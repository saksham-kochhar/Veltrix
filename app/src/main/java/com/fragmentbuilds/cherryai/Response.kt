package com.fragmentbuilds.cherryai

data class Response(
    val message : String,
    val Role : String,
    /** Set on a User message that could not be sent/answered; the UI shows it with Retry. */
    val error : String? = null
)

/** True when the model bubble is a rate/credit limit from the server (show offline fallback). */
fun Response.isLimitExhaustedMessage(): Boolean {
    if (Role != "Model") return false
    val lower = message.lowercase()
    return lower.contains("daily free request limit") ||
        lower.contains("daily credit limit") ||
        lower.contains("12-hour credit limit") ||
        lower.contains("your credit limit has been reached")
}
