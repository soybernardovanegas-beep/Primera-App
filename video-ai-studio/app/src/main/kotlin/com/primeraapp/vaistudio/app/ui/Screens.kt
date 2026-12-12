package com.primeraapp.vaistudio.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.primeraapp.vaistudio.app.EditorState
import com.primeraapp.vaistudio.app.ProjectViewModel
import com.primeraapp.vaistudio.core.formatDuration
import com.primeraapp.vaistudio.design.VaiColors

@Composable
fun rememberVideoPicker(vm: ProjectViewModel): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> -> vm.importVideos(uris) }
    return { launcher.launch(arrayOf("video/*")) }
}

@Composable
fun HomeScreen(state: EditorState, vm: ProjectViewModel, onOpenEditor: () -> Unit) {
    val pick = rememberVideoPicker(vm)
    val clips = state.timeline.clips
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Video AI Studio", style = MaterialTheme.typography.headlineLarge)
        Text("Importa tus videos para empezar a editar.", color = VaiColors.TextSecondary)
        Button(onClick = pick, shape = RoundedCornerShape(16.dp)) {
            Icon(Icons.Filled.VideoLibrary, null)
            Spacer(Modifier.padding(4.dp))
            Text("Importar videos")
        }
        if (state.importing) CircularProgressIndicator()
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (clips.isNotEmpty()) {
            Text("${clips.size} clip(s) · ${state.timeline.totalMs.formatDuration()}", color = VaiColors.TextSecondary)
            Button(onClick = onOpenEditor, shape = RoundedCornerShape(16.dp)) { Text("Abrir editor") }
        }
    }
}

@Composable
fun ComingSoon(title: String, detail: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text("No implementado todavía. $detail", color = VaiColors.TextSecondary)
    }
}
