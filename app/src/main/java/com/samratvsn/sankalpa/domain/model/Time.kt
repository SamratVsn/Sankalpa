package com.samratvsn.sankalpa.domain.model

import java.time.Instant
import java.time.ZoneOffset

fun interface TimeProvider {
    fun nowMillis(): Long
}

fun interface IdProvider {
    fun newId(): String
}

internal fun yearOf(epochMillis: Long): Int =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneOffset.UTC).year
