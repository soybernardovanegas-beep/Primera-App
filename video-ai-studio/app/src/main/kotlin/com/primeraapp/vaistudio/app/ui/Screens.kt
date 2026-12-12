package com.primeraapp.vaistudio.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.primeraapp.vaistudio.app.EditorState
import com.primeraapp.vaistudio.app.ProjectViewModel
import com.primeraapp.vaistudio.core.formatDuration
import com.primeraapp.vaistudio.design.VaiColors

@Composable
private fun rememberVideoPicker(vm: ProjectViewModel): () -> Unit {
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> -> vm.importVideos(uris) }
    return { launcher.launch(arrayOf("video/*")) }
}

@Composable
fun HomeScreen(state: EditorState, vm: ProjectViewModel, onOpenEditor: () -> Unit) {
    val pick = rememberVideoPicker(vm)
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Video AI Studio", style = MaterialTheme.typography.headlineLarge)
        Text(
            "Importa tus videos para empezar a editar.",
            color = VaiColors.TextSecondary,
        )
        Button(onClick = pick, shape = RoundedCornerShape(16.dp)) {
            Icon(Icons.Filled.VideoLibrary, null)
            Spacer(Modifier.padding(4.dp))
            Text("Importar videos")
        }
        if (state.importing) CircularProgressIndicator()
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.clickable { vm.dismissError() })
        }
        if (state.assets.isNotEmpty()) {
            Text("${state.assets.size} video(s) importado(s)", color = VaiColors.TextSecondary)
            Button(onClick = onOpenEditor, shape = RoundedCornerShape(16.dp)) { Text("Abrir editor") }
        }
    }
}

@Composable
fun EditorScreen(state: EditorState, vm: ProjectViewModel) {
    val pick = rememberVideoPicker(vm)
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val selected = state.selected
        Box(
            Modifier.fillMaxWidth().height(320.dp)
                .background(VaiColors.Graphite, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (selected == null) Text("Importa un video para previsualizarlo", color = VaiColors.TextSecondary)
            else VideoPreview(selected.uri)
        }
        Button(onClick = pick, shape = RoundedCornerShape(16.dp)) { Text("Agregar videos") }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.assets, key = { it.id }) { a ->
                Row(
                    Modifier.fillMaxWidth()
                        .background(
                            if (a.id == state.selectedId) VaiColors.GraphiteHigh else VaiColors.Graphite,
                            RoundedCornerShape(16.dp),
                        )
                        .clickable { vm.select(a.id) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(a.displayName, maxLines = 1)
                        Text(
                            "${a.durationMs.formatDuration()} · ${a.resolutionLabel} · " +
                                "${a.sizeBytes / 1_048_576} MB",
                            color = VaiColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    IconButton(onClick = { vm.remove(a.id) }) { Icon(Icons.Filled.Delete, "Quitar") }
                }
            }
        }
    }
}

@Composable
private fun VideoPreview(uri: String) {
    val context = LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(uri) {
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        onDispose { player.stop() }
    }
    DisposableEffect(Unit) { onDispose { player.release() } }
    AndroidView(
        factory = { PlayerView(it).apply { this.player = player } },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
fun ComingSoon(title: String, detail: String) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text("No implementado todavía. $detail", color = VaiColors.TextSecondary)
    }
}
