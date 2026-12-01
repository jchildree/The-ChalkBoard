package org.greensidegaming.chalkboard.data.tasks

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Bit 0 is Monday, bit 6 is Sunday. */
fun dayBit(day: DayOfWeek): Int = 1 shl (day.value - 1)

/** A chore repeats weekly from the day it was added. */
fun choreDueOn(chore: TaskEntity, date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    chore.days and dayBit(date.dayOfWeek) != 0 &&
        !date.isBefore(Instant.ofEpochMilli(chore.createdAt).atZone(zone).toLocalDate())

fun choreDoneOn(chore: TaskEntity, date: LocalDate): Boolean = date.toString() in chore.doneDays.split(',')

// ponytail: keeps the last 100 ticks in one text column; a history table if reports are wanted.
fun toggleDoneDay(doneDays: String, date: LocalDate): String {
    val days = doneDays.split(',').filter { it.isNotEmpty() }.toSet()
    val day = date.toString()
    return (if (day in days) days - day else days + day).sorted().takeLast(100).joinToString(",")
}
