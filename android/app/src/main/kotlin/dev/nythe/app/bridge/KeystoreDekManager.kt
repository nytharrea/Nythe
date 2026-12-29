package dev.nythe.app.bridge

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore (StrongBox with TEE fallback) wrapper for the 32-byte
 * SQLite vault DEK. Keystore keys never leave hardware; only the wrapped 32-byte DEK is
 * stored on disk and unwrapped briefly to transfer to Rust over UniFFI.
 */
class KeystoreDekManager(private val context: Context) {

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEK_ALIAS = "dev.nythe.app.vault.kek.v1"
        const val WRAPPED_DEK_FILE = "nythe_dek.bin"
        const val DEK_BYTES = 32
        const val GCM_IV_BYTES = 12
        const val GCM_TAG_BITS = 128
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    fun getOrCreateDek(): ByteArray {
        val file = File(context.noBackupFilesDir, WRAPPED_DEK_FILE)
        val kek = getOrCreateKek()
        if (file.exists()) {
            val raw = file.readBytes()
            if (raw.size > GCM_IV_BYTES) {
                val iv = raw.copyOfRange(0, GCM_IV_BYTES)
                val ct = raw.copyOfRange(GCM_IV_BYTES, raw.size)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, iv))
                return cipher.doFinal(ct)
            }
        }

        val dek = ByteArray(DEK_BYTES)
        SecureRandom().nextBytes(dek)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, kek)
        val iv = cipher.iv
        val ct = cipher.doFinal(dek)
        file.writeBytes(iv + ct)
        return dek
    }

    fun wipeKeyMaterial() {
        val file = File(context.noBackupFilesDir, WRAPPED_DEK_FILE)
        if (file.exists()) {
            file.delete()
        }
        try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (ks.containsAlias(KEK_ALIAS)) {
                ks.deleteEntry(KEK_ALIAS)
            }
        } catch (_: Exception) {
            // Keystore entry already absent or unavailable
        }
    }

    private fun getOrCreateKek(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEK_ALIAS, null) as? SecretKey)?.let { return it }

        val strongBoxSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)

        return try {
            generateKek(useStrongBox = strongBoxSupported)
        } catch (_: Exception) {
            generateKek(useStrongBox = false)
        }
    }

    private fun generateKek(useStrongBox: Boolean): SecretKey {
        val specBuilder = KeyGenParameterSpec.Builder(
            KEK_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)

        if (useStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            specBuilder.setIsStrongBoxBacked(true)
        }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(specBuilder.build())
        return generator.generateKey()
    }
}
