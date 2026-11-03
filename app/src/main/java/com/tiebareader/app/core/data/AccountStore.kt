package com.tiebareader.app.core.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.tiebareader.app.core.model.Account
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AccountStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("tieba_account", Context.MODE_PRIVATE)
    private val crypto = KeystoreCrypto()
    private val _account = MutableStateFlow(load())
    val account: StateFlow<Account?> = _account.asStateFlow()

    fun save(account: Account) {
        prefs.edit()
            .putString(KEY_UID, account.uid)
            .putString(KEY_NAME, account.name)
            .putString(KEY_PORTRAIT, account.portraitUrl)
            .putString(KEY_BDUSS, crypto.encrypt(account.bduss))
            .putString(KEY_STOKEN, crypto.encrypt(account.stoken))
            .putString(KEY_TBS, crypto.encrypt(account.tbs))
            .apply()
        _account.value = account
    }

    fun clear() {
        prefs.edit().clear().apply()
        _account.value = null
    }

    private fun load(): Account? {
        val bduss = prefs.getString(KEY_BDUSS, null)?.let(crypto::decrypt)?.takeIf { it.isNotBlank() } ?: return null
        return Account(
            uid = prefs.getString(KEY_UID, "").orEmpty(),
            name = prefs.getString(KEY_NAME, "").orEmpty(),
            portraitUrl = prefs.getString(KEY_PORTRAIT, null),
            bduss = bduss,
            stoken = prefs.getString(KEY_STOKEN, null)?.let(crypto::decrypt).orEmpty(),
            tbs = prefs.getString(KEY_TBS, null)?.let(crypto::decrypt).orEmpty(),
        )
    }

    private companion object {
        const val KEY_UID = "uid"
        const val KEY_NAME = "name"
        const val KEY_PORTRAIT = "portrait"
        const val KEY_BDUSS = "bduss"
        const val KEY_STOKEN = "stoken"
        const val KEY_TBS = "tbs"
    }
}

private class KeystoreCrypto {
    private val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun key(): SecretKey {
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    fun encrypt(value: String): String {
        if (value.isBlank()) return ""
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    fun decrypt(value: String): String {
        if (value.isBlank()) return ""
        return runCatching {
            val bytes = Base64.decode(value, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, IV_SIZE)
            val payload = bytes.copyOfRange(IV_SIZE, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(payload), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "tieba_lite_cookie"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
    }
}
