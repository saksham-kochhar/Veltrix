package com.fragmentbuilds.cherryai.Screen

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.fragmentbuilds.cherryai.ChatAttachment
import com.fragmentbuilds.cherryai.ImageApiError
import com.fragmentbuilds.cherryai.ImageJob
import com.fragmentbuilds.cherryai.ImageJobClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun ReportDialog(client: ImageJobClient, job: ImageJob, file: ChatAttachment, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reason by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!sending) close() },
        title = { Text("Report image") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("The Veltrix team will receive a smaller copy of your image, the prompt, model and your report.")
                listOf("unsafe or offensive", "real person", "copyright", "poor result", "other").forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(reason == item, { reason = item }, enabled = !sending)
                        Text(item.replaceFirstChar { it.uppercase() })
                    }
                }
                OutlinedTextField(note, { note = it.take(2000) }, label = { Text("Optional note") },
                    enabled = !sending, modifier = Modifier.fillMaxWidth(), maxLines = 4)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = !sending && reason.isNotEmpty(), onClick = {
                sending = true
                scope.launch {
                    try {
                        client.report(context, job, file, reason, note)
                        Toast.makeText(context, "Report sent", Toast.LENGTH_SHORT).show()
                        close()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        error = (failure as? ImageApiError)?.message ?: "Couldn't send report"
                    } finally {
                        sending = false
                    }
                }
            }) { Text(if (sending) "Sending…" else "Send report") }
        },
        dismissButton = { TextButton(close, enabled = !sending) { Text("Cancel") } }
    )
}
