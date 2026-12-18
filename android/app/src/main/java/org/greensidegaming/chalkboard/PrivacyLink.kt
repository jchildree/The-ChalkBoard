package org.greensidegaming.chalkboard

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** The policy lives on the server so it can change without an app update. */
fun openPrivacyPolicy(context: Context) = openServerPage(context, "/privacy")

/** The how-to guide is served the same way, from the backend's /guide page. */
fun openGuide(context: Context) = openServerPage(context, "/guide")

private fun openServerPage(context: Context, path: String) {
    val url = BuildConfig.API_BASE_URL.trimEnd('/') + path
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Read it at $url", Toast.LENGTH_LONG).show()
    }
}
