package org.greensidegaming.chalkboard.ads

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import org.greensidegaming.chalkboard.BuildConfig
import org.greensidegaming.chalkboard.ui.theme.ChalkBorder
import org.greensidegaming.chalkboard.ui.theme.ChalkInk
import org.greensidegaming.chalkboard.ui.theme.ChalkPurple
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleWash

/** A small recipe-style ad card, labelled "Ad". Takes no space when there is no ad. */
@Composable
fun NativeAdCard(modifier: Modifier = Modifier) {
    val enabled by Ads.enabled.collectAsState()
    val ready by Ads.ready.collectAsState()
    if (!enabled || !ready) return
    val context = LocalContext.current
    var ad by remember { mutableStateOf<NativeAd?>(null) }
    DisposableEffect(Unit) {
        var gone = false
        AdLoader.Builder(context, BuildConfig.AD_NATIVE)
            .forNativeAd { if (gone) it.destroy() else ad = it }
            .build()
            .loadAd(AdRequest.Builder().build())
        onDispose {
            gone = true
            ad?.destroy()
        }
    }
    val loaded = ad ?: return
    val wash = ChalkPurpleWash.toArgb()
    val border = ChalkBorder.toArgb()
    val ink = ChalkInk.toArgb()
    val purple = ChalkPurple.toArgb()
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, ctx.resources.displayMetrics).toInt() }
            val label = TextView(ctx).apply { text = "Ad"; setTextColor(purple); setTypeface(typeface, Typeface.BOLD); textSize = 11f }
            val headline = TextView(ctx).apply { setTextColor(ink); setTypeface(typeface, Typeface.BOLD); textSize = 16f }
            val body = TextView(ctx).apply { setTextColor(ink); textSize = 13f; maxLines = 2 }
            val cta = Button(ctx).apply { minHeight = dp(44f) }
            val column = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
                addView(label); addView(headline); addView(body); addView(cta)
            }
            NativeAdView(ctx).apply {
                background = GradientDrawable().apply { setColor(wash); cornerRadius = dp(14f).toFloat(); setStroke(dp(1f), border) }
                addView(column)
                headlineView = headline
                bodyView = body
                callToActionView = cta
            }
        },
        update = { view ->
            (view.headlineView as TextView).text = loaded.headline
            (view.bodyView as TextView).text = loaded.body.orEmpty()
            (view.callToActionView as Button).text = loaded.callToAction ?: "Learn more"
            view.setNativeAd(loaded)
        },
    )
}
