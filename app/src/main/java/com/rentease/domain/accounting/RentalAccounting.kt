package com.rentease.domain.accounting

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class OpenCharge(
    val id: String,
    val dueDate: LocalDate,
    val amount: BigDecimal,
    val allocated: BigDecimal = BigDecimal.ZERO,
)

data class PlannedAllocation(val chargeId: String, val amount: BigDecimal)

data class PaymentPlan(
    val allocations: List<PlannedAllocation>,
    val allocated: BigDecimal,
    val unapplied: BigDecimal,
)

enum class AgingBucket {
    CURRENT,
    DAYS_1_30,
    DAYS_31_60,
    DAYS_61_90,
    OVER_90,
}
object RentalAccounting {
    fun planPayment(amount: BigDecimal, charges: List<OpenCharge>): PaymentPlan {
        val payment = money(amount)
        require(payment > BigDecimal.ZERO) { "Payment must be positive" }
        var remaining = payment
        val allocations = mutableListOf<PlannedAllocation>()

        for (charge in charges.sortedWith(compareBy(OpenCharge::dueDate, OpenCharge::id))) {
            val total = money(charge.amount)
            val alreadyAllocated = money(charge.allocated)
            require(total >= BigDecimal.ZERO && alreadyAllocated >= BigDecimal.ZERO) {
                "Charge amounts cannot be negative"
            }
            require(alreadyAllocated <= total) { "A charge cannot be over-allocated" }
            val outstanding = total.subtract(alreadyAllocated)
            val applied = remaining.min(outstanding)
            if (applied > BigDecimal.ZERO) {
                allocations += PlannedAllocation(charge.id, applied)
                remaining = remaining.subtract(applied)
            }
            if (remaining == BigDecimal.ZERO) break
        }

        return PaymentPlan(
            allocations = allocations,
            allocated = payment.subtract(remaining),
            unapplied = remaining,
        )
    }

    fun agingBucket(dueDate: LocalDate, asOf: LocalDate): AgingBucket {
        val daysPastDue = ChronoUnit.DAYS.between(dueDate, asOf)
        return when {
            daysPastDue <= 0 -> AgingBucket.CURRENT
            daysPastDue <= 30 -> AgingBucket.DAYS_1_30
            daysPastDue <= 60 -> AgingBucket.DAYS_31_60
            daysPastDue <= 90 -> AgingBucket.DAYS_61_90
            else -> AgingBucket.OVER_90
        }
    }

    private fun money(amount: BigDecimal): BigDecimal =
        amount.setScale(2, RoundingMode.UNNECESSARY)
}
