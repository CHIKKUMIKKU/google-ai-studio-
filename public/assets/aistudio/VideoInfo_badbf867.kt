package com.yausername.youtubedl_android.mapper

class VideoFormat {
    val vcodec: String? = null
    val acodec: String? = null
    val ext: String? = null
    val url: String? = null
    val height = 0
    val width = 0
    val abr = 0
    val tbr = 0
    val fileSize = 0L
    val fileSizeApproximate = 0L
}

class VideoInfo {
    val title: String? = null
    val formats: ArrayList<VideoFormat>? = null
    val requestedFormats: ArrayList<VideoFormat>? = null
    val duration = 0
    val height = 0
    val fileSize = 0L
    val fileSizeApproximate = 0L
}
