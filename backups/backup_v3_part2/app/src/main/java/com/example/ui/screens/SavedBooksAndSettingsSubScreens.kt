package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SavedBookEntity
import com.example.data.prefs.AssistantSettings
import com.example.device.DeviceControlManager
import com.example.i18n.LocalizedStrings
import com.example.ui.components.CosmicBackground
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite

@Composable
fun SavedBooksScreen(
    strings: LocalizedStrings,
    books: List<SavedBookEntity>,
    onCreateBook: (String, String) -> Unit,
    onDeleteBook: (String) -> Unit,
    onOpenMemoryCenter: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newBookName by remember { mutableStateOf("") }
    var newBookDescription by remember { mutableStateOf("") }
    var selectedBook by remember { mutableStateOf<SavedBookEntity?>(null) }

    val filtered = remember(books, searchQuery) {
        books.filter {
            searchQuery.isBlank() ||
                it.name.contains(searchQuery, ignoreCase = true) ||
                it.description.contains(searchQuery, ignoreCase = true)
        }
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.navSavedBooks,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "User-named collections • Chats are never auto-saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = onOpenMemoryCenter,
                            modifier = Modifier.testTag("saved_books_memory_button")
                        ) {
                            Icon(Icons.Default.Memory, contentDescription = strings.memoryCenterTitle, tint = CyanGlow)
                        }
                        IconButton(
                            onClick = { showCreateDialog = true },
                            modifier = Modifier.testTag("create_book_top_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = strings.savedBooksCreateLabel, tint = ElectricBlue)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 16.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted) },
                        label = { Text(strings.savedBooksSearchHint) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("saved_books_search_input")
                    )
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = SurfaceCardTop.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, BorderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("saved_books_empty_state")
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = ElectricBlue,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Text(
                                        text = if (books.isEmpty()) strings.savedBooksEmptyTitle else "No matching books found.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                    Button(
                                        onClick = { showCreateDialog = true },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("empty_create_book_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(strings.savedBooksCreateLabel)
                                    }
                                }
                            }
                        }
                    }

                    items(filtered, key = { it.id }) { book ->
                        Surface(
                            onClick = { selectedBook = book },
                            shape = RoundedCornerShape(20.dp),
                            color = SurfaceCardTop.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("saved_book_card_${book.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(ElectricBlue.copy(alpha = 0.16f))
                                ) {
                                    Icon(Icons.Default.FolderOpen, contentDescription = null, tint = CyanGlow)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = book.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (book.description.isNotBlank()) {
                                        Text(
                                            text = book.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "${book.entryCount} saved items",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanGlow
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteBook(book.id) },
                                    modifier = Modifier.testTag("delete_book_${book.id}")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = strings.deleteLabel, tint = ErrorCrimson)
                                }
                            }
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = ElectricBlue,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("create_book_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.savedBooksCreateLabel, tint = SurfaceCardBottom)
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.savedBooksCreateLabel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.imePadding()) {
                    OutlinedTextField(
                        value = newBookName,
                        onValueChange = { newBookName = it },
                        label = { Text("Book Name (e.g. Study Notes)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("book_name_input")
                    )
                    OutlinedTextField(
                        value = newBookDescription,
                        onValueChange = { newBookDescription = it },
                        label = { Text("Description (Optional)") },
                        maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("book_description_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateBook(newBookName, newBookDescription)
                        newBookName = ""
                        newBookDescription = ""
                        showCreateDialog = false
                    },
                    enabled = newBookName.isNotBlank(),
                    modifier = Modifier.testTag("confirm_create_book_button")
                ) {
                    Text(strings.saveLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }

    selectedBook?.let { book ->
        AlertDialog(
            onDismissRequest = { selectedBook = null },
            title = { Text(book.name) },
            text = {
                Text(
                    text = if (book.description.isBlank()) "Book created locally. Content saving inside books arrives in the next Saved Books expansion."
                    else "${book.description}\n\n${book.entryCount} saved items.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { selectedBook = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
fun NotificationsSettingsScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    deviceManager: DeviceControlManager,
    onBack: () -> Unit,
    onUpdateNotifications: (Boolean) -> Unit
) {
    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.notificationsSettingsTitle,
                backDescription = strings.backLabel,
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = ElectricBlue)
                            Column {
                                Text("Assistant Status & Alerts", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                Text(
                                    text = "Show status notifications while active tasks or voice sessions run.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                        }
                        Switch(
                            checked = settings.notificationsEnabled,
                            onCheckedChange = onUpdateNotifications,
                            modifier = Modifier.testTag("notifications_toggle")
                        )
                    }
                }

                OutlinedButton(
                    onClick = { deviceManager.openNotificationSettings() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_os_notification_settings")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Android Notification Settings")
                }
            }
        }
    }
}

@Composable
fun AppearanceSettingsScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    onBack: () -> Unit,
    onUpdateAppearance: (Boolean, Boolean) -> Unit,
    onSelectShortcut: (String) -> Unit,
    onOpenLanguageSettings: () -> Unit
) {
    val shortcutOptions = listOf("DIALER", "CAMERA", "SEARCH", "VOICE")

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.appearanceSettingsTitle,
                backDescription = strings.backLabel,
                onBack = onBack
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Palette, contentDescription = null, tint = CyanGlow)
                            Text("Visual Motion & Density", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reduce Motion", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                                Text("Keep animations subtle for battery & visual comfort.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                            Switch(
                                checked = settings.reduceMotion,
                                onCheckedChange = { onUpdateAppearance(it, settings.compactDashboard) },
                                modifier = Modifier.testTag("reduce_motion_toggle")
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Compact Home Dashboard", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                                Text("Show smaller orb spacing to fit more cards above the fold.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            }
                            Switch(
                                checked = settings.compactDashboard,
                                onCheckedChange = { onUpdateAppearance(settings.reduceMotion, it) },
                                modifier = Modifier.testTag("compact_dashboard_toggle")
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceCardTop.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Configurable Home Shortcut", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                        Text("Choose the 6th quick-action shortcut on your Home screen.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            shortcutOptions.forEach { opt ->
                                FilterChip(
                                    selected = settings.customShortcutType == opt,
                                    onClick = { onSelectShortcut(opt) },
                                    label = { Text(opt.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenLanguageSettings,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Language, contentDescription = null, tint = NeonPurple)
                    Spacer(Modifier.width(8.dp))
                    Text("${strings.languageSettingsTitle} (${settings.appLanguage.nativeName})")
                }
            }
        }
    }
}
