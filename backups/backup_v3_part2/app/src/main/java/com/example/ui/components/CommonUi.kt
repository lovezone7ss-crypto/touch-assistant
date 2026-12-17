package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicNone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.LocalizedStrings
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.BottomNavBg
import com.example.ui.theme.CosmicBlack
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricIndigo
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceCardBottom
import com.example.ui.theme.SurfaceCardTop
import com.example.ui.theme.SurfaceInput
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSubtle
import com.example.ui.theme.TextWhite
import com.example.ui.theme.WarningAmber

@Composable
fun TouchAiTopBar(
    strings: LocalizedStrings,
    isOnline: Boolean = true,
    isMicActive: Boolean = false,
    isWakeStandby: Boolean = false,
    isSignedIn: Boolean = false,
    onMenuClick: () -> Unit,
    onAccountClick: () -> Unit,
    onProClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = onMenuClick,
            modifier = Modifier.testTag("menu_button")
        ) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = strings.menuTitle,
                tint = TextWhite,
                modifier = Modifier.size(24.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f)
        ) {
            val brandText = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        brush = Brush.horizontalGradient(listOf(ElectricBlue, CyanGlow, NeonPurple)),
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append(strings.appTitlePrefix)
                }
            }
            Text(
                text = brandText,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (onProClick != null) Modifier.clickable(onClick = onProClick) else Modifier
            )
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Service / Connectivity pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isOnline) SuccessGreen else WarningAmber)
                    )
                    Text(
                        text = if (isOnline) strings.onlineLabel else strings.offlineLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOnline) SuccessGreen else WarningAmber,
                        maxLines = 1
                    )
                }
                Text("•", style = MaterialTheme.typography.labelSmall, color = TextSubtle)
                // Microphone state indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.testTag("top_mic_indicator")
                ) {
                    Icon(
                        imageVector = if (isMicActive) Icons.Default.Mic else Icons.Default.MicNone,
                        contentDescription = if (isMicActive) strings.micActiveLabel else strings.micStandbyLabel,
                        tint = when {
                            isMicActive -> CyanGlow
                            isWakeStandby -> SuccessGreen
                            else -> TextMuted
                        },
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = when {
                            isMicActive -> strings.micActiveLabel
                            isWakeStandby -> strings.statusBackgroundListening
                            else -> strings.micStandbyLabel
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            isMicActive -> CyanGlow
                            isWakeStandby -> SuccessGreen
                            else -> TextMuted
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        IconButton(
            onClick = onAccountClick,
            modifier = Modifier.testTag("account_shortcut_button")
        ) {
            Icon(
                imageVector = Icons.Default.AccountCircle,
                contentDescription = strings.accountTitle,
                tint = if (isSignedIn) CyanGlow else TextWhite,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
fun SubScreenTopBar(
    title: String,
    backDescription: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = backDescription,
                tint = TextWhite
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
        )
        actions()
    }
}

@Composable
fun TouchAiPillActionButton(
    label: String,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = ""
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        modifier = modifier
            .height(54.dp)
            .shadow(8.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black, spotColor = ElectricBlue.copy(alpha = 0.22f))
            .background(
                brush = Brush.linearGradient(listOf(SurfaceCardTop.copy(alpha = 0.92f), SurfaceCardBottom.copy(alpha = 0.98f))),
                shape = RoundedCornerShape(24.dp)
            )
            .border(1.dp, BorderSubtle, RoundedCornerShape(24.dp))
            .let { if (testTag.isNotBlank()) it.testTag(testTag) else it }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun NeonPromptInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    isListening: Boolean,
    isOperationActive: Boolean = false,
    onSendClick: () -> Unit,
    onMicClick: () -> Unit,
    onStopClick: (() -> Unit)? = null,
    sendDescription: String,
    micDescription: String,
    stopDescription: String = "Stop",
    modifier: Modifier = Modifier
) {
    val borderBrush = Brush.horizontalGradient(listOf(ElectricBlue, CyanGlow, NeonPurple))
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(34.dp), spotColor = ElectricBlue.copy(alpha = 0.32f))
            .background(SurfaceInput, RoundedCornerShape(34.dp))
            .border(1.5.dp, borderBrush, RoundedCornerShape(34.dp))
            .padding(start = 16.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = ElectricBlue,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = InterFontFamily,
                        fontSize = 15.sp,
                        color = TextWhite
                    ),
                    cursorBrush = SolidColor(ElectricBlue),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (value.isNotBlank()) onSendClick()
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("prompt_input")
                )
            }
            if (isOperationActive && onStopClick != null) {
                IconButton(
                    onClick = onStopClick,
                    modifier = Modifier.testTag("home_stop_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = stopDescription,
                        tint = ErrorCrimson,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            if (value.isNotBlank()) {
                IconButton(
                    onClick = onSendClick,
                    modifier = Modifier.testTag("send_prompt_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = sendDescription,
                        tint = CyanGlow,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMicClick)
                    .testTag("mic_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(
                            if (isListening) Brush.linearGradient(listOf(ErrorCrimson, WarningAmber))
                            else Brush.linearGradient(listOf(ElectricBlue, ElectricIndigo, NeonPurple))
                        )
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = micDescription,
                        tint = TextWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

enum class BottomNavTab {
    HOME, SAVED_BOOKS, AUTOMATIONS, SETTINGS
}

@Composable
fun TouchAiBottomNavBar(
    selectedTab: BottomNavTab,
    strings: LocalizedStrings,
    onSelectTab: (BottomNavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = BottomNavBg,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(BorderSubtle)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    label = strings.navHome,
                    selected = selectedTab == BottomNavTab.HOME,
                    selectedIcon = Icons.Filled.Home,
                    unselectedIcon = Icons.Outlined.Home,
                    testTag = "nav_home",
                    onClick = { onSelectTab(BottomNavTab.HOME) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    label = strings.navSavedBooks,
                    selected = selectedTab == BottomNavTab.SAVED_BOOKS,
                    selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
                    unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
                    testTag = "nav_saved_books",
                    onClick = { onSelectTab(BottomNavTab.SAVED_BOOKS) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    label = strings.navAutomations,
                    selected = selectedTab == BottomNavTab.AUTOMATIONS,
                    selectedIcon = Icons.Filled.Bolt,
                    unselectedIcon = Icons.Outlined.Bolt,
                    testTag = "nav_automations",
                    onClick = { onSelectTab(BottomNavTab.AUTOMATIONS) },
                    modifier = Modifier.weight(1f)
                )
                BottomNavItem(
                    label = strings.navSettings,
                    selected = selectedTab == BottomNavTab.SETTINGS,
                    selectedIcon = Icons.Filled.Settings,
                    unselectedIcon = Icons.Outlined.Settings,
                    testTag = "nav_settings",
                    onClick = { onSelectTab(BottomNavTab.SETTINGS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    selected: Boolean,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = if (selected) ElectricBlue else TextMuted,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) CyanGlow else TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    if (selected) Brush.horizontalGradient(listOf(ElectricBlue, CyanGlow))
                    else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                )
        )
    }
}

@Composable
fun ActiveAutomationBanner(
    text: String,
    stopLabel: String,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = WarningAmber.copy(alpha = 0.16f),
        border = androidx.compose.foundation.BorderStroke(1.dp, WarningAmber.copy(alpha = 0.7f)),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = WarningAmber,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            Surface(
                onClick = onStop,
                color = ErrorCrimson,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("stop_automation_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = stopLabel, tint = TextWhite, modifier = Modifier.size(16.dp))
                    Text(stopLabel, style = MaterialTheme.typography.labelLarge, color = TextWhite)
                }
            }
        }
    }
}

@Composable
fun CosmicBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.background(
            Brush.radialGradient(
                colors = listOf(
                    DeepNavy,
                    CosmicBlack
                ),
                radius = 1200f
            )
        )
    ) {
        content()
    }
}
