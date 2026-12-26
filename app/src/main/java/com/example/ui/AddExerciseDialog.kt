package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.WorkoutDay
import com.example.ui.theme.DialogGlassBg
import com.example.ui.theme.GlassRimSoft
import com.example.ui.theme.GlassRimTopBright
import com.example.ui.theme.GlassTintActive
import com.example.ui.theme.GlassTintSubtle
import com.example.ui.theme.TextWhite
import com.example.ui.theme.TextWhiteSecondary

@Composable
fun AddExerciseDialog(
    initialDay: WorkoutDay,
    onDismiss: () -> Unit,
    onConfirm: (name: String, sets: Int, reps: String, day: WorkoutDay) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var setsText by remember { mutableStateOf("3") }
    var reps by remember { mutableStateOf("10-12") }
    var selectedDay by remember { mutableStateOf(initialDay) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val invalidNameMsg = stringResource(R.string.error_invalid_name)
    val invalidSetsMsg = stringResource(R.string.error_invalid_sets)
    val invalidRepsMsg = stringResource(R.string.error_invalid_reps)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = TextWhite,
        unfocusedBorderColor = GlassRimSoft,
        focusedLabelColor = TextWhite,
        unfocusedLabelColor = TextWhiteSecondary,
        focusedTextColor = TextWhite,
        unfocusedTextColor = TextWhite,
        cursorColor = TextWhite,
        focusedContainerColor = GlassTintActive,
        unfocusedContainerColor = GlassTintSubtle,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogGlassBg,
        titleContentColor = TextWhite,
        shape = RoundedCornerShape(30.dp),
        title = {
            Text(
                text = stringResource(R.string.dialog_add_title),
                style = MaterialTheme.typography.headlineMedium,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.field_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_exercise_name_input"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = setsText,
                        onValueChange = { input ->
                            setsText = input.filter { it.isDigit() }.take(2)
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.field_sets)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(0.4f)
                            .testTag("add_exercise_sets_input"),
                    )

                    OutlinedTextField(
                        value = reps,
                        onValueChange = {
                            reps = it.take(16)
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.field_reps)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(0.6f)
                            .testTag("add_exercise_reps_input"),
                    )
                }

                Column {
                    Text(
                        text = stringResource(R.string.field_day),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextWhiteSecondary,
                    )
                    Spacer(Modifier.height(6.dp))
                    // Pílulas compactas customizadas para não cortar "SEG/TER/QUA/QUI/SEX" em telas de 360 dp
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        WorkoutDay.entries.forEach { day ->
                            val selected = day == selectedDay
                            val pillShape = RoundedCornerShape(12.dp)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(pillShape)
                                    .background(if (selected) GlassTintActive else GlassTintSubtle)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) GlassRimTopBright else GlassRimSoft,
                                        shape = pillShape,
                                    )
                                    .clickable { selectedDay = day }
                                    .testTag("add_exercise_day_${day.shortLabel.lowercase()}"),
                            ) {
                                Text(
                                    text = day.shortLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        letterSpacing = 0.2.sp,
                                    ),
                                    color = if (selected) TextWhite else TextWhiteSecondary,
                                    maxLines = 1,
                                    softWrap = false,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = TextWhite,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val parsedSets = setsText.toIntOrNull()
                    val trimmedReps = reps.trim()
                    when {
                        trimmedName.isEmpty() -> errorMessage = invalidNameMsg
                        parsedSets == null || parsedSets !in 1..10 -> errorMessage = invalidSetsMsg
                        trimmedReps.isEmpty() -> errorMessage = invalidRepsMsg
                        else -> onConfirm(trimmedName, parsedSets, trimmedReps, selectedDay)
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GlassTintActive,
                    contentColor = TextWhite,
                ),
                border = BorderStroke(1.dp, GlassRimTopBright),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("add_exercise_save_button"),
            ) {
                Text(stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.dialog_cancel), color = TextWhiteSecondary)
            }
        },
    )
}
