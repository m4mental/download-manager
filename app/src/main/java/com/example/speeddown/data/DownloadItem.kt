package com.example.speeddown.data

import kotlinx.serialization.Serializable

enum class DownloadStatus {
    QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED
}

@Serializable
data class DownloadItem(
    val id: Long = nextId(),
    val url: String,
    val fileName: String,
    val filePath: String,
    val totalSize: Long = -1L,
    val downloadedSize: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val threads: Int = 4,
    val speed: Long = 0L,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val partProgress: List<Float> = emptyList(),
    val category: String = "Files",
    val isStreamable: Boolean = false,
    val isTorrent: Boolean = false,
    val isHls: Boolean = false,
    val torrentPeers: Int = 0,
    val torrentSeeds: Int = 0,
    val originalUrl: String? = null,
    val audioUrl: String? = null,
    val etag: String? = null,
    val lastModified: String? = null,
    val actualThreads: Int? = null
) {
    companion object {
        private val idSequence = java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis())
        fun nextId(): Long = idSequence.updateAndGet { prev -> maxOf(prev + 1L, System.currentTimeMillis()) }
    }

    val progress: Float
        get() = when {
            isHls && partProgress.isNotEmpty() -> partProgress.first().coerceIn(0f, 1f)
            totalSize > 0 -> (downloadedSize.toFloat() / totalSize.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    val progressPercent: Int
        get() = (progress * 100).toInt()

    val etaSeconds: Long
        get() {
            if (speed <= 0 || totalSize <= 0) return -1
            val remaining = totalSize - downloadedSize
            return remaining / speed
        }
}
