package org.greensidegaming.chalkboard.data.inbox.ocr

/** The household used up its receipt scans. [scope] is "daily" or "weekly". */
class ScanLimitException(val scope: String) : Exception("$scope scan limit reached") {
    val userMessage: String
        get() = if (scope == "weekly") {
            "Weekly scan limit reached. Try again later this week."
        } else {
            "Daily scan limit reached. Try again tomorrow."
        }
}
