package com.example.keepaccount.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.keepaccount.R
import com.example.keepaccount.SaveAnimationEffect
import com.example.keepaccount.SaveAnimationPreferences

@Composable
fun AppPreferencesActivityContent(onFinish: () -> Unit) {
    val context = LocalContext.current
    var saveAnimationEnabled by remember {
        mutableStateOf(SaveAnimationPreferences.isEnabled(context))
    }
    var selectedEffect by remember {
        mutableStateOf(SaveAnimationPreferences.selectedEffect(context))
    }
    SetStatusBarColor(Color.White)
    BackHandler(onBack = onFinish)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBg),
    ) {
        PreferencesHeader(onBack = onFinish)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_save_feedback_section),
                color = MutedText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            SaveAnimationSetting(
                enabled = saveAnimationEnabled,
                selectedEffect = selectedEffect,
                onEnabledChange = { enabled ->
                    saveAnimationEnabled = enabled
                    SaveAnimationPreferences.setEnabled(context, enabled)
                },
            )
            AnimatedVisibility(
                visible = saveAnimationEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(22.dp))
                    Text(
                        text = stringResource(R.string.settings_animation_style_section),
                        color = MutedText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                    )
                    AnimationEffectSelector(
                        selected = selectedEffect,
                        onSelected = { effect ->
                            selectedEffect = effect
                            SaveAnimationPreferences.setSelectedEffect(context, effect)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimationEffectSelector(
    selected: SaveAnimationEffect,
    onSelected: (SaveAnimationEffect) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Divider),
    ) {
        Column {
            SaveAnimationEffect.entries.forEachIndexed { index, effect ->
                AnimationEffectRow(
                    effect = effect,
                    selected = selected == effect,
                    onClick = { onSelected(effect) },
                )
                if (index != SaveAnimationEffect.entries.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 74.dp)
                            .height(1.dp)
                            .background(Divider),
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimationEffectRow(
    effect: SaveAnimationEffect,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val title = animationEffectTitle(effect)
    val subtitle = animationEffectSubtitle(effect)
    val icon = when (effect) {
        SaveAnimationEffect.CANNON_GUNDAM -> Icons.Rounded.PrecisionManufacturing
        SaveAnimationEffect.DIRECT_FIREWORKS -> Icons.Rounded.Celebration
        SaveAnimationEffect.LAUNCH_FIREWORKS -> Icons.Rounded.AutoAwesome
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(
                    color = if (selected) SoftGreen else Color(0xFFF1F3F2),
                    shape = RoundedCornerShape(8.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) BrandGreen else Color(0xFF7A827D),
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color(0xFF1F2328),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = MutedText,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(
                selectedColor = BrandGreen,
                unselectedColor = Color(0xFFB7C0BA),
            ),
        )
    }
}

@Composable
private fun animationEffectTitle(effect: SaveAnimationEffect): String = when (effect) {
    SaveAnimationEffect.CANNON_GUNDAM -> stringResource(R.string.settings_animation_cannon_title)
    SaveAnimationEffect.DIRECT_FIREWORKS -> stringResource(R.string.settings_animation_fireworks_title)
    SaveAnimationEffect.LAUNCH_FIREWORKS -> stringResource(R.string.settings_animation_launch_fireworks_title)
}

@Composable
private fun animationEffectSubtitle(effect: SaveAnimationEffect): String = when (effect) {
    SaveAnimationEffect.CANNON_GUNDAM -> stringResource(R.string.settings_animation_cannon_subtitle)
    SaveAnimationEffect.DIRECT_FIREWORKS -> stringResource(R.string.settings_animation_fireworks_subtitle)
    SaveAnimationEffect.LAUNCH_FIREWORKS -> stringResource(R.string.settings_animation_launch_fireworks_subtitle)
}

@Composable
private fun PreferencesHeader(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .statusBarsPadding()
            .height(64.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = Color(0xFF202421),
            )
        }
        Text(
            text = stringResource(R.string.settings_preferences_title),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            color = Color(0xFF17191C),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.size(48.dp))
    }
}

@Composable
private fun SaveAnimationSetting(
    enabled: Boolean,
    selectedEffect: SaveAnimationEffect,
    onEnabledChange: (Boolean) -> Unit,
) {
    val subtitle = if (enabled) {
        stringResource(
            R.string.settings_save_animation_current_effect,
            animationEffectTitle(selectedEffect),
        )
    } else {
        stringResource(R.string.settings_save_animation_disabled_subtitle)
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = enabled,
                role = Role.Switch,
                onValueChange = onEnabledChange,
            ),
        color = Color.White,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Divider),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(SoftGreen, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Celebration,
                    contentDescription = null,
                    tint = BrandGreen,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_save_animation_title),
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
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = enabled,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = BrandGreen,
                    checkedBorderColor = BrandGreen,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Color(0xFFE1E5E2),
                    uncheckedBorderColor = Color(0xFFD4D9D6),
                ),
            )
        }
    }
}
