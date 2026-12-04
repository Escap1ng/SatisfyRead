package com.satisfyread.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.satisfyread.app.di.AppContainer

@Composable
fun AppearanceSettingsScreen(container: AppContainer, navController: NavController) {
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(container))
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    SettingsSubPage("外观", navController) {
        SettingsSection("主题模式") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                THEME_MODE_OPTIONS.forEach { (mode, label) ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.setThemeMode(mode)
                        },
                        label = { Text(label) },
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.setDynamicColor(!settings.dynamicColor)
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "动态取色", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "跟随系统壁纸取色（Android 12+），关闭时使用粉色主题",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.dynamicColor,
                    onCheckedChange = null,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SettingsSection("启动页面") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HOME_TAB_OPTIONS.forEach { (tab, label) ->
                    FilterChip(
                        selected = settings.homeTab == tab,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.setHomeTab(tab)
                        },
                        label = { Text(label) },
                        shape = MaterialTheme.shapes.small,
                    )
                }
            }
            Text(
                text = "冷启动时默认打开所选页签",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}