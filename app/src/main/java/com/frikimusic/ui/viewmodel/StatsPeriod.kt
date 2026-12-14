/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ui.viewmodel

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

private val deviceZone: ZoneId = ZoneId.systemDefault()

enum class OptionStats(val label: String) {
    CONTINUOUS("Continuo"),
    WEEKS("Semanas"),
    MONTHS("Meses"),
    YEARS("Años"),
}

enum class StatPeriod(val label: String, val days: Long?) {
    WEEK_1("1 semana", 7),
    MONTH_1("1 mes", 30),
    MONTH_3("3 meses", 90),
    MONTH_6("6 meses", 180),
    YEAR_1("1 año", 365),
    ALL("Todo", null),
}

data class ListeningBySlot(val slot: Int, val timeListenedSeconds: Long)

data class ListeningSummary(
    val totalPlayCount: Int,
    val totalTimeListenedSeconds: Long,
    val uniqueSongsCount: Int,
    val uniqueArtistsCount: Int,
    val uniqueAlbumsCount: Int,
)

fun statToPeriodStart(selection: OptionStats, index: Int, now: LocalDateTime = LocalDateTime.now()): Long =
    when (selection) {
        OptionStats.CONTINUOUS -> {
            val period = StatPeriod.entries.getOrElse(index) { StatPeriod.ALL }
            val days = period.days
            if (days == null) 0L else now.minusDays(days).atZone(deviceZone).toInstant().toEpochMilli()
        }
        OptionStats.WEEKS -> {
            val startOfThisWeek = now.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toLocalDate().atStartOfDay()
            startOfThisWeek.minusWeeks(index.toLong()).atZone(deviceZone).toInstant().toEpochMilli()
        }
        OptionStats.MONTHS -> {
            val startOfThisMonth = now.withDayOfMonth(1).toLocalDate().atStartOfDay()
            startOfThisMonth.minusMonths(index.toLong()).atZone(deviceZone).toInstant().toEpochMilli()
        }
        OptionStats.YEARS -> {
            val startOfThisYear = now.withDayOfYear(1).toLocalDate().atStartOfDay()
            startOfThisYear.minusYears(index.toLong()).atZone(deviceZone).toInstant().toEpochMilli()
        }
    }

fun statToPeriodEnd(selection: OptionStats, index: Int, now: LocalDateTime = LocalDateTime.now()): Long =
    if (selection == OptionStats.CONTINUOUS || index == 0) {
        now.atZone(deviceZone).toInstant().toEpochMilli()
    } else {
        statToPeriodStart(selection, index - 1, now)
    }

private val weekLabelFormatter = DateTimeFormatter.ofPattern("dd MMM")
private val monthLabelFormatter = DateTimeFormatter.ofPattern("MMM")

fun buildPeriodChipLabels(
    selection: OptionStats,
    firstEventMillis: Long?,
    now: LocalDateTime = LocalDateTime.now(),
): List<Pair<Int, String>> {
    if (firstEventMillis == null) return emptyList()
    val first = java.time.Instant.ofEpochMilli(firstEventMillis).atZone(deviceZone).toLocalDateTime()
    return when (selection) {
        OptionStats.WEEKS -> {
            generateSequence(now) { it.minusWeeks(1) }
                .takeWhile { it.isAfter(first.minusWeeks(1)) }
                .mapIndexed { index, date ->
                    val start = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    val end = start.plusDays(6).coerceAtMost(now)
                    val text = when {
                        start.year != now.year -> "${weekLabelFormatter.format(start)}, ${start.year} - ${weekLabelFormatter.format(end)}, ${end.year}"
                        start.month != end.month -> "${weekLabelFormatter.format(start)} - ${weekLabelFormatter.format(end)}"
                        else -> "${start.dayOfMonth} - ${weekLabelFormatter.format(end)}"
                    }
                    index to text
                }.toList()
        }
        OptionStats.MONTHS -> {
            generateSequence(now.withDayOfMonth(1)) { it.minusMonths(1) }
                .takeWhile { it.isAfter(first.withDayOfMonth(1).minusDays(1)) }
                .mapIndexed { index, date ->
                    val text = if (date.year != now.year) "${monthLabelFormatter.format(date)} ${date.year}" else monthLabelFormatter.format(date)
                    index to text
                }.toList()
        }
        OptionStats.YEARS -> {
            generateSequence(now.withDayOfYear(1)) { it.minusYears(1) }
                .takeWhile { it.isAfter(first.withDayOfYear(1).minusDays(1)) }
                .mapIndexed { index, date -> index to "${date.year}" }
                .toList()
        }
        OptionStats.CONTINUOUS -> StatPeriod.entries.mapIndexed { index, period -> index to period.label }
    }
}
