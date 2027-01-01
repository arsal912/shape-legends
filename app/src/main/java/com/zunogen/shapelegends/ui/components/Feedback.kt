package com.zunogen.shapelegends.ui.components

import androidx.compose.runtime.staticCompositionLocalOf

/** UI sound and haptic cues. Components call these; the app wires them to the audio engine and vibrator. */
interface UiFeedback {
    fun tap()
    fun confirm()
    fun claim()
    fun error()
    fun toggle()

    object None : UiFeedback {
        override fun tap() = Unit
        override fun confirm() = Unit
        override fun claim() = Unit
        override fun error() = Unit
        override fun toggle() = Unit
    }
}

val LocalFeedback = staticCompositionLocalOf<UiFeedback> { UiFeedback.None }
