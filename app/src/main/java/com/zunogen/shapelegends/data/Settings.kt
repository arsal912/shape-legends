package com.zunogen.shapelegends.data

import kotlinx.serialization.Serializable

enum class GraphicsQuality { Auto, Low, Medium, High }

/** Position of one battle control, as a fraction of the screen (S91 controls editor). */
@Serializable
data class ControlSpot(val x: Float, val y: Float, val scale: Float = 1f)

@Serializable
data class Settings(
    val music: Float = 0.7f,
    val sfx: Float = 0.9f,
    val voice: Float = 0.8f,
    val haptics: Float = 0.7f,
    val graphics: GraphicsQuality = GraphicsQuality.Auto,
    val resolvedGraphics: GraphicsQuality = GraphicsQuality.Medium,
    val fps: Int = 60,
    val reduceMotion: Boolean = false,
    val screenShake: Boolean = true,
    val colorblind: Boolean = false,
    val largerText: Boolean = false,
    val damageNumbers: Boolean = true,
    val reminders: Boolean = false,
    val autoTarget: Boolean = true,
    val leftHanded: Boolean = false,
    val controls: Map<String, ControlSpot> = emptyMap(),
    val controlsOpacity: Float = 0.9f,
    val mute: Boolean = false,
    val floatingStick: Boolean = true,
    val buttonScale: Float = 1f,
    val skipRewardAnimations: Boolean = false,
    val confirmRecycle: Boolean = true,
    val fastCleared: Boolean = false,
    val autoTeam: Boolean = false,
    val seasonReminder: Boolean = false,
    val language: String = "en",
)
