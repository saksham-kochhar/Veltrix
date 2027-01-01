package com.fragmentbuilds.cherryai

/** The current message has priority, then the two previous successful user turns. */
internal fun attachmentHistory(
    prior: List<Response>,
    summarizedUntil: Int,
    current: List<ChatAttachment>,
    available: (ChatAttachment) -> Boolean
): List<Response> {
    val recent = prior.indices.filter { prior[it].Role == "User" && prior[it].error == null }.takeLast(2)
    val start = minOf(summarizedUntil.coerceIn(0, prior.size),
        recent.firstOrNull { prior[it].attachments.isNotEmpty() } ?: prior.size)
    val history = prior.drop(start).toMutableList()
    val count = current.size
    val bytes = current.sumOf { it.size }
    val candidates = recent.flatMap { index ->
        prior[index].attachments.filter(available)
    }.toMutableList()
    while (candidates.isNotEmpty() && (count + candidates.size > ChatAttachmentStore.MAX_FILES ||
        bytes + candidates.sumOf { it.size } > ChatAttachmentStore.MAX_TOTAL_BYTES)) {
        candidates.removeAt(0)
    }
    for (index in recent) {
        val turn = prior[index]
        if (turn.attachments.isEmpty()) continue
        val retained = turn.attachments.filter { it in candidates }
        val missing = turn.attachments.filterNot(available)
        val dropped = turn.attachments.filter { it !in retained && it !in missing }
        val text = buildString {
            append(turn.message)
            if (missing.isNotEmpty()) append(" [Attachment not on this device: ${missing.joinToString { it.name }}]")
            if (dropped.isNotEmpty()) append(" [Skipped due to attachment limits: ${dropped.joinToString { it.name }}]")
        }
        history[index - start] = turn.copy(message = text, attachments = retained)
    }
    return history.mapIndexedNotNull { index, turn ->
        if (turn.error != null) null
        else if (index + start in recent) turn
        else turn.copy(attachments = emptyList())
    }
}
