package com.daynotedaily.app
import org.junit.Assert.*
import org.junit.Test
import java.io.*

class ProTest {
    @Test fun protectedArchive() {
        val buf=ByteArray(540123){ (it%233).toByte() }
        val out=ByteArrayOutputStream()
        Vault.write(buf.inputStream(),out,"sample test password")
        val box=out.toByteArray()
        fun decode(src:ByteArray,password:String="sample test password"):ByteArray {
            val plain=ByteArrayOutputStream()
            Vault.read(src.inputStream(),plain,password)
            return plain.toByteArray()
        }
        assertArrayEquals(buf,decode(box))
        assertThrows(Exception::class.java){decode(box,"bad test password")}
        assertThrows(Exception::class.java){decode(box.copyOf(box.size-10))}
        assertThrows(Exception::class.java){decode(box.clone().apply{this[325000]=this[325000].inc()})}
    }
    @Test fun pin() {
        val value=pinRecord("123451")
        assertTrue(matchesPin("123451",value))
        assertFalse(matchesPin("123452",value))
        assertNotEquals(value,pinRecord("123451"))
    }
    @Test fun insights(){
        val data=Records(listOf("01","02","03","06").map{Journal("2024-02-$it")},
            expenses=listOf(Expense(kind="Expense",date="2024-02-29",amount=5125),
            Expense(kind="Income",date="2024-02-03",amount=10250)))
        assertEquals(3,data.streak)
        assertEquals(5125L,data.average)
        assertEquals("50.0%",data.savings)
        assertEquals(5125L,data.buckets("2024-02").last().second)
        assertEquals(5125L,data.buckets("2024")[1].second)
        assertEquals("2023-12",previousPeriod("2024-01"))
    }
}
