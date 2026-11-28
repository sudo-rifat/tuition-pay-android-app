package com.studentpay.manager.domain

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutstandingAndDatesTest {
    private val today = Period(2026, 4) // May 2026
    private fun pay(sid: Long, y: Int, m: Int) = Payment(0, sid, y, m, null, 1L, 100)

    // ---------- outstanding ----------
    @Test fun typeAOwesUpToTheCurrentMonth() {
        val s = Student(1, "Rafi", PaymentType.A, 500, billingStart = Period(2026, 1)) // from Feb
        val r = Outstanding.compute(listOf(s), listOf(pay(1, 2026, 1), pay(1, 2026, 3)), today)
        assertEquals(listOf(Period(2026, 2), Period(2026, 4)), r.students[0].months)   // Mar and May unpaid
        assertEquals(1000L, r.students[0].amount)
        assertEquals(2, r.totalMonths); assertEquals(1000L, r.totalAmount)
    }

    @Test fun typeBOwesUpToLastMonthOnly() {
        val s = Student(2, "Mina", PaymentType.B, 700, billingStart = Period(2026, 2))  // from March
        val r = Outstanding.compute(listOf(s), emptyList(), today)
        assertEquals(listOf(Period(2026, 2), Period(2026, 3)), r.students[0].months)    // Mar, Apr (May is collected in June)
        assertEquals(1400L, r.totalAmount)
    }

    @Test fun januaryTypeBLooksBackToPreviousDecember() {
        val s = Student(2, "Mina", PaymentType.B, 700, billingStart = Period(2025, 10))  // from Nov 2025
        val r = Outstanding.compute(listOf(s), listOf(pay(2, 2025, 10)), Period(2026, 0))
        assertEquals(listOf(Period(2025, 11)), r.students[0].months)                    // December 2025 only
    }

    @Test fun nothingOwedWhenPaidUpOrNotStartedOrDeleted() {
        val paidUp = Student(1, "A", PaymentType.A, 500, billingStart = Period(2026, 4))
        val future = Student(2, "B", PaymentType.A, 500, billingStart = Period(2026, 9))
        val gone = Student(3, "C", PaymentType.A, 500, deletedAtMillis = 5L, billingStart = Period(2026, 0))
        val r = Outstanding.compute(listOf(paidUp, future, gone), listOf(pay(1, 2026, 4)), today)
        assertTrue(r.students.isEmpty()); assertEquals(0L, r.totalAmount)
    }

    @Test fun unknownBillingStartFallsBackToTheFirstPaymentAndOtherwiseOwesNothing() {
        val s = Student(1, "A", PaymentType.A, 500)   // no billing start
        assertEquals(listOf(Period(2026, 3), Period(2026, 4)), Outstanding.compute(listOf(s), listOf(pay(1, 2026, 2)), today).students[0].months)
        assertTrue(Outstanding.compute(listOf(s), emptyList(), today).students.isEmpty())
    }

    @Test fun sortedByAmountDescendingThenName() {
        val a = Student(1, "Zed", PaymentType.A, 100, billingStart = Period(2026, 3))   // 2 months = 200
        val b = Student(2, "Amy", PaymentType.A, 300, billingStart = Period(2026, 4))   // 1 month = 300
        val c = Student(3, "Bob", PaymentType.A, 100, billingStart = Period(2026, 3))   // 200
        assertEquals(listOf("Amy", "Bob", "Zed"), Outstanding.compute(listOf(a, b, c), emptyList(), today).students.map { it.student.name })
    }

    @Test fun absurdBillingStartIsCapped() {
        val s = Student(1, "A", PaymentType.A, 1, billingStart = Period(1900, 0))
        assertEquals(600, Outstanding.compute(listOf(s), emptyList(), today).students[0].months.size)
    }

    // ---------- grid / due amount ----------
    @Test fun monthsBeforeBillingStartAreNotBilledAndNotDue() {
        val st = Dashboard.monthStates(1, 2026, listOf(pay(1, 2026, 3)), Period(2026, 6), billingStart = Period(2026, 2))
        assertEquals(MonthState.NOT_BILLED, st[0]); assertEquals(MonthState.NOT_BILLED, st[1])
        assertEquals(MonthState.DUE, st[2]); assertEquals(MonthState.PAID, st[3]); assertEquals(MonthState.FUTURE, st[8])
        // a paid month before the start is still PAID
        assertEquals(MonthState.PAID, Dashboard.monthStates(1, 2026, listOf(pay(1, 2026, 0)), Period(2026, 6), Period(2026, 2))[0])
        val r = Reports.student(Student(1, "A", PaymentType.A, 500, billingStart = Period(2026, 2)), listOf(pay(1, 2026, 3)), 2026, Period(2026, 6))
        assertEquals(1, r.paidMonths); assertEquals(4, r.dueMonths)   // Mar, May, Jun, Jul(= current month)
    }

    @Test fun dashboardDueAmountIsTheCurrentFeeOfUnpaidStudents() {
        val a = Student(1, "A", PaymentType.A, 500); val b = Student(2, "B", PaymentType.A, 700); val c = Student(3, "C", PaymentType.A, 0)
        val r = Dashboard.compute(listOf(a, b, c), listOf(pay(1, 2026, 4)), 4, 2026)
        assertEquals(700L, r.stats.dueAmount)
    }

    // ---------- payment dates ----------
    @Test fun pickerRoundTripAndFutureCheck() {
        val d = LocalDate.of(2026, 3, 5)
        assertEquals(d, PaymentDates.fromPicker(PaymentDates.toPicker(d)))
        assertTrue(PaymentDates.isAllowed(d, d)); assertTrue(PaymentDates.isAllowed(d.minusDays(1), d))
        assertFalse(PaymentDates.isAllowed(d.plusDays(1), d))
    }

    @Test fun storedInstantShowsAsTheChosenDayInTheZone() {
        val dhaka = ZoneId.of("Asia/Dhaka"); val now = 1_785_000_000_000L
        val today = PaymentDates.toDate(now, dhaka)
        assertEquals(now, PaymentDates.toPaidAtMillis(today, dhaka, now))                    // today keeps the real time
        val past = today.minusDays(10)
        val stored = PaymentDates.toPaidAtMillis(past, dhaka, now)
        assertEquals(past, PaymentDates.toDate(stored, dhaka))                                // shows as the chosen day
        assertEquals(past, PaymentDates.toDate(stored, ZoneId.of("UTC")))                     // noon: same day in UTC too
    }
}
