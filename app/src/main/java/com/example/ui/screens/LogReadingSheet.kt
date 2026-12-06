package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import com.example.data.GlucoseReading
import com.example.data.GlucoseUnit
import com.example.data.MealContext
import com.example.data.UserGlucoseSettings
import com.example.ui.components.GlucoseStatusBadge
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LogReadingSheet(
    existingReading: GlucoseReading?,
    settings: UserGlucoseSettings,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (valueMgDl: Int, context: MealContext, note: String?, recordedAtMillis: Long) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val unit = settings.unit

    var valueText by remember(existingReading, unit) {
        mutableStateOf(
            if (existingReading != null) {
                GlucoseConverter.formatValue(existingReading.valueInt, unit)
            } else {
                ""
            }
        )
    }
    var selectedContext by remember(existingReading) {
        mutableStateOf(existingReading?.mealContext ?: MealContext.FASTING)
    }
    var noteText by remember(existingReading) {
        mutableStateOf(existingReading?.note ?: "")
    }
    var recordedAtMillis by remember(existingReading) {
        mutableLongStateOf(
            existingReading?.effectiveTimeMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
        )
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedMgDl = remember(valueText, unit) {
        val raw = valueText.trim().toDoubleOrNull() ?: return@remember null
        when (unit) {
            GlucoseUnit.MG_DL -> raw.toInt()
            GlucoseUnit.MMOL_L -> GlucoseConverter.mmolToMgDl(raw)
        }
    }

    val dateFmt = remember { SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingReading == null) {
                        stringResource(R.string.title_new_reading)
                    } else {
                        stringResource(R.string.title_edit_reading)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (parsedMgDl != null && parsedMgDl in 20..800) {
                    GlucoseStatusBadge(
                        status = GlucoseConverter.classify(parsedMgDl, selectedContext, settings)
                    )
                }
            }

            OutlinedTextField(
                value = valueText,
                onValueChange = { input ->
                    val filtered = if (unit == GlucoseUnit.MG_DL) {
                        input.filter { it.isDigit() }.take(3)
                    } else {
                        input.filter { it.isDigit() || it == '.' }.take(5)
                    }
                    valueText = filtered
                    validationError = null
                },
                label = { Text("Blood Sugar (${unit.displayLabel})") },
                placeholder = {
                    Text(if (unit == GlucoseUnit.MG_DL) "e.g. 105" else "e.g. 5.8")
                },
                suffix = { Text(unit.shortLabel) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (unit == GlucoseUnit.MG_DL) {
                        KeyboardType.Number
                    } else {
                        KeyboardType.Decimal
                    }
                ),
                textStyle = MaterialTheme.typography.displayMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("glucose_value_input")
            )

            // Quick preset value chips
            val presetsMgDl = listOf(85, 100, 120, 145, 180)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presetsMgDl.forEach { preset ->
                    val label = GlucoseConverter.formatValue(preset, unit)
                    Surface(
                        onClick = {
                            valueText = label
                            validationError = null
                        },
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            maxLines = 1
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Reading Context",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MealContext.entries.forEach { ctx ->
                        FilterChip(
                            selected = selectedContext == ctx,
                            onClick = { selectedContext = ctx },
                            label = { Text(ctx.displayName) },
                            modifier = Modifier.testTag("form_ctx_${ctx.name}")
                        )
                    }
                }
            }

            // Date & Time selection row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .minimumInteractiveComponentSize()
                        .testTag("pick_date_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = dateFmt.format(Date(recordedAtMillis)),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = { showTimePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .minimumInteractiveComponentSize()
                        .testTag("pick_time_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccessTime,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = timeFmt.format(Date(recordedAtMillis)),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { if (it.length <= 240) noteText = it },
                label = { Text(stringResource(R.string.label_note_optional)) },
                placeholder = { Text(stringResource(R.string.hint_note)) },
                maxLines = 3,
                supportingText = { Text("${noteText.length}/240") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("glucose_note_input")
            )

            validationError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (existingReading != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(existingReading.id) },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sheet_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Button(
                    onClick = {
                        val mgDl = parsedMgDl
                        if (mgDl == null || mgDl !in 20..800) {
                            validationError = if (unit == GlucoseUnit.MG_DL) {
                                "Enter a reading between 20 and 800 mg/dL."
                            } else {
                                "Enter a reading between 1.1 and 44.4 mmol/L."
                            }
                            return@Button
                        }
                        onSave(mgDl, selectedContext, noteText, recordedAtMillis)
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("save_reading_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.action_save),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val localCal = Calendar.getInstance().apply { timeInMillis = recordedAtMillis }
        val utcInitCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localCal.get(Calendar.YEAR),
                localCal.get(Calendar.MONTH),
                localCal.get(Calendar.DAY_OF_MONTH)
            )
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = utcInitCal.timeInMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis <= System.currentTimeMillis() + 24L * 60L * 60L * 1000L
                }
            }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            val pickedUtc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = utcMillis
                            }
                            val updatedLocal = Calendar.getInstance().apply {
                                timeInMillis = recordedAtMillis
                                set(
                                    pickedUtc.get(Calendar.YEAR),
                                    pickedUtc.get(Calendar.MONTH),
                                    pickedUtc.get(Calendar.DAY_OF_MONTH)
                                )
                            }
                            recordedAtMillis = minOf(updatedLocal.timeInMillis, System.currentTimeMillis())
                        }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply { timeInMillis = recordedAtMillis }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updated = Calendar.getInstance().apply {
                            timeInMillis = recordedAtMillis
                            set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                            set(Calendar.MINUTE, timePickerState.minute)
                            set(Calendar.SECOND, 0)
                        }
                        recordedAtMillis = minOf(updated.timeInMillis, System.currentTimeMillis())
                        showTimePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
