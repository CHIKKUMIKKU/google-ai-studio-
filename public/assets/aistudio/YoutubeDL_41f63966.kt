package com.yausername.youtubedl_android

import com.yausername.youtubedl_android.mapper.VideoInfo

/** Play build placeholder so shared code compiles without yt-dlp. It downloads nothing. */
class YoutubeDL private constructor() {
    fun getInfo(request: YoutubeDLRequest): VideoInfo = unsupported()
    fun execute(request: YoutubeDLRequest, id: String, callback: (Float, Long, String) -> Unit): Unit = unsupported()
    fun destroyProcessById(id: String): Boolean = false

    private fun unsupported(): Nothing = throw UnsupportedOperationException("Only direct video files are supported")

    companion object {
        private val instance = YoutubeDL()
        fun getInstance() = instance
    }
}

class YoutubeDLRequest(val url: String) {
    fun addOption(option: String) = this
    fun addOption(option: String, value: String) = this
}
