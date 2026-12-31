package com.example.vipfinance

import android.content.Context
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35], manifest=Config.NONE)
class BankCheckHistoryTest {
    private lateinit var c: Context
    private val now get() = System.currentTimeMillis()
    @Before fun setup() {
        c = RuntimeEnvironment.getApplication()
        c.getSharedPreferences("vip_finance", Context.MODE_PRIVATE).edit().clear().commit()
        BankCheckHistoryStore.clear(c)
    }
    @After fun cleanup() { BankReviewRepository.clear(c) }

    private fun entry(at: Long, trigger: BankCheckTrigger = BankCheckTrigger.LAUNCH) =
        BankCheck(at, trigger, 48, BankScanSource(BankScanStatus.READY,2), BankScanSource(BankScanStatus.PERMISSION), 1, 1)

    @Test fun durableHistoryHasOnlyAggregateFieldsAndIsClearedWithBankData() {
        val store = FinanceStore(c)
        store.saveAccounts(listOf(Account("QA 4582",500.0)))
        BankCheckHistoryStore.check(c,entry(now))
        BankCheckHistoryStore.check(c,entry(now+1,BankCheckTrigger.MANUAL))
        BankCheckHistoryStore.decision(c,BankDecision.RECORDED)
        BankCheckHistoryStore.decision(c,BankDecision.BALANCE_KEPT)
        val h = BankCheckHistoryStore.read(c)
        assertEquals(BankCheckTrigger.MANUAL,h.checks.first().trigger)
        assertEquals(2,h.checks.first().sms.recognized)
        assertEquals(2,h.decisions.size)
        val file = File(c.noBackupFilesDir,"bank-check-history-v1.json")
        val contents = file.readText()
        assertFalse(contents.contains("QA 4582"))
        assertFalse(contents.contains("amount"))
        assertFalse(contents.contains("title"))
        assertFalse(contents.contains("card"))
        assertEquals(500.0,store.loadAccounts().single().balance,0.001)
        assertTrue(store.loadTransactions().isEmpty())
        BankReviewRepository.clear(c)
        assertFalse(file.exists())
        assertTrue(BankCheckHistoryStore.read(c).checks.isEmpty())
    }
    @Test fun historyIsBoundedAndExpiredEntriesNotDisplayed() {
        val base = now
        BankCheckHistoryStore.check(c,entry(base-31L*24*BANK_HOUR))
        assertTrue(BankCheckHistoryStore.read(c).checks.isEmpty())
        (1..65).forEach { BankCheckHistoryStore.check(c,entry(base-it)) }
        assertEquals(60,BankCheckHistoryStore.read(c).checks.size)
    }
    @Test fun reportsDeniedOrDisabledSourcesWithoutClaimingSuccess() {
        assertEquals(BankScanStatus.DISABLED,BankReviewRepository.scanSms(c).status)
        BankReviewRepository.setSmsEnabled(c,true)
        assertEquals(BankScanStatus.PERMISSION,BankReviewRepository.scanSms(c).status)
        val check = entry(now).copy(sms=BankScanSource(BankScanStatus.PERMISSION))
        assertEquals(BankScanStatus.PERMISSION,check.status)
        assertEquals(BankScanStatus.FAILED,check.copy(push=BankScanSource(BankScanStatus.FAILED)).status)
        assertEquals(BankScanStatus.READY,entry(now).status)
    }
}
