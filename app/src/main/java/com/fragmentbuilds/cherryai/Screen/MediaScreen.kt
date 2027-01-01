package com.fragmentbuilds.cherryai.Screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fragmentbuilds.cherryai.LibraryImage
import com.fragmentbuilds.cherryai.MediaLibrary
import com.fragmentbuilds.cherryai.cherryAiViewModel
import com.fragmentbuilds.cherryai.ui.theme.cherryUiColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun MediaScreen(viewModel: cherryAiViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val ui = cherryUiColors()
    val scope = rememberCoroutineScope()
    val uid = viewModel.mediaAccountId
    val library by produceState<List<LibraryImage>?>(null, uid) {
        if (uid == null) {
            value = emptyList()
        } else {
            MediaLibrary.changes.collect {
                value = withContext(Dispatchers.IO) { MediaLibrary.load(context, uid) }
            }
        }
    }
    var selectedId by rememberSaveable(uid) { mutableStateOf<String?>(null) }
    var reporting by rememberSaveable(uid) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(ui.pageBackground)
            .safeDrawingPadding().padding(horizontal = 16.dp)
    ) {
        Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart).background(ui.surfaceMuted, CircleShape)
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = ui.iconPrimary)
            }
            Text("Media", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = ui.textPrimary)
        }
        val images = library
        if (images.isNullOrEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (images == null) CircularProgressIndicator(color = ui.accent)
                else Text("Images you send or create will appear here.", color = ui.textSecondary)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 20.dp)
            ) {
                items(images, key = { it.file.id }) { item ->
                    val thumbnail by imageBitmap(item.file, 448)
                    Box(
                        modifier = Modifier.aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(ui.surfaceMuted)
                            .clickable(role = Role.Button, onClickLabel = "Open preview") {
                                selectedId = item.file.id
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        thumbnail?.getOrNull()?.let { bitmap ->
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = item.job?.prompt?.takeIf { it.isNotBlank() } ?: item.file.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
    val selected = library?.firstOrNull { it.file.id == selectedId } ?: return
    val job = selected.job
    if (reporting && job != null) {
        ReportDialog(viewModel.imageClient, job, selected.file) { reporting = false }
    } else {
        ImagePreview(
            file = selected.file,
            thumbnail = null,
            scope = scope,
            onReport = if (job != null) ({ reporting = true }) else null,
            onClose = { selectedId = null }
        )
    }
}
