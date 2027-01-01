package com.fragmentbuilds.cherryai

private val requestPrefix = Regex(
    """^(?:(?:please|(?:can|could|would|will) you|i (?:want|need)(?: you)? to|i(?:['’]d| would) like(?: you)? to|i (?:have|had) to)\s+)+"""
)
private val whitespace = Regex("""\s+""")
private val imageCommand = Regex(
    """^(?:generate|create|make|produce|render|design|show|give|send|draw|paint)\s+""" +
        """(?:(?:me|us|for me|for us)\s+)?(?:(?:a|an|the|one|new|another)\s+)?""" +
        """(?:(?:realistic|photorealistic|digital|cartoon|beautiful|cute|custom|artistic|3d|high-resolution|square|portrait|landscape|watercolor|black and white)\s+)*""" +
        """(?:image|picture|photo(?:graph)?|illustration|drawing|painting|artwork|sketch|poster|logo|wallpaper|portrait|icon|banner|avatar)\b""" +
        """(?!\s+(?:prompts?|descriptions?|captions?|ideas?|generators?|generation|code|files?|urls?|links?|analysis|search|metadata)\b)"""
)
private val drawingCommand = Regex("""^(?:draw|paint|sketch)\s+(?!a conclusion\b|attention\b|a blank\b|out\b|up\b|me a plan\b)\S""")
private val editCommand = Regex("""^(?:edit|modify|retouch|transform|change)\s+(?:this|the|my|these|attached|image|photo|picture)\b""")
private val removeBackground = Regex("""^remove\s+(?:the\s+)?background(?:\s+from\s+(?:this|the|my)\s+(?:image|photo|picture))?[.!?]*$""")

internal fun imageRequestAction(text: String, attachments: List<ChatAttachment>): String? {
    if (attachments.any { it.type != "image" }) return null
    val command = text.trim().lowercase().replace(whitespace, " ").replaceFirst(requestPrefix, "")
    if (attachments.size == 1 && removeBackground.matches(command)) return "remove_background"
    if (attachments.isNotEmpty() && editCommand.containsMatchIn(command)) return "edit"
    if (!imageCommand.containsMatchIn(command) && !drawingCommand.containsMatchIn(command)) return null
    return if (attachments.isEmpty()) "generate" else "edit"
}
