package com.fragmentbuilds.cherryai.Screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ActivityNotFoundException
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID
import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.fragmentbuilds.cherryai.ChatAttachment
import com.fragmentbuilds.cherryai.ChatAttachmentStore
import com.fragmentbuilds.cherryai.imageRequestAction
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import com.fragmentbuilds.cherryai.ModelDownloadState
import com.fragmentbuilds.cherryai.ModelPhase
import com.fragmentbuilds.cherryai.OfflineModel
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ripple
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.fragmentbuilds.cherryai.AiModelOption
import com.fragmentbuilds.cherryai.ProviderLogos
import com.fragmentbuilds.cherryai.AiModels
import com.fragmentbuilds.cherryai.ModelPickerPreferences
import com.fragmentbuilds.cherryai.R
import com.fragmentbuilds.cherryai.AiProvider
import com.fragmentbuilds.cherryai.ChatMode
import com.fragmentbuilds.cherryai.Authstate
import com.fragmentbuilds.cherryai.Navigation.Routes
import com.fragmentbuilds.cherryai.Response
import com.fragmentbuilds.cherryai.isLimitExhaustedMessage
import com.fragmentbuilds.cherryai.voice.ChatGptVoiceBar
import com.fragmentbuilds.cherryai.voice.VoiceInputViewModel
import com.fragmentbuilds.cherryai.voice.VoiceState
import com.fragmentbuilds.cherryai.voice.showVoiceBar
import com.fragmentbuilds.cherryai.chathistorry.ChatHistoryDrawerContent
import com.fragmentbuilds.cherryai.cherryAiViewModel
import com.fragmentbuilds.cherryai.ui.theme.CherryUiColors
import com.fragmentbuilds.cherryai.ui.theme.cherryUiColors
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatbotScreen(
    viewmodel: cherryAiViewModel,
    navController: NavHostController,
) {

    var question by rememberSaveable { mutableStateOf("") }
    val voiceViewModel: VoiceInputViewModel = viewModel()
    val modelDownload by viewmodel.modelDownload.collectAsState()
    val voiceState by voiceViewModel.state.collectAsState()
    val voiceWaveform by voiceViewModel.waveformBands.collectAsState()
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) voiceViewModel.start() }
    val selectedMode = viewmodel.chatMode.displayName
    var selectedModelId by remember { mutableStateOf(viewmodel.selectedModelId) }
    var showChatModeSheet by remember { mutableStateOf(false) }
    var showAttachMediaSheet by remember { mutableStateOf(false) }
    val chatModeSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val attachMediaSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val modeColor = when (selectedMode) {
        "Brainstorm" -> Color(0xFF7C4DFF)
        "Learn" -> Color(0xFFFF9800)
        "Coding" -> Color(0xFF009688)
        else -> Color(0xFFF5F5FA)
    }
    val context = LocalContext.current
    val ui = cherryUiColors()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var attachedMedia by rememberSaveable(
        viewmodel.currentSessionId,
        stateSaver = androidx.compose.runtime.saveable.listSaver(
            save = { files -> files.map { arrayListOf(it.id, it.type, it.name, it.mimeType, it.size) } },
            restore = { items -> items.map { ChatAttachment(it[0] as String, it[1] as String,
                it[2] as String, it[3] as String, it[4] as Long) } }
        )
    ) { mutableStateOf<List<ChatAttachment>>(emptyList()) }
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    fun dismissKeyboard() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }
    fun submitQuestion() {
        val text = question.trim().ifEmpty { if (attachedMedia.isEmpty()) "" else "Review these attachments." }
        if (importing || (text.isBlank() && attachedMedia.isEmpty())) return
        if (!viewmodel.OnlineMode && attachedMedia.isNotEmpty()) {
            Toast.makeText(context, "Switch to online chat to send attachments.", Toast.LENGTH_LONG).show()
            return
        }
        val imageAction = imageRequestAction(text, attachedMedia)
        if (imageAction != null && text.length > 4000) {
            Toast.makeText(context, "Image descriptions must be 4,000 characters or less.", Toast.LENGTH_LONG).show()
            return
        }
        if (imageAction != null && !viewmodel.OnlineMode) {
            Toast.makeText(context, "Switch to online chat to generate images.", Toast.LENGTH_LONG).show()
            return
        }
        // Offline inference cannot start until its model has finished downloading.
        // Keep this guard here as well as on the send button for IME/voice submits.
        if (!viewmodel.OnlineMode && !viewmodel.isModelDownloaded) return
        keyboardController?.hide()
        focusManager.clearFocus()
        viewmodel.initChatHistory(context)
        if (viewmodel.loading) {
            if (viewmodel.queuedMessage != null) {
                Toast.makeText(context, "Send the queued message first.", Toast.LENGTH_LONG).show()
                return
            }
            viewmodel.queueMessage(text, attachedMedia)
            attachedMedia = emptyList()
            question = ""
            return
        }
        if (viewmodel.OnlineMode) {
            viewmodel.sendmessage(text, attachedMedia)
        } else {
            viewmodel.sendMessageOffline(text)
        }
        attachedMedia = emptyList()
        question = ""
    }
    fun importFile(uri: Uri?, capture: File? = null) {
        if (uri == null || importing) {
            capture?.delete()
            return
        }
        if (attachedMedia.size >= ChatAttachmentStore.MAX_FILES) {
            capture?.delete()
            Toast.makeText(context, "You can attach up to 4 files", Toast.LENGTH_LONG).show()
            return
        }
        val remaining = ChatAttachmentStore.MAX_TOTAL_BYTES - attachedMedia.sumOf { it.size }
        val targetSession = viewmodel.currentSessionId
        importing = true
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    ChatAttachmentStore.import(context, uri, remaining)
                }
                if (targetSession == viewmodel.currentSessionId) {
                    attachedMedia = attachedMedia + file
                } else {
                    withContext(Dispatchers.IO) { ChatAttachmentStore.remove(context, file) }
                }
            } catch (error: Exception) {
                Toast.makeText(context, error.message ?: "Couldn't attach file", Toast.LENGTH_LONG).show()
            } finally {
                capture?.delete()
                importing = false
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        importFile(it)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        importFile(it)
    }
    var captureUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = captureUri ?: return@rememberLauncherForActivityResult
        captureUri = null
        val capture = File(context.cacheDir, "camera/${uri.lastPathSegment}")
        importFile(uri.takeIf { success }, capture)
    }
    fun takePhoto() {
        val directory = File(context.cacheDir, "camera")
        val capture = File(directory, "${UUID.randomUUID()}.jpg")
        try {
            directory.mkdirs()
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.media", capture)
            captureUri = uri
            camera.launch(uri)
        } catch (error: ActivityNotFoundException) {
            captureUri = null
            capture.delete()
            Toast.makeText(context, "No camera app available.", Toast.LENGTH_LONG).show()
        }
    }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val chatListState = rememberLazyListState()
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()

    fun scrollChatToEnd() {
        scope.launch {
            chatListState.scrollChatToEnd(
                messageCount = viewmodel.messagelist.size,
                isLoading = viewmodel.loading,
            )
        }
    }

    LaunchedEffect(imeBottom) {
        if (imeBottom > 0.dp) {
            delay(50)
            chatListState.scrollChatToEnd(
                messageCount = viewmodel.messagelist.size,
                isLoading = viewmodel.loading,
            )
        }
    }
    LaunchedEffect(drawerState) {
        snapshotFlow { drawerState.currentValue }.collect {
            dismissKeyboard()
        }
    }
    val userProfile by viewmodel.userProfile.collectAsState()
    val authState by viewmodel.authstate.observeAsState(Authstate.Unauthenticated)
    UsageAlertHandler(viewmodel)
    ModelUnavailableHandler(viewmodel)
    LaunchedEffect(authState) {
        if (authState is Authstate.Unauthenticated) {
            navController.navigate(Routes.Auth) {
                popUpTo(0) { inclusive = true }
            }
        }
    }
    LaunchedEffect(Unit) {
        voiceViewModel.pasteToInput.collect { text ->
            val insertion = if (question.isBlank()) text.replaceFirstChar { it.uppercase() } else " $text"
            question += insertion
        }
    }
    LaunchedEffect(Unit) {
        voiceViewModel.sendDirect.collect { text ->
            question = text.trim()
            submitQuestion()
        }
    }

    LaunchedEffect(voiceState) {
        if (voiceState is VoiceState.Error) {
            Toast.makeText(context, (voiceState as VoiceState.Error).message, Toast.LENGTH_LONG).show()
            voiceViewModel.clearError()
        }
    }

    LaunchedEffect(Unit) {
        viewmodel.initChatHistory(context)
        viewmodel.refreshModelStatus(context)
        if (viewmodel.OnlineMode) {
            viewmodel.refreshOnlineAccount()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ChatHistoryDrawerContent(
                sessions = viewmodel.sessionSummaries,
                currentSessionId = viewmodel.currentSessionId,
                statusMessage = viewmodel.historyStatusMessage,
                onNewChat = {
                    dismissKeyboard()
                    viewmodel.startNewChat(context)
                    scope.launch { drawerState.close() }
                },
                onMedia = {
                    dismissKeyboard()
                    scope.launch {
                        drawerState.close()
                        navController.navigate(Routes.media)
                    }
                },
                onOpenSession = { id ->
                    dismissKeyboard()
                    viewmodel.openSession(context, id)
                    scope.launch { drawerState.close() }
                },
                firstName = userProfile?.firstname,
                lastName = userProfile?.lastname,
                onOpenAccount = {
                    dismissKeyboard()
                    scope.launch {
                        drawerState.close()
                        navController.navigate(Routes.account)
                    }
                }
            )
        }
    ) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = if (ui.isDark) ui.chatScrim else modeColor.copy(alpha = 0.06f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Spacer(modifier = Modifier.height(40.dp))

            val selectedOnline = AiModels.find(selectedModelId)
            val displayModel = if (viewmodel.OnlineMode) {
                selectedOnline?.displayName ?: AiModels.displayName(selectedModelId)
            } else {
                AiModels.OFFLINE_DISPLAY
            }
            val selectedProvider = if (viewmodel.OnlineMode) {
                AiModels.providerOf(selectedModelId)
            } else {
                AiModels.offlineProvider
            }
            val modelIcon = when {
                !viewmodel.OnlineMode -> AiModels.offline.icon
                else -> selectedOnline?.icon ?: Icons.Outlined.AutoAwesome
            }
            val modelIconTint = when {
                !viewmodel.OnlineMode -> AiModels.offline.tint
                else -> selectedOnline?.tint ?: Color(0xFF5B4DFF)
            }
            val modelLogoRes = selectedProvider?.let { ProviderLogos.resFor(it.id) }
            val headerProviders = if (viewmodel.OnlineMode) {
                viewmodel.onlineProviders?.takeIf { it.isNotEmpty() } ?: AiModels.providers
            } else {
                listOf(AiModels.offlineProvider)
            }
            val modelAccess = viewmodel.onlineModelAccess
            val modelAvailability = viewmodel.onlineModelAvailability
            val freeOnlyMode = viewmodel.walletSnapshot.freeOnlyMode
            val headerSelectedModelId = if (viewmodel.OnlineMode) {
                selectedModelId
            } else {
                AiModels.offline.id
            }
            val canAttachMedia = viewmodel.OnlineMode && !importing
            val offlineAwaitingDownload = !viewmodel.OnlineMode && !viewmodel.isModelDownloaded

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable {
                            dismissKeyboard()
                            scope.launch {
                                if (drawerState.isClosed) {
                                    drawerState.open()
                                } else {
                                    drawerState.close()
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = "Chat history",
                        tint = ui.iconPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(ui.surfaceMuted)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModeButton(
                        title = "Online",
                        selected = viewmodel.OnlineMode,
                        icon = Icons.Outlined.Language,
                        activeColor = ui.accent,
                        modifier = Modifier.weight(1f)
                    ) {
                        viewmodel.switchToOnlineMode()
                    }

                    ModeButton(
                        title = "Offline",
                        selected = !viewmodel.OnlineMode,
                        icon = Icons.Outlined.CloudOff,
                        activeColor = Color(0xFF00C853),
                        modifier = Modifier.weight(1f)
                    ) {
                        viewmodel.switchToOfflineMode(context)
                    }
                }

                HeaderModelSelector(
                    displayName = displayModel,
                    icon = modelIcon,
                    iconTint = modelIconTint,
                    logoResId = modelLogoRes,
                    providers = headerProviders,
                    selectedId = headerSelectedModelId,
                    modelAccess = modelAccess,
                    modelAvailability = modelAvailability,
                    freeOnlyMode = freeOnlyMode,
                    offlineModelDownloaded = viewmodel.isModelDownloaded,
                    modelDownload = modelDownload,
                    modelPickerOpenNonce = viewmodel.modelPickerOpenNonce,
                    onRefreshCatalog = {
                        viewmodel.refreshOnlineAccount()
                        viewmodel.refreshModelStatus(context)
                    },
                    onDownloadOfflineModel = { viewmodel.downloadModel(context) },
                    onPickerDismissWithoutSelection = {
                        viewmodel.clearPendingChatRetryAfterModelPick()
                    },
                    onSelect = { modelId ->
                        if (viewmodel.OnlineMode) {
                            selectedModelId = modelId
                            viewmodel.onOnlineModelSelected(modelId)
                        }
                    }
                )
            }

            if (!offlineAwaitingDownload) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = true)
                        .defaultMinSize(minHeight = 0.dp)
                        .padding(vertical = 14.dp)
                ) {
                    MessageList(
                        messageList = viewmodel.messagelist,
                        listState = chatListState,
                        isLoading = viewmodel.loading,
                        isModelDownloaded = viewmodel.isModelDownloaded,
                        isOfflineMode = !viewmodel.OnlineMode,
                        onSwitchToOffline = { viewmodel.switchToOfflineMode(context) },
                        onRetry = { viewmodel.retryFailedMessage(it) },
                        imageCard = { message ->
                            ImageResultCard(message, viewmodel)
                        }
                    )
                }
            }

            if (offlineAwaitingDownload) {
                val offlineBannerScrollState = rememberScrollState()

                // The keyboard can make the download card taller than the remaining
                // viewport. Keep its action area reachable instead of leaving it
                // underneath the composer when the IME opens.
                LaunchedEffect(imeBottom, offlineAwaitingDownload) {
                    // Keep the complete card header visible normally. When the IME
                    // actually reduces the viewport, reveal the card's action area.
                    if (imeBottom > 0.dp) {
                        delay(100)
                        offlineBannerScrollState.animateScrollTo(offlineBannerScrollState.maxValue)
                    } else {
                        offlineBannerScrollState.scrollTo(0)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(offlineBannerScrollState),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    OfflineDownloadBanner(
                        download = modelDownload,
                        onUnmetered = { viewmodel.setUnmeteredDownload(context, it) },
                        onDownload = { viewmodel.downloadModel(context) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    )
                }
            }

            val composerBg = ui.composerSurface
            val composerControlBg = ui.composerControl
            val composerIconTint = ui.iconMuted
            val composerBorder = ui.composerBorder
            val sendColor by animateColorAsState(
                if (viewmodel.OnlineMode) ui.accent else Color(0xFF00C853),
                label = "sendColor"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (ui.isDark) {
                            Modifier
                        } else {
                            Modifier.shadow(
                                elevation = 16.dp,
                                shape = RoundedCornerShape(28.dp),
                                spotColor = ui.accent.copy(alpha = 0.14f),
                                ambientColor = ui.accent.copy(alpha = 0.08f)
                            )
                        }
                    )
                    .clip(RoundedCornerShape(28.dp))
                    .background(composerBg)
                    .border(1.5.dp, composerBorder, RoundedCornerShape(28.dp))
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                if (voiceState.showVoiceBar()) {
                    ChatGptVoiceBar(
                        state = voiceState,
                        waveformBands = voiceWaveform,
                        accentColor = sendColor,
                        ui = ui,
                        onCancel = { voiceViewModel.cancel() },
                        onStopPaste = { voiceViewModel.finishPaste() },
                        onSend = { voiceViewModel.finishSend() },
                    )
                } else {
                if (attachedMedia.isNotEmpty()) {
                    DraftAttachments(attachedMedia) { attachment ->
                        attachedMedia = attachedMedia.filterNot { it.id == attachment.id }
                        scope.launch(Dispatchers.IO) { ChatAttachmentStore.remove(context, attachment) }
                    }
                }
                BasicTextField(
                    value = question,
                    onValueChange = { question = it },
                    maxLines = if (attachedMedia.isEmpty()) Int.MAX_VALUE else 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 28.dp)
                        .onFocusChanged { focus ->
                            if (focus.isFocused) scrollChatToEnd()
                        },
                    textStyle = TextStyle(
                        fontSize = 16.sp,
                        color = ui.textPrimary,
                        lineHeight = 22.sp
                    ),
                    cursorBrush = SolidColor(ui.accent),
                    keyboardOptions = KeyboardOptions.Default.copy(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitQuestion() }),
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (question.isEmpty()) {
                                Text(
                                    "Ask anything…",
                                    color = ui.textPlaceholder,
                                    fontSize = 16.sp
                                )
                            }
                            inner()
                        }
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                viewmodel.queuedMessage?.let { queued ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ui.composerControl)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = (listOf(queued) + viewmodel.queuedAttachments.map { it.name }).joinToString("\n"),
                            fontSize = 13.sp,
                            color = ui.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { viewmodel.sendQueuedMessageNow() },
                            enabled = viewmodel.OnlineMode || (viewmodel.isModelDownloaded && viewmodel.queuedAttachments.isEmpty())
                        ) {
                            Text("Send now", color = ui.accent, fontSize = 13.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canAttachMedia) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(composerControlBg)
                                    .clickable {
                                        showAttachMediaSheet = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = "Attach media",
                                    tint = ui.iconPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        ComposerModeChip(
                            mode = selectedMode,
                            backgroundColor = composerControlBg,
                            onClick = { showChatModeSheet = true }
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(composerControlBg)
                                .clickable {
                                    if (context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                        voiceViewModel.start()
                                    } else {
                                        micPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = "Start voice input",
                                tint = composerIconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        val isGenerating = viewmodel.loading
                        val canSendMessage = viewmodel.OnlineMode || viewmodel.isModelDownloaded
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isGenerating -> sendColor
                                        (question.isNotBlank() || attachedMedia.isNotEmpty()) && canSendMessage && !importing -> sendColor
                                        else -> sendColor.copy(alpha = 0.45f)
                                    }
                                )
                                .clickable(
                                    enabled = isGenerating || ((question.isNotBlank() || attachedMedia.isNotEmpty()) && canSendMessage && !importing)
                                ) {
                                    if (isGenerating) {
                                        viewmodel.stopCurrentChat()
                                    } else {
                                        submitQuestion()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isGenerating) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color.White)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowUpward,
                                    contentDescription = "Send",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                }
            }

            if (showChatModeSheet) {
                ChatModeBottomSheet(
                    sheetState = chatModeSheetState,
                    selectedMode = selectedMode,
                    onDismiss = { showChatModeSheet = false },
                    onSelectMode = { mode ->
                        viewmodel.selectChatMode(ChatMode.fromDisplay(mode))
                        showChatModeSheet = false
                    }
                )
            }

            if (showAttachMediaSheet) {
                AttachMediaBottomSheet(
                    sheetState = attachMediaSheetState,
                    onDismiss = { showAttachMediaSheet = false },
                    onCamera = {
                        showAttachMediaSheet = false
                        takePhoto()
                    },
                    onAttachImage = {
                        showAttachMediaSheet = false
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onAttachFile = {
                        showAttachMediaSheet = false
                        filePicker.launch(arrayOf("application/pdf", "image/*"))
                    }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachMediaBottomSheet(
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onAttachImage: () -> Unit,
    onAttachFile: () -> Unit
) {
    val ui = cherryUiColors()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ui.surface,
        contentColor = ui.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            AttachmentOption(Icons.Outlined.CameraAlt, "Camera", onCamera)
            AttachmentOption(Icons.Outlined.Image, "Photos", onAttachImage)
            AttachmentOption(Icons.Outlined.AttachFile, "Files", onAttachFile)
        }
    }
}

@Composable
private fun AttachmentOption(icon: ImageVector, label: String, onClick: () -> Unit) {
    val ui = cherryUiColors()
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(44.dp).background(ui.surfaceMuted, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = ui.iconPrimary)
        }
        Text(label, fontSize = 17.sp, fontWeight = FontWeight.Medium, color = ui.textPrimary)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatModeBottomSheet(
    sheetState: SheetState,
    selectedMode: String,
    onDismiss: () -> Unit,
    onSelectMode: (mode: String) -> Unit
) {
    val ui = cherryUiColors()
    val accent = if (ui.isDark) ui.accent else Color(0xFF5B4DFF)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (ui.isDark) ui.surface else Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp)
        ) {
            Text(
                text = "Mode",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = ui.textPrimary
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModeGridCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.AutoAwesome,
                    title = "Normal",
                    subtitle = "Balanced assistant",
                    color = accent,
                    selected = selectedMode == "Normal",
                    onClick = { onSelectMode("Normal") }
                )
                ModeGridCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Lightbulb,
                    title = "Brainstorm",
                    subtitle = "Generate ideas",
                    color = Color(0xFF7C4DFF),
                    selected = selectedMode == "Brainstorm",
                    onClick = { onSelectMode("Brainstorm") }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModeGridCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.School,
                    title = "Learn",
                    subtitle = "Explain concepts",
                    color = Color(0xFFFF9800),
                    selected = selectedMode == "Learn",
                    onClick = { onSelectMode("Learn") }
                )
                ModeGridCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Outlined.Code,
                    title = "Coding",
                    subtitle = "Write or debug code",
                    color = Color(0xFF009688),
                    selected = selectedMode == "Coding",
                    onClick = { onSelectMode("Coding") }
                )
            }
        }
    }
}

@Composable
fun ModelLogoBadge(
    icon: ImageVector,
    tint: Color,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    logoResId: Int? = null
) {
    if (logoResId != null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Color(0xFFF5F6FA)),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = logoResId),
                contentDescription = name,
                modifier = Modifier.size(size - 10.dp),
                contentScale = ContentScale.Fit
            )
        }
        return
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tint),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = name,
            tint = Color.White,
            modifier = Modifier.size(iconSize)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeaderModelSelector(
    displayName: String,
    icon: ImageVector,
    iconTint: Color,
    logoResId: Int? = null,
    providers: List<AiProvider>,
    selectedId: String,
    modelAccess: Map<String, Boolean>?,
    modelAvailability: Map<String, Boolean>?,
    freeOnlyMode: Boolean,
    offlineModelDownloaded: Boolean = true,
    modelDownload: ModelDownloadState = ModelDownloadState(),
    modelPickerOpenNonce: Int = 0,
    onRefreshCatalog: () -> Unit = {},
    onDownloadOfflineModel: () -> Unit = {},
    onPickerDismissWithoutSelection: () -> Unit = {},
    onSelect: (String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    var skipDismissClear by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(modelPickerOpenNonce) {
        if (modelPickerOpenNonce > 0) showPicker = true
    }
    LaunchedEffect(showPicker) {
        if (showPicker) {
            onRefreshCatalog()
        } else if (!skipDismissClear) {
            onPickerDismissWithoutSelection()
        }
        skipDismissClear = false
    }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "headerModelPressScale"
    )

    ModelLogoBadge(
        icon = icon,
        tint = iconTint,
        name = displayName,
        logoResId = logoResId,
        modifier = Modifier
            .scale(pressScale)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = { showPicker = true }
            )
    )

    if (showPicker) {
        ModelProviderSheet(
            sheetState = sheetState,
            standaloneModels = AiModels.standaloneOnline,
            providers = providers,
            selectedId = selectedId,
            modelAccess = modelAccess,
            modelAvailability = modelAvailability,
            catalogLoaded = providers.isNotEmpty() || modelAccess != null,
            freeOnlyMode = freeOnlyMode,
            offlineModelDownloaded = offlineModelDownloaded,
            modelDownload = modelDownload,
            onDownloadOfflineModel = onDownloadOfflineModel,
            onDismiss = { showPicker = false },
            onSelect = { modelId ->
                skipDismissClear = true
                onSelect(modelId)
                showPicker = false
            }
        )
    }
}

@Composable
private fun ModelPickerPlanFilterToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ui = cherryUiColors()
    val accent = if (ui.isDark) ui.accent else Color(0xFF5B4DFF)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (ui.isDark) ui.surfaceMuted else Color(0xFFF5F5FA))
            .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Only included models",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = ui.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = if (ui.isDark) ui.divider else Color(0xFFD4D4DC),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun ModelPickerNoResults(
    query: String,
    modifier: Modifier = Modifier
) {
    val ui = cherryUiColors()
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.ic_model_search_empty),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .heightIn(max = 200.dp)
                .padding(bottom = 12.dp),
            contentScale = ContentScale.Fit
        )
        Text(
            text = "No models found",
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            color = ui.textPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "We couldn't find any models matching \"$query\"",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = ui.textMuted,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelProviderSheet(
    sheetState: SheetState,
    standaloneModels: List<AiModelOption>,
    providers: List<AiProvider>,
    selectedId: String,
    modelAccess: Map<String, Boolean>?,
    modelAvailability: Map<String, Boolean>?,
    catalogLoaded: Boolean,
    freeOnlyMode: Boolean,
    offlineModelDownloaded: Boolean = true,
    modelDownload: ModelDownloadState = ModelDownloadState(),
    onDownloadOfflineModel: () -> Unit = {},
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val ui = cherryUiColors()
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var onlyIncludedModels by remember(context) {
        mutableStateOf(ModelPickerPreferences.onlyIncludedModels(context))
    }
    val sortedStandalone = remember(standaloneModels) {
        AiModels.sortStandaloneCatalog(standaloneModels)
    }
    val sortedProviders = remember(providers) {
        AiModels.sortProviderCatalog(providers)
    }
    val (visibleStandalone, visibleProviders) = remember(
        searchQuery,
        onlyIncludedModels,
        sortedStandalone,
        sortedProviders,
        modelAccess
    ) {
        val (fromSearchStandalone, fromSearchProviders) = AiModels.filterPickerCatalog(
            searchQuery,
            sortedStandalone,
            sortedProviders
        )
        if (!onlyIncludedModels) {
            fromSearchStandalone to fromSearchProviders
        } else {
            AiModels.filterPickerByPlanIncluded(
                fromSearchStandalone,
                fromSearchProviders,
                modelAccess
            )
        }
    }
    val searchActive = searchQuery.trim().isNotEmpty()
    val selectedProviderId = remember(selectedId, sortedProviders) {
        sortedProviders.find { provider -> provider.models.any { it.id == selectedId } }?.id
    }
    var expandedProviderId by remember { mutableStateOf(selectedProviderId) }

    val sheetHeight = (LocalConfiguration.current.screenHeightDp * 0.7f).dp
    val listScrollState = rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (ui.isDark) ui.surface else Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight)
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp)
        ) {
            Text(
                text = "Choose a model",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = ui.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pick a provider, then a model",
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = ui.textMuted
            )
            Text(
                text = "Upgrade-locked models stay visible. Names and pricing sync from OpenRouter when you open this list.",
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = ui.textPlaceholder,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (ui.isDark) ui.surfaceMuted else Color(0xFFF0F1F5))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = ui.iconMuted,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        color = ui.textPrimary
                    ),
                    decorationBox = { inner ->
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search providers or models",
                                fontSize = 15.sp,
                                color = ui.textPlaceholder
                            )
                        }
                        inner()
                    }
                )
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Clear search",
                            tint = ui.iconMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val listEmpty = visibleStandalone.isEmpty() && visibleProviders.isEmpty()
            val noSearchResults = searchActive && listEmpty
            val catalogLoading = !catalogLoaded && listEmpty && !searchActive

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (catalogLoading) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Syncing live models…",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = ui.textPrimary
                        )
                        Text(
                            text = "Only models OpenRouter reports as available are shown.",
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = ui.textMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                } else if (noSearchResults) {
                    ModelPickerNoResults(
                        query = searchQuery.trim(),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 8.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(listScrollState)
                    ) {
                val autoModel = visibleStandalone.find { it.id == AiModels.auto.id }
                val otherStandalone = visibleStandalone.filter { it.id != AiModels.auto.id }

                autoModel?.let { model ->
                    val allowed = AiModels.isModelAllowed(model.id, modelAccess)
                    val live = AiModels.isOpenRouterAvailable(model.id, modelAvailability)
                    ProviderModelRow(
                        model = model,
                        selected = model.id == selectedId,
                        allowed = allowed,
                        openRouterAvailable = live,
                        freeOnlyMode = freeOnlyMode,
                        showTierLabel = false,
                        onClick = {
                            handleModelSelection(
                                context = context,
                                model = model,
                                allowed = allowed,
                                openRouterAvailable = live,
                                freeOnlyMode = freeOnlyMode,
                                onSelect = onSelect
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ModelPickerPlanFilterToggle(
                        checked = onlyIncludedModels,
                        onCheckedChange = { enabled ->
                            onlyIncludedModels = enabled
                            ModelPickerPreferences.setOnlyIncludedModels(context, enabled)
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (autoModel == null) {
                    ModelPickerPlanFilterToggle(
                        checked = onlyIncludedModels,
                        onCheckedChange = { enabled ->
                            onlyIncludedModels = enabled
                            ModelPickerPreferences.setOnlyIncludedModels(context, enabled)
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (listEmpty && onlyIncludedModels && !searchActive) {
                    Text(
                        text = "No models included in your plan.",
                        fontSize = 14.sp,
                        color = ui.textMuted,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }

                otherStandalone.forEach { model ->
                    val allowed = AiModels.isModelAllowed(model.id, modelAccess)
                    val live = AiModels.isOpenRouterAvailable(model.id, modelAvailability)
                    ProviderModelRow(
                        model = model,
                        selected = model.id == selectedId,
                        allowed = allowed,
                        openRouterAvailable = live,
                        freeOnlyMode = freeOnlyMode,
                        showTierLabel = model.id != AiModels.auto.id,
                        onClick = {
                            handleModelSelection(
                                context = context,
                                model = model,
                                allowed = allowed,
                                openRouterAvailable = live,
                                freeOnlyMode = freeOnlyMode,
                                onSelect = onSelect
                            )
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                visibleProviders.forEach { provider ->
                    ProviderAccordion(
                        provider = provider,
                        selectedId = selectedId,
                        modelAccess = modelAccess,
                        modelAvailability = modelAvailability,
                        freeOnlyMode = freeOnlyMode,
                        offlineModelDownloaded = offlineModelDownloaded,
                        modelDownload = modelDownload,
                        onDownloadOfflineModel = onDownloadOfflineModel,
                        expanded = searchActive || expandedProviderId == provider.id,
                        onToggle = {
                            if (!searchActive) {
                                expandedProviderId =
                                    if (expandedProviderId == provider.id) null else provider.id
                            }
                        },
                        onSelect = onSelect
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                    }
                }
            }
        }
    }
}

@Composable
fun ProviderAccordion(
    provider: AiProvider,
    selectedId: String,
    modelAccess: Map<String, Boolean>?,
    modelAvailability: Map<String, Boolean>?,
    freeOnlyMode: Boolean,
    offlineModelDownloaded: Boolean = true,
    modelDownload: ModelDownloadState = ModelDownloadState(),
    onDownloadOfflineModel: () -> Unit = {},
    expanded: Boolean,
    onToggle: () -> Unit,
    onSelect: (String) -> Unit
) {
    val context = LocalContext.current
    val ui = cherryUiColors()
    val accent = if (ui.isDark) ui.accent else Color(0xFF5B4DFF)
    val containsSelected = provider.models.any { it.id == selectedId }
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "providerChevron"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (containsSelected) {
                if (ui.isDark) Color(0xFF29223F) else accent.copy(alpha = 0.06f)
            } else if (ui.isDark) ui.surfaceMuted else Color(0xFFF5F5FA))
            .border(
                width = if (containsSelected) 1.5.dp else 0.dp,
                color = if (containsSelected) accent else Color.Transparent,
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModelLogoBadge(
                icon = provider.icon,
                tint = provider.tint,
                name = provider.displayName,
                size = 44.dp,
                iconSize = 18.dp,
                logoResId = ProviderLogos.resFor(provider.id)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = provider.displayName,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = ui.textPrimary
                )
                Text(
                    text = "${provider.models.size} ${if (provider.models.size == 1) "model" else "models"}",
                    fontSize = 12.sp,
                    color = ui.textMuted
                )
            }
            Icon(
                imageVector = Icons.Outlined.KeyboardArrowDown,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = ui.iconMuted,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(rotation)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                provider.models.forEach { model ->
                    val allowed = AiModels.isModelAllowed(model.id, modelAccess)
                    val live = AiModels.isOpenRouterAvailable(model.id, modelAvailability)
                    ProviderModelRow(
                        model = model,
                        selected = model.id == selectedId,
                        allowed = allowed,
                        openRouterAvailable = live,
                        freeOnlyMode = freeOnlyMode,
                        offlineModelDownloaded = offlineModelDownloaded,
                        modelDownload = modelDownload,
                        onDownloadOfflineModel = onDownloadOfflineModel,
                        onClick = {
                            handleModelSelection(
                                context = context,
                                model = model,
                                allowed = allowed,
                                openRouterAvailable = live,
                                freeOnlyMode = freeOnlyMode,
                                offlineModelDownloaded = offlineModelDownloaded,
                                onSelect = onSelect
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ProviderModelRow(
    model: AiModelOption,
    selected: Boolean,
    allowed: Boolean,
    openRouterAvailable: Boolean = true,
    freeOnlyMode: Boolean,
    showTierLabel: Boolean = true,
    offlineModelDownloaded: Boolean = true,
    modelDownload: ModelDownloadState = ModelDownloadState(),
    onDownloadOfflineModel: () -> Unit = {},
    onClick: () -> Unit
) {
    val ui = cherryUiColors()
    val accent = if (ui.isDark) ui.accent else Color(0xFF5B4DFF)
    val offlineGreen = if (ui.isDark) Color(0xFF00D866) else Color(0xFF00C853)
    val muted = ui.textMuted
    val isLocal = AiModels.isLocalModel(model.id)
    val enabled = when {
        isLocal -> offlineModelDownloaded
        else -> allowed && openRouterAvailable
    }
    val showSelectedChrome = selected && (!isLocal || offlineModelDownloaded)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                when {
                    showSelectedChrome -> if (ui.isDark) ui.surface else Color.White
                    !enabled -> if (ui.isDark) Color(0xFF24242A) else Color(0xFFF3F3F6)
                    else -> if (ui.isDark) ui.surfaceMuted else Color.White.copy(alpha = 0.7f)
                }
            )
            .border(
                width = if (showSelectedChrome) 1.5.dp else 1.dp,
                color = if (showSelectedChrome) accent else if (ui.isDark) ui.divider else Color(0xFFE8E8F0),
                shape = RoundedCornerShape(16.dp)
            )
            .then(
                if (isLocal && !offlineModelDownloaded) {
                    Modifier
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = model.displayName,
                fontWeight = if (showSelectedChrome) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 15.sp,
                color = if (enabled) ui.textPrimary else muted
            )
            when {
                isLocal && !offlineModelDownloaded -> {
                    Text(
                        text = "${modelDownload.status} · ${modelDownload.percent}%",
                        fontSize = 12.sp,
                        color = ui.textMuted
                    )
                }
                showTierLabel || !allowed || !openRouterAvailable -> {
                    Text(
                        text = when {
                            !openRouterAvailable -> "Temporarily unavailable on OpenRouter"
                            !allowed -> AiModels.lockLabel(model.minTier, freeOnlyMode)
                            else -> AiModels.tierLabel(model.minTier)
                        },
                        fontSize = 12.sp,
                        color = when {
                            !openRouterAvailable -> ui.textMuted
                            !allowed -> Color(0xFFE57373)
                            else -> ui.textMuted
                        }
                    )
                }
            }
        }
        if (isLocal && !offlineModelDownloaded) {
            IconButton(
                onClick = onDownloadOfflineModel,
                enabled = !modelDownload.busy || modelDownload.active,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = when (modelDownload.action) {
                        "Pause" -> Icons.Default.Pause
                        "Resume" -> Icons.Default.PlayArrow
                        else -> Icons.Default.Download
                    },
                    contentDescription = modelDownload.action,
                    tint = offlineGreen,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            if (!allowed && !isLocal) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Locked",
                    tint = muted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .border(
                        width = 2.dp,
                        color = if (showSelectedChrome) accent else if (ui.isDark) ui.iconMuted else Color(0xFFC8C8D4),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (showSelectedChrome) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                }
            }
        }
    }
}

private fun handleModelSelection(
    context: android.content.Context,
    model: AiModelOption,
    allowed: Boolean,
    openRouterAvailable: Boolean,
    freeOnlyMode: Boolean,
    offlineModelDownloaded: Boolean = true,
    onSelect: (String) -> Unit,
) {
    if (AiModels.isLocalModel(model.id) && !offlineModelDownloaded) return
    when {
        !allowed -> {
            android.widget.Toast.makeText(
                context,
                AiModels.lockLabel(model.minTier, freeOnlyMode),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
        !openRouterAvailable -> {
            android.widget.Toast.makeText(
                context,
                "This model is temporarily unavailable on OpenRouter.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
        else -> onSelect(model.id)
    }
}

@Composable
fun ComposerModeChip(
    mode: String,
    backgroundColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ui = cherryUiColors()
    val displayName = when (mode) {
        "Learn" -> "Learning"
        else -> mode
    }

    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = displayName,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = ui.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.Outlined.KeyboardArrowUp,
            contentDescription = "Change mode",
            tint = ui.iconMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun ModeGridCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val ui = cherryUiColors()
    val accent = if (ui.isDark) ui.accent else Color(0xFF5B4DFF)
    val borderColor = if (selected) accent else Color.Transparent
    val bgColor = if (ui.isDark) {
        if (selected) Color(0xFF29223F) else ui.surfaceMuted
    } else if (selected) {
        accent.copy(alpha = 0.08f)
    } else {
        Color(0xFFF5F5FA)
    }

    Box(
        modifier = modifier
            .height(148.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = borderColor,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Column(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(30.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = ui.textPrimary
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = if (ui.isDark) ui.textMuted else Color(0xFF8A8A98),
                maxLines = 2,
                lineHeight = 15.sp
            )
        }
    }
}

@Composable
fun ModelOption(
    icon: ImageVector,
    title: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = Color(0xFF5B4DFF)
    val bgColor = if (selected) accent.copy(alpha = 0.08f) else Color(0xFFF5F5FA)
    val borderColor = if (selected) accent else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = borderColor,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(color.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text = title,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            color = Color(0xFF1A1A3A),
            modifier = Modifier.weight(1f)
        )

        Box(
            modifier = Modifier
                .size(24.dp)
                .border(
                    width = 2.dp,
                    color = if (selected) accent else Color(0xFFC8C8D4),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
    }
}

@Composable
fun ModeButton(
    title: String,
    selected: Boolean,
    icon: ImageVector,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor =
        if (selected) Color.White
        else Color.Transparent

    val contentColor =
        if (selected) activeColor
        else Color(0xFF8A8A98)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .background(bgColor)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )

            Spacer(modifier = Modifier.width(4.dp))

            Text(
                text = title,
                color = contentColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 13.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SuggestionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    color: Color,
    selected: Boolean = false,
    onClick: () -> Unit
) {

    Card(
        modifier = Modifier
            .width(170.dp)
            .border(
                width = if(selected) 2.dp else 0.dp,
                color = if(selected) color else Color.Transparent,
                shape = RoundedCornerShape(24.dp)
            )
            .clickable {
                onClick()
            },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {

        Column(
            modifier = Modifier.padding(18.dp)
        ) {

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(color.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {

                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = Color(0xFF16162E)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = subtitle,
                color = Color.Gray,
                fontSize = 15.sp
            )
        }
    }
}

@Composable
fun OfflineDownloadBanner(
    download: ModelDownloadState,
    onUnmetered: (Boolean) -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ui = cherryUiColors()
    val cardColor = if (ui.isDark) ui.card else Color.White
    val iconBackground = if (ui.isDark) Color(0xFF123D29) else Color(0xFFE9FFF0)
    val success = if (ui.isDark) Color(0xFF00D866) else Color(0xFF00C853)
    val badgeBackground = if (ui.isDark) Color(0xFF123D29) else Color(0xFFE8FFF1)
    val badgeText = if (ui.isDark) Color(0xFF69E7A2) else Color(0xFF00A651)
    val secondaryText = if (ui.isDark) ui.textMuted else Color.Gray
    val progressTrack = if (ui.isDark) ui.surfaceMuted else Color(0xFFE0E0E0)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row {
                Box(
                    modifier = Modifier
                        .size(90.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(iconBackground),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = null,
                        tint = success,
                        modifier = Modifier.size(42.dp)
                    )
                }

                Spacer(modifier = Modifier.width(18.dp))

                Column {
                    Text(
                        "Download Offline Model",
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Surface(
                        color = badgeBackground,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            "Recommended",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            color = badgeText
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        "Get the model to use Cherry AI offline.\nThis model only needs to be downloaded once.",
                        color = secondaryText,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(Modifier, DividerDefaults.Thickness, ui.divider)
            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(download.status, modifier = Modifier.weight(1f), color = secondaryText, fontSize = 14.sp)
                Text("${download.percent}%", fontWeight = FontWeight.Bold, color = success)
            }
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { download.progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = success,
                trackColor = progressTrack
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "${download.bytes / 1_000_000} MB / ${OfflineModel.size / 1_000_000} MB",
                color = secondaryText,
                fontSize = 12.sp
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Unmetered networks only", modifier = Modifier.weight(1f), color = secondaryText)
                Switch(
                    checked = download.unmetered,
                    enabled = download.phase != ModelPhase.Checking && download.phase != ModelPhase.Verifying,
                    onCheckedChange = onUnmetered
                )
            }
            Button(
                onClick = onDownload,
                enabled = !download.busy || download.active,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = success)
            ) {
                Text(download.action)
            }
        }
    }
}

private suspend fun LazyListState.scrollChatToEnd(messageCount: Int, isLoading: Boolean) {
    // The typing-indicator row disappears once the reply bubble exists, so clamp
    // to the real item count instead of trusting messageCount + 1.
    val lastIndex = minOf(
        messageCount - 1 + if (isLoading) 1 else 0,
        layoutInfo.totalItemsCount - 1
    )
    if (lastIndex < 0) return
    // Only jump when the last row isn't already on screen; jumping to its top
    // after generation ends was a visible "refresh" for tall replies.
    if (layoutInfo.visibleItemsInfo.lastOrNull()?.index != lastIndex) scrollToItem(lastIndex)
    // Then pin to the true bottom (clamped by the list).
    scrollBy(Float.MAX_VALUE / 4f)
}

@Composable
fun MessageList(
    messageList: List<Response>,
    listState: LazyListState = rememberLazyListState(),
    isLoading: Boolean = false,
    isModelDownloaded: Boolean = false,
    isOfflineMode: Boolean = false,
    onSwitchToOffline: () -> Unit = {},
    onRetry: (Int) -> Unit = {},
    imageCard: @Composable (Response) -> Unit = {}
) {
    val ui = cherryUiColors()

    LaunchedEffect(messageList.size, isLoading, messageList.lastOrNull()?.message) {
        listState.scrollChatToEnd(messageList.size, isLoading)
    }

    val bubbleTextStyle = TextStyle(
        fontSize = 16.sp,
        lineHeight = 25.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false)
    )
    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        itemsIndexed(
            items = messageList,
            key = { index, message ->
                // The message text changes while an assistant response streams.
                // Keep the row identity stable so Compose updates the existing
                // bubble instead of removing/re-adding it on every chunk.
                "${index}_${message.Role}"
            },
            contentType = { _, message -> message.Role }
        ) { index, message ->
            val prompt = message.imageJob?.prompt
            val isImageResult = message.Role == "Model" && (message.imageJob != null || message.attachments.isNotEmpty())
            if (isImageResult && prompt.isNullOrBlank()) {
                imageCard(message)
                return@itemsIndexed
            }
            ChatMessageRow(
                message = if (isImageResult) Response(prompt.orEmpty(), "User") else message,
                onRetry = { onRetry(index) },
                screenWidthDp = screenWidthDp,
                bubbleTextStyle = bubbleTextStyle,
                ui = ui,
                isOfflineMode = isOfflineMode,
                isModelDownloaded = isModelDownloaded,
                onSwitchToOffline = onSwitchToOffline,
                context = context,
                isStreaming = !isImageResult && isLoading && message === messageList.lastOrNull() && message.Role == "Model"
            )
            if (isImageResult) imageCard(message)
        }

        // Once the streamed assistant bubble exists, keep the typing indicator
        // out of the list so it cannot flash below or over the live response.
        val lastMessage = messageList.lastOrNull()
        if (isLoading && (lastMessage?.Role != "Model" || lastMessage.message.isBlank())) {
            item(key = "typing_indicator", contentType = "typing") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Start
                ) {
                    val typingShape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = 6.dp,
                        bottomEnd = 20.dp
                    )
                    if (ui.assistantPlainOnDark) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = (LocalConfiguration.current.screenWidthDp * 0.82f).dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            TypingIndicator(accent = ui.accent)
                        }
                    } else {
                    Box(
                        modifier = Modifier
                            .widthIn(max = (LocalConfiguration.current.screenWidthDp * 0.82f).dp)
                            .border(1.dp, ui.assistantBubbleBorder, typingShape)
                            .clip(typingShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(ui.assistantBubbleStart, ui.assistantBubbleEnd)
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        TypingIndicator(accent = ui.accent)
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageRow(
    message: Response,
    screenWidthDp: Int,
    bubbleTextStyle: TextStyle,
    ui: CherryUiColors,
    isOfflineMode: Boolean,
    isModelDownloaded: Boolean,
    onSwitchToOffline: () -> Unit,
    context: Context,
    isStreaming: Boolean = false,
    onRetry: () -> Unit = {}
) {
    val isUser = message.Role == "User"
    // The reserved, still-empty assistant slot is invisible; the typing indicator covers it.
    if (!isUser && message.message.isBlank()) return
    val isLimitMessage = message.isLimitExhaustedMessage()
    val textColor = if (isUser) Color.White else ui.textPrimary
    val maxBubbleWidth = (screenWidthDp * 0.8f).dp
    val bubbleShape = RoundedCornerShape(22.dp)
    val displayText = message.message.trim()
    // Live replies parse markdown synchronously (no empty first frame); history
    // rows keep the async path so opening a long chat stays cheap.
    var wasStreaming by remember { mutableStateOf(isStreaming) }
    if (isStreaming && !wasStreaming) wasStreaming = true

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement =
                if (isUser) Arrangement.End else Arrangement.Start
        ) {
            if (isUser) {
                Column(
                    modifier = Modifier.widthIn(max = maxBubbleWidth),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    message.attachments.forEach { attachment ->
                        key(attachment.id) { AttachmentPreview(attachment, context) }
                    }
                    if (displayText.isNotBlank()) {
                        Text(
                            text = displayText,
                            color = textColor,
                            style = bubbleTextStyle.copy(lineHeight = 23.sp),
                            modifier = Modifier.clip(bubbleShape)
                                .background(Brush.horizontalGradient(listOf(ui.userBubbleStart, ui.userBubbleEnd)))
                                .padding(horizontal = 17.dp, vertical = 11.dp)
                        )
                    }
                }
            } else {
                Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    // One renderer for streaming AND the finished message, so
                    // the tree never changes when generation ends (no reflow).
                    StreamingAssistantMarkdownContent(
                        markdown = displayText,
                        textColor = textColor,
                        linkColor = ui.link,
                        baseStyle = bubbleTextStyle,
                        codeBackgroundHint = ui.codeBackground,
                        immediate = wasStreaming
                    )
                    if (displayText.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    val clipboard =
                                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("Assistant reply", displayText)
                                    )
                                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy response",
                                    tint = ui.iconMuted,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isUser && message.error != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clickable(onClick = onRetry),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = Color(0xFFE53935),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = message.error,
                    color = Color(0xFFE53935),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Retry",
                    tint = Color(0xFFE53935),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = " Retry",
                    color = Color(0xFFE53935),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (isLimitMessage && !isOfflineMode) {
            OfflineLimitCard(
                isModelDownloaded = isModelDownloaded,
                onUseOffline = onSwitchToOffline
            )
        }
    }
}

@Composable
fun OfflineLimitCard(
    isModelDownloaded: Boolean,
    onUseOffline: () -> Unit
) {
    val offlineGreen = Color(0xFF00C853)
    val offlineGreenLight = Color(0xFFE8FFF1)
    val offlineGreenBanner = Color(0xFFE9FFF0)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(offlineGreenBanner),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Storage,
                        contentDescription = null,
                        tint = offlineGreen,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Switch to Offline Model",
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = Color(0xFF111133)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Continue chatting without internet. Responses may take more time.",
                        color = Color.Gray,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                color = offlineGreenLight,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WifiOff,
                        contentDescription = null,
                        tint = offlineGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isModelDownloaded) {
                            "Offline mode is enabled on your device. No internet required."
                        } else {
                            "Download the model to chat without internet."
                        },
                        color = Color(0xFF007A3D),
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onUseOffline,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = offlineGreen)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudOff,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Use Offline Model",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
@Composable
fun TypingIndicator(accent: Color = Color(0xFF5B4DFF)) {
    val dotCount = 3
    val infiniteTransition = rememberInfiniteTransition(label = "typing")

    val offsets = List(dotCount) { index ->
        val delay = index * 150
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = -6f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 900
                    0f at delay
                    6f at delay + 200
                    0f at delay + 400
                    0f at 900
                },
                repeatMode = RepeatMode.Restart
            ),
            label = "dot_$index"
        )
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(20.dp)
    ) {
        offsets.forEach { offset ->
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .offset(y = offset.value.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.5f))
            )
        }
    }
}

@Composable
private fun DraftAttachments(attachments: List<ChatAttachment>, onRemove: (ChatAttachment) -> Unit) {
    val context = LocalContext.current
    val ui = cherryUiColors()
    val scroll = rememberScrollState()
    LaunchedEffect(attachments.last().id) {
        scroll.scrollTo(scroll.maxValue)
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp).horizontalScroll(scroll),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        attachments.forEach { attachment ->
            key(attachment.id) {
                val isImage = attachment.type == "image"
                val thumbnail by produceState<android.graphics.Bitmap?>(null, attachment.id) {
                    if (isImage) {
                        value = withContext(Dispatchers.IO) {
                            runCatching { ChatAttachmentStore.thumbnail(context, attachment, 384) }.getOrNull()
                        }
                    }
                }
                Box(
                    modifier = Modifier.size(if (isImage) 92.dp else 116.dp, 104.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ui.composerControl),
                    contentAlignment = Alignment.Center
                ) {
                    val image = thumbnail
                    if (image != null) {
                        Image(
                            bitmap = image.asImageBitmap(),
                            contentDescription = attachment.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (isImage) {
                        Icon(Icons.Outlined.Image, attachment.name, tint = ui.iconMuted)
                    } else {
                        Column(
                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, "PDF", tint = ui.accent)
                            Text(
                                text = attachment.name,
                                color = ui.textPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(
                        onClick = { onRemove(attachment) },
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Box(
                            modifier = Modifier.size(28.dp).background(Color.Black.copy(alpha = 0.72f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Remove ${attachment.name}",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentPreview(attachment: ChatAttachment, context: Context) {
    val ui = cherryUiColors()
    val exists by produceState<Boolean?>(null, attachment.id) {
        value = withContext(Dispatchers.IO) { ChatAttachmentStore.exists(context, attachment) }
    }
    val isImage = attachment.type == "image"
    val thumbnail by produceState<android.graphics.Bitmap?>(null, attachment.id, exists) {
        if (exists == true && isImage) {
            value = withContext(Dispatchers.IO) {
                runCatching { ChatAttachmentStore.thumbnail(context, attachment, 960) }.getOrNull()
            }
        }
    }
    val image = thumbnail
    if (image == null) {
        val missing = if (exists == false) " � attachment not on this device" else ""
        Row(
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(ui.composerControl).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(if (isImage) Icons.Outlined.Image else Icons.Outlined.PictureAsPdf, null, tint = ui.iconMuted)
            Text(attachment.name + missing, color = ui.textPrimary, fontSize = 14.sp)
        }
        return
    }

    var expanded by remember { mutableStateOf(false) }
    val ratio = image.width.toFloat() / image.height
    Image(
        bitmap = image.asImageBitmap(),
        contentDescription = attachment.name,
        modifier = Modifier.widthIn(max = 260.dp).heightIn(max = 340.dp)
            .aspectRatio(ratio).clip(RoundedCornerShape(18.dp))
            .clickable { expanded = true },
        contentScale = ContentScale.Fit
    )
    if (expanded) {
        Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black).clickable { expanded = false }) {
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = attachment.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
                IconButton(
                    onClick = { expanded = false },
                    modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                ) {
                    Icon(Icons.Outlined.Close, "Close image", tint = Color.White)
                }
            }
        }
    }
}
