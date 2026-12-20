package com.cybercleaner.app.ui.audio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cybercleaner.app.data.converter.AudioToolSettings
import com.cybercleaner.app.data.converter.ConversionManager
import com.cybercleaner.app.data.converter.ConversionSpec
import com.cybercleaner.app.data.converter.ConversionTask
import com.cybercleaner.app.data.converter.FfmpegEngine
import com.cybercleaner.app.data.converter.MediaProbe
import com.cybercleaner.app.ui.converter.PickedMedia
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AudioStudioUiState(
    val input: PickedMedia? = null,
    val probe: MediaProbe? = null,
    val settings: AudioToolSettings = AudioToolSettings(),
    val message: String? = null,
)

@HiltViewModel
class AudioStudioViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val engine: FfmpegEngine,
    private val manager: ConversionManager,
) : ViewModel() {

    private val _ui = MutableStateFlow(AudioStudioUiState())
    val ui: StateFlow<AudioStudioUiState> = _ui.asStateFlow()

    /** Solo las tareas de este estudio (la cola es compartida con el convertidor). */
    val tasks: StateFlow<List<ConversionTask>> = manager.tasks
        .map { list -> list.filter { it.spec is ConversionSpec.AudioTool } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateSettings(transform: (AudioToolSettings) -> AudioToolSettings) =
        _ui.update { it.copy(settings = transform(it.settings)) }

    fun dismissMessage() = _ui.update { it.copy(message = null) }

    fun pick(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val media = resolve(uri)
            _ui.update { it.copy(input = media, probe = null) }
            val probe = engine.probe(media.uri, media.name, media.sizeBytes)
            _ui.update { if (it.input?.uri == media.uri) it.copy(probe = probe) else it }
        }
    }

    fun clearInput() = _ui.update { it.copy(input = null, probe = null) }

    fun start() {
        val s = _ui.value
        val input = s.input
        if (input == null) {
            _ui.update { it.copy(message = "Elige primero un audio o un video") }
            return
        }
        manager.enqueue(listOf(ConversionTask(manager.newId(), input.name, input.uri, input.sizeBytes, ConversionSpec.AudioTool(s.settings))))
        _ui.update { it.copy(message = "Procesando… puedes salir de la pantalla, seguirá en segundo plano") }
    }

    fun cancelAll() = manager.cancelAll()
    fun clearFinished() = manager.clearFinished()

    private fun resolve(uri: Uri): PickedMedia {
        var name = uri.lastPathSegment ?: "audio"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getString(0)?.let { name = it }
                    size = if (c.isNull(1)) 0L else c.getLong(1)
                }
            }
        }
        return PickedMedia(uri, name, size)
    }
}
