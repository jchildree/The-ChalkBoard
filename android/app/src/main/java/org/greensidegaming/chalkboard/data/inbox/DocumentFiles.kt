package org.greensidegaming.chalkboard.data.inbox

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.InputStream
import java.util.UUID

@Serializable
data class Attachment(val id: String, val name: String, val mime: String, val size: Long)

private val attachmentJson = Json { ignoreUnknownKeys = true }
private val attachmentList = ListSerializer(Attachment.serializer())

fun parseAttachments(json: String): List<Attachment> =
    runCatching { attachmentJson.decodeFromString(attachmentList, json) }.getOrDefault(emptyList())

fun encodeAttachments(list: List<Attachment>): String = attachmentJson.encodeToString(attachmentList, list)

/** Names arrive from other devices, so keep them to one harmless path segment. */
fun safeFileName(name: String): String = name
    .substringAfterLast('/')
    .substringAfterLast('\\')
    .replace(Regex("[^\\p{L}\\p{N}._ ()-]"), "_")
    .takeLast(80)
    .trim('.', ' ')
    .ifEmpty { "file" }

const val MAX_ATTACHMENT_BYTES = 10 * 1024 * 1024

/**
 * Attachment bytes on this phone: <dir>/<id>/<name>, plus <dir>/<id>.pending until
 * the server has the file.
 */
class DocumentFiles(private val dir: File, private val shareDir: File, private val api: ChalkboardApi) {

    fun localFile(attachment: Attachment): File? {
        val id = runCatching { UUID.fromString(attachment.id).toString() }.getOrNull() ?: return null
        return File(File(dir, id), safeFileName(attachment.name))
    }

    /** Copies a picked file in and queues its upload. Null when unreadable or over the size limit. */
    suspend fun add(resolver: ContentResolver, uri: Uri): Attachment? = withContext(Dispatchers.IO) {
        runCatching {
            val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
                ?: uri.lastPathSegment ?: "file"
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            resolver.openInputStream(uri)?.use { store(it, name, mime) }
        }.getOrNull()
    }

    fun store(input: InputStream, name: String, mime: String): Attachment? {
        val attachment = Attachment(UUID.randomUUID().toString(), safeFileName(name), mime, 0)
        val file = localFile(attachment) ?: return null
        file.parentFile?.mkdirs()
        var total = 0L
        file.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            while (total <= MAX_ATTACHMENT_BYTES) {
                val read = input.read(buffer)
                if (read < 0) break
                out.write(buffer, 0, read)
                total += read
            }
        }
        if (total > MAX_ATTACHMENT_BYTES) {
            file.parentFile?.deleteRecursively()
            return null
        }
        File(dir, "${attachment.id}.pending").createNewFile()
        return attachment.copy(size = total)
    }

    /** True when nothing is left waiting to upload. */
    suspend fun uploadPending(): Boolean = withContext(Dispatchers.IO) {
        var allSent = true
        dir.listFiles { f -> f.name.endsWith(".pending") }.orEmpty().forEach { marker ->
            val id = marker.name.removeSuffix(".pending")
            val file = File(dir, id).listFiles()?.firstOrNull()
            if (file == null) {
                marker.delete()
                return@forEach
            }
            val sent = runCatching {
                api.uploadDocumentFile(id, file.asRequestBody("application/octet-stream".toMediaType())).isSuccessful
            }.getOrDefault(false)
            if (sent) marker.delete() else allSent = false
        }
        allSent
    }

    /** The local copy, downloading it the first time. Null when it cannot be fetched. */
    suspend fun fetch(attachment: Attachment): File? = withContext(Dispatchers.IO) {
        val file = localFile(attachment) ?: return@withContext null
        if (file.exists()) return@withContext file
        runCatching {
            val body = api.downloadDocumentFile(attachment.id).takeIf { it.isSuccessful }?.body()
                ?: return@runCatching null
            file.parentFile?.mkdirs()
            // Written aside first so a dropped connection never leaves a half file.
            val part = File(dir, "${attachment.id}.part")
            body.use { b -> part.outputStream().use { b.byteStream().copyTo(it) } }
            if (part.renameTo(file)) file else null
        }.getOrNull()
    }

    fun clear() {
        dir.deleteRecursively()
        shareDir.deleteRecursively()
    }
}
