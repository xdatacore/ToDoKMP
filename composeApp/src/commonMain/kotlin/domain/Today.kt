package domain

import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

fun today() = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
