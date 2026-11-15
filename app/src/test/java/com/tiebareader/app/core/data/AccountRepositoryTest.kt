package com.tiebareader.app.core.data

import com.tiebareader.app.core.model.Account
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AccountRepositoryTest {

    @Test
    fun saveMultipleAccountsAndSwitchInstantly() {
        val storage = InMemoryAccountStorage()
        val cipher = PrefixCipher()
        val repo = AccountRepository(storage, cipher)

        val accA = Account("1001", "一号马甲", "https://example.com/a.jpg", "bduss_a", "stoken_a", "tbs_a")
        val accB = Account("1002", "二号大号", null, "bduss_b", "stoken_b", "tbs_b")

        repo.save(accA)
        assertEquals(listOf(accA), repo.accounts.value)
        assertEquals(accA, repo.account.value)

        repo.save(accB)
        assertEquals(listOf(accA, accB), repo.accounts.value)
        assertEquals(accB, repo.account.value)

        // Switch back to A without losing B
        repo.switchAccount("1001")
        assertEquals(accA, repo.account.value)
        assertEquals(2, repo.accounts.value.size)

        // Reload from persisted storage preserves both accounts and active uid
        val reloaded = AccountRepository(storage, cipher)
        assertEquals(listOf(accA, accB), reloaded.accounts.value)
        assertEquals(accA, reloaded.account.value)
    }

    @Test
    fun updateExistingAccountReplacesInPlace() {
        val storage = InMemoryAccountStorage()
        val repo = AccountRepository(storage, PrefixCipher())

        val accA1 = Account("1001", "旧昵称", null, "old_bduss", "old_stoken", "old_tbs")
        val accB = Account("1002", "二号", null, "bduss_b", "stoken_b", "tbs_b")
        repo.save(accA1)
        repo.save(accB)

        val accA2 = Account("1001", "新昵称", "https://example.com/new.jpg", "new_bduss", "new_stoken", "new_tbs")
        repo.save(accA2)

        assertEquals(listOf(accA2, accB), repo.accounts.value)
        assertEquals(accA2, repo.account.value)
    }

    @Test
    fun switchToAnonymousKeepsSavedAccounts() {
        val storage = InMemoryAccountStorage()
        val cipher = PrefixCipher()
        val repo = AccountRepository(storage, cipher)

        val accA = Account("1001", "一号", null, "bduss_a", "stoken_a")
        val accB = Account("1002", "二号", null, "bduss_b", "stoken_b")
        repo.save(accA)
        repo.save(accB)

        repo.switchAccount(null)
        assertNull(repo.account.value)
        assertEquals(listOf(accA, accB), repo.accounts.value)

        val reloaded = AccountRepository(storage, cipher)
        assertNull(reloaded.account.value)
        assertEquals(listOf(accA, accB), reloaded.accounts.value)
    }

    @Test
    fun removeActiveAccountFallsBackToNextAvailable() {
        val storage = InMemoryAccountStorage()
        val repo = AccountRepository(storage, PrefixCipher())

        val accA = Account("1001", "一号", null, "bduss_a", "stoken_a")
        val accB = Account("1002", "二号", null, "bduss_b", "stoken_b")
        repo.save(accA)
        repo.save(accB)
        assertEquals(accB, repo.account.value)

        // Removing non-active account A keeps B active
        repo.removeAccount("1001")
        assertEquals(listOf(accB), repo.accounts.value)
        assertEquals(accB, repo.account.value)

        // Add A back, make A active, then remove A -> falls back to B
        repo.save(accA)
        assertEquals(accA, repo.account.value)
        repo.removeAccount("1001")
        assertEquals(accB, repo.account.value)

        // Remove last account -> anonymous
        repo.removeAccount("1002")
        assertEquals(emptyList<Account>(), repo.accounts.value)
        assertNull(repo.account.value)
    }

    @Test
    fun migratesLegacySingleAccountOnFirstLoad() {
        val cipher = PrefixCipher()
        val storage = InMemoryAccountStorage(
            initial = mutableMapOf(
                "uid" to "9999",
                "name" to "老用户",
                "portrait" to "https://example.com/old.jpg",
                "bduss" to cipher.encrypt("legacy_bduss"),
                "stoken" to cipher.encrypt("legacy_stoken"),
                "tbs" to cipher.encrypt("legacy_tbs"),
            ),
        )

        val repo = AccountRepository(storage, cipher)

        val expected = Account("9999", "老用户", "https://example.com/old.jpg", "legacy_bduss", "legacy_stoken", "legacy_tbs")
        assertEquals(listOf(expected), repo.accounts.value)
        assertEquals(expected, repo.account.value)
        assertFalse(storage.contains("bduss"))
        assertFalse(storage.contains("uid"))
    }

    @Test
    fun updateTbsUpdatesTargetAccountWithoutSwitchingActiveAccount() {
        val storage = InMemoryAccountStorage()
        val repo = AccountRepository(storage, PrefixCipher())

        val accA = Account("1001", "一号", null, "bduss_a", "stoken_a", "old_tbs")
        val accB = Account("1002", "二号", null, "bduss_b", "stoken_b", "tbs_b")
        repo.save(accA)
        repo.save(accB)
        assertEquals(accB, repo.account.value)

        repo.updateTbs("1001", "new_tbs")

        assertEquals(accB, repo.account.value)
        assertEquals("new_tbs", repo.accounts.value.first { it.uid == "1001" }.tbs)
    }
}

private class InMemoryAccountStorage(
    initial: MutableMap<String, String?> = mutableMapOf(),
) : AccountStorage {
    private val map = initial

    override fun contains(key: String): Boolean = map.containsKey(key)

    override fun getString(key: String): String? = map[key]

    override fun edit(block: AccountStorageEditor.() -> Unit) {
        val editor = object : AccountStorageEditor {
            override fun putString(key: String, value: String?): AccountStorageEditor {
                if (value == null) map.remove(key) else map[key] = value
                return this
            }

            override fun remove(key: String): AccountStorageEditor {
                map.remove(key)
                return this
            }
        }
        editor.block()
    }
}

private class PrefixCipher : AccountSecretCipher {
    override fun encrypt(value: String): String = if (value.isBlank()) "" else "enc:$value"

    override fun decrypt(value: String): String = value.removePrefix("enc:")
}
