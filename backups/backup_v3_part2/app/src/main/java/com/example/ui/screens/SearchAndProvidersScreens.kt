package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
                        label = { Text("Search Wikipedia & DuckDuckGo") },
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
                            border = androidx.compose.foundation.BorderStroke(1.dp, WarningAmber)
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
                            border = androidx.compose.foundation.BorderStroke(1.dp, ErrorCrimson)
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
                            border = androidx.compose.foundation.BorderStroke(1.dp, NeonPurple.copy(alpha = 0.55f)),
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
                            text = "Retrieved Live Sources",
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
                            border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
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
    onBack: () -> Unit,
    onSaveConfig: (ProviderSelectionMode, String, String, String, String) -> Unit,
    onTestCustom: (String, String, String) -> Unit
) {
    var selectedMode by remember(settings.providerMode) { mutableStateOf(settings.providerMode) }
    var customName by remember(settings.customProviderName) { mutableStateOf(settings.customProviderName) }
    var baseUrl by remember(settings.customProviderBaseUrl) { mutableStateOf(settings.customProviderBaseUrl) }
    var modelName by remember(settings.customProviderModel) { mutableStateOf(settings.customProviderModel) }
    var apiKey by remember(settings.customProviderApiKey) { mutableStateOf(settings.customProviderApiKey) }

    CosmicBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            SubScreenTopBar(
                title = strings.aiProvidersTitle,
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
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                                Text("Primary Cloud Engine: Firebase AI Logic", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            }
                            Text(
                                text = "Primary: gemini-4-hydrogen (25s timeout) -> Automatic Fallback: gemini-3.5-flash-lite (35s timeout). Secured via Firebase App Check (no client API key exposed).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                            Text(
                                text = "Network Status: ${if (isOnline) "Online" else "Offline (Local Engine active)"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOnline) SuccessGreen else WarningAmber
                            )
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Smart Provider Routing Mode", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            Spacer(Modifier.height(8.dp))
                            ProviderSelectionMode.entries.forEach { mode ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedMode = mode }
                                ) {
                                    RadioButton(
                                        selected = selectedMode == mode,
                                        onClick = { selectedMode = mode }
                                    )
                                    Text(mode.label, style = MaterialTheme.typography.bodyMedium, color = TextWhite)
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = SurfaceCardTop.copy(alpha = 0.88f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.SmartToy, contentDescription = null, tint = CyanGlow)
                                Text("Optional Custom / BYOK OpenAI-Compatible API", style = MaterialTheme.typography.titleMedium, color = TextWhite)
                            }
                            Text(
                                text = "Credentials are encrypted at rest using Android Keystore AES-256-GCM and never written to source code or logs.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            OutlinedTextField(
                                value = customName,
                                onValueChange = { customName = it },
                                label = { Text("Provider Display Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = baseUrl,
                                onValueChange = { baseUrl = it },
                                label = { Text("Base URL (e.g. https://api.openai.com/v1)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = modelName,
                                onValueChange = { modelName = it },
                                label = { Text("Model ID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = apiKey,
                                onValueChange = { apiKey = it },
                                label = { Text("API Key (stored encrypted in Keystore)") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (!providerTestStatus.isNullOrBlank()) {
                                Text(providerTestStatus, style = MaterialTheme.typography.labelSmall, color = CyanGlow)
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { onTestCustom(baseUrl, apiKey, modelName) },
                                    enabled = baseUrl.isNotBlank() && apiKey.isNotBlank(),
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Text("Test API")
                                }
                                Button(
                                    onClick = { onSaveConfig(selectedMode, customName, baseUrl, modelName, apiKey) },
                                    modifier = Modifier.weight(1f).height(48.dp).testTag("save_provider_button")
                                ) {
                                    Text(strings.saveLabel)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
