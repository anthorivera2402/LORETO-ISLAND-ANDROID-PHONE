package com.anthony.auraisland.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class PendingAttachment(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val base64Data: String,
    val isImage: Boolean,
    val previewBitmap: Bitmap? = null
)

sealed interface AttachmentLoadResult {
    data class Success(val attachment: PendingAttachment) : AttachmentLoadResult
    data class Error(val message: String) : AttachmentLoadResult
}

/**
 * Carga archivos elegidos por el usuario vía Storage Access Framework (sin permisos de almacenamiento).
 * Aplica lista blanca estricta de MIME types, límite de 8 MB y compresión automática de imágenes.
 */
object AttachmentHelper {

    const val MAX_FILE_BYTES: Long = 8L * 1024 * 1024 // 8 MB máx
    private const val MAX_IMAGE_DIMENSION = 1280

    val ALLOWED_MIME_TYPES = arrayOf(
        "image/jpeg",
        "image/png",
        "image/webp",
        "application/pdf",
        "text/plain",
        "text/csv"
    )

    private val allowedSet = ALLOWED_MIME_TYPES.toSet()

    suspend fun loadFromUri(context: Context, uri: Uri): AttachmentLoadResult = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri)?.lowercase()?.trim().orEmpty()
            val fileName = resolveFileName(context, uri)
            val resolvedMime = when {
                rawMime in allowedSet -> rawMime
                fileName.endsWith(".pdf", true) -> "application/pdf"
                fileName.endsWith(".jpg", true) || fileName.endsWith(".jpeg", true) -> "image/jpeg"
                fileName.endsWith(".png", true) -> "image/png"
                fileName.endsWith(".webp", true) -> "image/webp"
                fileName.endsWith(".csv", true) -> "text/csv"
                fileName.endsWith(".txt", true) -> "text/plain"
                else -> ""
            }

            if (resolvedMime !in allowedSet) {
                return@withContext AttachmentLoadResult.Error(
                    "Formato no permitido. Usa imágenes (JPG/PNG/WEBP), PDF, TXT o CSV."
                )
            }

            val isImage = resolvedMime.startsWith("image/")
            if (isImage) {
                loadAndCompressImage(context, uri, fileName)
            } else {
                loadBinaryDocument(context, uri, fileName, resolvedMime)
            }
        } catch (_: SecurityException) {
            AttachmentLoadResult.Error("No se pudo acceder al archivo seleccionado.")
        } catch (e: Exception) {
            AttachmentLoadResult.Error("Error al leer el archivo: ${e.localizedMessage ?: "intenta de nuevo"}")
        }
    }

    private fun loadAndCompressImage(
        context: Context,
        uri: Uri,
        fileName: String
    ): AttachmentLoadResult {
        val resolver = context.contentResolver

        // 1. Medir dimensiones sin cargar toda la imagen en RAM
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            ?: return AttachmentLoadResult.Error("No se pudo abrir la imagen.")

        val longest = max(boundsOpts.outWidth, boundsOpts.outHeight)
        var sampleSize = 1
        while (longest / sampleSize > MAX_IMAGE_DIMENSION * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            ?: return AttachmentLoadResult.Error("No se pudo decodificar la imagen.")

        val scaled = scaleDownIfNeeded(decoded, MAX_IMAGE_DIMENSION)
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, output)
        val compressedBytes = output.toByteArray()

        if (compressedBytes.size > MAX_FILE_BYTES) {
            return AttachmentLoadResult.Error("La imagen comprimida supera el límite seguro de 8 MB.")
        }

        val preview = scaleDownIfNeeded(scaled, 180)
        val base64 = Base64.encodeToString(compressedBytes, Base64.NO_WRAP)
        return AttachmentLoadResult.Success(
            PendingAttachment(
                fileName = fileName,
                mimeType = "image/jpeg",
                sizeBytes = compressedBytes.size.toLong(),
                base64Data = base64,
                isImage = true,
                previewBitmap = preview
            )
        )
    }

    private fun loadBinaryDocument(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String
    ): AttachmentLoadResult {
        val resolver = context.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buf)
                if (read == -1) break
                total += read
                if (total > MAX_FILE_BYTES) {
                    return AttachmentLoadResult.Error("El archivo excede el límite seguro de 8 MB.")
                }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        } ?: return AttachmentLoadResult.Error("No se pudo leer el documento.")

        if (bytes.isEmpty()) {
            return AttachmentLoadResult.Error("El archivo está vacío.")
        }

        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return AttachmentLoadResult.Success(
            PendingAttachment(
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = bytes.size.toLong(),
                base64Data = base64,
                isImage = false,
                previewBitmap = null
            )
        )
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val name = cursor.getString(0)?.trim()
                if (!name.isNullOrBlank()) return name.take(64)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.take(64) ?: "archivo_adjunto"
    }

    fun formatSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            else -> String.format("%.1f MB", bytes / (1024f * 1024f))
        }
    }
}
