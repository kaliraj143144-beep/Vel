package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

object DocumentInspector {

    const val MAX_FILE_SIZE_BYTES = 50L * 1024L * 1024L // 50 MB

    val PDF_MIME_TYPES: Array<String> = arrayOf("application/pdf")

    val IMAGE_AND_WORD_MIME_TYPES: Array<String> = arrayOf(
        "image/jpeg",
        "image/png",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    )

    val ALLOWED_MIME_TYPES: Array<String> = arrayOf(
        "application/pdf",
        "image/jpeg",
        "image/png",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    )

    private val ALLOWED_EXTENSIONS = setOf("pdf", "jpg", "jpeg", "png", "doc", "docx")

    suspend fun inspectUri(context: Context, uri: Uri): Result<SelectedDocumentInfo> =
        withContext(Dispatchers.IO) {
            try {
                // Attempt persistable permission for SAF URIs so sharing later stays valid
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {
                    // Not all document providers grant persistable permissions; safe to ignore
                }

                val resolver = context.contentResolver
                var displayName = "document.pdf"
                var fileSize = -1L

                resolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            val rawName = cursor.getString(nameIdx)
                            if (!rawName.isNullOrBlank()) {
                                displayName = rawName.take(180)
                            }
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            fileSize = cursor.getLong(sizeIdx)
                        }
                    }
                }

                val rawMime = (resolver.getType(uri) ?: inferMimeFromName(displayName))
                    .substringBefore(';')
                    .trim()
                    .lowercase()
                val extension = displayName.substringAfterLast('.', "").lowercase()

                // Copy to a fixed, safe app-private cache path (prevents path traversal and ensures
                // seekable file descriptor for PdfRenderer even on Google Drive / cloud providers)
                val cacheDir = File(context.cacheDir, "vel_xerox_uploads").apply { mkdirs() }
                val safeCacheFile = File(cacheDir, "selected_upload_${System.currentTimeMillis()}.tmp")

                // Clean older temp uploads to keep storage tidy
                cacheDir.listFiles()?.forEach { oldFile ->
                    if (oldFile.name != safeCacheFile.name) {
                        oldFile.delete()
                    }
                }

                val digest = MessageDigest.getInstance("SHA-256")
                var countedBytes = 0L
                val headerBytes = ByteArray(8)
                var headerRead = 0

                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(safeCacheFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            if (headerRead < headerBytes.size) {
                                val toCopy = minOf(read, headerBytes.size - headerRead)
                                System.arraycopy(buffer, 0, headerBytes, headerRead, toCopy)
                                headerRead += toCopy
                            }
                            countedBytes += read
                            if (countedBytes > MAX_FILE_SIZE_BYTES) {
                                safeCacheFile.delete()
                                return@withContext Result.failure(
                                    IllegalArgumentException("File exceeds 50 MB limit. Please compress or split it.")
                                )
                            }
                            digest.update(buffer, 0, read)
                            output.write(buffer, 0, read)
                        }
                    }
                } ?: run {
                    safeCacheFile.delete()
                    return@withContext Result.failure(
                        IllegalArgumentException("Unable to read selected document.")
                    )
                }

                // Magic-byte PDF detection (%PDF) so cloud PDFs with generic MIME types still work
                val isPdfMagic = headerRead >= 4 &&
                    headerBytes[0] == 0x25.toByte() &&
                    headerBytes[1] == 0x50.toByte() &&
                    headerBytes[2] == 0x44.toByte() &&
                    headerBytes[3] == 0x46.toByte()

                val resolvedMime = when {
                    isPdfMagic -> "application/pdf"
                    rawMime in ALLOWED_MIME_TYPES -> rawMime
                    else -> inferMimeFromName(displayName)
                }

                val isAllowed = isPdfMagic ||
                    resolvedMime in ALLOWED_MIME_TYPES ||
                    extension in ALLOWED_EXTENSIONS
                if (!isAllowed) {
                    safeCacheFile.delete()
                    return@withContext Result.failure(
                        IllegalArgumentException("Unsupported file type. Please upload PDF, JPG, PNG, DOC, or DOCX.")
                    )
                }

                val finalSize = if (countedBytes > 0) countedBytes else fileSize.coerceAtLeast(1L)
                val sha256Hex = digest.digest().joinToString("") { "%02x".format(it) }.take(64)

                var detectedPages = 1
                var autoDetected = false
                if (resolvedMime == "application/pdf" || extension == "pdf" || isPdfMagic) {
                    try {
                        ParcelFileDescriptor.open(safeCacheFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                            PdfRenderer(pfd).use { renderer ->
                                if (renderer.pageCount > 0) {
                                    detectedPages = renderer.pageCount.coerceIn(1, 5000)
                                    autoDetected = true
                                }
                            }
                        }
                    } catch (_: Exception) {
                        // Password-protected or unusual PDF: allow user to confirm page count manually
                        detectedPages = 1
                        autoDetected = false
                    }
                } else if (resolvedMime.startsWith("image/")) {
                    detectedPages = 1
                    autoDetected = true
                }

                val safeDisplayName = if (isPdfMagic && !displayName.lowercase().endsWith(".pdf")) {
                    "${displayName.take(175)}.pdf"
                } else {
                    displayName.ifBlank { "document.pdf" }
                }

                Result.success(
                    SelectedDocumentInfo(
                        uriString = uri.toString(),
                        localCachedPath = safeCacheFile.absolutePath,
                        fileName = safeDisplayName,
                        mimeType = resolvedMime.take(120),
                        sizeBytes = finalSize,
                        sha256 = sha256Hex,
                        detectedPages = detectedPages,
                        pagesAutoDetected = autoDetected
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun renderPdfPage(
        context: Context,
        localCachedPath: String?,
        uriString: String,
        pageIndex: Int = 0
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val pfd = if (!localCachedPath.isNullOrBlank()) {
                val file = File(localCachedPath)
                if (file.exists()) {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                } else {
                    context.contentResolver.openFileDescriptor(Uri.parse(uriString), "r")
                }
            } else {
                context.contentResolver.openFileDescriptor(Uri.parse(uriString), "r")
            }

            pfd?.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (renderer.pageCount <= 0) return@withContext null
                    val safeIndex = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIndex).use { page ->
                        val targetWidth = 540
                        val targetHeight = ((page.height.toFloat() / page.width.coerceAtLeast(1)) * targetWidth)
                            .toInt()
                            .coerceIn(280, 760)
                        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun inferMimeFromName(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            else -> "application/octet-stream"
        }
    }

    fun buildWhatsAppChatIntent(whatsappNumber: String, message: String): Intent {
        val cleanNum = whatsappNumber.filter { it.isDigit() }.ifBlank { DEFAULT_WHATSAPP_NUMBER }
        val uri = Uri.parse("https://wa.me/$cleanNum?text=${Uri.encode(message)}")
        return Intent(Intent.ACTION_VIEW, uri)
    }

    fun buildShareDocumentIntent(
        uriString: String,
        mimeType: String,
        orderCode: String,
        summaryText: String
    ): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, Uri.parse(uriString))
            putExtra(Intent.EXTRA_SUBJECT, "VEL XEROX Order $orderCode")
            putExtra(Intent.EXTRA_TEXT, summaryText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, "Send document to VEL XEROX (7825878523)")
    }

    fun buildDialShopIntent(phone: String): Intent {
        val cleanPhone = phone.filter { it.isDigit() || it == '+' }.ifBlank { DEFAULT_CONTACT_PHONE }
        return Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanPhone"))
    }

    fun buildUpiPaymentIntent(
        upiId: String,
        payeeName: String,
        amountPaise: Long,
        orderCode: String
    ): Intent {
        val uri = Uri.Builder()
            .scheme("upi")
            .authority("pay")
            .appendQueryParameter("pa", upiId.trim())
            .appendQueryParameter("pn", payeeName.trim().ifBlank { DEFAULT_SHOP_NAME })
            .appendQueryParameter("tr", orderCode)
            .appendQueryParameter("tn", "Vel Xerox Print Order $orderCode")
            .appendQueryParameter("am", PrintPriceCalculator.formatInrDecimal(amountPaise))
            .appendQueryParameter("cu", "INR")
            .build()
        return Intent.createChooser(Intent(Intent.ACTION_VIEW, uri), "Pay via UPI App")
    }
}
