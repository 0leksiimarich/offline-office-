package com.example.data.storage

import com.example.data.local.OfficeDocumentEntity
import com.example.data.model.SheetsDocument
import com.example.data.model.SlidesDocument
import com.example.data.model.WriterDocument
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

data class BackupManifest(
    val version: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val documents: List<OfficeDocumentEntity> = emptyList()
)

object DocumentSerialization {
    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val writerAdapter = moshi.adapter(WriterDocument::class.java)
    private val sheetsAdapter = moshi.adapter(SheetsDocument::class.java)
    private val slidesAdapter = moshi.adapter(SlidesDocument::class.java)
    private val backupAdapter = moshi.adapter(BackupManifest::class.java)

    fun toJson(doc: WriterDocument): String = writerAdapter.toJson(doc)
    fun writerFromJson(json: String): WriterDocument? = runCatching { writerAdapter.fromJson(json) }.getOrNull()

    fun toJson(doc: SheetsDocument): String = sheetsAdapter.toJson(doc)
    fun sheetsFromJson(json: String): SheetsDocument? = runCatching { sheetsAdapter.fromJson(json) }.getOrNull()

    fun toJson(doc: SlidesDocument): String = slidesAdapter.toJson(doc)
    fun slidesFromJson(json: String): SlidesDocument? = runCatching { slidesAdapter.fromJson(json) }.getOrNull()

    fun toJson(manifest: BackupManifest): String = backupAdapter.toJson(manifest)
    fun backupFromJson(json: String): BackupManifest? = runCatching { backupAdapter.fromJson(json) }.getOrNull()
}
