package com.primeraapp.vaistudio.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.primeraapp.vaistudio.core.MediaAsset
import com.primeraapp.vaistudio.media.MediaImporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditorState(
    val assets: List<MediaAsset> = emptyList(),
    val selectedId: String? = null,
    val importing: Boolean = false,
    val error: String? = null,
) {
    val selected: MediaAsset? get() = assets.firstOrNull { it.id == selectedId }
}

class ProjectViewModel(app: Application) : AndroidViewModel(app) {
    private val importer = MediaImporter(app)
    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    fun importVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(importing = true, error = null) }
            for (uri in uris) {
                importer.import(uri)
                    .onSuccess { a ->
                        _state.update { s ->
                            s.copy(assets = s.assets + a, selectedId = s.selectedId ?: a.id)
                        }
                    }
                    .onFailure { e ->
                        _state.update { it.copy(error = e.message ?: "No se pudo importar el video") }
                    }
            }
            _state.update { it.copy(importing = false) }
        }
    }

    fun select(id: String) = _state.update { it.copy(selectedId = id) }
    fun remove(id: String) = _state.update { s ->
        val left = s.assets.filterNot { it.id == id }
        s.copy(assets = left, selectedId = if (s.selectedId == id) left.firstOrNull()?.id else s.selectedId)
    }
    fun dismissError() = _state.update { it.copy(error = null) }
}
