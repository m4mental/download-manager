package com.example.speeddown

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.speeddown.data.DownloadItem
import com.example.speeddown.data.DownloadSettings
import com.example.speeddown.data.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DownloadViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = DownloadRepository(application)

    val downloads = repo.allDownloads.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val settings = repo.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DownloadSettings()
    )

    private val _incomingShareUrl = MutableStateFlow<String?>(null)
    val incomingShareUrl = _incomingShareUrl.asStateFlow()

    private val _youtubeExtractionState = MutableStateFlow<YouTubeExtractionState>(YouTubeExtractionState.Idle)
    val youtubeExtractionState = _youtubeExtractionState.asStateFlow()

    fun setIncomingShareUrl(url: String) {
        _incomingShareUrl.value = url
    }

    fun onShareUrlHandled() {
        _incomingShareUrl.value = null
    }

    fun extractYouTubeMedia(url: String) {
        viewModelScope.launch {
            _youtubeExtractionState.value = YouTubeExtractionState.Loading(url)
            val result = com.example.speeddown.extractor.YouTubeExtractorEngine.extract(url, getApplication())
            result.fold(
                onSuccess = { info ->
                    _youtubeExtractionState.value = YouTubeExtractionState.Success(info)
                },
                onFailure = { error ->
                    _youtubeExtractionState.value = YouTubeExtractionState.Error(error.message ?: "Failed to extract YouTube media")
                }
            )
        }
    }

    fun clearYouTubeExtraction() {
        _youtubeExtractionState.value = YouTubeExtractionState.Idle
    }

    fun updateSettings(newSettings: DownloadSettings) {
        viewModelScope.launch { repo.updateSettings(newSettings) }
    }

    fun addDownload(
        url: String,
        fileName: String,
        threads: Int,
        audioUrl: String? = null,
        originalUrl: String? = null,
        overwriteExisting: Boolean = false
    ) {
        repo.addDownloadAsync(
            url = url,
            fileName = fileName,
            threads = threads,
            audioUrl = audioUrl,
            originalUrl = originalUrl,
            overwriteExisting = overwriteExisting
        )
    }

    fun addBatchDownloads(urls: List<String>, threads: Int) {
        repo.addBatchDownloadsAsync(urls, threads)
    }

    suspend fun calculateChecksums(filePath: String): Pair<String, String> {
        return repo.calculateChecksums(filePath)
    }

    fun pause(item: DownloadItem) {
        viewModelScope.launch(Dispatchers.IO) { repo.pauseDownload(item) }
    }

    fun resume(item: DownloadItem) {
        viewModelScope.launch(Dispatchers.IO) { repo.resumeDownload(item) }
    }

    /** Fixed: passes full item so QUEUED items can be cancelled directly */
    fun cancel(item: DownloadItem) {
        viewModelScope.launch(Dispatchers.IO) { repo.cancelDownload(item) }
    }

    fun open(item: DownloadItem) = repo.openFile(item)

    fun isNothingPlayerInstalled(): Boolean = repo.isNothingPlayerInstalled()

    fun openInNothingPlayer(item: DownloadItem): Boolean = repo.openInNothingPlayer(item)

    fun streamInNothingPlayer(item: DownloadItem) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.streamInNothingPlayer(item)
        }
    }

    fun launchNothingPlayer(): Boolean = repo.launchNothingPlayerApp()

    fun checkDuplicate(fileName: String): java.io.File? = repo.checkDuplicateFile(fileName)

    fun refreshUrl(downloadId: Long, newUrl: String) {
        viewModelScope.launch(Dispatchers.IO) { repo.refreshDownloadUrl(downloadId, newUrl) }
    }

    suspend fun getStorageBreakdown(): DownloadRepository.StorageBreakdown = repo.calculateStorageBreakdown()

    fun cleanupOrphanedParts(onComplete: (Int) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val count = repo.cleanupOrphanedParts()
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                onComplete(count)
            }
        }
    }

    fun delete(item: DownloadItem, deleteFile: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) { repo.deleteDownload(item, deleteFile) }
    }

    fun clearCompleted() {
        viewModelScope.launch(Dispatchers.IO) { repo.clearCompleted() }
    }
}

sealed class YouTubeExtractionState {
    object Idle : YouTubeExtractionState()
    data class Loading(val url: String) : YouTubeExtractionState()
    data class Success(val mediaInfo: com.example.speeddown.extractor.YouTubeMediaInfo) : YouTubeExtractionState()
    data class Error(val message: String) : YouTubeExtractionState()
}
