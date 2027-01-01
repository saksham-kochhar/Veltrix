# Image generation and attachments plan

Last updated: 30 December 2026

## Goal

Let online users attach images and documents to chat, and generate or edit images, from the plus button in the composer. Show only the actions that the selected model and the user's plan support.

Delivery is in two phases. Phase 1 is attachments. Phase 2 is image generation and editing.

## Current state

### App
- `Homeui.kt` has a plus button, an "Add media" sheet and an image picker. The picked file is shown as "Media attached" but is never sent or saved.
- The plus button is hidden for **every** model today: the backend sends no image-support field and every app default is `false`.
- Chat messages are plain text in requests, in local history and in Firestore.
- Retry and queued messages keep only text.
- There is no `FileProvider`, so files cannot be shared yet.

### Backend
- `/v1/models` returns plan access, availability, pricing and context length, but no input or output types.
- Token estimates, trimming size and message building assume text.
- There is no image route, image model list or media storage.
- Paid wallets are already metered in US dollars: plan price minus a 20% margin, converted at the live USD/INR rate when the billing period starts.

### Already done (local, not yet committed or deployed)
- Router models with a `-1` price are no longer billed. They caused negative charges for Ultra users on Auto.
- The current message is no longer sent twice.
- The wallet can hold and settle an exact dollar amount (`cost_usd_micros`), and settles each request only once.
- Money and free credits held by running requests count against limits. Holds abandoned for an hour are released.
- A request blocked only by another running one gets its own message.
- `/v1/meta` is rate and size limited per user.
- A model is disabled only after 3 different users fail on it within 10 minutes. Refused requests and account problems do not count.
- History trimming keeps instructions, profile, summary and the current message.
- The app no longer allows plain HTTP.
- The app is not in production, so there are no older installed versions or real user data to protect.
- The exchange rate has a backup provider and falls back to the last live rate.

## Decisions

Confirmed on 30 December 2026.

| Question | Decision |
|---|---|
| Where is media stored? | On the phone only |
| Which plans get image generation? | All paid plans, not free |
| What is charged? | The cost OpenRouter reports |
| File types in the first release | Images and PDF |
| Attachment limits | Up to 4 files and 10 MB in total per request |
| How are files uploaded? | Base64 inside the chat request, with no server-side file storage |
| How long are attachments resent? | With their turn and the next 2 user messages |
| When are phone files deleted on account deletion? | At the deletion request, with a warning |
| Phone storage limit | 200 MB, removing the oldest files first |
| Who picks the model for Auto? | The backend |

**Still open (does not block phase 1)**
- Whether to extract text from non-PDF files later.

## Product behavior

1. **Plus button:** shown online when the selected model accepts an attachment, or when the user can generate images. Hidden offline.
2. **Menu actions:** "Attach image", "Attach file" and, in phase 2, "Generate image". Unavailable actions explain why.
3. **Attachments:** show name, type and thumbnail, allow removal before sending, and keep a summary in the chat bubble.
4. **Generation:** a separate flow with prompt, model and only the options that model supports. Show the expected price before generating. An attached image can be used as an edit input when the model allows it.
5. **Results:** preview, save, share and report.

## Phase 1: attachments

### Storage and message format (do this first)
- Each attachment has an ID, type (`image` or `pdf`), display name, MIME type and size.
- Copy picked files into app storage, named after the attachment ID. Do not rely on temporary picker grants.
- Save attachment details (never file bytes) inside their message, in local history and in the Firestore chat document. Messages need no ID, and existing chats need no migration.
- Include attachment details in the chat document size check.
- A missing file shows "attachment not on this device".
- Exclude the media folder from Android backup.
- Keep at most 200 MB of files, removing the oldest first.
- **Account deletion:** the app deletes phone files before signing out, after warning that they cannot be restored during the 30-day window. Other devices delete their copies when they next run and see the deleted account. Server chat documents follow the existing account deletion.
- **Chat deletion:** the app has none yet. When added, it must delete that chat's files.

> **Review comment**
> - **What was wrong:** Attachment records were linked to message IDs that do not exist, in a separate collection with its own rule and deletion step.
> - **Fix:** Keep the details inside the message and give the attachment its own ID.
> - **Why it is required:** The separate collection only protected older app versions, and there are none. All test devices must use the new build.

### Request format

Text-only requests are unchanged. `attachments` is optional, on the current message and on history entries.

```json
{
  "message": "What is in this?",
  "attachments": [
    { "id": "a1", "type": "image", "name": "photo.jpg",
      "mime_type": "image/jpeg", "data": "<base64>" }
  ],
  "history": [
    { "role": "user", "content": "Read this", "attachments": [] }
  ]
}
```

The backend converts each attachment to an OpenRouter content part: `image_url` with a data URL for images, `file` for PDFs.

| Status | Meaning |
|---|---|
| `400` | The chosen model cannot read this attachment |
| `413` | Too many files or too large |
| `415` | Unsupported file type |
| `422` | Damaged file, or a PDF over 20 pages |

### Model selection
- **Auto, paid plan, with an image:** the cheapest allowed paid model that reads images; a free one only if no paid model can.
- **Auto, free plan, with an image:** the free router, with image-capable backups only.
- **PDF:** any model. Use native file input where the model has it; otherwise set the `cloudflare-ai` converter explicitly. Unset, OpenRouter uses `mistral-ocr` at $2 per 1,000 pages. The free converter may read scanned pages poorly.
- **Chosen model cannot read images:** ask the user to pick another. Never switch silently.
- Return `supports_image_input` from `/v1/models`. Treat missing capability data as unsupported.

### Cost
- **Hold:** 3,000 tokens per image and 1,500 per PDF page, up to 20 pages. These are starting assumptions to tune after real tests.
- **Charge:** deduct the `usage.cost` OpenRouter returns, using the wallet's `cost_usd_micros`. The chat 1.2 multiplier does not apply. If the cost is missing, use the token calculation. Free-plan credits stay token based.
- **New work:** read `usage.cost` from the chat stream, and add a PDF page-counting library to the backend.

> **Review comment**
> - **What was wrong:** There was no request format, no rule for Auto and no way to estimate the cost of a file.
> - **Fix:** Define all three.
> - **Why it is required:** The app and backend cannot be built separately without an agreed format, and a hold is needed before a request is sent.

### Backend
- Authenticate every request. Validate actual bytes and MIME signatures, not only the file name or declared type. Reject archives, and never fetch URLs supplied by the client.
- Allow 4 files and 10 MB of file data per request, including files resent from history (about 13.4 MB once encoded). Server middleware enforces a 15 MB body limit while bytes arrive, before parsing. Do not rely on `Content-Length`.
- Limit concurrent attachment requests per user.
- Resend an attachment with its turn and the next 2 user messages. Over 10 MB, drop the oldest first and add a text note naming it.
- Make token estimates and trimming handle images and files.
- Never log file contents.
- Release the hold on any failure.
- Tell users before their first upload that the content goes to the model provider.

### App
- Use the Android photo picker for images and the document picker for PDFs.
- Resize images to 1536 px at most. Check limits and show clear errors.
- Keep attachments on retry, on queued messages and until a send succeeds.
- Titles and context summaries are built from text, so note attachment names in them.

## Phase 2: image generation and editing

> **Replaced by [IMAGE_GENERATION_PLAN.md](IMAGE_GENERATION_PLAN.md).** Follow that document. The notes below are kept only as history, and differ from it (for example, it never deducts an estimated cost).

### Billing flow
1. The app sends a unique request ID. A repeated ID returns the existing job, so a retry never charges twice.
2. The server holds an estimated cost, in the same transaction that checks the monthly, daily and 12-hour limits.
3. The server starts an OpenRouter image job (`POST /api/v1/images/jobs`) and records the job ID with the hold.
4. The app polls the server, which polls OpenRouter.
5. On success, charge `usage.cost` and remove the hold. If the cost is missing, look it up by the job's generation ID. On failure, remove the hold and charge nothing.
6. The app downloads the image and saves it on the phone. OpenRouter's links expire within 24 hours and should be treated as secrets.

**Deadline for unsettled jobs**

Resolve every known job within 20 hours of starting it. `submission_unknown` is the exception: keep its hold until manual reconciliation determines whether OpenRouter accepted it.

| State at the deadline | Action |
|---|---|
| Completed, cost found | Charge the cost |
| Completed, cost still unknown | Make a provisional debit at the held estimate and flag the job for review |
| Failed | Release the hold |
| Submission outcome unknown, or no job ID was saved | Mark `submission_unknown`, keep the hold, include it in wallet limit calculations, and flag for manual review against OpenRouter activity records. It does not occupy the active image-job slot, so the user can submit another job. Never deliver an image unless a matching completed job is confirmed. Release only after review confirms no accepted generation (or a confirmed failed job). |

> **Review comment**
> - **What was wrong:** A job with an unknown cost could wait forever, and nothing said what to charge.
> - **Fix:** A 20-hour deadline with one action for each state.
> - **Why it is required:** OpenRouter keeps job results for 24 hours. Without a deadline, a user's money stays held, or the generic cleanup releases it and the image is free.

- **Correcting a provisional debit (new work).** The wallet settles each request only once. Add a separate adjustment that records the old and new amounts and moves the difference in the current billing period. If the period has ended, record it without changing the new period's balance.
- **Holds across periods (new work).** A billing period reset clears all holds. A `submission_unknown` job must stay on record so review can still settle it.
- **Manual review owner.** Name who reviews flagged jobs and how often. Proposed: daily. Without a job ID, records can only be matched by time, model and cost.

> **Review comment**
> - **What was wrong:** An uncertain job start led to releasing the hold, and provisional charges could not be corrected by the current wallet.
> - **Fix:** Keep the hold as `submission_unknown` without blocking the user's next job, and add an adjustment step.
> - **Why it is required:** OpenRouter may have accepted and billed the job even though the server never saved its ID.

**Required before launch**
- **Settle before releasing.** The current cleanup (`_expire_stale_holds`) releases any hold after an hour. It must skip image holds, which follow the deadline above.
- **Scheduled cleanup.** Run it at least hourly to settle jobs for users who do not come back.
- **One job per user at a time.** Reject a second image request while one is unsettled.
- A `submission_unknown` job retains its wallet hold but does not occupy the one-active-image-job slot while awaiting manual reconciliation.
- **Strict limit check (new work).** Reject an image request when spent + held + estimate would exceed the monthly, daily or 12-hour limit, even if nothing else is held. Chat keeps its current rule.

> **Review comment**
> - **What was wrong:** The one-job heading no longer contained the one-job rule, and the limit rule was described as if it already existed.
> - **Fix:** State the two rules separately and mark the strict check as new work.
> - **Why it is required:** Today the wallet admits a request with nothing else held, even if its estimate exceeds the 12-hour or daily limit. For an image with a known price, that would let users overshoot every window.

- **Account check.** Async jobs need stored image URLs enabled on the OpenRouter account and no zero-data-retention setting. Confirm with one test generation that the job returns a cost. If this check fails, phase 2 waits for a new design.
- **Polling and cancellation.** App cancellation should stop local polling and clearly state whether provider work may continue. Only offer “cancel generation” as a true cancel if the provider exposes and confirms job cancellation; otherwise the server must continue polling/reconciling the accepted job.
- **Idempotency scope.** Persist request ID, owner, input hash, provider job/generation ID, state, hold and settlement result. Reject reuse of a request ID with different input, and return the existing state for an identical retry.

### Models and pricing
- Read the list from `GET /api/v1/images/models` and prices from each model's `endpoints` URL.
- Start with a short allowlist of flat per-image models, so estimates are reliable. Add token-priced models later.
- Return `can_generate_images` for Auto, based on plan and available models. `openrouter/auto` is not an image model.
- Enforce plan access and limits on the server.
- Do not hard-code public-facing prices or request limits from a sample exchange rate. Calculate from the currently selected endpoint's pricing and current wallet policy, show an estimate with an explicit “may vary” label, and enforce the server-side cap.

> **Review comment**
> - **What was wrong:** The plan offered the synchronous image endpoint as a fallback without designing it.
> - **Fix:** Removed. Async jobs are the only path.
> - **Why it is required:** The synchronous endpoint returns image data rather than a URL by default, and a dropped connection loses the paid result. It would need its own billing and recovery design.

**Estimated Pro allowance (planning snapshot, 30 December 2026)**, at ₹93.48 per dollar with no chat use. Prices and the exchange rate change, so the app must calculate them live; these figures are not guaranteed allowances.

| Model | Price per image | Per 12 hours | Per day |
|---|---|---|---|
| Seedream 5.0 Lite | $0.035 (about ₹3.3) | 3 | 7 |
| FLUX 3 at 1K | $0.048 (about ₹4.5) | 2 | 5 |

> **Review comment**
> - **What was wrong:** The allowance figures had been removed.
> - **Fix:** Restored and labelled as estimates.
> - **Why it is required:** Which plans get images cannot be decided without knowing how many images each plan buys.

### Margin check
The 20% margin is built into the wallet budget. Image requests ultimately deduct exactly the cost OpenRouter reports; the chat 1.2 multiplier does not apply to image charges. An estimate is only a hold until settlement. If a completed job's usage is missing at the 20-hour deadline, the estimate may be debited provisionally, but the ledger must be adjusted when the exact provider cost is found. Confirm the 20% wallet margin covers OpenRouter credit purchase fees, payment fees, any app store cut and tax.

> **Review comment**
> - **What was wrong:** The plan did not say whether the 20% margin applies to the wallet budget or to each image.
> - **Fix:** State that it is built into the budget and images debit the reported cost.
> - **Why it is required:** Applying it twice would overcharge users, and applying it nowhere would lose money.

### App
- Generation screen with model, options and price.
- Progress, stop-waiting, failure and finished states. Resume polling after the app restarts. Distinguish stopping the screen from canceling provider work.
- Preview, save and Android share sheet (add a `FileProvider`).
- Report control for generated images and a reachable report intake flow. Add safeguards for disallowed content as part of launch readiness; reporting is required alongside prevention and response handling.
- Never expose OpenRouter signed URLs in chat history, analytics or crash logs. Download outputs promptly to app-owned storage and share through a content URI with temporary read permission.

## Verification

- Text-only chat and streaming behave as before.
- Unsupported types, oversized files, a PDF over 20 pages and picker cancellation.
- Over 4 files or 10 MB is rejected by app and server; an oversized body is rejected even with a false `Content-Length`.
- Attachments survive retry, queueing and app restart.
- Auto never sends an image to a model that cannot read it, including backups.
- A long chat with several files drops the oldest and still sends the new message.
- The wallet is charged the reported cost, and the hold is released on failure.
- Account deletion removes phone files. The 200 MB limit removes the oldest first.
- Repeated request IDs, parallel requests, failed jobs, missing cost and abandoned jobs charge correctly.
- Each job deadline state settles correctly; a `submission_unknown` job survives a billing period reset.
- A provisional debit can be corrected once, in either direction.
- One chat and one generation against real Firestore.

## Delivery order

1. Commit the finished fixes.
2. Attachment format in the app's messages and history.
3. Request format, capability fields, model selection and image attachments, with the plus menu.
4. PDF attachments.
5. One test image generation, then finish the phase 2 design (below).
6. Image generation billing and endpoints.
7. Generation screen, results, sharing and reporting.

**Phase 2 is not ready to build.** It still needs: the app's job endpoints, how generated images are saved in chat history, limits for edit inputs, where reports go, and the test generation.

## References

- [Image Generation API](https://openrouter.ai/docs/guides/overview/multimodal/image-generation)
- [PDF Inputs](https://openrouter.ai/docs/guides/overview/multimodal/pdfs)
- [Models API](https://openrouter.ai/docs/guides/overview/models)
