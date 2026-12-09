package com.mjuspy.controletv.tv

import kotlinx.coroutines.flow.StateFlow

enum class Brand(val label: String, val defaultName: String) {
    Lg("LG webOS", "TV LG"),
    Google("Google TV", "Google TV"),
}

sealed interface TvState {
    data object Idle : TvState
    data object Connecting : TvState
    data object Pairing : TvState
    data class AwaitingCode(val error: String? = null) : TvState
    data object Connected : TvState
    data class Offline(val reason: String) : TvState
}

data class Volume(val level: Int, val muted: Boolean)

data class TvApp(val id: String, val title: String, val icon: String?)

data class TvInput(val id: String, val label: String)

interface TvRemote {
    val brand: Brand
    val state: StateFlow<TvState>
    val volume: StateFlow<Volume?>
    val apps: StateFlow<List<TvApp>>
    val inputs: StateFlow<List<TvInput>>
    val turnedOff: Boolean

    fun connect(host: String)
    fun close()

    fun button(name: String)
    fun settings()
    fun volumeUp()
    fun volumeDown()
    fun toggleMute()
    fun channelUp()
    fun channelDown()
    fun play()
    fun pause()
    fun stop()
    fun rewind()
    fun fastForward()
    fun launch(appId: String)
    fun switchInput(inputId: String)
    fun typeText(text: String, pressEnter: Boolean)
    fun deleteCharacters(count: Int)
    fun turnOff()

    suspend fun refreshApps()
    suspend fun refreshInputs()
}
