package com.fragmentbuilds.cherryai.Screen

import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fragmentbuilds.cherryai.ChatAttachment
import com.fragmentbuilds.cherryai.ChatAttachmentStore
import com.fragmentbuilds.cherryai.GeneratedImageStore
import com.fragmentbuilds.cherryai.ImageJob
import com.fragmentbuilds.cherryai.Response
import com.fragmentbuilds.cherryai.cherryAiViewModel
import com.fragmentbuilds.cherryai.ui.theme.cherryUiColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

@Composable
internal fun ImageResultCard(message: Response, viewModel: cherryAiViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ui = cherryUiColors()
    val job = message.imageJob
    val file = message.attachments.firstOrNull()
    if (file == null) {
        if (job != null && job.pending && viewModel.isGeneratingImage(job.requestId)) {
            GeneratingImage(job, message.message)
        } else {
            Text(message.message, color = ui.textPrimary, modifier = Modifier.padding(vertical = 12.dp))
            if (job?.pending == true) {
                TextButton(viewModel::resumeImages) { Text("Check status") }
            }
        }
        return
    }

    var preview by rememberSaveable(file.id) { mutableStateOf(false) }
    var reporting by rememberSaveable(file.id) { mutableStateOf(false) }
    val thumbnail by imageBitmap(file, 768)
    val image = thumbnail?.getOrNull()
    if (image == null) {
        Text(
            if (thumbnail == null) "Loading image…" else "Image unavailable on this device",
            color = ui.textSecondary
        )
        return
    }

    fun report() {
        preview = false
        reporting = true
    }

    Column(Modifier.padding(vertical = 10.dp)) {
        if (job?.pending == true) {
            Text(message.message, color = ui.textSecondary, modifier = Modifier.padding(bottom = 8.dp))
        }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = "Generated image",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp)
                    .clickable(role = Role.Button, onClickLabel = "Open preview") { preview = true }
            )
            IconButton(
                onClick = { shareImage(context, file) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
            ) {
                Icon(Icons.Outlined.Share, "Share image", tint = Color.White)
            }
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                scope.launch {
                    try {
                        GeneratedImageStore.copyToClipboard(context, file)
                        if (Build.VERSION.SDK_INT < 33) {
                            Toast.makeText(context, "Image copied", Toast.LENGTH_SHORT).show()
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Toast.makeText(context, "Couldn't copy image", Toast.LENGTH_SHORT).show()
                    }
                }
            }) {
                Icon(Icons.Outlined.ContentCopy, "Copy image", tint = ui.iconMuted)
            }
            ImageReactions(file.id, viewModel)
            if (job != null) ImageMenu(ui.iconMuted, ::report)
        }
    }

    if (preview) {
        ImagePreview(file, image, scope, if (job != null) ::report else null) { preview = false }
    }
    if (reporting && job != null) {
        ReportDialog(viewModel.imageClient, job, file) { reporting = false }
    }
}

@Composable
internal fun imageBitmap(file: ChatAttachment, maxEdge: Int): State<Result<Bitmap>?> {
    val context = LocalContext.current
    return produceState<Result<Bitmap>?>(null, file.id, maxEdge) {
        value = withContext(Dispatchers.IO) {
            runCatching { checkNotNull(ChatAttachmentStore.thumbnail(context, file, maxEdge)) }
        }
    }
}

@Composable
private fun ImageReactions(id: String, viewModel: cherryAiViewModel) {
    val ui = cherryUiColors()
    val preferences = remember(viewModel, id) { viewModel.imageReactions() }
    var reaction by remember(id, preferences) { mutableStateOf(preferences?.getString(id, null)) }

    fun select(value: String) {
        reaction = if (reaction == value) null else value
        preferences?.edit()?.putString(id, reaction)?.apply()
    }

    IconToggleButton(checked = reaction == "like", onCheckedChange = { select("like") }) {
        val liked = reaction == "like"
        Icon(if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp, "Like image",
            tint = if (liked) ui.accent else ui.iconMuted)
    }
    IconToggleButton(checked = reaction == "dislike", onCheckedChange = { select("dislike") }) {
        val disliked = reaction == "dislike"
        Icon(if (disliked) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown, "Dislike image",
            tint = if (disliked) ui.accent else ui.iconMuted)
    }
}

@Composable
private fun ImageMenu(tint: Color, onReport: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Outlined.MoreVert, "More image options", tint = tint)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Report") },
                onClick = {
                    expanded = false
                    onReport()
                }
            )
        }
    }
}

private fun shareImage(context: android.content.Context, file: ChatAttachment) {
    runCatching { GeneratedImageStore.share(context, file) }.onFailure {
        Toast.makeText(context, "Couldn't share image", Toast.LENGTH_SHORT).show()
    }
}

@Composable
internal fun ImagePreview(
    file: ChatAttachment,
    thumbnail: Bitmap?,
    scope: kotlinx.coroutines.CoroutineScope,
    onReport: (() -> Unit)?,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val ui = cherryUiColors()
    val fullImage by imageBitmap(file, 2048)
    var saving by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF101015)).safeDrawingPadding()
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Outlined.Close, "Close preview", tint = Color.White) }
                Spacer(Modifier.weight(1f))
                if (onReport != null) ImageMenu(Color.White, onReport)
                IconButton(enabled = !saving, onClick = {
                    saving = true
                    scope.launch {
                        try {
                            val saved = withContext(Dispatchers.IO) {
                                runCatching { GeneratedImageStore.save(context, file) }.isSuccess
                            }
                            Toast.makeText(context, if (saved) "Saved to gallery" else "Couldn't save image",
                                Toast.LENGTH_SHORT).show()
                        } finally {
                            saving = false
                        }
                    }
                }) {
                    Icon(Icons.Outlined.Download, "Download image", tint = if (saving) Color.Gray else Color.White)
                }
                FilledTonalButton(
                    onClick = { shareImage(context, file) },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = ui.accent, contentColor = Color.White)
                ) {
                    Text("Share")
                }
            }
            val image = fullImage?.getOrNull() ?: thumbnail
            if (image != null) {
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = "Image preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (fullImage == null) CircularProgressIndicator(color = ui.accent)
                    else Text("Image unavailable on this device", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun GeneratingImage(job: ImageJob, status: String) {
    val ui = cherryUiColors()
    val percentage by produceState(0, job.requestId) {
        while (true) {
            val elapsed = (System.currentTimeMillis() - job.startedAt).coerceAtLeast(0L)
            // The provider only reports job states. Slow the estimate as the wait grows.
            value = (90 * (1.0 - exp(-elapsed / 25000.0))).toInt()
            delay(1000)
        }
    }
    val cycle = rememberInfiniteTransition(label = "Image generation")
    val phase by cycle.animateFloat(
        initialValue = 0f, targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing)),
        label = "Light across the dots"
    )
    val ratio = when (job.aspectRatio) {
        "3:4" -> 0.75f
        "4:3" -> 4f / 3f
        else -> 1f
    }
    val violet = if (ui.isDark) Color(0xFFAB8AFF) else ui.accent
    val blue = if (ui.isDark) Color(0xFF59D6FF) else Color(0xFF087EAF)
    Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            if (status == "Preparing image…") "Creating image…" else status,
            color = ui.textSecondary
        )
        Box(
            Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(ui.surface, ui.surfaceMuted)))
        ) {
            Canvas(Modifier.matchParentSize()) {
                val angle = phase
                val step = size.minDimension / 22f
                val columns = (size.width / step).toInt()
                val rows = (size.height / step).toInt()
                val centerX = 0.5f + 0.28f * cos(angle)
                val centerY = 0.5f + 0.26f * sin(angle * 2f)
                for (row in 0 until rows) {
                    val y = (row + 0.5f) / rows
                    for (column in 0 until columns) {
                        val x = (column + 0.5f) / columns
                        val dx = x - centerX
                        val dy = y - centerY
                        val light = exp(-7f * (dx * dx + dy * dy))
                        val wave = 0.5f + 0.5f * cos(9f * (x + y) - angle * 2f)
                        val strength = 0.15f + light * (0.55f + 0.3f * wave)
                        drawCircle(
                            color = lerp(violet, blue, wave).copy(alpha = strength),
                            radius = step * (0.045f + strength * 0.14f),
                            center = Offset(x * size.width, y * size.height)
                        )
                    }
                }
            }
            Surface(
                modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp),
                shape = CircleShape, color = ui.surface, contentColor = ui.textPrimary
            ) {
                Text("Est. $percentage%", modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
