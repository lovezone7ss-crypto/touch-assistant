package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyOff
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.AiProviderKind
import com.example.ai.AiProviderProfile
import com.example.ai.LocalModelAvailability
import com.example.ai.ProviderHealthRecord
import com.example.ai.ProviderValidationState
import com.example.data.prefs.AssistantSettings
import com.example.data.prefs.ProviderSelectionMode
import com.example.i18n.LocalizedStrings
import com.example.ui.SearchUiState
import com.example.ui.components.CosmicBackground
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ProGold
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber

@Composable
fun SearchOnlineScreen(
    strings: LocalizedStrings,
    searchState: SearchUiState,
    isOnline: Boolean,
    onBack: () -> Unit,
    onSearch: (String) -> Unit
) {
    val context = LocalContext.current
    var query by remember(searchState.query) { mutableStateOf(searchState.query) }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.searchOnline,
                backDescription = strings.backLabel,
                onBack = onBack
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
            ) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Search Wikipedia, DuckDuckGo & Live Weather") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_online_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onSearch(query) },
                        enabled = query.isNotBlank() && !searchState.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("search_online_button")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (searchState.isLoading) "Searching..." else strings.searchOnline)
                    }
                }

                if (!isOnline) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = WarningAmber.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, WarningAmber)
                        ) {
                            Text(
                                text = "Device is offline. Live web search requires an active internet connection.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = WarningAmber,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                if (searchState.errorMessage != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ErrorCrimson.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, ErrorCrimson)
                        ) {
                            Text(
                                text = searchState.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ErrorCrimson,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                if (searchState.isSummarizing || searchState.aiSummary.isNotBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = SurfaceCardTop.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = NeonPink, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "AI Generated Summary (from retrieved sources)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CyanGlow
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                if (searchState.isSummarizing && searchState.aiSummary.isBlank()) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                } else {
                                    Text(
                                        text = searchState.aiSummary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextWhite
                                    )
                                }
                            }
                        }
                    }
                }

                if (searchState.results.isNotEmpty()) {
                    item {
                        Text(
                            text = "Retrieved Live Sources (Verified URLs)",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricBlue,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(searchState.results) { item ->
                        Surface(
                            onClick = {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                                } catch (_: Exception) {
                                }
                            },
                            shape = RoundedCornerShape(18.dp),
                            color = SurfaceCardBottom,
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Public, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                        Text(item.source, style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                                    }
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open link", tint = TextMuted, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(item.title, style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                Spacer(Modifier.height(4.dp))
                                Text(item.snippet, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiProviderManagerScreen(
    strings: LocalizedStrings,
    settings: AssistantSettings,
    isOnline: Boolean,
    providerTestStatus: String?,
    validatingProviderId: String?,
    providerHealthMap: Map<String, ProviderHealthRecord>,
    localModelAvailability: LocalModelAvailability,
    onBack: () -> Unit,
    onUpdateRoutingFlags: (ProviderSelectionMode, Boolean, Boolean, Boolean) -> Unit,
    onAddCustomProvider: (String, AiProviderKind, String, String, String) -> Unit,
    onUpdateProviderDetails: (String, String, String, String, String) -> Unit,
    onValidateProvider: (String) -> Unit,
    onSetDefaultProvider: (String) -> Unit,
    onToggleProviderEnabled: (String, Boolean) -> Unit,
    onMoveProviderPriority: (String, Boolean) -> Unit,
    onRemoveCredentials: (String) -> Unit,
    onDeleteCustomProvider: (String) -> Unit,
    onRemoveLocalModel: () -> Unit,
    onOpenOnlineSearch: (() -> Unit)? = null
) {
    var editingProvider by remember { mutableStateOf<AiProviderProfile?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val sortedProviders = remember(settings.aiProviders) {
        settings.aiProviders.sortedBy { it.priorityOrder }
    }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.aiProvidersTitle,
                backDescription = strings.backLabel,
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("add_provider_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add AI Provider", tint = CyanGlow)
                    }
                }
            )

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 660.dp)
                    .fillMaxWidth()
                    .align(Alignment.CenterHorizontally)
                    .testTag("providers_lazy_list")
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("AI Brain Routing & Orchestration", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            Text(
                                text = "Network: ${if (isOnline) "Online" else "Offline (Local Utilities Active)"} • API keys stored AES-256 encrypted via Android Keystore.",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOnline) SuccessGreen else WarningAmber
                            )
                            ProviderSelectionMode.entries.forEach { mode ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onUpdateRoutingFlags(
                                                mode,
                                                settings.allowCrossProviderFallback,
                                                settings.costAwareRoutingEnabled,
                                                settings.localModelEnabled
                                            )
                                        }
                                ) {
                                    RadioButton(
                                        selected = settings.providerMode == mode,
                                        onClick = {
                                            onUpdateRoutingFlags(
                                                mode,
                                                settings.allowCrossProviderFallback,
                                                settings.costAwareRoutingEnabled,
                                                settings.localModelEnabled
                                            )
                                        }
                                    )
                                    Text(mode.label, style = MaterialTheme.typography.bodyMedium, color = TextWhite)
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Cross-Provider Fallback", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                                    Text("Try next enabled provider if primary fails or times out.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Switch(
                                    checked = settings.allowCrossProviderFallback,
                                    onCheckedChange = {
                                        onUpdateRoutingFlags(settings.providerMode, it, settings.costAwareRoutingEnabled, settings.localModelEnabled)
                                    },
                                    modifier = Modifier.testTag("fallback_toggle")
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Cost-Aware Smart Routing", style = MaterialTheme.typography.titleSmall, color = TextWhite)
                                    Text("Prefer lower-cost enabled providers for standard queries.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Switch(
                                    checked = settings.costAwareRoutingEnabled,
                                    onCheckedChange = {
                                        onUpdateRoutingFlags(settings.providerMode, settings.allowCrossProviderFallback, it, settings.localModelEnabled)
                                    },
                                    modifier = Modifier.testTag("cost_aware_toggle")
                                )
                            }
                        }
                    }
                }

                if (!providerTestStatus.isNullOrBlank()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SurfaceCardBottom,
                            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().testTag("provider_status_banner")
                        ) {
                            Text(
                                text = providerTestStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = CyanGlow,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Configured Providers (Fallback Order)", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                        OutlinedButton(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.height(48.dp).testTag("add_custom_provider_cta")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Provider")
                        }
                    }
                }

                itemsIndexed(sortedProviders, key = { _, p -> p.id }) { index, provider ->
                    val health = providerHealthMap[provider.id]
                    val isValidating = validatingProviderId == provider.id
                    val statusColor = when (provider.validationState) {
                        ProviderValidationState.VERIFIED -> SuccessGreen
                        ProviderValidationState.INVALID -> ErrorCrimson
                        ProviderValidationState.VALIDATING -> CyanGlow
                        ProviderValidationState.NOT_VALIDATED -> WarningAmber
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.9f),
                        border = BorderStroke(
                            1.dp,
                            if (provider.isDefault) ElectricBlue.copy(alpha = 0.8f) else BorderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("provider_card_${provider.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("#${index + 1} ${provider.displayName}", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                        if (provider.isDefault) {
                                            Icon(Icons.Default.Star, contentDescription = "Default", tint = ProGold, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Text(
                                        text = "${provider.kind.label} • ${provider.modelId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanGlow
                                    )
                                }
                                Switch(
                                    checked = provider.enabled,
                                    onCheckedChange = { onToggleProviderEnabled(provider.id, it) },
                                    modifier = Modifier.testTag("provider_toggle_${provider.id}")
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    imageVector = when (provider.validationState) {
                                        ProviderValidationState.VERIFIED -> Icons.Default.CheckCircle
                                        ProviderValidationState.INVALID -> Icons.Default.ErrorOutline
                                        else -> Icons.Default.Verified
                                    },
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "${provider.validationState.label}: ${provider.lastValidationMessage}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor
                                )
                            }

                            if (health != null) {
                                Text(
                                    text = "Health: ${health.lastStatus}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (health.healthy) SuccessGreen else ErrorCrimson
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                IconButton(
                                    onClick = { onMoveProviderPriority(provider.id, true) },
                                    enabled = index > 0
                                ) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move priority up", tint = TextWhite, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onMoveProviderPriority(provider.id, false) },
                                    enabled = index < sortedProviders.lastIndex
                                ) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move priority down", tint = TextWhite, modifier = Modifier.size(18.dp))
                                }
                                OutlinedButton(
                                    onClick = { editingProvider = provider },
                                    modifier = Modifier.height(48.dp).testTag("edit_provider_${provider.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (provider.apiKey.isBlank() && provider.requiresApiKey) "Add Key" else "Edit")
                                }
                                if (provider.requiresApiKey) {
                                    Button(
                                        onClick = { onValidateProvider(provider.id) },
                                        enabled = provider.apiKey.isNotBlank() && !isValidating,
                                        modifier = Modifier.height(48.dp).testTag("validate_provider_${provider.id}")
                                    ) {
                                        if (isValidating) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        } else {
                                            Text("Validate")
                                        }
                                    }
                                }
                                if (!provider.isDefault && (!provider.requiresApiKey || provider.apiKey.isNotBlank())) {
                                    OutlinedButton(
                                        onClick = { onSetDefaultProvider(provider.id) },
                                        modifier = Modifier.height(48.dp).testTag("default_provider_${provider.id}")
                                    ) {
                                        Text("Default")
                                    }
                                }
                                if (provider.requiresApiKey && provider.apiKey.isNotBlank()) {
                                    IconButton(
                                        onClick = { onRemoveCredentials(provider.id) },
                                        modifier = Modifier.testTag("clear_key_${provider.id}")
                                    ) {
                                        Icon(Icons.Default.KeyOff, contentDescription = "Remove key", tint = WarningAmber, modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (provider.id.startsWith("custom_")) {
                                    IconButton(
                                        onClick = { onDeleteCustomProvider(provider.id) },
                                        modifier = Modifier.testTag("delete_provider_${provider.id}")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete provider", tint = ErrorCrimson, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Offline Intelligence & Local Model Hardware Check Card
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("local_model_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Memory, contentDescription = null, tint = CyanGlow)
                                Text("Offline Intelligence & Optional Local Model", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            }
                            Text(
                                text = "Free Storage: ${localModelAvailability.freeStorageMb} MB • Total RAM: ${localModelAvailability.totalRamMb} MB • Min Safe Hardware: ${if (localModelAvailability.meetsMinimumHardware) "OK" else "Limited"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricBlue
                            )
                            Text(
                                text = "Install Status: ${if (localModelAvailability.installedModelFileName != null) "Installed (${localModelAvailability.installedModelFileName}, ${localModelAvailability.installedModelSizeMb} MB)" else "Not installed (Optional)"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (localModelAvailability.installedModelFileName != null) SuccessGreen else WarningAmber
                            )
                            Text(
                                text = localModelAvailability.honestStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Enable Optional Local Model (when installed)", style = MaterialTheme.typography.bodyMedium, color = TextWhite, modifier = Modifier.weight(1f))
                                Switch(
                                    checked = settings.localModelEnabled,
                                    enabled = localModelAvailability.installedModelFileName != null && localModelAvailability.meetsMinimumHardware,
                                    onCheckedChange = {
                                        onUpdateRoutingFlags(
                                            settings.providerMode,
                                            settings.allowCrossProviderFallback,
                                            settings.costAwareRoutingEnabled,
                                            it
                                        )
                                    },
                                    modifier = Modifier.testTag("local_model_toggle")
                                )
                            }
                            if (localModelAvailability.installedModelFileName != null) {
                                OutlinedButton(
                                    onClick = onRemoveLocalModel,
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("remove_local_model_button")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = ErrorCrimson)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Remove Local Model (${localModelAvailability.installedModelFileName})")
                                }
                            }
                        }
                    }
                }

                if (onOpenOnlineSearch != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = SurfaceCardTop.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Public, contentDescription = null, tint = ElectricBlue)
                                    Text("Authorized Online Search Providers", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                                }
                                Text(
                                    text = "Live queries route to Wikipedia, DuckDuckGo Instant Answer, and Open-Meteo weather when online, returning verified URLs.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                                OutlinedButton(
                                    onClick = onOpenOnlineSearch,
                                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("providers_open_search_button")
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.searchOnline)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingProvider?.let { target ->
        EditProviderDialog(
            provider = target,
            strings = strings,
            onDismiss = { editingProvider = null },
            onSave = { name, url, model, key ->
                onUpdateProviderDetails(target.id, name, url, model, key)
                editingProvider = null
            }
        )
    }

    if (showAddDialog) {
        AddCustomProviderDialog(
            strings = strings,
            onDismiss = { showAddDialog = false },
            onAdd = { name, kind, url, model, key ->
                onAddCustomProvider(name, kind, url, model, key)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun EditProviderDialog(
    provider: AiProviderProfile,
    strings: LocalizedStrings,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(provider.displayName) }
    var baseUrl by remember { mutableStateOf(provider.baseUrl) }
    var modelId by remember { mutableStateOf(provider.modelId) }
    var apiKey by remember { mutableStateOf(provider.apiKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure ${provider.displayName}") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()).imePadding()
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (provider.requiresApiKey) {
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modelId,
                        onValueChange = { modelId = it },
                        label = { Text("Model ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key (Encrypted with Keystore)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_provider_key_input")
                    )
                } else {
                    Text(
                        "Firebase AI Logic uses App Check and does not require a manual API key.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, baseUrl, modelId, apiKey) },
                modifier = Modifier.testTag("save_provider_dialog_button")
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
private fun AddCustomProviderDialog(
    strings: LocalizedStrings,
    onDismiss: () -> Unit,
    onAdd: (String, AiProviderKind, String, String, String) -> Unit
) {
    var selectedKind by remember { mutableStateOf(AiProviderKind.OPENAI_COMPATIBLE) }
    var name by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf("https://api.openai.com/v1") }
    var modelId by remember { mutableStateOf("gpt-4o-mini") }
    var apiKey by remember { mutableStateOf("") }

    val customKinds = listOf(
        AiProviderKind.OPENAI_COMPATIBLE,
        AiProviderKind.ANTHROPIC_COMPATIBLE,
        AiProviderKind.GEMINI_API_BYOK
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add AI Provider") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState()).imePadding()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    customKinds.forEach { k ->
                        FilterChip(
                            selected = selectedKind == k,
                            onClick = {
                                selectedKind = k
                                when (k) {
                                    AiProviderKind.OPENAI_COMPATIBLE -> {
                                        baseUrl = "https://api.openai.com/v1"
                                        modelId = "gpt-4o-mini"
                                    }
                                    AiProviderKind.ANTHROPIC_COMPATIBLE -> {
                                        baseUrl = "https://api.anthropic.com/v1"
                                        modelId = "claude-3-5-haiku-latest"
                                    }
                                    AiProviderKind.GEMINI_API_BYOK -> {
                                        baseUrl = "https://generativelanguage.googleapis.com/v1beta"
                                        modelId = "gemini-2.5-flash"
                                    }
                                    else -> Unit
                                }
                            },
                            label = { Text(k.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Provider Name (e.g. Groq / OpenRouter)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_provider_name_input")
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Endpoint Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("Model ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_provider_key_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, selectedKind, baseUrl, modelId, apiKey) },
                enabled = baseUrl.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_provider_button")
            ) {
                Text(strings.saveLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelAction) }
        }
    )
}
