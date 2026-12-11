package com.example.engine.common

import android.graphics.Color
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object XmlHelpers {
    fun escapeXml(text: String): String {
        val sb = StringBuilder(text.length + 16)
        for (c in text) {
            when (c) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> if (c.code >= 0x20 || c == '\n' || c == '\r' || c == '\t') {
                    sb.append(c)
                }
            }
        }
        return sb.toString()
    }

    fun normalizeHex(hex: String?, fallback: String = "000000"): String {
        if (hex.isNullOrBlank()) return fallback
        val clean = hex.trim().removePrefix("#").uppercase()
        return when (clean.length) {
            6 -> clean
            8 -> clean.substring(2)
            else -> fallback
        }
    }

    fun parseColorSafe(hex: String?, fallback: Int = Color.BLACK): Int {
        if (hex.isNullOrBlank()) return fallback
        return try {
            val clean = if (hex.startsWith("#")) hex else "#$hex"
            Color.parseColor(clean)
        } catch (_: Exception) {
            fallback
        }
    }

    fun writeZipEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    fun writeZipEntryBytes(zos: ZipOutputStream, name: String, bytes: ByteArray) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(bytes)
        zos.closeEntry()
    }

    fun readZipEntries(inputStream: InputStream): Map<String, ByteArray> {
        val map = linkedMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val baos = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var read = zis.read(buf)
                    while (read != -1) {
                        baos.write(buf, 0, read)
                        read = zis.read(buf)
                    }
                    map[entry.name] = baos.toByteArray()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }
}
