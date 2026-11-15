package com.tiebareader.app.feature.sign

import com.tiebareader.app.core.model.Account
import com.tiebareader.app.core.model.Forum
import com.tiebareader.app.core.model.SignPace
import com.tiebareader.app.core.network.TiebaException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SignTaskControllerTest {

    private val accountA = Account("1001", "账号A", null, "bduss_a", "stoken_a", "tbs_a")
    private val accountB = Account("1002", "账号B", null, "bduss_b", "stoken_b", "tbs_b")

    private val sampleForums = listOf(
        Forum(id = 1L, name = "吧1", displayName = "吧1"),
        Forum(id = 2L, name = "吧2", displayName = "吧2"),
        Forum(id = 3L, name = "吧3", displayName = "吧3"),
    )

    private fun createController(
        testScope: TestScope,
        followedForums: suspend (Account) -> List<Forum> = { sampleForums },
        signForum: suspend (Account, Long, String) -> Unit = { _, _, _ -> },
        fetchTbs: suspend (Account) -> String = { "tbs_fresh" },
        onAccountTbsRefreshed: (Account, String) -> Unit = { _, _ -> },
        signedMap: MutableMap<String, MutableSet<Long>> = mutableMapOf(),
        interactionsEnabled: suspend () -> Boolean = { true },
        currentAccount: () -> Account? = { accountA },
        activeEvents: MutableList<Boolean> = mutableListOf(),
    ): SignTaskController = SignTaskController(
        scope = testScope,
        fetchFollowedForums = followedForums,
        signForum = signForum,
        fetchTbs = fetchTbs,
        onAccountTbsRefreshed = onAccountTbsRefreshed,
        signedToday = { uid -> uid?.let { signedMap[it] }.orEmpty() },
        markSigned = { uid, fid ->
            if (uid != null) signedMap.getOrPut(uid) { mutableSetOf() }.add(fid)
        },
        interactionsEnabled = interactionsEnabled,
        currentAccount = currentAccount,
        onTaskActiveChanged = { activeEvents += it },
        elapsedRealtimeMs = { testScope.testScheduler.currentTime },
        randomDelayMs = { min, _ -> min },
    )

    @Test
    fun batchSignSkipsAlreadySignedAndMarksUnreadResultWhenScreenHidden() = runTest(StandardTestDispatcher()) {
        val signedMap = mutableMapOf("1001" to mutableSetOf(1L))
        val signedCalls = mutableListOf<Pair<String, Long>>()
        val activeEvents = mutableListOf<Boolean>()
        val controller = createController(
            testScope = this,
            signedMap = signedMap,
            signForum = { acc, fid, _ -> signedCalls += acc.uid to fid },
            activeEvents = activeEvents,
        )

        val started = controller.start(
            accountA,
            SignTaskConfig(
                ids = listOf(1L, 2L, 3L),
                randomOrder = false,
                skipSigned = true,
                pace = SignPace.Fast,
                restEnabled = false,
            ),
        )
        assertTrue(started)
        advanceUntilIdle()

        val state = controller.state.value
        assertEquals(SignPhase.DONE, state.phase)
        assertFalse(state.isRunning)
        assertTrue(state.hasUnreadResult)
        assertEquals(2, state.total)
        assertEquals(2, state.successCount)
        assertEquals(listOf("1001" to 2L, "1001" to 3L), signedCalls)
        assertEquals(setOf(1L, 2L, 3L), signedMap["1001"])
        assertEquals(listOf(true, false), activeEvents)

        controller.setScreenVisible(true)
        assertFalse(controller.state.value.hasUnreadResult)
    }

    @Test
    fun startWhileRunningIsRejectedAndAccountSnapshotIsIsolated() = runTest(StandardTestDispatcher()) {
        var activeAcc: Account? = accountA
        val signedCalls = mutableListOf<String>()
        val signedMap = mutableMapOf<String, MutableSet<Long>>()
        val controller = createController(
            testScope = this,
            signedMap = signedMap,
            currentAccount = { activeAcc },
            signForum = { acc, _, _ ->
                delay(200)
                signedCalls += acc.uid
            },
        )
        controller.setScreenVisible(true)

        assertTrue(
            controller.start(
                accountA,
                SignTaskConfig(listOf(1L, 2L), randomOrder = false, skipSigned = false, SignPace.Fast, false),
            ),
        )
        advanceTimeBy(100)

        // Switching active account mid-flight should not hijack or overwrite the running task
        activeAcc = accountB
        assertFalse(
            controller.start(
                accountB,
                SignTaskConfig(listOf(3L), randomOrder = false, skipSigned = false, SignPace.Fast, false),
            ),
        )

        advanceUntilIdle()
        assertEquals(listOf("1001", "1001"), signedCalls)
        assertEquals(setOf(1L, 2L), signedMap["1001"])
        assertFalse(signedMap.containsKey("1002"))
        assertFalse(controller.state.value.hasUnreadResult)
    }

    @Test
    fun pauseResumeAndStopWorkCleanly() = runTest(StandardTestDispatcher()) {
        val signedCalls = mutableListOf<Long>()
        val controller = createController(
            testScope = this,
            signForum = { _, fid, _ ->
                delay(100)
                signedCalls += fid
            },
        )

        controller.start(
            accountA,
            SignTaskConfig(listOf(1L, 2L, 3L), randomOrder = false, skipSigned = false, SignPace.Fast, false),
        )
        advanceTimeBy(150) // forum 1 signed, now waiting countdown before forum 2
        assertEquals(listOf(1L), signedCalls)

        controller.pause()
        assertEquals(SignPhase.PAUSED, controller.state.value.phase)
        advanceTimeBy(5_000)
        assertEquals(listOf(1L), signedCalls)

        controller.resume()
        assertEquals(SignPhase.SIGNING, controller.state.value.phase)
        advanceTimeBy(1_200)
        assertEquals(listOf(1L, 2L), signedCalls)

        controller.stop()
        val stoppedState = controller.state.value
        assertEquals(SignPhase.DONE, stoppedState.phase)
        assertTrue(stoppedState.stoppedByUser)
        assertFalse(stoppedState.hasUnreadResult)
        assertFalse(stoppedState.isRunning)
    }

    @Test
    fun handlesAlreadySignedFailureLimitAndRetryFailed() = runTest(StandardTestDispatcher()) {
        var shouldFail = true
        val signedMap = mutableMapOf<String, MutableSet<Long>>()
        val forums = (1L..5L).map { Forum(id = it, name = "吧$it", displayName = "吧$it") }
        val controller = createController(
            testScope = this,
            followedForums = { forums },
            signedMap = signedMap,
            signForum = { _, fid, _ ->
                when {
                    fid == 1L -> throw TiebaException.Api(160002, "今日已签到")
                    shouldFail -> throw TiebaException.Api(500, "未知错误")
                }
            },
        )

        controller.start(
            accountA,
            SignTaskConfig(listOf(1L, 2L, 3L, 4L, 5L), randomOrder = false, skipSigned = false, SignPace.Fast, false),
        )
        advanceUntilIdle()

        val afterStop = controller.state.value
        assertEquals(SignPhase.DONE, afterStop.phase)
        assertEquals(1, afterStop.alreadyCount)
        assertEquals(3, afterStop.failedCount)
        assertEquals("连续签到失败，已自动停止", afterStop.message)
        assertEquals(setOf(1L), signedMap["1001"])

        shouldFail = false
        controller.retryFailed()
        advanceUntilIdle()

        val afterRetry = controller.state.value
        assertEquals(SignPhase.DONE, afterRetry.phase)
        assertEquals(0, afterRetry.failedCount)
        assertEquals(4, afterRetry.successCount)
        assertEquals(1, afterRetry.alreadyCount)
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L), signedMap["1001"])
    }

    @Test
    fun sessionExpiredStopsImmediately() = runTest(StandardTestDispatcher()) {
        val controller = createController(
            testScope = this,
            signForum = { _, _, _ -> throw TiebaException.SessionExpired() },
        )

        controller.start(
            accountA,
            SignTaskConfig(listOf(1L, 2L), randomOrder = false, skipSigned = false, SignPace.Fast, false),
        )
        advanceUntilIdle()

        val state = controller.state.value
        assertEquals(SignPhase.DONE, state.phase)
        assertEquals(1, state.failedCount)
        assertEquals("登录已过期，请重新登录", state.message)
        assertTrue(state.hasUnreadResult)
    }
}
