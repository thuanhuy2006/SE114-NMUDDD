package com.se114.recipeandmealplanner.core.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

const val DAYS_IN_WEEK = 7

private val DAY_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")

/** Thứ Hai của tuần chứa ngày này. */
fun LocalDate.startOfWeek(): LocalDate =
    with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** "23/12" */
fun LocalDate.dayMonth(): String = format(DAY_MONTH)

/** "Thứ Tư" */
fun LocalDate.weekdayName(): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "Thứ Hai"
    DayOfWeek.TUESDAY -> "Thứ Ba"
    DayOfWeek.WEDNESDAY -> "Thứ Tư"
    DayOfWeek.THURSDAY -> "Thứ Năm"
    DayOfWeek.FRIDAY -> "Thứ Sáu"
    DayOfWeek.SATURDAY -> "Thứ Bảy"
    else -> "Chủ Nhật"
}

/** "21/12 – 27/12" */
fun weekRange(weekStart: LocalDate): String =
    "${weekStart.dayMonth()} – ${weekStart.plusDays(DAYS_IN_WEEK - 1L).dayMonth()}"

/** Nhãn ghi ở các mục Đi chợ sinh ra từ kế hoạch của một tuần; cũng dùng để tìm lại chúng. */
fun planLabel(weekStart: LocalDate): String = "Kế hoạch ${weekRange(weekStart)}"
