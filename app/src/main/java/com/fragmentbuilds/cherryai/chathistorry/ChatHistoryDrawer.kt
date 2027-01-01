package com.fragmentbuilds.cherryai.chathistorry

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fragmentbuilds.cherryai.Screen.ProfileAvatar
import com.fragmentbuilds.cherryai.ui.theme.cherryUiColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HistoryPurple = Color(0xFF635BFF)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ChatHistoryDrawerContent(
    sessions: List<ChatSessionSummary>,
    currentSessionId: String,
    statusMessage: String?,
    onNewChat: () -> Unit,
    onMedia: () -> Unit,
    onOpenSession: (String) -> Unit,
    onOpenAccount: () -> Unit,
    firstName: String? = null,
    lastName: String? = null
) {
    val ui = cherryUiColors()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    fun dismissKeyboard() {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }
    var searchQuery by remember { mutableStateOf("") }
    val filteredSessions by remember(sessions, searchQuery) {
        derivedStateOf {
            val query = searchQuery.trim()
            if (query.isEmpty()) sessions else sessions.filter {
                it.title.contains(query, ignoreCase = true) ||
                    it.summary.contains(query, ignoreCase = true)
            }
        }
    }

    ModalDrawerSheet(
        modifier = Modifier
            .width(340.dp)
            .fillMaxHeight()
            .padding(end = 10.dp, top = 6.dp, bottom = 10.dp)
            .shadow(12.dp, RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)),
        drawerContainerColor = ui.drawerBackground,
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    ) {
        val historyListState = rememberLazyListState()
        val locale = Locale.getDefault()
        val timeFormat = remember(locale) { SimpleDateFormat("MMM d, h:mm a", locale) }
        LaunchedEffect(historyListState) {
            snapshotFlow { historyListState.isScrollInProgress }
                .collect { scrolling -> if (scrolling) dismissKeyboard() }
        }
        LazyColumn(
            state = historyListState,
            modifier = Modifier.fillMaxWidth().fillMaxHeight()
                .statusBarsPadding().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "History",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = ui.drawerTitle
                    )
                    ProfileAvatar(
                        firstName = firstName,
                        lastName = lastName,
                        size = 40.dp,
                        fontSize = 14.sp,
                        modifier = Modifier.clickable {
                            dismissKeyboard()
                            onOpenAccount()
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))
            }
            stickyHeader {
                Box(Modifier.fillMaxWidth().background(ui.drawerBackground).padding(vertical = 8.dp)) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50)),
                        placeholder = {
                            Text(
                                text = "Search chats...",
                                color = ui.drawerMuted,
                                fontSize = 15.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = ui.drawerMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = ui.drawerSearchBg,
                            unfocusedContainerColor = ui.drawerSearchBg,
                            disabledContainerColor = ui.drawerSearchBg,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            cursorColor = HistoryPurple
                        )
                    )
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                DrawerAction("New chat", Icons.Filled.Add) {
                    dismissKeyboard()
                    onNewChat()
                }
                Spacer(Modifier.height(4.dp))
                DrawerAction("Images", Icons.Outlined.PhotoLibrary, filled = false) {
                    dismissKeyboard()
                    onMedia()
                }
                if (!statusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = statusMessage,
                        fontSize = 13.sp,
                        color = Color(0xFFD32F2F)
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = 6.dp),
                    color = ui.divider
                )
            }
            if (filteredSessions.isEmpty()) {
                item {
                    Text(
                        text = if (searchQuery.isBlank()) "No chats yet" else "No matching chats",
                        fontSize = 14.sp,
                        color = ui.drawerMuted,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                items(filteredSessions, key = { it.id }) { session ->
                    val selected = session.id == currentSessionId
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) ui.drawerSelectedBg else Color.Transparent)
                            .clickable {
                                dismissKeyboard()
                                onOpenSession(session.id)
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = session.title.ifBlank { "New chat" },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = ui.drawerTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (session.updatedAt > 0L) {
                            val timestamp = remember(session.updatedAt, timeFormat) {
                                timeFormat.format(Date(session.updatedAt))
                            }
                            Text(
                                text = timestamp,
                                fontSize = 12.sp,
                                color = ui.iconMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerAction(
    label: String,
    icon: ImageVector,
    filled: Boolean = true,
    onClick: () -> Unit
) {
    val ui = cherryUiColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(if (filled) ui.drawerNewChatBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = if (filled) 14.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (filled) HistoryPurple else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (filled) Color.White else ui.drawerMuted,
                modifier = Modifier.size(if (filled) 16.dp else 21.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = ui.drawerTitle
        )
    }
}
