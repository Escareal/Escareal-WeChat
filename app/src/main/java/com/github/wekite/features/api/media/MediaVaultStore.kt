package com.github.wekite.features.api.media

import android.content.Context
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileNotFoundException
import java.security.KeyStore
import java.nio.file.Files
import java.nio.file.StandardCopyOption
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

    private const val LEGACY_KEY_ALIAS = "wekit_media_vault_key"
    private const val AUTHENTICATED_KEY_ALIAS = "escareal_media_vault_auth_v2"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val LEGACY_VERSION = 1
    private const val AUTHENTICATED_VERSION = 2
    const val AUTH_VALIDITY_SECONDS = 300
    private const val MIB = 1024L * 1024L
    val capacityOptionsMiB = listOf(256, 512, 1024, 2048)

    fun capacityMiB(context: Context): Int =
        context.getSharedPreferences("media_vault", Context.MODE_PRIVATE).getInt("capacity_mib", 512)
            .takeIf { it in capacityOptionsMiB } ?: 512

    fun setCapacityMiB(context: Context, value: Int) {
        require(value in capacityOptionsMiB)
        context.getSharedPreferences("media_vault", Context.MODE_PRIVATE)
            .edit().putInt("capacity_mib", value).apply()
    }

    @Synchronized
    fun usedBytes(context: Context): Long = objectsDir(context).listFiles().orEmpty()
        .asSequence().filter { it.isFile && it.extension == "bin" }.sumOf(File::length)

    data class Item(
        val id: String,
        val displayName: String,
        val size: Long,
        val trashed: Boolean,
        val objectFile: File,
        val legacyEncryption: Boolean = false,
    )

    @Synchronized
    fun list(context: Context, includeTrash: Boolean = false): List<Item> {
        val index = readIndex(context)
        return (0 until index.length()).mapNotNull { i ->
            val obj = index.optJSONObject(i) ?: return@mapNotNull null
            val file = objectFile(context, obj.optString("id")) ?: return@mapNotNull null
            Item(
                id = obj.optString("id"),
                displayName = obj.optString("name", "未命名"),
                size = file.length(),
                trashed = obj.optBoolean("trashed", false),
                objectFile = file,
                legacyEncryption = runCatching { file.inputStream().use { it.read() == LEGACY_VERSION } }.getOrDefault(false),
            )
        }.filter { includeTrash || !it.trashed }
            .sortedByDescending { it.objectFile.lastModified() }
    }

    @Synchronized
    fun import(context: Context, uri: Uri, displayName: String): Item {
        val index = readIndex(context)
        val id = UUID.randomUUID().toString()
        val dir = objectsDir(context).apply { mkdirs() }
        val file = File(dir, "$id.bin")
        val remaining = capacityMiB(context) * MIB - usedBytes(context)
        try {
            val version = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) AUTHENTICATED_VERSION else LEGACY_VERSION
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, encryptionKey(version))
            }
            val availablePlainBytes = remaining - 2 - cipher.iv.size - GCM_TAG_BITS / 8
            require(availablePlainBytes >= 0L) { "媒体空间容量不足" }
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { raw ->
                    raw.write(version)
                    raw.write(byteArrayOf(cipher.iv.size.toByte()))
                    raw.write(cipher.iv)
                    CipherOutputStream(raw, cipher).use { encrypted ->
                        val buffer = ByteArray(128 * 1024)
                        var transferred = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count == -1) break
                            transferred += count
                            require(transferred <= availablePlainBytes) { "媒体空间容量不足" }
                            encrypted.write(buffer, 0, count)
                        }
                    }
                }
            } ?: error("无法读取所选文件")
            addIndex(context, index, id, displayName, file.length())
            return Item(id, displayName, file.length(), false, file)
        } catch (e: Exception) {
            file.delete()
            throw e
        }
    }

    /** Re-encrypts only the requested object; the old object stays intact until atomic replacement. */
    @Synchronized
    fun migrateLegacy(context: Context, item: Item) {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        val file = objectFile(context, item.id) ?: error("媒体文件不存在")
        require(file.length() <= 32 * MIB) { "文件超过安全迁移大小限制" }
        val temp = File.createTempFile("vault-migration-", ".pending", file.parentFile)
        try {
            DataInputStream(file.inputStream().buffered()).use { encrypted ->
                require(encrypted.read() == LEGACY_VERSION) { "文件已迁移或格式无效" }
                val decrypt = readDecryptCipher(encrypted, LEGACY_VERSION)
                val encrypt = Cipher.getInstance(TRANSFORMATION).apply {
                    init(Cipher.ENCRYPT_MODE, encryptionKey(AUTHENTICATED_VERSION))
                }
                val ciphertext = encrypted.readBytes()
                val plaintext = decrypt.doFinal(ciphertext)
                try {
                    temp.outputStream().use { raw ->
                        raw.write(AUTHENTICATED_VERSION)
                        raw.write(encrypt.iv.size)
                        raw.write(encrypt.iv)
                        raw.write(encrypt.doFinal(plaintext))
                        raw.fd.sync()
                    }
                } finally {
                    plaintext.fill(0)
                }
            }
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
    }

    fun export(context: Context, item: Item, uri: Uri) {
        context.contentResolver.openOutputStream(uri, "w")?.use { output ->
            decryptToStream(item, output)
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

    @Synchronized
    fun deletePermanently(context: Context, item: Item) {
        val index = readIndex(context)
        val file = objectFile(context, item.id) ?: return
        check(file.delete()) { "无法删除所选媒体" }
        val next = JSONArray()
        for (i in 0 until index.length()) {
            val obj = index.optJSONObject(i) ?: continue
            if (obj.optString("id") != item.id) next.put(obj)
        }
        writeIndex(context, next)
    }

    private fun decryptToStream(item: Item, output: java.io.OutputStream) {
        DataInputStream(item.objectFile.inputStream().buffered()).use { input ->
            val version = input.read()
            require(version == LEGACY_VERSION || version == AUTHENTICATED_VERSION) { "媒体文件头损坏" }
            CipherInputStream(input, readDecryptCipher(input, version)).use { decrypted ->
                decrypted.copyTo(output, 128 * 1024)
            }
        }
    }

    private fun readDecryptCipher(input: DataInputStream, version: Int): Cipher {
        val ivLength = input.read()
        require(ivLength in 12..32) { "媒体文件 IV 损坏" }
        val iv = ByteArray(ivLength)
        input.readFully(iv)
        val store = KeyStore.getInstance("AndroidKeyStore").also { it.load(null) }
        val key = store.getKey(aliasFor(version), null) as? SecretKey ?: error("无法读取媒体空间密钥")
        return Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        }
    }

    private fun uniqueName(name: String, used: MutableSet<String>): String {
        val base = name.replace('\\', '/').substringAfterLast('/')
            .filterNot { it.isISOControl() || it == ':' }
            .takeUnless { it.isBlank() || it == "." || it == ".." }
            ?: "media"
        var candidate = base
        var index = 1
        while (!used.add(candidate)) {
            candidate = "${base.substringBeforeLast('.', base)}-${index++}" +
                base.substringAfterLast('.', "").let { if (it.isBlank()) "" else ".$it" }
        }
        return candidate
    }

    @Synchronized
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

    private fun addIndex(context: Context, index: JSONArray, id: String, name: String, size: Long) {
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

    private fun readIndex(context: Context): JSONArray {
        val path = indexFile(context)
        val file = AtomicFile(path)
        val raw = try {
            file.readFully()
        } catch (e: FileNotFoundException) {
            if (path.exists() || File(path.parentFile, path.name + ".bak").exists()) {
                throw IllegalStateException("无法读取媒体索引", e)
            }
            return JSONArray()
        }
        return try {
            JSONArray(raw.toString(Charsets.UTF_8))
        } catch (e: org.json.JSONException) {
            throw IllegalStateException("媒体索引损坏，已保留原文件", e)
        }
    }

    private fun writeIndex(context: Context, index: JSONArray) {
        val file = AtomicFile(indexFile(context))
        val output = file.startWrite()
        try {
            output.write(index.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(output)
        } catch (e: Exception) {
            file.failWrite(output)
            throw e
        }
    }

    private fun indexFile(context: Context): File =
        File(context.filesDir, "media_vault/index.json").apply { parentFile?.mkdirs() }

    private fun objectsDir(context: Context): File =
        File(context.filesDir, "media_vault/objects")

    private fun objectFile(context: Context, id: String): File? {
        if (runCatching { UUID.fromString(id).toString() }.getOrNull() != id) return null
        val file = File(objectsDir(context), "$id.bin")
        return file.takeIf { it.isFile }
    }

    private fun aliasFor(version: Int): String =
        if (version == AUTHENTICATED_VERSION) AUTHENTICATED_KEY_ALIAS else LEGACY_KEY_ALIAS

    private fun encryptionKey(version: Int): SecretKey {
        val alias = aliasFor(version)
        val store = KeyStore.getInstance("AndroidKeyStore").also { it.load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)

        if (version == AUTHENTICATED_VERSION && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            spec.setUserAuthenticationRequired(true)
                .setUserAuthenticationParameters(
                    AUTH_VALIDITY_SECONDS,
                    KeyProperties.AUTH_BIOMETRIC_STRONG or KeyProperties.AUTH_DEVICE_CREDENTIAL,
                )
        }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(spec.build())
        return generator.generateKey()
    }

}
