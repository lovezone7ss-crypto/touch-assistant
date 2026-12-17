package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryEntity
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.PersonalityMode
import com.example.data.prefs.RegionalSpeechStyle
import com.example.i18n.LocalizedStrings
import com.example.ui.components.CosmicBackground
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ProGold
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite

@Composable
fun MemoryCenterScreen(
    strings: LocalizedStrings,
    memories: List<MemoryEntity>,
    isSignedIn: Boolean,
    exportJsonProvider: () -> String,
    onBack: () -> Unit,
    onSaveMemory: (MemoryEntity) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearAllMemories: () -> Unit = {}
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<MemoryCategory?>(null) }
    var editingMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteConfirmMemory by remember { mutableStateOf<MemoryEntity?>(null) }
    var showClearAllConfirm by remember { mutableStateOf(false) }

    val filtered = remember(memories, searchQuery, selectedCategory) {
        memories.filter { item ->
            val matchesCat = selectedCategory == null || item.category == selectedCategory!!.name
            val matchesQ = searchQuery.isBlank() ||
                item.title.contains(searchQuery, ignoreCase = true) ||
                item.content.contains(searchQuery, ignoreCase = true)
            matchesCat && matchesQ
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingMemory = null
                    showEditor = true
                },
                containerColor = NeonPurple,
                contentColor = TextWhite,
                modifier = Modifier.testTag("add_memory_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add memory")
            }
        }
    ) { innerPadding ->
        CosmicBackground(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Column(modifier = Modifier.fillMaxSize()) {
                SubScreenTopBar(
                    title = strings.memoryCenterTitle,
                    backDescription = strings.backLabel,
                    onBack = onBack,
                    actions = {
                        if (memories.isNotEmpty()) {
                            IconButton(
                                onClick = { showClearAllConfirm = true },
                                modifier = Modifier.testTag("clear_all_memories_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Clear all memories", tint = ErrorCrimson)
                            }
                        }
                        IconButton(
                            onClick = {
                                val json = exportJsonProvider()
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_SUBJECT, "Touch AI Memory Export")
                                    putExtra(Intent.EXTRA_TEXT, json)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Export Memory Center"))
                            },
                            modifier = Modifier.testTag("export_memory_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Export Memory JSON", tint = CyanGlow)
                        }
                    }
                )

                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = if (isSignedIn) "Local Room + Cloud Sync Ready • You control every item."
                        else "Stored locally on device • Sign in under Account to enable Cloud Sync.",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Filter memories") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("All") }
                        )
                        MemoryCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                text = strings.emptyMemory,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        }
                    }
                    items(filtered, key = { it.id }) { mem ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = SurfaceCardTop.copy(alpha = 0.88f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = MemoryCategory.entries.firstOrNull { it.name == mem.category }?.label ?: mem.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanGlow
                                    )
                                    Row {
                                        IconButton(onClick = { onSaveMemory(mem.copy(pinned = !mem.pinned)) }) {
                                            Icon(
                                                imageVector = if (mem.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                                contentDescription = "Pin memory",
                                                tint = if (mem.pinned) ProGold else TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(onClick = {
                                            editingMemory = mem
                                            showEditor = true
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = strings.editLabel, tint = TextWhite, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(
                                            onClick = { deleteConfirmMemory = mem },
                                            modifier = Modifier.testTag("delete_memory_${mem.id}")
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = strings.deleteLabel, tint = ErrorCrimson, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Text(mem.title, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                Spacer(Modifier.height(4.dp))
                                Text(mem.content, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        MemoryEditorDialog(
            initial = editingMemory,
            strings = strings,
            onDismiss = { showEditor = false },
            onSave = { saved ->
                onSaveMemory(saved)
                showEditor = false
            }
        )
    }

    deleteConfirmMemory?.let { mem ->
        AlertDialog(
            onDismissRequest = { deleteConfirmMemory = null },
            title = { Text("Delete Memory?") },
            text = { Text("Remove \"${mem.title}\" from Memory Center?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteMemory(mem.id)
                        deleteConfirmMemory = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                    modifier = Modifier.testTag("confirm_delete_memory_button")
                ) {
                    Text(strings.deleteLabel, color = TextWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmMemory = null }) { Text(strings.cancelAction) }
            }
        )
    }

    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text("Clear All Memories?") },
            text = { Text("This deletes all ${memories.size} Memory Center entries locally and from your synced cloud Memory Center.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllMemories()
                        showClearAllConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson),
                    modifier = Modifier.testTag("confirm_clear_all_memories_button")
                ) {
                    Text("Clear All", color = TextWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) { Text(strings.cancelAction) }
            }
        )
    }
}

@Composable
private fun MemoryEditorDialog(
    initial: MemoryEntity?,
    strings: LocalizedStrings,
    onDismiss: () -> Unit,
    onSave: (MemoryEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var content by remember { mutableStateOf(initial?.content ?: "") }
    var category by remember {
        mutableStateOf(
            MemoryCategory.entries.firstOrNull { it.name == initial?.category }
                ?: MemoryCategory.PERSONAL_FACT
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Memory" else "Edit Memory") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Memory Detail") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entity = (initial ?: MemoryEntity(
                        category = category.name,
                        title = title.trim().ifBlank { category.label },
                        content = content.trim()
                    )).copy(
                        category = category.name,
                        title = title.trim().ifBlank { category.label },
                        content = content.trim(),
                        updatedAt = System.currentTimeMillis()
                    )
                    onSave(entity)
                },
                enabled = content.isNotBlank()
            ) {
                Text(strings.saveLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelAction) }
        }
    )
}

@Composable
fun PersonalizationScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    onBack: () -> Unit,
    onSave: (String, String, PersonalityMode, RegionalSpeechStyle, String, Boolean) -> Unit
) {
    var preferredName by remember(settings.preferredName) { mutableStateOf(settings.preferredName) }
    var nickname by remember(settings.assistantNickname) { mutableStateOf(settings.assistantNickname) }
    var personality by remember(settings.personalityMode) { mutableStateOf(settings.personalityMode) }
    var regionalStyle by remember(settings.regionalStyle) { mutableStateOf(settings.regionalStyle) }
    var customInstructions by remember(settings.customInstructions) { mutableStateOf(settings.customInstructions) }
    var roleplayMode by remember(settings.roleplayTransparencyMode) { mutableStateOf(settings.roleplayTransparencyMode) }
    var savedBanner by remember { mutableStateOf(false) }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.personalizationTitle,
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                OutlinedTextField(
                    value = preferredName,
                    onValueChange = { preferredName = it },
                    label = { Text("Your Preferred Name (used in greeting & chat)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("preferred_name_input")
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("Assistant Nickname (saved in Memory)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Personality Mode", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PersonalityMode.entries.forEach { mode ->
                        FilterChip(
                            selected = personality == mode,
                            onClick = { personality = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Text("Regional Language & Bengali Speech Style", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RegionalSpeechStyle.entries.forEach { style ->
                        FilterChip(
                            selected = regionalStyle == style,
                            onClick = { regionalStyle = style },
                            label = { Text(style.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = customInstructions,
                    onValueChange = { customInstructions = it },
                    label = { Text("Custom Tone & Behavior Instructions") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCardTop.copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Expressive Roleplay Mode", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            Text(
                                "Allows creative persona style while always remaining transparent that it is Touch AI.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(checked = roleplayMode, onCheckedChange = { roleplayMode = it })
                    }
                }

                if (savedBanner) {
                    Text("Personalization saved to Memory Center!", style = MaterialTheme.typography.labelLarge, color = CyanGlow)
                }

                Button(
                    onClick = {
                        onSave(preferredName, nickname, personality, regionalStyle, customInstructions, roleplayMode)
                        savedBanner = true
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_personalization_button")
                ) {
                    Text(strings.saveLabel)
                }
            }
        }
    }
}
