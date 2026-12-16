package org.greensidegaming.chalkboard.ui.cookbook

import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import org.greensidegaming.chalkboard.ui.theme.ChalkPurpleText
import org.greensidegaming.chalkboard.data.cookbook.RecipeImportRepositoryImpl
import org.greensidegaming.chalkboard.data.cookbook.ImportedRecipeDto
import org.greensidegaming.chalkboard.ChalkboardApp
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import org.greensidegaming.chalkboard.ui.components.ChalkChipButton
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Photos the user picks are shrunk to a small JPEG data URI so they sync with
// the recipe row and need no file storage; the server caps the field at 400 KB.
internal const val MAX_PHOTO_PX = 640
internal const val MAX_PHOTO_BYTES = 150_000

internal fun isDataImage(url: String): Boolean = url.startsWith("data:image/")

internal fun isWebImage(url: String): Boolean = url.startsWith("https://")

private val SOURCE_META = Regex(">>\\s*source:\\s*(https?://\\S+)")

internal fun recipeSourceUrl(cookSource: String): String? = SOURCE_META.find(cookSource)?.groupValues?.get(1)

internal fun decodeDataImage(url: String): Bitmap? = runCatching {
    val bytes = Base64.decode(url.substringAfter("base64,"), Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
}.getOrNull()

internal suspend fun photoToDataUri(context: Context, uri: Uri): String? =
    shrinkPhoto(context, uri, MAX_PHOTO_PX, MAX_PHOTO_BYTES)
        ?.let { "data:image/jpeg;base64," + Base64.encodeToString(it, Base64.NO_WRAP) }

/** The photo as an upright JPEG no longer than [maxPx] on a side, aiming for [maxBytes]. */
internal suspend fun shrinkPhoto(context: Context, uri: Uri, maxPx: Int, maxBytes: Int): ByteArray? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxPx * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return@runCatching null
        val scale = maxPx.toFloat() / maxOf(bmp.width, bmp.height)
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * scale).toInt().coerceAtLeast(1),
                (bmp.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            bmp
        }
        // Cameras record rotation as a tag, which re-encoding drops.
        val degrees = context.contentResolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        val upright = if (degrees == 0f) {
            scaled
        } else {
            Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, Matrix().apply { postRotate(degrees) }, true)
        }
        var quality = 85
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            upright.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 10
        } while (bytes.size > maxBytes && quality > 25)
        bytes
    }.getOrNull()
}

// Draws the photo over the emoji tile; if the photo is missing or fails to
// load, the emoji underneath stays visible.
@Composable
internal fun RecipePhoto(imageUrl: String, modifier: Modifier = Modifier) {
    when {
        isDataImage(imageUrl) -> {
            val bitmap = remember(imageUrl) { decodeDataImage(imageUrl)?.asImageBitmap() }
            if (bitmap != null) {
                Image(bitmap = bitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
            }
        }
        isWebImage(imageUrl) ->
            AsyncImage(model = imageUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = modifier)
    }
}

private val IMAGE_FILE = Regex("""\.(jpe?g|png|webp|gif)(\?.*)?$""", RegexOption.IGNORE_CASE)

@Composable
internal fun PhotoField(
    id: String,
    title: String,
    imageUrl: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onRecipe: (ImportedRecipeDto) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var linkOpen by remember { mutableStateOf(false) }
    var link by remember { mutableStateOf(if (isWebImage(imageUrl)) imageUrl else "") }
    var error by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    val openedWith = remember { link }
    val fill by rememberUpdatedState(onRecipe)

    // A link to a recipe page fills the form. Waits for typing to stop.
    LaunchedEffect(link) {
        val url = link.trim()
        note = null
        if (url == openedWith || !isWebImage(url) || IMAGE_FILE.containsMatchIn(url)) return@LaunchedEffect
        delay(1_200)
        note = "Reading the recipe..."
        val api = (context.applicationContext as ChalkboardApp).api
        try {
            fill(RecipeImportRepositoryImpl(api).importFromUrl(url).recipe)
            note = "Filled in what the page had. Check it before saving."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            note = "No recipe found at that link."
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val data = photoToDataUri(context, uri)
                if (data == null) {
                    error = "Could not read that photo"
                } else {
                    error = null
                    onChange(data)
                }
            }
        }
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            RecipeTile(id = id, title = title, size = 96.dp, imageUrl = imageUrl)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChalkChipButton(
                    modifier = Modifier.fillMaxWidth(),
                    large = true,
                    text = "Choose photo",
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                )
                ChalkChipButton(text = "Use web link", onClick = { linkOpen = !linkOpen }, modifier = Modifier.fillMaxWidth(), large = true)
                if (imageUrl.isNotEmpty()) {
                    ChalkChipButton(
                        modifier = Modifier.fillMaxWidth(),
                        large = true,
                        text = "Remove photo",
                        onClick = {
                            link = ""
                            onChange("")
                        },
                    )
                }
            }
        }
        if (linkOpen) {
            OutlinedTextField(
                value = link,
                onValueChange = {
                    link = it
                    if (isWebImage(it.trim())) onChange(it.trim())
                },
                placeholder = { Text("https://... recipe or image link") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        note?.let { Text(text = it, style = MaterialTheme.typography.labelMedium, color = ChalkPurpleText) }
        error?.let { Text(text = it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error) }
    }
}
