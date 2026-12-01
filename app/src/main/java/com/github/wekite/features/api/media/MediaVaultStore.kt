package com.github.wekite.features.api.media

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * App-private encrypted media vault. Files are imported only by explicit user
 * action; WeChat chat databases and media directories are never scanned.
 */
object MediaVaultStore {

    private const val KEY_ALIAS = "wekit_media_vault_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val HEADER_VERSION = 1

    data class Item(
        val id: String,
        val displayName: String,
        val size: Long,
        val trashed: Boolean,
        val objectFile: File,
    )

    fun list(context: Context, includeTrash: Boolean = false): List<Item> {
        val index = readIndex(context)
        return (0 until index.length()).mapNotNull { i ->
            val obj = index.optJSONObject(i) ?: return@mapNotNull null
            val file = objectFile(context, obj.optString("id")) ?: return@mapNotNull null
            Item(
                id = obj.optString("id"),
                displayName = obj.optString("name", "未命名"),
                size = obj.optLong("size", 0),
                trashed = obj.optBoolean("trashed", false),
                objectFile = file,
            )
        }.filter { includeTrash || !it.trashed }
            .sortedByDescending { it.objectFile.lastModified() }
    }

    fun import(context: Context, uri: Uri, displayName: String): Item {
        val id = UUID.randomUUID().toString()
        val dir = objectsDir(context).apply { mkdirs() }
        val file = File(dir, "$id.bin")
        try {
            val cipher = encryptCipher()
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { raw ->
                    raw.write(byteArrayOf(HEADER_VERSION.toByte()))
                    raw.write(byteArrayOf(cipher.iv.size.toByte()))
                    raw.write(cipher.iv)
                    CipherOutputStream(raw, cipher).use { encrypted ->
                        input.copyTo(encrypted, 128 * 1024)
                    }
                }
            } ?: error("无法读取所选文件")
            addIndex(context, id, displayName, file.length())
            return Item(id, displayName, file.length(), false, file)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    fun export(context: Context, item: Item, uri: Uri) {
        val input = item.objectFile.inputStream()
        val headerVersion = input.read()
        require(headerVersion == HEADER_VERSION) { "媒体文件头损坏" }
        val ivLength = input.read()
        require(ivLength in 12..32) { "媒体文件 IV 损坏" }
        val iv = ByteArray(ivLength)
        require(input.read(iv) == iv.size) { "媒体文件 IV 不完整" }
        val cipher = decryptCipher(iv)
        context.contentResolver.openOutputStream(uri, "w")?.use { output ->
            CipherInputStream(input, cipher).use { decrypted ->
                decrypted.copyTo(output, 128 * 1024)
            }
        } ?: error("无法写入目标文件")
    }

    fun exportAllZip(context: Context, items: List<Item>, uri: Uri) {
        context.contentResolver.openOutputStream(uri, "w")?.use { raw ->
            ZipOutputStream(BufferedOutputStream(raw)).use { zip ->
                val usedNames = mutableSetOf<String>()
                for (item in items) {
                    if (item.trashed) continue
                    val name = uniqueName(item.displayName, usedNames)
                    zip.putNextEntry(ZipEntry(name))
                    decryptToStream(item, zip)
                    zip.closeEntry()
                }
            }
        } ?: error("无法写入 ZIP")
    }

    fun moveToTrash(context: Context, item: Item) = setTrashed(context, item.id, true)

    fun restore(context: Context, item: Item) = setTrashed(context, item.id, false)

    fun deletePermanently(context: Context, item: Item) {
        item.objectFile.delete()
        val index = readIndex(context)
        val next = JSONArray()
        for (i in 0 until index.length()) {
            val obj = index.optJSONObject(i) ?: continue
            if (obj.optString("id") != item.id) next.put(obj)
        }
        writeIndex(context, next)
    }

    private fun decryptToStream(item: Item, output: java.io.OutputStream) {
        item.objectFile.inputStream().use { input ->
            val version = input.read()
            require(version == HEADER_VERSION) { "媒体文件头损坏" }
            val ivLength = input.read()
            require(ivLength in 12..32) { "媒体文件 IV 损坏" }
            val iv = ByteArray(ivLength)
            require(input.read(iv) == iv.size) { "媒体文件 IV 不完整" }
            CipherInputStream(input, decryptCipher(iv)).use { decrypted ->
                decrypted.copyTo(output, 128 * 1024)
            }
        }
    }

    private fun uniqueName(name: String, used: MutableSet<String>): String {
        val base = name.ifBlank { "media" }
        var candidate = base
        var index = 1
        while (!used.add(candidate)) {
            candidate = "${base.substringBeforeLast('.', base)}-${index++}" +
                base.substringAfterLast('.', "").let { if (it.isBlank()) "" else ".$it" }
        }
        return candidate
    }

    private fun setTrashed(context: Context, id: String, trashed: Boolean) {
        val index = readIndex(context)
        for (i in 0 until index.length()) {
            val obj = index.optJSONObject(i) ?: continue
            if (obj.optString("id") == id) {
                obj.put("trashed", trashed)
                break
            }
        }
        writeIndex(context, index)
    }

    private fun addIndex(context: Context, id: String, name: String, size: Long) {
        val index = readIndex(context)
        index.put(
            JSONObject()
                .put("id", id)
                .put("name", name)
                .put("size", size)
                .put("trashed", false)
                .put("createdAt", System.currentTimeMillis()),
        )
        writeIndex(context, index)
    }

    private fun readIndex(context: Context): JSONArray =
        runCatching {
            val file = indexFile(context)
            if (file.isFile) JSONArray(file.readText(Charsets.UTF_8)) else JSONArray()
        }.getOrElse { JSONArray() }

    private fun writeIndex(context: Context, index: JSONArray) {
        val file = indexFile(context)
        val temp = File(file.parentFile, file.name + ".tmp")
        temp.writeText(index.toString(), Charsets.UTF_8)
        if (!temp.renameTo(file)) {
            temp.copyTo(file, overwrite = true)
            temp.delete()
        }
    }

    private fun indexFile(context: Context): File =
        File(context.filesDir, "media_vault/index.json").apply { parentFile?.mkdirs() }

    private fun objectsDir(context: Context): File =
        File(context.filesDir, "media_vault/objects")

    private fun objectFile(context: Context, id: String): File? {
        if (id.isBlank()) return null
        val file = File(objectsDir(context), "$id.bin")
        return file.takeIf { it.isFile }
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").also { it.load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encryptCipher(): Cipher =
        Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.ENCRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, randomIv()))
        }

    private fun decryptCipher(iv: ByteArray): Cipher =
        Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        }

    private fun randomIv(): ByteArray = ByteArray(12).also(SecureRandom()::nextBytes)
}
