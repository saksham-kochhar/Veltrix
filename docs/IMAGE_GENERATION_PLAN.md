# Image Generation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task by task.

Last updated: 30 December 2026. This replaces the Phase 2 section of `IMAGE_ATTACHMENTS_PLAN.md`.

**Goal:** Paid users can create images, edit them, remove backgrounds and report a bad result. They pay what OpenRouter charges.

**Architecture:** The app asks our backend to start an image job and then checks on it. The backend holds money in the wallet, sends the job to OpenRouter, and deducts the real cost when OpenRouter reports it. The phone keeps the lasting copy; a temporary copy sits in a private Backblaze B2 bucket until the phone has it.

**Tech stack:** Kotlin and Compose (app), FastAPI and Firestore (backend), OpenRouter image jobs API.

**Code locations:** backend paths start at `Backend/veltrix-backend-main/veltrix-backend-main/`, a separate git repository. The server that runs is the top-level `main.py`, not `app/main.py`.

---

## 1. What the user sees

1. The plus menu has **Generate image**. With an image attached it offers **Edit image** and **Remove background**.
2. A screen asks for a description and a shape (square, portrait, landscape). The model is **Auto** unless the user picks one.
3. Before starting, it shows the estimated price in rupees, marked "may vary".
4. While it runs, a progress card appears in the chat. Closing the screen or the app does not stop the job.
5. The app downloads the image in the background, even if closed, and sends a notification. It appears in the chat with **Save**, **Share**, **Edit** and **Report**.
6. A failure shows a plain message and costs nothing.

Free users see the option with "Available on paid plans".

## 2. Which model is used

The action the user taps decides the model. The backend never guesses from the wording.

| Action | Model | Price per image | Settings sent |
|---|---|---|---|
| Generate | `bytedance-seed/seedream-5-0-lite` | $0.035 | 2K, JPEG |
| Edit | `black-forest-labs/flux-3-image` | $0.048 at 1K | 1K |
| Remove background | `recraft/remove-background` | $0.01 | none |

- A user can choose Seedream or FLUX 3 by hand for generate and edit.
- The resolution is fixed by the backend. FLUX 3 costs $0.607 at 4K, so the app must not be able to ask for it.
- The list lives in one backend file, so a model can be changed without an app update.
- A model is offered only if OpenRouter still lists it. Prices are read from OpenRouter, not copied from this table.

## 3. What the app and backend say to each other

All calls need the user's sign-in token.

| Call | Purpose |
|---|---|
| `GET /v1/images/options` | May this user generate? Which models, at what estimated price? |
| `POST /v1/images` | Start a job |
| `GET /v1/images/{request_id}` | Check a job |
| `POST /v1/images/{request_id}/received` | The phone has saved the image; delete our copy |
| `POST /v1/reports` | Report a result |

**Start a job.** The app sends `request_id` (a new random ID made by the app), `action` (`generate`, `edit` or `remove_background`), `prompt`, `aspect_ratio`, optional `model`, and `attachments` in the same format as chat.

**Why the app makes the ID:** if the connection drops, the app sends the same ID again and gets the existing job back. The user is never charged twice. The same ID with different content is rejected.

**Retry key to OpenRouter.** The backend sends an `Idempotency-Key` made from the user ID and request ID. Resending an identical request within 24 hours returns the original job instead of starting another. A different body returns 422; 409 means it is still being sent (up to 15 minutes), then 503 means the outcome is unresolved. We do not store the prompt or input images, so the app keeps them until the job is accepted and resends exactly the same request. Do not change the OpenRouter API key while jobs are open: a new key starts a new scope.

**Check a job.** The answer has `state`, and when finished, the download links and the cost.

| State | Meaning | Money |
|---|---|---|
| `submitting` | Being sent to OpenRouter | Held |
| `running` | OpenRouter is working | Held |
| `completed` | Image ready | Deducted |
| `failed` | No image | Released |
| `cost_pending` | Image ready, cost not reported yet | Held |
| `submission_unknown` | We don't know if OpenRouter received it | Held |

| Error | Meaning |
|---|---|
| 402 / 429 | Not enough balance, or a 12-hour, daily or monthly limit |
| 403 | Free plan |
| 409 | Another image job is still running, or the ID was reused with different content |
| 413 / 415 / 422 | Too large, wrong file type, or damaged |

**Input limits.** Edit: up to 4 images and 10 MB. Remove background: exactly 1 image. FLUX 3 needs each side to be at least 256 px. The existing checks in `app/attachments.py` are reused. PDFs are refused.

## 4. How money works

1. **Hold.** The backend holds the estimated price. The job is refused if spent + held + estimate would pass the monthly, daily or 12-hour limit.
2. **Send.** It calls `POST https://openrouter.ai/api/v1/images/jobs`.
3. **Deduct.** When the job completes, it deducts exactly `usage.cost`, even if that is more than the estimate or the balance. No 1.2 multiplier and no extra margin: the margin is already in the wallet budget.
4. **Release.** A failed job costs nothing, because OpenRouter does not bill failed image jobs.

**Negative balance.** The app shows it as negative, paid requests are blocked while it is below zero, and the debt comes out of the next period's budget (₹800 budget with a ₹20 debt starts at ₹780). A cost that arrives after the reset comes out of the new balance. Money still on hold stays on hold through a reset.

**When the cost is unknown.** Nothing is deducted by guess. The money stays on hold.

- `cost_pending`: the backend keeps checking. OpenRouter keeps a job readable for 24 hours.
- `submission_unknown`: happens if the server restarts or the connection drops while sending. The job does not block new jobs. Neither does `cost_pending`, or any job flagged for review; their money stays held. A paid image that could not be delivered is flagged `image_not_delivered`.
- After 20 hours either one is flagged `needs_review`. You compare it with your OpenRouter activity page, then settle it through an admin call with the real cost, or release it.

**What counts as a failure when sending.** A clear refusal from OpenRouter (400, 401, 402, 403, 429) releases the hold. A timeout or server error after sending is `submission_unknown`, because OpenRouter may have accepted it.

**One job at a time** per user. Checking for a running job, creating the job and holding the money happen in **one Firestore transaction**, so two requests at once cannot both start and no hold can be left without a job.

## 5. What is stored

**Firestore `image_jobs`** (written only by the backend): user ID, request ID, a fingerprint of the input, action, model, OpenRouter job ID, state, hold ID, held amount, final cost, error, times, and `needs_review`. No prompt, image or download link is stored.

**Temporary copy (Backblaze B2).** When a job completes, the backend downloads the image from OpenRouter and saves it to the private bucket under `generated/{user}/{request}/`. The app gets a 1-hour link to our copy, renewed on each check. The copy is deleted when the app reports it has saved the image; after 7 days the link stops working, and a bucket rule deletes the file a day later. Account deletion removes it too. The code is in `app/media_storage.py`.

**On the phone:** the finished image goes into the same `media` folder as attachments. It is therefore covered by the 200 MB limit, backup exclusion and account-deletion cleanup. The chat message stores only the ID, name, type and size.

**Download links** work for anyone who has them until they expire. Never put them in logs, chat history or crash reports.

**Editing a generated image** uses the Edit button, which attaches that image to a new request. Images in assistant messages are never resent with normal chat; the backend rejects that.

## 6. Reports

- The button opens a list of reasons (unsafe or offensive, real person, copyright, poor result, other) and an optional note.
- The app sends the reason, note, prompt, model, request ID and a smaller copy of the image (longest side 1024 px, JPEG). It tells the user this image will be shared with you.
- The app shrinks the copy until it is under 500 KB before sending.
- You review new reports daily. When filters miss something, block that kind of request or remove the model. Google Play requires reports to inform filtering.
- The backend saves it in Firestore `reports` with status `new`. The copy is kept inside the document, so Firebase Storage is not needed.
- You read reports in the Firebase console now. The admin panel will use the same collection later.
- Each user can send at most 10 reports a day.
- Content blocking relies on the model providers' own filters.

## Global constraints

- Paid plans only; a paid user whose balance is used up cannot generate.
- Charge the OpenRouter cost. Never deduct an estimate.
- The server keeps an image only as a temporary copy (downloadable for 7 days, deleted a day later), or in a report the user chooses to send.
- Server checks every rule; the app's checks are only for convenience.
- Never log prompts, image bytes or download links.

## Review focus

1. The app retries after a lost connection: one job, one charge.
2. The monthly period resets while a job is on hold: the hold survives and is settled once.
3. The app is closed during a job: the image appears when it is reopened.
4. The phone stays offline past the storage period: show "image expired", not a crash.
5. A transparent background-removal result stays transparent (PNG, never converted to JPEG).

---

## Task 0: Check the real account (do first)

Parts of this plan depend on behaviour the OpenRouter documentation does not state.

- [ ] Turn on stored image URLs and turn off zero data retention in the OpenRouter account. Image jobs return 400 otherwise.
- [ ] Run one job per model in the table. Costs about $0.10.
- [ ] Send a job with an `Idempotency-Key`, ignore the reply, resend it, and check the same job ID comes back.
- [ ] Record: does the finished job return `usage.cost`? Does `GET /api/v1/generation?id=` return the cost if not? Does Recraft accept a request with or without a prompt? What does a finished job's response look like?
- [ ] Save the responses, with links removed, as test fixtures.

**If jobs return no cost and it cannot be looked up, stop.** The billing design would need changing.

## Task 1: Wallet changes

**Files:** `app/wallet.py`, `tests/test_wallet_holds.py`
**Produces:** `reserve_allowance(..., cost_usd_micros, strict=True, hold_kind="image")`

- [ ] Write failing tests:
  - `test_strict_hold_rejects_over_window_even_with_nothing_held`
  - `test_stale_cleanup_keeps_image_holds` (an image hold older than 1 hour stays reserved)
  - `test_holds_survive_a_period_reset_and_settle_once`
  - `test_debt_is_taken_from_the_next_period`
  - `test_negative_balance_blocks_paid_requests`
- [ ] Add `strict`: today a request passes with nothing held even if its estimate is over a limit.
- [ ] Add `hold_kind`: today `_expire_stale_holds` releases every hold after an hour, which would make images free.
- [ ] `_reset_period_wallet` must keep holds and carry over `max(0, spent - budget)`. Today it wipes both. Remove the matching period check in `_expire_stale_holds`.
- [ ] Return a negative remaining balance (`remaining_budget_usd_micros` clamps to 0 today) and show it in the app.
- [ ] Run all backend tests; commit.

## Task 2: Model list and prices

**Files:** create `app/image_models.py`, `tests/test_image_models.py`
**Produces:** `options(tier) -> list` and `pick(action, requested) -> (model_id, settings, estimate_micros)`

- [ ] Write failing tests: each action picks the model in section 2; an unknown or unlisted model is refused; FLUX is always 1K; missing price means unavailable, never free.
- [ ] Read prices from `https://openrouter.ai/api/v1/images/models/{id}/endpoints`, cached for one hour.
- [ ] Run tests; commit.

## Task 3: Job endpoints

**Files:** create `app/image_jobs.py` (router and states), `tests/test_image_jobs.py`; modify `app/openrouter.py` (submit and poll), `main.py` (include router, add `/v1/images` to the body size limit)
**Consumes:** Tasks 1 and 2.

- [ ] Write failing tests:
  - same ID twice gives one OpenRouter call and one hold; same ID with a new prompt gives 409
  - a second job while one runs gives 409
  - free plan gives 403
  - completed with cost deducts exactly that; failed releases
  - completed without cost becomes `cost_pending` and deducts nothing
  - timeout on submit becomes `submission_unknown`; a 402 from OpenRouter releases
  - one user cannot read another user's job
- [ ] Add `test_two_starts_with_different_ids_make_one_job` and `test_lost_response_is_recovered_with_same_key`.
- [ ] In one transaction: check for a running job, create the job, hold the money. `reserve_allowance` must accept the request ID instead of making its own.
- [ ] Ask OpenRouter for status only when the app or the cleanup asks. The server runs no background loop.
- [ ] On completion, copy the image with `media_storage.save`, return `link()` URLs, and add the `received` call that runs `delete_job`. Never store links.
- [ ] Run all tests; commit.

## Task 4: Cleanup and admin settling

**Files:** `app/image_jobs.py`, `app/internal_api.py`, `app/admin_api.py`, `app/account_deletion.py`

- [ ] Cleanup also copies finished images to B2 before OpenRouter's 24 hours end, retrying failed copies.
- [ ] Write failing tests: cleanup settles a finished job nobody checked; a job older than 20 hours with no cost is flagged and stays held; admin settle works once only; the cron call without the secret is refused.
- [ ] Add `POST /internal/jobs/image-cleanup`, protected by `CRON_SECRET`.
- [ ] Add `POST /v1/admin/image-jobs/{id}/settle`, taking a real cost or "release".
- [ ] Add `image_jobs` and `reports` to the data removed with an account.
- [ ] **Set up the trigger:** a Render cron job or an outside cron service calls the cleanup every 30 minutes. `main.py` has no scheduler.
- [ ] Run all tests; commit.

## Task 5: App

**Files:** create `ImageJobClient.kt`, `GeneratedImageStore.kt`, `Screen/ImageGenerationScreen.kt`; modify `Homeui.kt`, `Response.kt`, `cherryAiViewModel.kt`, `ChatAttachmentStore.kt`; add `FileProvider` to the manifest.

- [ ] Write failing unit tests for: the same request ID is reused on retry; state-to-screen mapping; assistant images are left out of chat history; a PNG result is saved as PNG.
- [ ] Save the request ID with the chat before calling the server, so a restart can resume.
- [ ] Check every 3 seconds for half a minute, then every 10 seconds, while the app is open. Use WorkManager to keep checking and download in the background until the job finishes.
- [ ] Call `received` only after the file is saved.
- [ ] Label the button "Hide", not "Cancel": OpenRouter offers no cancel, and the job may still be charged.
- [ ] Save to gallery through `MediaStore`; share through `FileProvider` with temporary read access.
- [ ] Tell the user before first use that the description and images go to the model provider.
- [ ] Run unit tests; commit.

## Task 6: Report button

**Files:** create `app/reports.py`, `tests/test_reports.py`, `ReportDialog.kt`; modify `main.py`, `Homeui.kt`

- [ ] Write failing tests: a report is saved with status `new`; an unknown reason or an image over 500 KB is refused; the 11th report in a day gets 429.
- [ ] Add the endpoint and dialog as in section 6.
- [ ] Run all tests; commit.

## Task 7: End-to-end check on a phone

- [ ] Generate, edit and remove a background with real money; compare each deduction with OpenRouter's activity page.
- [ ] Turn off the network just after tapping Generate, then turn it on.
- [ ] Close the app during a job and reopen it.
- [ ] Send a report and read it in the Firebase console.

---

## Before launch

- **Margin (your decision, affects chat too):** confirm the 20% covers OpenRouter's credit fee, payment fees, tax and any app store cut.
- Add image generation, the temporary server copy and reporting to the privacy policy.
- Check Google Play's current rules for AI-generated content.

## References

- [Image generation](https://openrouter.ai/docs/guides/overview/multimodal/image-generation)
- [Image models](https://openrouter.ai/api/v1/images/models)
