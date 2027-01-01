package com.zunogen.shapelegends

import androidx.compose.runtime.staticCompositionLocalOf

val LocalApp = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }
