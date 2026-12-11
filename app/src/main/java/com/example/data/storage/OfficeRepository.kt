package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.DocumentDao
import com.example.data.local.OfficeDocumentEntity
import com.example.data.model.DocumentType
import com.example.data.model.OfficeFont
import com.example.data.model.SheetCell
import com.example.data.model.SheetTab
import com.example.data.model.SheetsDocument
import com.example.data.model.SlideElement
import com.example.data.model.SlideElementKind
import com.example.data.model.SlideLayout
import com.example.data.model.SlidePage
import com.example.data.model.SlideTransition
import com.example.data.model.SlidesDocument
import com.example.data.model.TextAlignMode
import com.example.data.model.WriterBlock
import com.example.data.model.WriterBlockType
import com.example.data.model.WriterDocument
import com.example.engine.common.XmlHelpers
import com.example.engine.sheets.OoxmlSheetsEngine
import com.example.engine.slides.OoxmlSlidesEngine
import com.example.engine.writer.OoxmlWriterEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipOutputStream

enum class ExportFormat(val extension: String, val mimeType: String, val labelUk: String) {
    DOCX("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "Word (.docx)"),
    TXT("txt", "text/plain", "Текст (.txt)"),
    PDF("pdf", "application/pdf", "PDF (.pdf)"),
    XLSX("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "Excel (.xlsx)"),
    CSV("csv", "text/csv", "CSV (.csv)"),
    PPTX("pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation", "PowerPoint (.pptx)")
}

class OfficeRepository(
    private val context: Context,
    private val documentDao: DocumentDao
) {
    private val docsDir: File = File(context.filesDir, "documents").apply { mkdirs() }
    val mediaDir: File = File(context.filesDir, "media").apply { mkdirs() }

    val allDocuments: Flow<List<OfficeDocumentEntity>> = documentDao.getAllDocuments()
    val recentDocuments: Flow<List<OfficeDocumentEntity>> = documentDao.getRecentDocuments(10)

    fun documentsByType(type: DocumentType): Flow<List<OfficeDocumentEntity>> =
        documentDao.getDocumentsByType(type)

    fun searchDocuments(query: String): Flow<List<OfficeDocumentEntity>> =
        documentDao.searchDocuments(query)

    suspend fun getMetadata(id: String): OfficeDocumentEntity? = withContext(Dispatchers.IO) {
        documentDao.getById(id)
    }

    private fun payloadFile(fileName: String): File = File(docsDir, fileName)

    private fun writeAtomic(file: File, content: String) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    suspend fun createWriterDocument(
        title: String,
        defaultFont: OfficeFont = OfficeFont.INTER,
        showPageNumbers: Boolean = true
    ): String = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val fileName = "$id.json"
        val doc = WriterDocument(
            title = title,
            showPageNumbers = showPageNumbers,
            blocks = listOf(
                WriterBlock(
                    id = UUID.randomUUID().toString(),
                    type = WriterBlockType.HEADING_1,
                    text = title,
                    bold = true,
                    fontSizeSp = 24f,
                    font = defaultFont
                ),
                WriterBlock(
                    id = UUID.randomUUID().toString(),
                    type = WriterBlockType.PARAGRAPH,
                    text = "",
                    fontSizeSp = 16f,
                    font = defaultFont
                )
            )
        )
        writeAtomic(payloadFile(fileName), DocumentSerialization.toJson(doc))
        val now = System.currentTimeMillis()
        documentDao.upsert(
            OfficeDocumentEntity(
                id = id,
                title = title,
                type = DocumentType.WRITER,
                fileName = fileName,
                previewSnippet = "Текстовий документ",
                createdAt = now,
                updatedAt = now
            )
        )
        id
    }

    suspend fun createSheetsDocument(title: String): String = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val fileName = "$id.json"
        val doc = SheetsDocument(
            title = title,
            activeSheetIndex = 0,
            sheets = listOf(
                SheetTab(
                    id = UUID.randomUUID().toString(),
                    name = "Аркуш 1",
                    rowCount = 40,
                    colCount = 12,
                    cells = emptyMap()
                )
            )
        )
        writeAtomic(payloadFile(fileName), DocumentSerialization.toJson(doc))
        val now = System.currentTimeMillis()
        documentDao.upsert(
            OfficeDocumentEntity(
                id = id,
                title = title,
                type = DocumentType.SHEETS,
                fileName = fileName,
                previewSnippet = "Електронна таблиця • Аркуш 1",
                createdAt = now,
                updatedAt = now
            )
        )
        id
    }

    suspend fun createSlidesDocument(title: String): String = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val fileName = "$id.json"
        val firstSlide = SlidePage(
            id = UUID.randomUUID().toString(),
            layout = SlideLayout.TITLE,
            backgroundColorHex = "#FFFFFF",
            transition = SlideTransition.FADE,
            elements = listOf(
                SlideElement(
                    id = UUID.randomUUID().toString(),
                    kind = SlideElementKind.TEXT,
                    xPercent = 0.08f,
                    yPercent = 0.25f,
                    widthPercent = 0.84f,
                    heightPercent = 0.22f,
                    text = title,
                    fontSizeSp = 30f,
                    bold = true,
                    textColorHex = "#1B385A",
                    align = TextAlignMode.CENTER
                ),
                SlideElement(
                    id = UUID.randomUUID().toString(),
                    kind = SlideElementKind.TEXT,
                    xPercent = 0.14f,
                    yPercent = 0.52f,
                    widthPercent = 0.72f,
                    heightPercent = 0.16f,
                    text = "Торкніться, щоб додати підзаголовок",
                    fontSizeSp = 18f,
                    textColorHex = "#536079",
                    align = TextAlignMode.CENTER
                )
            )
        )
        val doc = SlidesDocument(title = title, slides = listOf(firstSlide))
        writeAtomic(payloadFile(fileName), DocumentSerialization.toJson(doc))
        val now = System.currentTimeMillis()
        documentDao.upsert(
            OfficeDocumentEntity(
                id = id,
                title = title,
                type = DocumentType.SLIDES,
                fileName = fileName,
                previewSnippet = "Презентація • 1 слайд",
                createdAt = now,
                updatedAt = now
            )
        )
        id
    }

    suspend fun loadWriterDocument(id: String): WriterDocument? = withContext(Dispatchers.IO) {
        val meta = documentDao.getById(id) ?: return@withContext null
        val file = payloadFile(meta.fileName)
        if (!file.exists()) return@withContext null
        DocumentSerialization.writerFromJson(file.readText(Charsets.UTF_8))
    }

    suspend fun saveWriterDocument(id: String, doc: WriterDocument) = withContext(Dispatchers.IO) {
        val meta = documentDao.getById(id) ?: return@withContext
        writeAtomic(payloadFile(meta.fileName), DocumentSerialization.toJson(doc))
        val snippet = doc.blocks.firstOrNull { it.text.isNotBlank() }?.text?.take(80) ?: "Текстовий документ"
        documentDao.upsert(
            meta.copy(
                title = doc.title,
                previewSnippet = snippet,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun loadSheetsDocument(id: String): SheetsDocument? = withContext(Dispatchers.IO) {
        val meta = documentDao.getById(id) ?: return@withContext null
        val file = payloadFile(meta.fileName)
        if (!file.exists()) return@withContext null
        DocumentSerialization.sheetsFromJson(file.readText(Charsets.UTF_8))
    }

    suspend fun saveSheetsDocument(id: String, doc: SheetsDocument) = withContext(Dispatchers.IO) {
        val meta = documentDao.getById(id) ?: return@withContext
        writeAtomic(payloadFile(meta.fileName), DocumentSerialization.toJson(doc))
        val nonEmpty = doc.sheets.sumOf { it.cells.size }
        val snippet = "${doc.sheets.size} арк. • $nonEmpty заповнених клітинок"
        documentDao.upsert(
            meta.copy(
                title = doc.title,
                previewSnippet = snippet,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun loadSlidesDocument(id: String): SlidesDocument? = withContext(Dispatchers.IO) {
        val meta = documentDao.getById(id) ?: return@withContext null
        val file = payloadFile(meta.fileName)
        if (!file.exists()) return@withContext null
        DocumentSerialization.slidesFromJson(file.readText(Charsets.UTF_8))
    }

    suspend fun saveSlidesDocument(id: String, doc: SlidesDocument) = withContext(Dispatchers.IO) {
        val meta = documentDao.getById(id) ?: return@withContext
        writeAtomic(payloadFile(meta.fileName), DocumentSerialization.toJson(doc))
        val snippet = "${doc.slides.size} слайдів"
        documentDao.upsert(
            meta.copy(
                title = doc.title,
                previewSnippet = snippet,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun renameDocument(id: String, newTitle: String) = withContext(Dispatchers.IO) {
        val cleanTitle = newTitle.trim().ifEmpty { return@withContext }
        val meta = documentDao.getById(id) ?: return@withContext
        when (meta.type) {
            DocumentType.WRITER -> {
                loadWriterDocument(id)?.let { doc ->
                    writeAtomic(payloadFile(meta.fileName), DocumentSerialization.toJson(doc.copy(title = cleanTitle)))
                }
            }
            DocumentType.SHEETS -> {
                loadSheetsDocument(id)?.let { doc ->
                    writeAtomic(payloadFile(meta.fileName), DocumentSerialization.toJson(doc.copy(title = cleanTitle)))
                }
            }
            DocumentType.SLIDES -> {
                loadSlidesDocument(id)?.let { doc ->
                    writeAtomic(payloadFile(meta.fileName), DocumentSerialization.toJson(doc.copy(title = cleanTitle)))
                }
            }
        }
        documentDao.upsert(meta.copy(title = cleanTitle, updatedAt = System.currentTimeMillis()))
    }

    suspend fun togglePin(id: String) = withContext(Dispatchers.IO) {
        val meta = documentDao.getById(id) ?: return@withContext
        documentDao.upsert(meta.copy(isPinned = !meta.isPinned))
    }

    suspend fun duplicateDocument(id: String): String? = withContext(Dispatchers.IO) {
        val meta = documentDao.getById(id) ?: return@withContext null
        val src = payloadFile(meta.fileName)
        if (!src.exists()) return@withContext null
        val newId = UUID.randomUUID().toString()
        val newFileName = "$newId.json"
        val newTitle = "${meta.title} (копія)"
        val now = System.currentTimeMillis()

        when (meta.type) {
            DocumentType.WRITER -> {
                val doc = DocumentSerialization.writerFromJson(src.readText(Charsets.UTF_8))?.copy(title = newTitle)
                    ?: return@withContext null
                writeAtomic(payloadFile(newFileName), DocumentSerialization.toJson(doc))
            }
            DocumentType.SHEETS -> {
                val doc = DocumentSerialization.sheetsFromJson(src.readText(Charsets.UTF_8))?.copy(title = newTitle)
                    ?: return@withContext null
                writeAtomic(payloadFile(newFileName), DocumentSerialization.toJson(doc))
            }
            DocumentType.SLIDES -> {
                val doc = DocumentSerialization.slidesFromJson(src.readText(Charsets.UTF_8))?.copy(title = newTitle)
                    ?: return@withContext null
                writeAtomic(payloadFile(newFileName), DocumentSerialization.toJson(doc))
            }
        }

        documentDao.upsert(
            meta.copy(
                id = newId,
                title = newTitle,
                fileName = newFileName,
                createdAt = now,
                updatedAt = now,
                isPinned = false
            )
        )
        newId
    }

    suspend fun deleteDocument(id: String) = withContext(Dispatchers.IO) {
        val meta = documentDao.getById(id) ?: return@withContext
        payloadFile(meta.fileName).delete()
        documentDao.deleteById(id)
    }

    suspend fun importMediaImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
            var sampleSize = 1
            while (opts.outWidth / sampleSize > 1600 || opts.outHeight / sampleSize > 1600) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
                ?: return@withContext null
            val outFile = File(mediaDir, "img_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            bmp.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    suspend fun exportDocumentToUri(id: String, format: ExportFormat, destUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            val meta = documentDao.getById(id) ?: return@withContext false
            runCatching {
                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    when (meta.type) {
                        DocumentType.WRITER -> {
                            val doc = loadWriterDocument(id) ?: return@use
                            when (format) {
                                ExportFormat.DOCX -> OoxmlWriterEngine.exportDocx(doc, out)
                                ExportFormat.TXT -> OoxmlWriterEngine.exportTxt(doc, out)
                                ExportFormat.PDF -> OoxmlWriterEngine.exportPdf(doc, out)
                                else -> OoxmlWriterEngine.exportDocx(doc, out)
                            }
                        }
                        DocumentType.SHEETS -> {
                            val doc = loadSheetsDocument(id) ?: return@use
                            when (format) {
                                ExportFormat.XLSX -> OoxmlSheetsEngine.exportXlsx(doc, out)
                                ExportFormat.CSV -> OoxmlSheetsEngine.exportCsv(doc, out)
                                ExportFormat.PDF -> OoxmlSheetsEngine.exportPdf(doc, out)
                                else -> OoxmlSheetsEngine.exportXlsx(doc, out)
                            }
                        }
                        DocumentType.SLIDES -> {
                            val doc = loadSlidesDocument(id) ?: return@use
                            when (format) {
                                ExportFormat.PPTX -> OoxmlSlidesEngine.exportPptx(doc, out)
                                ExportFormat.PDF -> OoxmlSlidesEngine.exportPdf(doc, out)
                                else -> OoxmlSlidesEngine.exportPptx(doc, out)
                            }
                        }
                    }
                }
                true
            }.getOrDefault(false)
        }

    suspend fun importExternalUri(uri: Uri): Result<Pair<String, DocumentType>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val displayName = resolveDisplayName(uri) ?: "Імпортований файл"
                val baseTitle = displayName.substringBeforeLast(".").ifBlank { displayName }
                val ext = displayName.substringAfterLast(".", "").lowercase()

                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Не вдалося прочитати файл")

                val resolvedExt = if (ext in listOf("docx", "txt", "xlsx", "csv", "pptx")) {
                    ext
                } else {
                    // Sniff zip entries if extension is missing
                    if (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
                        val entries = XmlHelpers.readZipEntries(ByteArrayInputStream(bytes))
                        when {
                            entries.containsKey("word/document.xml") -> "docx"
                            entries.containsKey("xl/workbook.xml") -> "xlsx"
                            entries.containsKey("ppt/presentation.xml") -> "pptx"
                            else -> "txt"
                        }
                    } else "txt"
                }

                val newId = UUID.randomUUID().toString()
                val fileName = "$newId.json"
                val now = System.currentTimeMillis()

                when (resolvedExt) {
                    "docx" -> {
                        val doc = OoxmlWriterEngine.importDocx(baseTitle, ByteArrayInputStream(bytes), mediaDir)
                        writeAtomic(payloadFile(fileName), DocumentSerialization.toJson(doc))
                        documentDao.upsert(
                            OfficeDocumentEntity(
                                id = newId, title = doc.title, type = DocumentType.WRITER,
                                fileName = fileName,
                                previewSnippet = doc.blocks.firstOrNull { it.text.isNotBlank() }?.text?.take(80) ?: "Імпортовано з DOCX",
                                createdAt = now, updatedAt = now
                            )
                        )
                        newId to DocumentType.WRITER
                    }
                    "txt" -> {
                        val doc = OoxmlWriterEngine.importTxt(baseTitle, ByteArrayInputStream(bytes))
                        writeAtomic(payloadFile(fileName), DocumentSerialization.toJson(doc))
                        documentDao.upsert(
                            OfficeDocumentEntity(
                                id = newId, title = doc.title, type = DocumentType.WRITER,
                                fileName = fileName,
                                previewSnippet = doc.blocks.firstOrNull { it.text.isNotBlank() }?.text?.take(80) ?: "Імпортовано з TXT",
                                createdAt = now, updatedAt = now
                            )
                        )
                        newId to DocumentType.WRITER
                    }
                    "xlsx" -> {
                        val doc = OoxmlSheetsEngine.importXlsx(baseTitle, ByteArrayInputStream(bytes))
                        writeAtomic(payloadFile(fileName), DocumentSerialization.toJson(doc))
                        documentDao.upsert(
                            OfficeDocumentEntity(
                                id = newId, title = doc.title, type = DocumentType.SHEETS,
                                fileName = fileName,
                                previewSnippet = "${doc.sheets.size} арк. • Імпортовано з XLSX",
                                createdAt = now, updatedAt = now
                            )
                        )
                        newId to DocumentType.SHEETS
                    }
                    "csv" -> {
                        val doc = OoxmlSheetsEngine.importCsv(baseTitle, ByteArrayInputStream(bytes))
                        writeAtomic(payloadFile(fileName), DocumentSerialization.toJson(doc))
                        documentDao.upsert(
                            OfficeDocumentEntity(
                                id = newId, title = doc.title, type = DocumentType.SHEETS,
                                fileName = fileName,
                                previewSnippet = "Імпортовано з CSV",
                                createdAt = now, updatedAt = now
                            )
                        )
                        newId to DocumentType.SHEETS
                    }
                    "pptx" -> {
                        val doc = OoxmlSlidesEngine.importPptx(baseTitle, ByteArrayInputStream(bytes), mediaDir)
                        writeAtomic(payloadFile(fileName), DocumentSerialization.toJson(doc))
                        documentDao.upsert(
                            OfficeDocumentEntity(
                                id = newId, title = doc.title, type = DocumentType.SLIDES,
                                fileName = fileName,
                                previewSnippet = "${doc.slides.size} слайдів • Імпортовано з PPTX",
                                createdAt = now, updatedAt = now
                            )
                        )
                        newId to DocumentType.SLIDES
                    }
                    else -> throw IllegalArgumentException("Непідтримуваний формат: .$resolvedExt")
                }
            }
        }

    suspend fun exportFullBackup(destUri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val entities = documentDao.getAllSnapshot()
            val manifest = BackupManifest(documents = entities)
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                ZipOutputStream(out).use { zos ->
                    XmlHelpers.writeZipEntry(zos, "manifest.json", DocumentSerialization.toJson(manifest))
                    for (doc in entities) {
                        val f = payloadFile(doc.fileName)
                        if (f.exists()) {
                            XmlHelpers.writeZipEntryBytes(zos, "documents/${doc.fileName}", f.readBytes())
                        }
                    }
                    mediaDir.listFiles()?.forEach { mf ->
                        if (mf.isFile) {
                            XmlHelpers.writeZipEntryBytes(zos, "media/${mf.name}", mf.readBytes())
                        }
                    }
                }
            }
            true
        }.getOrDefault(false)
    }

    suspend fun restoreFullBackup(srcUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val entries = context.contentResolver.openInputStream(srcUri)?.use {
                XmlHelpers.readZipEntries(it)
            } ?: throw IllegalStateException("Не вдалося відкрити архів")

            val manifestBytes = entries["manifest.json"]
                ?: throw IllegalStateException("Невірний формат резервної копії")
            val manifest = DocumentSerialization.backupFromJson(manifestBytes.toString(Charsets.UTF_8))
                ?: throw IllegalStateException("Пошкоджений маніфест копії")

            // Restore media first
            for ((path, bytes) in entries) {
                if (path.startsWith("media/")) {
                    val name = path.removePrefix("media/")
                    if (name.isNotBlank() && !name.contains("..")) {
                        File(mediaDir, name).writeBytes(bytes)
                    }
                }
            }

            var restoredCount = 0
            for (entity in manifest.documents) {
                val docBytes = entries["documents/${entity.fileName}"] ?: continue
                writeAtomic(payloadFile(entity.fileName), docBytes.toString(Charsets.UTF_8))
                documentDao.upsert(entity)
                restoredCount++
            }
            restoredCount
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast("/")
    }
}
