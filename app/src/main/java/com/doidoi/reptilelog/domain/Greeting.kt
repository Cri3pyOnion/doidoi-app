package com.doidoi.reptilelog.domain

import java.time.LocalDate
import java.time.LocalTime

enum class GreetingPeriod { MORNING, AFTERNOON, EVENING }

fun greetingFor(time: LocalTime): GreetingPeriod = when (time.hour) {
    in 5..11 -> GreetingPeriod.MORNING
    in 12..17 -> GreetingPeriod.AFTERNOON
    else -> GreetingPeriod.EVENING
}

/** Seven days with today in the middle (index 3), like the reference app. */
fun weekStrip(today: LocalDate): List<LocalDate> = (-3L..3L).map { today.plusDays(it) }
