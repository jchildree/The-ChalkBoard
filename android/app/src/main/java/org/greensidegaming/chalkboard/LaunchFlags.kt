package org.greensidegaming.chalkboard

// Features hidden for the first release because they cannot work yet. Turn one on only when
// what it needs is in place.
object LaunchFlags {
    // Needs the Play subscription "plus" and GOOGLE_PLAY_KEY_BASE64 on the server:
    // subscribing, Chalky's built-in chat and community recipes.
    const val PLUS = true

    // Needs ANTHROPIC_API_KEY on the server.
    const val RECEIPT_SCAN = false

    // Needs Google OAuth credentials and a callback that does not trust the household id.
    const val GOOGLE_CALENDAR = false

    // Needs SMTP settings on the server.
    const val CONTACT_FORM = false
}
