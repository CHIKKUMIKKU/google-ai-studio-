package com.example.fastdownloader

import android.content.Context

/** Play build: no extractor engine and no runtime code updates. */
object EngineManager {
    fun ensureInitialized(context: Context) = Unit
    fun updateExtractor(context: Context): String = "Updates come from Google Play"
}
