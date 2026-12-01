package org.greensidegaming.chalkboard.data.chalky

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri

const val GEMINI_PACKAGE = "com.google.android.apps.bard"
private const val GEMINI_WEB = "https://gemini.google.com/app"

enum class GeminiResult { OpenedApp, CopiedOpenedWeb }

// Gemini runs under whatever Google account the person is signed into there, so no
// API key or plan is involved. The reply stays in Gemini; nothing comes back to the app.
fun buildGeminiPrompt(context: String, question: String): String = buildString {
    append("You are helping a family run their household. Use the snapshot below to answer.\n\n")
    append("Household snapshot:\n")
    append(context.trim())
    append("\n\nQuestion: ")
    append(question.trim())
}

fun openGemini(context: Context, prompt: String): GeminiResult {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, prompt)
        setPackage(GEMINI_PACKAGE)
    }
    return try {
        context.startActivity(send)
        GeminiResult.OpenedApp
    } catch (e: ActivityNotFoundException) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Chalky question", prompt))
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GEMINI_WEB)))
        GeminiResult.CopiedOpenedWeb
    }
}
