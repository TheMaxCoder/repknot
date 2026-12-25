package com.repknot.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.repknot.app.ProgressUiState
import com.repknot.app.R

/** The full check-in: any date and a note; [initialWeight] and [initialWaist] start filled in. */
@Composable
fun CheckInDialog(state: ProgressUiState, save: (String, String, String, String) -> Boolean,
                  initialWeight: String = "", initialWaist: String = "", dismiss: () -> Unit) {
    var date by rememberSaveable { mutableStateOf(state.today.toString()) }
    var weight by rememberSaveable { mutableStateOf(initialWeight) }
    var waist by rememberSaveable { mutableStateOf(initialWaist) }
    var notes by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(R.string.add_check_in)) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(date, { date = it }, label = { Text(stringResource(R.string.check_in_date)) }, singleLine = true)
            OutlinedTextField(weight, { weight = it }, label = { Text(stringResource(R.string.check_in_weight)) },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(waist, { waist = it }, label = { Text(stringResource(R.string.check_in_waist)) },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(notes, { notes = it }, label = { Text(stringResource(R.string.notes)) })
            if (error) Text(stringResource(R.string.check_in_error), color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = {
        TextButton(onClick = { if (save(date, weight, waist, notes)) dismiss() else error = true }) {
            Text(stringResource(R.string.save))
        }
    }, dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) } })
}
