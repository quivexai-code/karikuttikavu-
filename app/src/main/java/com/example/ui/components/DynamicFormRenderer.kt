package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DynamicFormField
import com.example.data.preferences.AppLanguage
import com.example.domain.KuriFinancialEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicFormFieldsSection(
    fields: List<DynamicFormField>,
    values: Map<String, String>,
    contextValues: Map<String, String>,
    language: AppLanguage,
    onValueChange: (fieldId: String, value: String) -> Unit
) {
    val visibleFields = remember(fields, contextValues) {
        fields.filter { KuriFinancialEngine.isFieldVisible(it, contextValues) }
    }
    if (visibleFields.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        visibleFields.forEach { field ->
            val baseLabel = if (language == AppLanguage.ML && field.labelMl.isNotBlank()) field.labelMl else field.labelEn
            val labelText = if (field.required) "$baseLabel *" else baseLabel
            val currentVal = values[field.fieldId].orEmpty()

            if (field.fieldType == "dropdown") {
                val options = remember(field.optionsCsv) {
                    field.optionsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
                }
                var expanded by remember(field.fieldId) { mutableStateOf(false) }
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = it }
                ) {
                    OutlinedTextField(
                        value = currentVal,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(labelText) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        options.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt, style = MaterialTheme.typography.bodyMedium) },
                                onClick = {
                                    onValueChange(field.fieldId, opt)
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = currentVal,
                    onValueChange = { onValueChange(field.fieldId, it) },
                    label = { Text(labelText) },
                    keyboardOptions = if (field.fieldType == "number") {
                        KeyboardOptions(keyboardType = KeyboardType.Number)
                    } else {
                        KeyboardOptions.Default
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
