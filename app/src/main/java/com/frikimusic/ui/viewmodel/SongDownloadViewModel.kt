package com.frikimusic.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.frikimusic.data.model.DownloadTask
import com.frikimusic.data.model.DownloadFormat
import com.frikimusic.data.repository.DownloadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class SongDownloadViewModel @Inject constructor(
    private val downloadRepository: DownloadRepository,
) : ViewModel() {
    val tasks: StateFlow<Map<String, DownloadTask>> = downloadRepository.tasks
    val pendingSelection = downloadRepository.pendingSelection

    fun download(song: com.frikimusic.data.model.Song) = downloadRepository.download(song)
    fun selectFormat(format: DownloadFormat) = downloadRepository.confirmDownloadSelection(format)
    fun dismissFormatSelection() = downloadRepository.dismissDownloadSelection()
}
