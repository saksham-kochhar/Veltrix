# Offline model download plan

## Goal

Keep saved bytes through pauses, connection drops and process death. Let users resume from the app or notification and load only a verified model.

## Current behavior

The Qwen download in `cherryAiViewModel.kt` writes directly to the final `.task` file. A transfer error deletes the file and resets progress. Startup accepts files larger than 1.4 GB, and `Screen/Homeui.kt` assumes a total of 1,500 MB.

## Verified model identity

On 31 December 2026, the [Hugging Face model endpoint](https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_seq128_q8_ekv4096.task) returned HTTP 302 with these headers. A GET using the pinned revision and `Range: bytes=1-1` followed the redirect and returned HTTP 206 with `Content-Range: bytes 1-1/1567364648`.

- Repository revision from `X-Repo-Commit` is `60257f9f1d00ca1f24cc5ce3b829b4139be1ca2b`.
- Expected size from `X-Linked-Size` is 1,567,364,648 bytes.
- Expected SHA-256 from `X-Linked-ETag` is `98c289e1c43cc592ac535594d5de4bdde449e8dc012ac66909064b6880f8b717`.

Bundle these values and the filename in the app. The review confirmed all three headers. Use the pinned revision in place of `main` for every request. Future model upgrades must update the values together.

## Dependencies, manifest and backups

- Add OkHttp and AndroidX Preferences DataStore in `app/build.gradle.kts`. Reuse WorkManager 2.11.1. Use one application-scoped DataStore in `noBackupFilesDir` for device-local transfer state. Await the persisted pause intent before cancelling work.
- Add `android.permission.FOREGROUND_SERVICE` and `android.permission.FOREGROUND_SERVICE_DATA_SYNC` to the manifest. Merge `androidx.work.impl.foreground.SystemForegroundService` with `tools:node="merge"` and `android:foregroundServiceType="dataSync"`. Pass the dataSync type in `ForegroundInfo` and inspect the merged manifest.
- Store new models and partials in `filesDir/offline_models/`. Exclude that directory and the exact legacy root filename `Qwen2.5-1.5B-Instruct_seq128_q8_ekv4096.task` in `backup_rules.xml` and both cloud-backup and device-transfer sections of `data_extraction_rules.xml`. [Android backup paths](https://developer.android.com/identity/data/autobackup) require literal paths. Update discovery, loading and deletion together. Move verified legacy files by same-filesystem rename under the model lock.

## Background execution and state

- Use one unique WorkManager `CoroutineWorker` with `ExistingWorkPolicy.KEEP` for both Homeui entry points. Promote it to foreground before transferring. Declare the dataSync service type and foreground service permissions. Keep the ViewModel responsible for UI actions and observing state.
- Account for [Android 15 dataSync time limits](https://developer.android.com/develop/background-work/services/fgs/timeout) and [Android 16 job quotas](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running). On interruption close streams, preserve progress and let WorkManager reschedule eligible work. Offer manual Resume if scheduling is blocked. Test on API 30, 35 and 36.
- Use an application-scoped repository exposing a `StateFlow` to Compose and notifications. Track Idle, Queued, Downloading, Waiting for connection, Paused, Verifying, Ready and Failed. Persist user intent, model identity and retry count. Recover the offset from the actual `.part` length.
- Serialize state transitions, publication, loading and deletion with a per-model mutex. Keep network reads and hashing outside the lock. Check the active transfer ID before publishing. Pause records intent, cancels the HTTP call and pending work, and waits for cleanup before allowing Resume. Reject deletion during transfer or verification. Close the engine before deleting an installed model. Startup refresh only observes files and schedules validation.
- On process restart reconcile the saved intent with WorkManager and disk. Resume eligible active work automatically. Honor manual pauses and offer Resume for interrupted work with no live job. After a force stop, recover when the user opens the app again.
- On API 31+ handle [ForegroundServiceStartNotAllowedException](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start) explicitly at foreground promotion, including wrapped failures. Persist Paused with a reason requiring user action, preserve bytes and stop automatic retries. Offer Resume when the app is visible. Reconcile stopped work on reopening if the system interrupts promotion before the worker can record the outcome.

## Transfer and recovery

1. Check free space with the installed model still present. Require free bytes ≥ remaining download bytes + 128 MiB headroom. The installed file already reduces available space. A fresh upgrade needs room for both models at peak. If space is insufficient, keep the installation and report the shortfall. Write to a same-directory `.part` file.
2. Use OkHttp with automatic redirects disabled. Resolve the pinned URL afresh on every attempt. Follow up to five HTTPS redirects manually, rebuilding each GET with `Accept-Encoding: identity` and the requested Range. Keep signed URLs in memory only. Check the Hub revision, linked size and linked digest against the bundled values before accepting bytes.
3. For a nonzero offset request `Range: bytes=<offset>-`. Append only on 206 with a matching start, valid end and exact total in `Content-Range`. Bound writes to the declared range. For a 200 full response truncate before writing. Reject mismatched metadata or invalid ranges. Discard stale partial data when the bundled identity changes.
4. Verify immediately if the partial length equals the expected size. On 416 recheck disk length and any reported total. Verify a complete matching file. For an inconsistent offset restart once from zero, then report failure if it recurs.
5. Retry transient network failures, premature EOF, HTTP 408, 429 and 5xx up to five times after the initial attempt. Use delays of 2, 4, 8, 16 and 32 seconds, honoring longer Retry-After values. Re-resolve an expired CDN link within that budget. Show Waiting for connection during retries. Preserve bytes and offer Resume on exhaustion. Surface local storage, permission and permanent HTTP errors immediately.
6. Require a matching SHA-256 before publication. The Hub redirect headers identify the requested file. Stream the saved bytes through SHA-256 on an IO dispatcher after checking exact length. Show Verifying during hashing. On mismatch discard the corrupt partial and offer a fresh download. Atomically rename the verified file to `.task` under the model lock, then refresh the list and load it. Recover a crash after rename by validating the installed file.
7. Validate legacy installations offline against the bundled size and digest once. Cache successful verification against file identity, size and modification time. Recheck on change. Preserve unmatched files for explicit replacement or deletion and keep them out of the loader.

## Controls and notifications

- Show actual downloaded bytes, total and percentage in both entry points. Offer Pause while transferring or waiting and Resume for saved progress.
- Offer an unmetered-only option using WorkManager network constraints. Preserve progress on a switch to metered data and show the reason for waiting. Apply the saved preference to every retry.
- Show a foreground progress notification with Pause. Replace it with a paused notification with Resume when work stops. Route actions through the same repository as Compose. Retain completion and terminal failure notifications. Keep in-app controls available when notification permission is denied.

## Acceptance checks

- Block background foreground-service promotion after process death and confirm manual Resume works from the visible app.
- Check backup and device-transfer exclusions for legacy and current files, partials and transfer state. Test an upgrade with insufficient space and verify the old installation stays usable.

- Drop connectivity for one second and confirm recovery from the saved offset. Check retry timing, exhaustion and pause during backoff.
- Kill the process mid-transfer, during verification and immediately after rename. Confirm recovery without duplicate work. Reopen after a manual pause and confirm no network request until Resume.
- Start from both entry points and use notification actions during rapid pause/resume. Verify one writer and consistent progress.
- Test expired redirects, ignored ranges, wrong offsets, changed identity and 416 with complete and incomplete partial files. Confirm a complete partial goes directly to verification.
- Test low storage, disk exhaustion, truncated data and same-size corruption. Confirm only verified bytes reach the loader.
- Validate existing installations offline. Exercise refresh, deletion and loading during publication. Test metered transitions, denied notifications, service timeout and job quota interruption.

## Review

Implementation starts after approval of this plan.
