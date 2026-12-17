package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SavedBookEntity
import com.example.data.local.SavedBookEntryEntity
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
import kotlinx.coroutines.flow.Flow

@Composable
fun SavedBooksScreen(
    strings: LocalizedStrings,
    books: List<SavedBookEntity>,
    observeBookEntries: (String) -> Flow<List<SavedBookEntryEntity>>,
    onCreateBook: (String, String) -> Unit,
    onUpdateBook: (SavedBookEntity, String, String) -> Unit,
    onDeleteBook: (String) -> Unit,
    onSaveEntry: (bookId: String, title: String, content: String, entryType: String, existingId: String?) -> Unit,
    onDeleteEntry: (bookId: String, entryId: String) -> Unit,
    onRunSavedCommand: (String) -> Unit,
    onOpenMemoryCenter: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newBookName by remember { mutableStateOf("") }
    var newBookDescription by remember { mutableStateOf("") }
    var editingBook by remember { mutableStateOf<SavedBookEntity?>(null) }
    var deleteConfirmBook by remember { mutableStateOf<SavedBookEntity?>(null) }
    var openedBookId by remember { mutableStateOf<String?>(null) }

    val openedBook = remember(books, openedBookId) {
        openedBookId?.let { id -> books.firstOrNull { it.id == id } }
    }

    if (openedBook != null) {
        SavedBookDetailView(
            book = openedBook,
            strings = strings,
            entriesFlow = remember(openedBook.id) { observeBookEntries(openedBook.id) },
            onBack = { openedBookId = null },
            onEditBook = { editingBook = openedBook },
            onSaveEntry = { title, content, type, existingId ->
                onSaveEntry(openedBook.id, title, content, type, existingId)
            },
            onDeleteEntry = { entryId -> onDeleteEntry(openedBook.id, entryId) },
            onRunCommand = onRunSavedCommand
        )
    } else {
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
                        Spacer(Modifier.height(8.dp))
                        // Optional user-triggered templates — never auto-created!
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            listOf("Work", "Personal", "Important Commands", "Notes").forEach { suggestion ->
                                if (books.none { it.name.equals(suggestion, ignoreCase = true) }) {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            newBookName = suggestion
                                            newBookDescription = ""
                                            showCreateDialog = true
                                        },
                                        label = { Text("+ $suggestion") }
                                    )
                                }
                            }
                        }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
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
                                onClick = { openedBookId = book.id },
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
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                        onClick = { editingBook = book },
                                        modifier = Modifier.testTag("edit_book_${book.id}")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = strings.editLabel, tint = TextWhite)
                                    }
                                    IconButton(
                                        onClick = { deleteConfirmBook = book },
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
                        label = { Text("Book Name (e.g. Work or Study Notes)") },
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

    editingBook?.let { bookToEdit ->
        var editName by remember(bookToEdit.id) { mutableStateOf(bookToEdit.name) }
        var editDesc by remember(bookToEdit.id) { mutableStateOf(bookToEdit.description) }
        AlertDialog(
            onDismissRequest = { editingBook = null },
            title = { Text("Edit Saved Book") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.imePadding()) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Book Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_book_name_input")
                    )
                    OutlinedTextField(
                        value = editDesc,
                        onValueChange = { editDesc = it },
                        label = { Text("Description") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateBook(bookToEdit, editName, editDesc)
                        editingBook = null
                    },
                    enabled = editName.isNotBlank(),
                    modifier = Modifier.testTag("confirm_edit_book_button")
                ) {
                    Text(strings.saveLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingBook = null }) { Text(strings.cancelAction) }
            }
        )
    }

    deleteConfirmBook?.let { bookToDelete ->
        AlertDialog(
            onDismissRequest = { deleteConfirmBook = null },
            title = { Text("Delete Saved Book?") },
            text = {
                Text("Delete \"${bookToDelete.name}\" and all entries inside it? This cannot be undone.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (openedBookId == bookToDelete.id) openedBookId = null
                        onDeleteBook(bookToDelete.id)
                        deleteConfirmBook = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                    modifier = Modifier.testTag("confirm_delete_book_button")
                ) {
                    Text(strings.deleteLabel, color = TextWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmBook = null }) { Text(strings.cancelAction) }
            }
        )
    }
}

@Composable
private fun SavedBookDetailView(
    book: SavedBookEntity,
    strings: LocalizedStrings,
    entriesFlow: Flow<List<SavedBookEntryEntity>>,
    onBack: () -> Unit,
    onEditBook: () -> Unit,
    onSaveEntry: (title: String, content: String, entryType: String, existingId: String?) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onRunCommand: (String) -> Unit
) {
    BackHandler { onBack() }

    val entries by entriesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var searchQuery by remember { mutableStateOf("") }
    var filterType by remember { mutableStateOf("ALL") } // ALL, NOTE, COMMAND
    var showEntryDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<SavedBookEntryEntity?>(null) }
    var deleteConfirmEntry by remember { mutableStateOf<SavedBookEntryEntity?>(null) }

    val filteredEntries = remember(entries, searchQuery, filterType) {
        entries.filter { e ->
            val matchesType = filterType == "ALL" || e.entryType == filterType
            val matchesQ = searchQuery.isBlank() ||
                e.title.contains(searchQuery, ignoreCase = true) ||
                e.content.contains(searchQuery, ignoreCase = true)
            matchesType && matchesQ
        }
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                SubScreenTopBar(
                    title = book.name,
                    backDescription = strings.backLabel,
                    onBack = onBack,
                    actions = {
                        IconButton(onClick = onEditBook, modifier = Modifier.testTag("detail_edit_book_button")) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit book", tint = TextWhite)
                        }
                    }
                )

                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (book.description.isNotBlank()) {
                        Text(book.description, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    }
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted) },
                        label = { Text("Search inside ${book.name}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("book_entries_search_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("ALL" to "All", "NOTE" to "Notes", "COMMAND" to "Commands").forEach { (key, label) ->
                            FilterChip(
                                selected = filterType == key,
                                onClick = { filterType = key },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                ) {
                    if (filteredEntries.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = SurfaceCardTop.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, BorderSubtle),
                                modifier = Modifier.fillMaxWidth().testTag("book_entries_empty_state")
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Description, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(36.dp))
                                    Text(
                                        text = if (entries.isEmpty()) "No notes or commands inside \"${book.name}\" yet." else "No matching entries in this book.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextMuted
                                    )
                                    Button(
                                        onClick = {
                                            editingEntry = null
                                            showEntryDialog = true
                                        },
                                        modifier = Modifier.height(48.dp).testTag("empty_add_entry_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add Note or Command")
                                    }
                                }
                            }
                        }
                    }

                    items(filteredEntries, key = { it.id }) { entry ->
                        val isCommand = entry.entryType == "COMMAND"
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SurfaceCardTop.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, if (isCommand) NeonPurple.copy(alpha = 0.45f) else BorderSubtle),
                            modifier = Modifier.fillMaxWidth().testTag("book_entry_card_${entry.id}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            imageVector = if (isCommand) Icons.Default.Bolt else Icons.Default.Description,
                                            contentDescription = null,
                                            tint = if (isCommand) CyanGlow else ElectricBlue,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (isCommand) "SAVED COMMAND" else "NOTE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isCommand) CyanGlow else ElectricBlue
                                        )
                                    }
                                    Row {
                                        if (isCommand) {
                                            IconButton(
                                                onClick = { onRunCommand(entry.content) },
                                                modifier = Modifier.testTag("run_entry_${entry.id}")
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = "Run command", tint = ElectricBlue)
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                editingEntry = entry
                                                showEntryDialog = true
                                            },
                                            modifier = Modifier.testTag("edit_entry_${entry.id}")
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = strings.editLabel, tint = TextWhite, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { deleteConfirmEntry = entry },
                                            modifier = Modifier.testTag("delete_entry_${entry.id}")
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = strings.deleteLabel, tint = ErrorCrimson, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Text(entry.title, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                Text(entry.content, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                            }
                        }
                    }
                }
            }

            FloatingActionButton(
                onClick = {
                    editingEntry = null
                    showEntryDialog = true
                },
                containerColor = CyanGlow,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .navigationBarsPadding()
                    .testTag("add_book_entry_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add entry", tint = SurfaceCardBottom)
            }
        }
    }

    if (showEntryDialog) {
        var entryTitle by remember(editingEntry?.id) { mutableStateOf(editingEntry?.title ?: "") }
        var entryContent by remember(editingEntry?.id) { mutableStateOf(editingEntry?.content ?: "") }
        var entryType by remember(editingEntry?.id) { mutableStateOf(editingEntry?.entryType ?: "NOTE") }

        AlertDialog(
            onDismissRequest = { showEntryDialog = false },
            title = { Text(if (editingEntry == null) "Add to ${book.name}" else "Edit Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.imePadding()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = entryType == "NOTE",
                            onClick = { entryType = "NOTE" },
                            label = { Text("Note") }
                        )
                        FilterChip(
                            selected = entryType == "COMMAND",
                            onClick = { entryType = "COMMAND" },
                            label = { Text("Command") }
                        )
                    }
                    OutlinedTextField(
                        value = entryTitle,
                        onValueChange = { entryTitle = it },
                        label = { Text("Title (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("entry_title_input")
                    )
                    OutlinedTextField(
                        value = entryContent,
                        onValueChange = { entryContent = it },
                        label = { Text(if (entryType == "COMMAND") "Command or Prompt" else "Note Content") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("entry_content_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveEntry(entryTitle, entryContent, entryType, editingEntry?.id)
                        showEntryDialog = false
                    },
                    enabled = entryContent.isNotBlank(),
                    modifier = Modifier.testTag("confirm_save_entry_button")
                ) {
                    Text(strings.saveLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEntryDialog = false }) { Text(strings.cancelAction) }
            }
        )
    }

    deleteConfirmEntry?.let { entryToDelete ->
        AlertDialog(
            onDismissRequest = { deleteConfirmEntry = null },
            title = { Text("Delete Entry?") },
            text = { Text("Delete \"${entryToDelete.title}\" from ${book.name}?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(entryToDelete.id)
                        deleteConfirmEntry = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                    modifier = Modifier.testTag("confirm_delete_entry_button")
                ) {
                    Text(strings.deleteLabel, color = TextWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmEntry = null }) { Text(strings.cancelAction) }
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
    onUpdateNotifications: (Boolean) -> Unit,
    onOpenNotificationBriefing: (() -> Unit)? = null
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
                                    text = "Show status notifications while active tasks, background listening, or planner reminders run.",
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

                if (onOpenNotificationBriefing != null) {
                    Button(
                        onClick = onOpenNotificationBriefing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_notification_briefing_button")
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Notification Briefing & App Exclusions")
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
