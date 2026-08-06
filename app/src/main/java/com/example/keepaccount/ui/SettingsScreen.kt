package com.example.keepaccount.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ImportExport
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.keepaccount.R

@Composable
internal fun SettingsPage(
    onOpenAppPreferences: () -> Unit,
    onOpenBeautyPage: () -> Unit,
    onOpenLanguagePage: () -> Unit,
    onOpenChangePhonePage: () -> Unit,
    onOpenCategoryManagement: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenDataTransfer: () -> Unit,
    onOpenOfflineOcr: () -> Unit,
    onPlayFireworks: (FireworksEffect) -> Unit,
    onLaunchRocket: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.tab_settings),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF17191C),
        )
        Spacer(modifier = Modifier.height(28.dp))
        SettingsSection(title = stringResource(R.string.settings_section_personalize)) {
            SettingsListItem(
                icon = SettingsIconType.Preferences,
                title = stringResource(R.string.settings_preferences_title),
                subtitle = stringResource(R.string.settings_preferences_subtitle),
                onClick = onOpenAppPreferences,
            )
            SettingsDivider()
            SettingsListItem(
                icon = SettingsIconType.Beauty,
                title = stringResource(R.string.beauty_title),
                subtitle = stringResource(R.string.settings_beauty_subtitle),
                onClick = onOpenBeautyPage,
            )
            SettingsDivider()
            SettingsListItem(
                icon = SettingsIconType.Language,
                title = stringResource(R.string.language_title),
                subtitle = stringResource(R.string.settings_language_subtitle),
                onClick = onOpenLanguagePage,
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        SettingsSection(title = stringResource(R.string.settings_section_transfer)) {
            SettingsListItem(
                icon = SettingsIconType.Transfer,
                title = stringResource(R.string.change_phone_title),
                subtitle = stringResource(R.string.settings_change_phone_subtitle),
                onClick = onOpenChangePhonePage,
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        SettingsSection(title = stringResource(R.string.settings_tools_section)) {
            SettingsListItem(
                icon = SettingsIconType.Category,
                title = stringResource(R.string.settings_categories_title),
                subtitle = stringResource(R.string.settings_categories_subtitle),
                onClick = onOpenCategoryManagement,
            )
            SettingsDivider()
            SettingsListItem(
                icon = SettingsIconType.Template,
                title = stringResource(R.string.settings_templates_title),
                subtitle = stringResource(R.string.settings_templates_subtitle),
                onClick = onOpenTemplates,
            )
            SettingsDivider()
            SettingsListItem(
                icon = SettingsIconType.Calendar,
                title = stringResource(R.string.settings_calendar_title),
                subtitle = stringResource(R.string.settings_calendar_subtitle),
                onClick = onOpenCalendar,
            )
            SettingsDivider()
            SettingsListItem(
                icon = SettingsIconType.DataTransfer,
                title = stringResource(R.string.settings_transfer_title),
                subtitle = stringResource(R.string.settings_transfer_subtitle),
                onClick = onOpenDataTransfer,
            )
            SettingsDivider()
            SettingsListItem(
                icon = SettingsIconType.Ocr,
                title = stringResource(R.string.settings_ocr_title),
                subtitle = stringResource(R.string.settings_ocr_subtitle),
                onClick = onOpenOfflineOcr,
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        SettingsSection(title = stringResource(R.string.settings_section_entertainment)) {
            SettingsListItem(
                icon = SettingsIconType.Fireworks,
                title = stringResource(R.string.settings_fireworks_title),
                subtitle = stringResource(R.string.settings_fireworks_subtitle),
                onClick = { onPlayFireworks(FireworksEffect.DIRECT_BURST) },
            )
            SettingsDivider()
            SettingsListItem(
                icon = SettingsIconType.LaunchFireworks,
                title = stringResource(R.string.settings_launch_fireworks_title),
                subtitle = stringResource(R.string.settings_launch_fireworks_subtitle),
                onClick = { onPlayFireworks(FireworksEffect.LAUNCH) },
            )
            SettingsDivider()
            SettingsListItem(
                icon = SettingsIconType.Rocket,
                title = stringResource(R.string.settings_rocket_title),
                subtitle = stringResource(R.string.settings_rocket_subtitle),
                onClick = onLaunchRocket,
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = MutedText,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White),
            content = content,
        )
    }
}

@Composable
private fun SettingsListItem(
    icon: SettingsIconType,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsIconBadge(icon = icon)
        Spacer(modifier = Modifier.width(14.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = title,
                color = Color(0xFF1F2328),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = MutedText,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            text = "\u203a",
            color = Color(0xFFB6BDC6),
            style = MaterialTheme.typography.headlineSmall,
        )
    }
}

@Composable
private fun SettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 74.dp)
            .height(1.dp)
            .background(Divider),
    )
}

@Composable
private fun SettingsIconBadge(icon: SettingsIconType) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(SoftGreen),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = when (icon) {
                SettingsIconType.Preferences -> Icons.Rounded.Tune
                SettingsIconType.Beauty -> Icons.Rounded.Palette
                SettingsIconType.Language -> Icons.Rounded.Translate
                SettingsIconType.Transfer -> Icons.Rounded.PhoneAndroid
                SettingsIconType.Category -> Icons.Rounded.Category
                SettingsIconType.Template -> Icons.Rounded.Bookmark
                SettingsIconType.Calendar -> Icons.Rounded.CalendarMonth
                SettingsIconType.DataTransfer -> Icons.Rounded.ImportExport
                SettingsIconType.Ocr -> Icons.Rounded.DocumentScanner
                SettingsIconType.Fireworks -> Icons.Rounded.Celebration
                SettingsIconType.LaunchFireworks -> Icons.Rounded.AutoAwesome
                SettingsIconType.Rocket -> Icons.Rounded.RocketLaunch
            },
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = BrandGreen,
        )
    }
}

private enum class SettingsIconType {
    Preferences,
    Beauty,
    Language,
    Transfer,
    Category,
    Template,
    Calendar,
    DataTransfer,
    Ocr,
    Fireworks,
    LaunchFireworks,
    Rocket,
}
