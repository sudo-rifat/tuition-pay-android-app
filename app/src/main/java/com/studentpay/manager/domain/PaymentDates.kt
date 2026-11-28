package com.studentpay.manager.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Choosing and storing a payment's date. A payment is stored as one instant (UTC epoch millis). */
object PaymentDates {
    /** Material date pickers speak "UTC midnight of the chosen day". */
    fun fromPicker(utcMillis: Long): LocalDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()

    fun toPicker(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    fun toDate(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    /** Money cannot have been received in the future. */
    fun isAllowed(date: LocalDate, today: LocalDate): Boolean = !date.isAfter(today)

    /**
     * What to store for [date]: today keeps the real time, any other day is stored at noon local time so it shows as
     * that day in every time zone offset and across daylight-saving changes.
     */
    fun toPaidAtMillis(date: LocalDate, zone: ZoneId, nowMillis: Long): Long =
        if (date == toDate(nowMillis, zone)) nowMillis
        else date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
}
