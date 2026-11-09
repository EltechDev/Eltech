package com.rozetka.presentation.ui.home

import com.rozetka.model.Dormitory
import com.rozetka.model.Lesson

data class HomeOverviewData(
    val lessons: List<Pair<String, Lesson>>? = null,
    val scheduleError: Boolean = false,
    val bills: List<Dormitory> = emptyList()
)
