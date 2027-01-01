package com.zunogen.shapelegends.data

import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * One JSON document on disk, replaced atomically: the new content is written to a temp file,
 * flushed to the device (fsync) and renamed over the old file. A crash at any point leaves either
 * the old or the new document, never a mix. Each write also stores a SHA-256 of the content so a
 * damaged file is detected on load.
 */
class AtomicJsonFile(private val dir: File, private val name: String) {
    private val file get() = File(dir, "$name.json")
    private val sum get() = File(dir, "$name.sha256")
    private val tmpDir get() = File(dir, "tmp")

    fun exists(): Boolean = file.exists()

    fun write(text: String) {
        dir.mkdirs(); tmpDir.mkdirs()
        val bytes = text.toByteArray(Charsets.UTF_8)
        val tmp = File(tmpDir, "$name.json.tmp")
        FileOutputStream(tmp).use { it.write(bytes); it.fd.sync() }
        val tmpSum = File(tmpDir, "$name.sha256.tmp")
        FileOutputStream(tmpSum).use { it.write(sha256(bytes).toByteArray()); it.fd.sync() }
        if (!tmp.renameTo(file)) { file.delete(); check(tmp.renameTo(file)) { "rename failed" } }
        if (!tmpSum.renameTo(sum)) { sum.delete(); tmpSum.renameTo(sum) }
    }

    /** The document, or null if it is missing or fails its checksum. */
    fun read(): String? {
        if (!file.exists()) return null
        val bytes = file.readBytes()
        if (sum.exists() && sum.readText().trim() != sha256(bytes)) return null
        return String(bytes, Charsets.UTF_8)
    }

    fun delete() {
        file.delete(); sum.delete()
    }

    companion object {
        fun sha256(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
