package com.example

import com.example.model.CnyDeduction
import com.example.model.CnyOperationType
import com.example.model.CnyPoolAllocation
import com.example.model.CnyPoolCalculator
import com.example.model.CnySourceKind
import com.example.model.ExchangeBatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CnyPoolCalculatorTest {

    @Test
    fun `computeSummary calculates weighted rate across all exchanges and priced topUps rounded to 2 decimals`() {
        val batches = listOf(
            ExchangeBatch(
                id = "b1",
                exchangeDateMillis = 1000L,
                spentRub = 12_000.0,
                receivedCny = 1000.0,
                remainingCny = 0.0,
                effectiveRate = 12.0
            ),
            ExchangeBatch(
                id = "b2",
                exchangeDateMillis = 2000L,
                spentRub = 14_000.0,
                receivedCny = 1000.0,
                remainingCny = 400.0,
                effectiveRate = 14.0
            )
        )
        val operations = listOf(
            CnyDeduction(
                id = "t1",
                deductionDateMillis = 3000L,
                amountCny = 250.0,
                operationType = CnyOperationType.TOP_UP.code,
                remainingCny = 250.0,
                effectiveRate = 0.0 // unpriced top-up must not dilute weighted rate
            ),
            CnyDeduction(
                id = "t2",
                deductionDateMillis = 4000L,
                amountCny = 1000.0,
                equivalentRub = 15_000.0,
                operationType = CnyOperationType.TOP_UP.code,
                remainingCny = 1000.0,
                effectiveRate = 15.0
            ),
            CnyDeduction(
                id = "d1",
                deductionDateMillis = 5000L,
                amountCny = 100.0,
                operationType = CnyOperationType.DEDUCTION.code,
                remainingCny = 0.0
            )
        )

        val summary = CnyPoolCalculator.computeSummary(batches, operations)
        assertEquals(1650.0, summary.totalRemainingCny, 0.001)
        // All exchanges + priced top-ups: (12000 + 14000 + 15000) / (1000 + 1000 + 1000) = 41000 / 3000 = 13.6666 -> 13.67
        assertEquals(13.67, summary.weightedAverageRate, 0.0001)
        assertEquals(26_000.0, summary.totalSpentRub, 0.001)
        assertEquals(2000.0, summary.totalReceivedCny, 0.001)
    }

    @Test
    fun `computeSummary ignores tiny remaining bias and rounds to 2 decimal places`() {
        val batches = listOf(
            ExchangeBatch(
                id = "b1",
                exchangeDateMillis = 1000L,
                spentRub = 12_790.0,
                receivedCny = 1000.0,
                remainingCny = 0.0,
                effectiveRate = 12.79
            ),
            ExchangeBatch(
                id = "b2",
                exchangeDateMillis = 2000L,
                spentRub = 12_990.0,
                receivedCny = 1000.0,
                remainingCny = 0.72,
                effectiveRate = 12.99
            )
        )

        val summary = CnyPoolCalculator.computeSummary(batches, emptyList())
        assertEquals(0.72, summary.totalRemainingCny, 0.001)
        // (12790 + 12990) / (1000 + 1000) = 25780 / 2000 = 12.89 (NOT 12.99 from the 0.72 remaining)
        assertEquals(12.89, summary.weightedAverageRate, 0.0001)
        assertEquals(12.89, CnyPoolCalculator.roundRate(12.8925), 0.0001)
        assertEquals(12.90, CnyPoolCalculator.roundRate(12.895), 0.0001)
    }

    @Test
    fun `planFifoDeduction spans batches and topUps chronologically`() {
        val batches = listOf(
            ExchangeBatch(
                id = "b2",
                exchangeDateMillis = 3000L,
                remainingCny = 500.0,
                effectiveRate = 13.0
            ),
            ExchangeBatch(
                id = "b1",
                exchangeDateMillis = 1000L,
                remainingCny = 300.0,
                effectiveRate = 12.0
            )
        )
        val operations = listOf(
            CnyDeduction(
                id = "t1",
                deductionDateMillis = 2000L,
                amountCny = 400.0,
                operationType = CnyOperationType.TOP_UP.code,
                remainingCny = 400.0,
                effectiveRate = 12.5
            )
        )

        val plan = CnyPoolCalculator.planFifoDeduction(
            requestedCny = 850.0,
            batches = batches,
            operations = operations
        )

        assertEquals(1200.0, plan.totalAvailableCny, 0.001)
        assertEquals(850.0, plan.totalDeductedCny, 0.001)
        // 300*12.0 (b1) + 400*12.5 (t1) + 150*13.0 (b2) = 3600 + 5000 + 1950 = 10550
        assertEquals(10550.0, plan.equivalentRub, 0.001)
        assertEquals("", plan.singleBatchId)
        assertEquals(3, plan.allocations.size)
        assertEquals(CnySourceKind.BATCH, plan.allocations[0].kind)
        assertEquals("b1", plan.allocations[0].id)
        assertEquals(300.0, plan.allocations[0].amountCny, 0.001)
        assertEquals(CnySourceKind.TOP_UP, plan.allocations[1].kind)
        assertEquals("t1", plan.allocations[1].id)
        assertEquals(400.0, plan.allocations[1].amountCny, 0.001)
        assertEquals(CnySourceKind.BATCH, plan.allocations[2].kind)
        assertEquals("b2", plan.allocations[2].id)
        assertEquals(150.0, plan.allocations[2].amountCny, 0.001)

        val decoded = CnyPoolCalculator.decodeAllocations(plan.encodedAllocations)
        assertEquals(3, decoded.size)
        assertEquals(plan.allocations.map { it.kind to it.id }, decoded.map { it.kind to it.id })
        assertTrue(CnyPoolCalculator.decodeAllocations("").isEmpty())
    }

    @Test
    fun `encode and decode allocations handle single batch and edge inputs`() {
        val allocs = listOf(
            CnyPoolAllocation(kind = CnySourceKind.BATCH, id = "batch_abc", amountCny = 123.456789)
        )
        val encoded = CnyPoolCalculator.encodeAllocations(allocs)
        val decoded = CnyPoolCalculator.decodeAllocations("$encoded;invalid_entry;X:bad:10")
        assertEquals(1, decoded.size)
        assertEquals(CnySourceKind.BATCH, decoded[0].kind)
        assertEquals("batch_abc", decoded[0].id)
        assertEquals(123.456789, decoded[0].amountCny, 0.0001)
    }
}
