package com.rentease.domain.accounting

import java.math.BigDecimal
import java.time.LocalDate
import com.rentease.domain.sync.SyncConflictPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RentalAccountingTest {
    @Test
    fun paymentAllocatesOldestChargeFirstAndLeavesUnappliedCredit() {
        val plan = RentalAccounting.planPayment(
            amount = BigDecimal("700.00"),
            charges = listOf(
                OpenCharge("later", LocalDate.parse("2026-12-01"), BigDecimal("500.00")),
                OpenCharge("oldest", LocalDate.parse("2026-10-01"), BigDecimal("600.00")),
            ),
        )

        assertEquals(
            listOf(
                PlannedAllocation("oldest", BigDecimal("600.00")),
                PlannedAllocation("later", BigDecimal("100.00")),
            ),
            plan.allocations,
        )
        assertEquals(BigDecimal("700.00"), plan.allocated)
        assertEquals(BigDecimal("0.00"), plan.unapplied)
    }

    @Test
    fun paymentLeavesExcessAsUnapplied() {
        val plan = RentalAccounting.planPayment(
            amount = BigDecimal("250.00"),
            charges = listOf(OpenCharge("charge", LocalDate.parse("2026-12-01"), BigDecimal("200.00"))),
        )

        assertEquals(BigDecimal("200.00"), plan.allocated)
        assertEquals(BigDecimal("50.00"), plan.unapplied)
    }

    @Test
    fun paymentRejectsFractionsOfACentAndOverAllocatedCharges() {
        assertThrows(ArithmeticException::class.java) {
            RentalAccounting.planPayment(BigDecimal("1.001"), emptyList())
        }
        assertThrows(IllegalArgumentException::class.java) {
            RentalAccounting.planPayment(
                BigDecimal("1.00"),
                listOf(OpenCharge("charge", LocalDate.now(), BigDecimal("1.00"), BigDecimal("1.01"))),
            )
        }
    }

    @Test
    fun agingBucketsUseInclusiveThirtyDayBands() {
        val asOf = LocalDate.parse("2026-12-10")
        assertEquals(AgingBucket.CURRENT, RentalAccounting.agingBucket(asOf, asOf))
        assertEquals(AgingBucket.DAYS_1_30, RentalAccounting.agingBucket(asOf.minusDays(30), asOf))
        assertEquals(AgingBucket.DAYS_31_60, RentalAccounting.agingBucket(asOf.minusDays(31), asOf))
        assertEquals(AgingBucket.DAYS_61_90, RentalAccounting.agingBucket(asOf.minusDays(61), asOf))
        assertEquals(AgingBucket.OVER_90, RentalAccounting.agingBucket(asOf.minusDays(91), asOf))
    }

    @Test
    fun newerServerVersionWinsButEqualVersionDoesNotConflict() {
        assertEquals(
            true,
            SyncConflictPolicy.serverWins("2026-12-10T00:00:00Z", "2026-12-10T00:00:01Z"),
        )
        assertEquals(
            false,
            SyncConflictPolicy.serverWins("2026-12-10T00:00:00Z", "2026-12-10T00:00:00Z"),
        )
        assertEquals(true, SyncConflictPolicy.serverWins(null, "2026-12-10T00:00:00Z"))
    }
}
