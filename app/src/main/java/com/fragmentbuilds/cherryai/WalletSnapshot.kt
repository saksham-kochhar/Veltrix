package com.fragmentbuilds.cherryai

import org.json.JSONObject

data class WalletSnapshot(
    val window12hUsedPercent: Int = 0,
    val freeOnlyMode: Boolean = false,
    val tier: String = "free",
    val monthlyUsedPercent: Int = 0,
    val monthlyRemainingPercent: Int = 100,
    val dailyUsedPercent: Int = 0,
    val dailyRemainingPercent: Int = 100,
    val dailyAlertLevel: Int = 0,
    val monthlyAlertLevel: Int = 0,
    val dailyAlertMessage: String = "",
    val monthlyAlertMessage: String = "",
    val periodEnd: String = "",
    val limitBlockReason: String = "none",
    val creditsUnlockAt: String = "",
) {
    companion object {
        fun fromJson(obj: JSONObject): WalletSnapshot = WalletSnapshot(
            window12hUsedPercent = obj.optInt("window_12h_used_percent", 0),
            freeOnlyMode = obj.optBoolean("free_only_mode", false),
            tier = obj.optString("tier", "free").ifBlank { "free" },
            monthlyUsedPercent = obj.optInt("monthly_used_percent", 0),
            monthlyRemainingPercent = obj.optInt("monthly_remaining_percent", 100),
            dailyUsedPercent = obj.optInt("daily_used_percent", 0),
            dailyRemainingPercent = obj.optInt("daily_remaining_percent", 100),
            dailyAlertLevel = obj.optInt("daily_alert_level", 0),
            monthlyAlertLevel = obj.optInt("monthly_alert_level", 0),
            dailyAlertMessage = obj.optString("daily_alert_message", ""),
            monthlyAlertMessage = obj.optString("monthly_alert_message", ""),
            periodEnd = obj.optString("period_end", ""),
            limitBlockReason = obj.optString("limit_block_reason", "none"),
            creditsUnlockAt = obj.optString("credits_unlock_at", ""),
        )
    }
}
