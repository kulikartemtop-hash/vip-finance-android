package com.example.vipfinance
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
class HomeMoneyFlowTest {
    @Test fun currentMonthNoTransfersOrFutureAndSelectedAccount() {
        val now = Calendar.getInstance().apply { set(2026,Calendar.MARCH,15,12,0,0);set(Calendar.MILLISECOND,0) }.timeInMillis
        fun at(day:Int, month:Int=Calendar.MARCH) = Calendar.getInstance().apply { set(2026,month,day,10,0,0);set(Calendar.MILLISECOND,0) }.timeInMillis
        val tx = listOf(
            Transaction(title="salary",amount=1000.0,income=true,accountName="A",timestamp=at(2)),
            Transaction(title="food",amount=300.0,income=false,accountName="A",category="Food",timestamp=at(4)),
            Transaction(title="other",amount=200.0,income=false,accountName="B",category="Other",timestamp=at(5)),
            Transaction(title="transfer",amount=500.0,income=false,accountName="A",operationType="transfer",timestamp=at(6)),
            Transaction(title="old",amount=90.0,income=false,accountName="A",timestamp=at(20,Calendar.FEBRUARY)),
            Transaction(title="future",amount=90.0,income=false,accountName="A",timestamp=at(20))
        )
        val all = monthMoney(tx,null,"RUB",false,emptyMap(),now)
        assertEquals(1000.0,all.income,0.0); assertEquals(500.0,all.expense,0.0)
        assertEquals(500.0,all.dailyNet.last(),0.0)
        assertEquals(listOf("Food" to 300.0,"Other" to 200.0),all.categoryExpenses)
        val a = monthMoney(tx,"A","RUB",false,emptyMap(),now)
        assertEquals(300.0,a.expense,0.0);assertEquals(700.0,a.dailyNet.last(),0.0)
        assertEquals(16,a.dailyNet.size)
    }
}