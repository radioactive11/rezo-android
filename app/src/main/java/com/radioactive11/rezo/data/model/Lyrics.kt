package com.radioactive11.rezo.data.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames

// GET /api/v1/tracks/lyrics?am_id=… returns the lines ([] when a song has no lyrics). Times are
// milliseconds from the start of the song. Unlike the rest of the API these keys are camelCase
// (startMs); the snake_case spelling is accepted too, as the iPhone app's decoder would.
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class LyricLine(
    val text: String,
    @JsonNames("start_ms") val startMs: Double,
    @JsonNames("end_ms") val endMs: Double,
    // Per-word timing; often missing (line-level only).
    val words: List<LyricWord>? = null,
)

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class LyricWord(
    val text: String,
    @JsonNames("start_ms") val startMs: Double,
    @JsonNames("end_ms") val endMs: Double,
)
