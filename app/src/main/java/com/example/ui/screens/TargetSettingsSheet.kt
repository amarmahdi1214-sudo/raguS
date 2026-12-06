package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GlucoseConverter
import com.example.data.GlucoseUnit
import com.example.data.UserGlucoseSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetSettingsSheet(
    settings: UserGlucoseSettings,
    userEmail: String?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (unit: GlucoseUnit, lowMgDl: Int, highMgDl: Int, fastingHighMgDl: Int) -> Unit,
    onSignOut: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedUnit by remember(settings) { mutableStateOf(settings.unit) }
    var lowText by remember(settings) {
        mutableStateOf(GlucoseConverter.formatValue(settings.lowInt, settings.unit))
    }
    var highText by remember(settings) {
        mutableStateOf(GlucoseConverter.formatValue(settings.highInt, settings.unit))
    }
    var fastingText by remember(settings) {
        mutableStateOf(GlucoseConverter.formatValue(settings.fastingHighInt, settings.unit))
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun convertFieldsForUnit(newUnit: GlucoseUnit) {
        val currentLowMg = parseToMgDl(lowText, selectedUnit) ?: settings.lowInt
        val currentHighMg = parseToMgDl(highText, selectedUnit) ?: settings.highInt
        val currentFastingMg = parseToMgDl(fastingText, selectedUnit) ?: settings.fastingHighInt
        selectedUnit = newUnit
        lowText = GlucoseConverter.formatValue(currentLowMg, newUnit)
        highText = GlucoseConverter.formatValue(currentHighMg, newUnit)
        fastingText = GlucoseConverter.formatValue(currentFastingMg, newUnit)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.title_target_settings),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Display Unit",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlucoseUnit.entries.forEach { unit ->
                    FilterChip(
                        selected = selectedUnit == unit,
                        onClick = { if (selectedUnit != unit) convertFieldsForUnit(unit) },
                        label = { Text(unit.displayLabel) },
                        modifier = Modifier.testTag("unit_chip_${unit.name}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = lowText,
                    onValueChange = {
                        lowText = it
                        errorMsg = null
                    },
                    label = { Text("Low (${selectedUnit.shortLabel})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (selectedUnit == GlucoseUnit.MG_DL) KeyboardType.Number else KeyboardType.Decimal
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("target_low_input")
                )
                OutlinedTextField(
                    value = highText,
                    onValueChange = {
                        highText = it
                        errorMsg = null
                    },
                    label = { Text("High (${selectedUnit.shortLabel})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (selectedUnit == GlucoseUnit.MG_DL) KeyboardType.Number else KeyboardType.Decimal
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("target_high_input")
                )
            }

            OutlinedTextField(
                value = fastingText,
                onValueChange = {
                    fastingText = it
                    errorMsg = null
                },
                label = { Text("Fasting Upper Limit (${selectedUnit.shortLabel})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (selectedUnit == GlucoseUnit.MG_DL) KeyboardType.Number else KeyboardType.Decimal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("target_fasting_input")
            )

            errorMsg?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val lowMg = parseToMgDl(lowText, selectedUnit)
                    val highMg = parseToMgDl(highText, selectedUnit)
                    val fastingMg = parseToMgDl(fastingText, selectedUnit)
                    if (lowMg == null || lowMg !in 40..150) {
                        errorMsg = "Low target must be between 40 and 150 mg/dL (2.2–8.3 mmol/L)."
                        return@Button
                    }
                    if (highMg == null || highMg !in 100..350 || highMg <= lowMg) {
                        errorMsg = "High target must be greater than low target (100–350 mg/dL)."
                        return@Button
                    }
                    if (fastingMg == null || fastingMg !in 70..200) {
                        errorMsg = "Fasting target must be between 70 and 200 mg/dL."
                        return@Button
                    }
                    onSave(selectedUnit, lowMg, highMg, fastingMg)
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_settings_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Save Target Preferences")
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Signed in account",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = userEmail ?: "Google Account",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_sign_out))
                }
            }
        }
    }
}

private fun parseToMgDl(text: String, unit: GlucoseUnit): Int? {
    val parsed = text.trim().toDoubleOrNull() ?: return null
    return when (unit) {
        GlucoseUnit.MG_DL -> parsed.toInt()
        GlucoseUnit.MMOL_L -> GlucoseConverter.mmolToMgDl(parsed)
    }
}
