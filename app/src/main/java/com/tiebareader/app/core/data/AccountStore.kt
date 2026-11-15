package com.tiebareader.app.core.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.tiebareader.app.core.model.Account
import java.security.KeyStore
import java.util.Base64 as JavaBase64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal interface AccountSecretCipher {
    fun encrypt(value: String): String
    fun decrypt(value: String): String
}

internal interface AccountStorage {
    fun contains(key: String): Boolean
    fun getString(key: String): String?
    fun edit(block: AccountStorageEditor.() -> Unit)
}

internal interface AccountStorageEditor {
    fun putString(key: String, value: String?): AccountStorageEditor
    fun remove(key: String): AccountStorageEditor
}

internal class AccountRepository(
    private val storage: AccountStorage,
    private val cipher: AccountSecretCipher,
) {
    private val lock = Any()
    private val _accounts = MutableStateFlow<List<Account>>(emptyList())
    val accounts: StateFlow<List<Account>> = _accounts.asStateFlow()

    private val _account = MutableStateFlow<Account?>(null)
    val account: StateFlow<Account?> = _account.asStateFlow()

    init {
        val (loadedAccounts, activeUid) = loadInitial()
        _accounts.value = loadedAccounts
        _account.value = activeUid?.let { uid -> loadedAccounts.firstOrNull { it.uid == uid } }
    }

    fun save(account: Account) {
        if (account.bduss.isBlank()) return
        val normalized = if (account.uid.isNotBlank()) {
            account
        } else {
            account.copy(uid = "bduss_${account.bduss.hashCode()}")
        }
        synchronized(lock) {
            val current = _accounts.value
            val index = current.indexOfFirst { it.uid == normalized.uid }
            val updated = if (index >= 0) {
                current.toMutableList().apply { set(index, normalized) }
            } else {
                current + normalized
            }
            persist(updated, normalized.uid)
            _accounts.value = updated
            _account.value = normalized
        }
    }

    fun updateTbs(uid: String, tbs: String) {
        if (uid.isBlank() || tbs.isBlank()) return
        synchronized(lock) {
            val current = _accounts.value
            val index = current.indexOfFirst { it.uid == uid }
            if (index < 0) return
            val target = current[index]
            if (target.tbs == tbs) return
            val updatedAccount = target.copy(tbs = tbs)
            val updated = current.toMutableList().apply { set(index, updatedAccount) }
            val activeUid = _account.value?.uid
            persist(updated, activeUid)
            _accounts.value = updated
            if (activeUid == uid) {
                _account.value = updatedAccount
            }
        }
    }

    fun switchAccount(uid: String?): Account? {
        synchronized(lock) {
            val current = _accounts.value
            val target = uid?.let { id -> current.firstOrNull { it.uid == id } }
            storage.edit {
                putString(KEY_ACTIVE_UID, target?.uid.orEmpty())
            }
            _account.value = target
            return target
        }
    }

    fun removeAccount(uid: String) {
        synchronized(lock) {
            val current = _accounts.value
            if (current.none { it.uid == uid }) return
            val updated = current.filterNot { it.uid == uid }
            val currentActive = _account.value
            val nextActive = if (currentActive?.uid == uid) {
                updated.firstOrNull()
            } else {
                currentActive?.let { active -> updated.firstOrNull { it.uid == active.uid } }
            }
            persist(updated, nextActive?.uid)
            _accounts.value = updated
            _account.value = nextActive
        }
    }

    fun clear() {
        synchronized(lock) {
            persist(emptyList(), null)
            _accounts.value = emptyList()
            _account.value = null
        }
    }

    private fun loadInitial(): Pair<List<Account>, String?> {
        if (storage.contains(KEY_ACCOUNTS_JSON)) {
            val json = storage.getString(KEY_ACCOUNTS_JSON).orEmpty()
            val list = decodeAccounts(json)
            val activeUid = storage.getString(KEY_ACTIVE_UID)?.takeIf { it.isNotBlank() }
            return list to activeUid
        }
        val legacyBduss = storage.getString(LEGACY_KEY_BDUSS)
            ?.let(cipher::decrypt)
            ?.takeIf { it.isNotBlank() }
            ?: return emptyList<Account>() to null
        val legacyAccount = Account(
            uid = storage.getString(LEGACY_KEY_UID).orEmpty().ifBlank { "bduss_${legacyBduss.hashCode()}" },
            name = storage.getString(LEGACY_KEY_NAME).orEmpty(),
            portraitUrl = storage.getString(LEGACY_KEY_PORTRAIT),
            bduss = legacyBduss,
            stoken = storage.getString(LEGACY_KEY_STOKEN)?.let(cipher::decrypt).orEmpty(),
            tbs = storage.getString(LEGACY_KEY_TBS)?.let(cipher::decrypt).orEmpty(),
        )
        val migrated = listOf(legacyAccount)
        storage.edit {
            putString(KEY_ACCOUNTS_JSON, encodeAccounts(migrated))
            putString(KEY_ACTIVE_UID, legacyAccount.uid)
            remove(LEGACY_KEY_UID)
            remove(LEGACY_KEY_NAME)
            remove(LEGACY_KEY_PORTRAIT)
            remove(LEGACY_KEY_BDUSS)
            remove(LEGACY_KEY_STOKEN)
            remove(LEGACY_KEY_TBS)
        }
        return migrated to legacyAccount.uid
    }

    private fun persist(accounts: List<Account>, activeUid: String?) {
        storage.edit {
            putString(KEY_ACCOUNTS_JSON, encodeAccounts(accounts))
            putString(KEY_ACTIVE_UID, activeUid.orEmpty())
        }
    }

    private fun encodeAccounts(accounts: List<Account>): String =
        accounts.joinToString("\n") { acc ->
            listOf(
                encodeField(acc.uid),
                encodeField(acc.name),
                encodeField(acc.portraitUrl.orEmpty()),
                encodeField(cipher.encrypt(acc.bduss)),
                encodeField(cipher.encrypt(acc.stoken)),
                encodeField(cipher.encrypt(acc.tbs)),
            ).joinToString("|")
        }

    private fun decodeAccounts(encoded: String): List<Account> {
        if (encoded.isBlank()) return emptyList()
        return encoded.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split('|')
                if (parts.size < 6) return@mapNotNull null
                val uid = decodeField(parts[0]).takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val bduss = cipher.decrypt(decodeField(parts[3])).takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val portrait = decodeField(parts[2]).takeIf { it.isNotBlank() }
                Account(
                    uid = uid,
                    name = decodeField(parts[1]),
                    portraitUrl = portrait,
                    bduss = bduss,
                    stoken = cipher.decrypt(decodeField(parts[4])),
                    tbs = cipher.decrypt(decodeField(parts[5])),
                )
            }
            .toList()
    }

    private fun encodeField(value: String): String =
        JavaBase64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun decodeField(value: String): String =
        runCatching {
            String(JavaBase64.getDecoder().decode(value), Charsets.UTF_8)
        }.getOrDefault("")

    private companion object {
        const val KEY_ACCOUNTS_JSON = "accounts_v2"
        const val KEY_ACTIVE_UID = "active_uid"

        const val LEGACY_KEY_UID = "uid"
        const val LEGACY_KEY_NAME = "name"
        const val LEGACY_KEY_PORTRAIT = "portrait"
        const val LEGACY_KEY_BDUSS = "bduss"
        const val LEGACY_KEY_STOKEN = "stoken"
        const val LEGACY_KEY_TBS = "tbs"
    }
}

class AccountStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("tieba_account", Context.MODE_PRIVATE)
    private val repository = AccountRepository(
        storage = SharedPrefsAccountStorage(prefs),
        cipher = KeystoreCrypto(),
    )

    val accounts: StateFlow<List<Account>> = repository.accounts
    val account: StateFlow<Account?> = repository.account

    fun save(account: Account) = repository.save(account)

    fun updateTbs(uid: String, tbs: String) = repository.updateTbs(uid, tbs)

    fun switchAccount(uid: String?): Account? = repository.switchAccount(uid)

    fun removeAccount(uid: String) = repository.removeAccount(uid)

    fun clear() = repository.clear()
}

private class SharedPrefsAccountStorage(
    private val prefs: SharedPreferences,
) : AccountStorage {
    override fun contains(key: String): Boolean = prefs.contains(key)

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun edit(block: AccountStorageEditor.() -> Unit) {
        val editor = prefs.edit()
        val wrapper = object : AccountStorageEditor {
            override fun putString(key: String, value: String?): AccountStorageEditor {
                editor.putString(key, value)
                return this
            }

            override fun remove(key: String): AccountStorageEditor {
                editor.remove(key)
                return this
            }
        }
        wrapper.block()
        editor.apply()
    }
}

private class KeystoreCrypto : AccountSecretCipher {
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

    override fun encrypt(value: String): String {
        if (value.isBlank()) return ""
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    override fun decrypt(value: String): String {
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
