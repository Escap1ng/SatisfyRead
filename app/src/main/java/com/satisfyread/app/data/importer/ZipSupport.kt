package com.satisfyread.app.data.importer

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * 内存 Zip 读取工具：所有路径统一 '/' 分隔，防止 zip-slip 名称干扰。
 */
internal object ZipSupport {

    fun looksLikeZip(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

    fun entryNames(bytes: ByteArray, maxEntries: Int = 5000): Set<String> {
        val names = LinkedHashSet<String>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            var count = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                count += 1
                if (count > maxEntries) break
                if (!entry.isDirectory) names += normalizeName(entry.name)
            }
        }
        return names
    }

    fun readMatchingEntries(
        bytes: ByteArray,
        match: (String) -> Boolean,
        maxEntryBytes: Long,
        maxTotalBytes: Long,
    ): LinkedHashMap<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        var total = 0L
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                val name = normalizeName(entry.name)
                if (!match(name)) continue
                val data = readLimited(zip, maxEntryBytes)
                total += data.size
                if (total > maxTotalBytes) throw IOException("压缩包内容过大")
                entries[name] = data
            }
        }
        return entries
    }

    fun readEntry(bytes: ByteArray, name: String, maxBytes: Long): ByteArray? {
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) continue
                if (normalizeName(entry.name) == name) {
                    return readLimited(zip, maxBytes)
                }
            }
        }
        return null
    }

    private fun readLimited(input: InputStream, limit: Long): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) throw IOException("压缩包条目过大")
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun normalizeName(name: String): String = name.replace('\\', '/').trimStart('/')
}
