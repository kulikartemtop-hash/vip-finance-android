package com.example.vipfinance

import java.math.BigDecimal
import org.junit.Assert.*
import org.junit.Test

class CashFlowSankeyTest {
    private val now = 1_000_000L
    private fun t(id: Long, amount: Double, income: Boolean, category: String, currency: String="RUB",
        time: Long=now, applied: Boolean=true, transfer: Boolean=false) =
        Transaction(id=id,title=category,amount=amount,income=income,category=category,currency=currency,
            timestamp=time,balanceApplied=applied,operationType=if(transfer) "transfer" else if(income) "income" else "expense")

    private fun graph(tx: List<Transaction>, auto:Boolean=false, rates:Map<String,Double> = emptyMap()) =
        calculateCashFlowGraphs(tx, "RUB", auto, rates, now).graphs.single()

    private fun checkConservation(g: CashFlowGraph) {
        assertEquals(0, g.left.fold(BigDecimal.ZERO){a,b->a+b.minor}.compareTo(g.totalMinor))
        assertEquals(0, g.right.fold(BigDecimal.ZERO){a,b->a+b.minor}.compareTo(g.totalMinor))
    }

    @Test fun surplusAndRecordedFactsReconcileWithExactOperationMembership() {
        val g = graph(listOf(t(1,1000.0,true,"Зарплата"),t(2,200.0,true,"Зарплата"),t(3,350.0,false,"Продукты"),
            t(4,200.0,false,"Связь"),t(5,10000.0,true,"Будущее",time=now+1),t(6,999.0,false,"План",applied=false),
            t(7,999.0,false,"Перевод",transfer=true),t(8,Double.NaN,false,"Некорректно"),t(9,-3.0,false,"Минус")))
        assertEquals(BigDecimal("120000"),g.incomeMinor)
        assertEquals(BigDecimal("55000"),g.expenseMinor)
        assertEquals(BigDecimal("65000"),g.netMinor)
        assertEquals(setOf(1L,2L),g.left.single().operationIds)
        assertEquals(setOf(3L),g.right.first { it.label=="Продукты" }.operationIds)
        val rest=g.right.single {it.kind==CashFlowKind.SURPLUS}
        assertEquals(setOf(1L,2L,3L,4L),rest.operationIds)
        assertEquals("Sankey • Расчёт остатка: доходы и расходы",cashFlowDrilldownCaption(rest))
        checkConservation(g)
    }

    @Test fun expensesOnlyShowComputedDeficitNotFakeIncome() {
        val g=graph(listOf(t(10,125.0,false,"Транспорт")))
        assertEquals(0,g.incomeMinor.signum())
        assertEquals(BigDecimal("12500"),g.expenseMinor)
        assertEquals(CashFlowKind.SHORTFALL,g.left.single().kind)
        assertEquals(BigDecimal("-12500"),g.netMinor)
        checkConservation(g)
        val incomes=graph(listOf(t(11,800.0,true,"Доход")))
        assertEquals(0,incomes.expenseMinor.signum())
        assertEquals(CashFlowKind.SURPLUS,incomes.right.single().kind)
        checkConservation(incomes)
        assertTrue(calculateCashFlowGraphs(emptyList(),"RUB",false,emptyMap(),now).graphs.isEmpty())
    }

    @Test fun categoryGroupingNeverConfusesNamedCategoryAndGroupedOther() {
        val expenses=(1L..8L).map { i -> t(i, (100-i).toDouble(),false,if(i==1L) "Другие категории (4)" else if (i==2L) "Другие категории (4) · группа" else "Категория $i") }
        val g=graph(listOf(t(99,1000.0,true,"Доход"))+expenses)
        val real=g.right.single { it.label=="Другие категории (4)" && !it.grouped }
        val grouped=g.right.single { it.grouped }
        assertEquals("Другие категории (4) · группа · группа",grouped.label)
        assertEquals(g.right.size,g.right.map { it.label }.distinct().size)
        assertNotEquals(real.key,grouped.key)
        assertEquals(setOf(1L),real.operationIds)
        assertEquals(setOf(5L,6L,7L,8L),grouped.operationIds)
        checkConservation(g)
    }

    @Test fun validConversionOnlyAndMissingRatesKeepNativeUnitsSeparate() {
        val values=listOf(t(1,10.0,true,"Зарплата","USD"),t(2,200.0,false,"Покупки"))
        val rates=mapOf("USD" to 1.0,"RUB" to 90.0)
        val converted=calculateCashFlowGraphs(values,"RUB",true,rates,now)
        assertFalse(converted.nativeCurrencyMode)
        assertEquals(BigDecimal("90000"),converted.graphs.single().incomeMinor)
        checkConservation(converted.graphs.single())
        for ((auto,r) in listOf(false to rates, true to emptyMap(),true to mapOf("USD" to 0.0,"RUB" to 90.0))) {
            val result=calculateCashFlowGraphs(values,"RUB",auto,r,now)
            assertTrue(result.nativeCurrencyMode)
            assertEquals(listOf("RUB","USD"),result.graphs.map {it.currency})
            assertEquals(BigDecimal("20000"),result.graphs[0].expenseMinor)
            assertEquals(BigDecimal("1000"),result.graphs[1].incomeMinor)
            result.graphs.forEach(::checkConservation)
        }
    }

    @Test fun computedResidualLabelDoesNotMasqueradeAsARealCategory() {
        val g = graph(listOf(t(1,10.0,true,"Дефицит периода"),t(2,20.0,false,"Продукты")))
        val deficit=g.left.single { it.kind==CashFlowKind.SHORTFALL }
        assertEquals("Дефицит периода · расчёт",deficit.label)
        assertEquals(setOf(1L,2L),deficit.operationIds)
        assertEquals("Sankey • Расчёт дефицита: доходы и расходы",cashFlowDrilldownCaption(deficit))
        checkConservation(g)
        val g2=graph(listOf(t(3,100.0,true,"Зарплата"),t(4,25.0,false,"Остаток периода")))
        assertEquals("Остаток периода · расчёт",g2.right.single {it.kind==CashFlowKind.SURPLUS}.label)
        checkConservation(g2)
    }

    @Test fun roundedCentConservationAndZero() {
        val g=graph(listOf(t(1,.005,true,"A"),t(2,.005,true,"B"),t(3,.004,false,"C")))
        assertEquals(BigDecimal.ONE,g.incomeMinor)
        assertEquals(0,g.expenseMinor.signum())
        checkConservation(g)
        assertEquals("₽0,01",cashFlowMoney(g.incomeMinor,"RUB"))
        assertEquals(1f,cashFlowFraction(g.incomeMinor,g.totalMinor),0.00001f)
        assertEquals(0f,cashFlowFraction(BigDecimal.ZERO,BigDecimal.ZERO),0.00001f)
        val zero=graph(listOf(t(9,.001,false,"Копейки")))
        assertEquals(0,zero.totalMinor.signum())
        checkConservation(zero)
    }
}
