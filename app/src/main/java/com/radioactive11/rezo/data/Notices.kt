package com.radioactive11.rezo.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// A short message over the bottom of the screen for a moment ("Added to queue"), like the iPhone
// app's Toaster and rezo-web's notify(). The player, the library and any screen post them here;
// the app frame shows `current` (with an Undo button when it has one). A new message replaces the
// one showing.
class Notices(private val scope: CoroutineScope) {
    class Notice(
        val text: String,
        // Shown as an Undo button when there's something to undo.
        val undo: (() -> Unit)?,
        // How long it stays up.
        val durationMs: Long,
        // Something's under way ("Starting song radio…"): a spinner shows with it, and it stays up
        // until the next message (the result) replaces it.
        val busy: Boolean = false,
    )

    private val _current = MutableStateFlow<Notice?>(null)
    val current: StateFlow<Notice?> = _current.asStateFlow()

    private var hideJob: Job? = null

    fun show(text: String, seconds: Double = 2.2, undo: (() -> Unit)? = null) {
        post(Notice(text, undo, (seconds * 1000).toLong()))
    }

    // A message with a spinner while something slow happens. Show the result with [show], which
    // replaces it.
    fun working(text: String) = post(Notice(text, undo = null, durationMs = WORKING_LIMIT_MS, busy = true))

    private fun post(notice: Notice) {
        _current.value = notice
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(notice.durationMs)
            if (_current.value === notice) _current.value = null
        }
    }

    // The Undo button: runs the undo and puts the message away.
    fun undo() {
        val notice = _current.value ?: return
        hideJob?.cancel()
        _current.value = null
        notice.undo?.invoke()
    }

    // Puts the message away early (swiped off).
    fun dismiss() {
        hideJob?.cancel()
        _current.value = null
    }

    private companion object {
        // A spinner message gives up after this long, in case nothing replaces it.
        const val WORKING_LIMIT_MS = 30_000L
    }
}
