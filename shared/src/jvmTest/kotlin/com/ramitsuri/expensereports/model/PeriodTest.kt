package com.ramitsuri.expensereports.model

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class PeriodTest {
    @Test
    fun `referencing a Period subtype before Period all does not leave nulls in Period all`() {
        val thisYear = Period.ThisYear
        assertNotNull(thisYear)

        val all = Period.all
        assertEquals(9, all.size)
        all.forEach { period ->
            assertNotNull(period)
        }
    }
}
