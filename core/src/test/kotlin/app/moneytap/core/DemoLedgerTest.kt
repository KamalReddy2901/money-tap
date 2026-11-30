package app.moneytap.core

import app.moneytap.core.demo.DemoLedger
import app.moneytap.core.model.EntrySource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoLedgerTest {
    private val now = 1_800_000_000_000L

    @Test fun everyRecordIsMarkedDemo() {
        val all = DemoLedger.generate(now)
        assertTrue(all.size > 30)
        assertTrue(all.all { it.source == EntrySource.DEMO && it.id.startsWith("demo-") && DemoLedger.isDemo(it) })
        assertTrue(all.all { it.merchant!!.endsWith("(demo)") })
        assertTrue(all.none { it.occurredAt > now })
    }

    @Test fun deterministic() {
        assertEquals(DemoLedger.generate(now), DemoLedger.generate(now))
        assertEquals(all().map { it.id }.toSet().size, all().size)
    }

    private fun all() = DemoLedger.generate(now)
}
