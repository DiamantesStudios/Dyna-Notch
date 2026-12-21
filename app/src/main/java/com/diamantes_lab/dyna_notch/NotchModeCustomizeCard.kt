package com.diamantes_lab.dyna_notch

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NotchModeCustomizeCard(
    preferences: SharedPreferences,
    modifier: Modifier = Modifier,
    onSettingChanged: () -> Unit = {}
) {
    var notchEnabled by remember {
        mutableStateOf(
            preferences.getBoolean(IslandEventContract.KEY_NOTCH_MODE_ENABLED, false)
        )
    }
    var notchWidth by remember {
        mutableFloatStateOf(
            preferences.getFloat(IslandEventContract.KEY_NOTCH_WIDTH_DP, 205f)
                .coerceIn(160f, 260f)
        )
    }
    var notchHeight by remember {
        mutableFloatStateOf(
            preferences.getFloat(IslandEventContract.KEY_NOTCH_HEIGHT_DP, 30f)
                .coerceIn(24f, 44f)
        )
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1C1C23)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Notch Mode",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "iPhone X–13 Pro style top cutout & speaker",
                        color = Color(0xFF8E8E93),
                        fontSize = 12.sp
                    )
                }

                Switch(
                    checked = notchEnabled,
                    onCheckedChange = { checked ->
                        notchEnabled = checked
                        preferences.edit()
                            .putBoolean(IslandEventContract.KEY_NOTCH_MODE_ENABLED, checked)
                            .apply()
                        onSettingChanged()
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF34C759)
                    )
                )
            }

            if (notchEnabled) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Color(0xFF2C2C35))
                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Notch Width (${notchWidth.toInt()} dp)",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = notchWidth,
                    onValueChange = { newW ->
                        notchWidth = newW
                        preferences.edit()
                            .putFloat(IslandEventContract.KEY_NOTCH_WIDTH_DP, newW)
                            .apply()
                        onSettingChanged()
                    },
                    valueRange = 160f..260f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF34C759),
                        activeTrackColor = Color(0xFF34C759)
                    )
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "Notch Height (${notchHeight.toInt()} dp)",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Slider(
                    value = notchHeight,
                    onValueChange = { newH ->
                        notchHeight = newH
                        preferences.edit()
                            .putFloat(IslandEventContract.KEY_NOTCH_HEIGHT_DP, newH)
                            .apply()
                        onSettingChanged()
                    },
                    valueRange = 24f..44f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color(0xFF34C759),
                        activeTrackColor = Color(0xFF34C759)
                    )
                )
            }
        }
    }
}