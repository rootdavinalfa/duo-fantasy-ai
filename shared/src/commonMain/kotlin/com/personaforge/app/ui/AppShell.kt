package com.personaforge.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.personaforge.core.AppConfig

data class ShellCampaign(
    val title: String,
    val companionName: String,
    val questIndex: Int,
    val questCount: Int,
)

/** Desktop sidebar or phone header + bottom bar around the pushed screen. */
@Composable
fun AppShell(
    config: AppConfig,
    campaign: ShellCampaign?,
    current: Screen,
    onNavigate: (Screen) -> Unit,
    onNewCampaign: () -> Unit,
    onBack: () -> Unit,
    content: @Composable (Screen) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.ground)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    false
                } else {
                    when (event.key) {
                        Key.Escape, Key.ButtonB -> {
                            if (current != Screen.Chronicle) onBack()
                            true
                        }
                        Key.DirectionDown, Key.DirectionRight -> {
                            focusManager.moveFocus(FocusDirection.Next)
                            true
                        }
                        Key.DirectionUp, Key.DirectionLeft -> {
                            focusManager.moveFocus(FocusDirection.Previous)
                            true
                        }
                        else -> false
                    }
                }
            },
    ) {
        if (maxWidth >= 900.dp) {
            Row(modifier = Modifier.fillMaxSize()) {
                Sidebar(config, campaign, current, onNavigate, onNewCampaign)
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().padding(24.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(modifier = Modifier.widthIn(max = 1230.dp).fillMaxWidth()) {
                        content(current)
                    }
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                PhoneHeader(campaign, onNavigate)
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content(current) }
                BottomBar(current, onNavigate, onNewCampaign)
            }
        }
    }
}

@Composable
private fun Sidebar(
    config: AppConfig,
    campaign: ShellCampaign?,
    current: Screen,
    onNavigate: (Screen) -> Unit,
    onNewCampaign: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(210.dp)
            .fillMaxHeight()
            .background(AppColors.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CampaignBlock(campaign)
        Button(onClick = onNewCampaign, modifier = Modifier.fillMaxWidth()) { Text("New campaign") }
        Text("Play", color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        NavItem("Chronicle", current == Screen.Chronicle) { onNavigate(Screen.Chronicle) }
        NavItem("Story", current == Screen.Stories) { onNavigate(Screen.Stories) }
        NavItem("Companions", current == Screen.Companions) { onNavigate(Screen.Companions) }
        Spacer(modifier = Modifier.weight(1f))
        Text("Configure", color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        NavItem("Engine", current == Screen.Engine) { onNavigate(Screen.Engine) }
        Text("${config.flavor.name.lowercase()} build", color = AppColors.faint, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun CampaignBlock(campaign: ShellCampaign?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppColors.raised, RoundedCornerShape(cardRadius))
            .border(1.dp, AppColors.rule, RoundedCornerShape(cardRadius))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(campaign?.title ?: "No campaign", style = MaterialTheme.typography.titleMedium, color = AppColors.text)
        if (campaign != null) {
            Text(campaign.companionName, color = AppColors.muted)
            Text(
                "Quest ${campaign.questIndex.coerceAtLeast(0) + 1} of ${campaign.questCount}",
                color = AppColors.faint,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun PhoneHeader(campaign: ShellCampaign?, onNavigate: (Screen) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppColors.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(campaign?.title ?: "No campaign", style = MaterialTheme.typography.titleMedium, color = AppColors.text)
            if (campaign != null) Text(campaign.companionName, color = AppColors.muted)
        }
        TextButton(onClick = { onNavigate(Screen.Character) }) { Text("Sheet", color = AppColors.accent) }
    }
}

@Composable
private fun BottomBar(current: Screen, onNavigate: (Screen) -> Unit, onNewCampaign: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppColors.surface)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        BarItem("Chronicle", current == Screen.Chronicle) { onNavigate(Screen.Chronicle) }
        BarItem("Story", current == Screen.Stories) { onNavigate(Screen.Stories) }
        BarItem("Companions", current == Screen.Companions) { onNavigate(Screen.Companions) }
        BarItem("New", false, onNewCampaign)
        BarItem("Engine", current == Screen.Engine) { onNavigate(Screen.Engine) }
    }
}

@Composable
private fun NavItem(label: String, selected: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = if (selected) AppColors.accent else AppColors.text)
    }
}

@Composable
private fun BarItem(label: String, selected: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick) {
        Text(label, color = if (selected) AppColors.accent else AppColors.muted)
    }
}
