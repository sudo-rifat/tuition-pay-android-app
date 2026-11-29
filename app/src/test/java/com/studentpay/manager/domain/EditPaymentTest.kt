package com.studentpay.manager.domain

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditPaymentTest {
    private val dhaka = ZoneId.of("Asia/Dhaka")
    private val now = 1_785_000_000_000L

    @Test fun unchangedDayKeepsTheOriginalInstant() {
        val original = 1_784_000_123_456L
        val sameDay = PaymentDates.toDate(original, dhaka)
        assertEquals(original, PaymentDates.editedPaidAtMillis(original, sameDay, dhaka, now))
    }

    @Test fun changedDayIsStoredAtNoonOfThatDay() {
        val original = 1_784_000_123_456L
        val newDate = PaymentDates.toDate(original, dhaka).minusDays(3)
        val stored = PaymentDates.editedPaidAtMillis(original, newDate, dhaka, now)
        assertEquals(newDate, PaymentDates.toDate(stored, dhaka))
        assertEquals(newDate, PaymentDates.toDate(stored, ZoneId.of("UTC")))
    }

    @Test fun changingToTodayUsesTheRealTime() {
        val today = PaymentDates.toDate(now, dhaka)
        assertEquals(now, PaymentDates.editedPaidAtMillis(1_000L, today, dhaka, now))
    }

    @Test fun dashboardRowsCarryTheirPaymentSoItCanBeEdited() {
        val a = Student(1, "Rafi", PaymentType.A, 500)
        val b = Student(2, "Mina", PaymentType.A, 700)
        val p = Payment(42, 1, 2026, 4, 4, 5L, 450)          // Rafi paid 450 (not his 500 fee) for May
        val r = Dashboard.compute(listOf(a, b), listOf(p), 4, 2026)
        assertEquals(p, r.rows[0].payment)
        assertEquals(450, r.rows[0].amount)
        assertNull(r.rows[1].payment)                          // unpaid: nothing to edit
        assertTrue(r.rows[0].isPaid && !r.rows[1].isPaid)
        assertNotNull(r.rows[0].payment?.id)
    }
}
