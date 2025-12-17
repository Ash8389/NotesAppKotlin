package com.example.notes.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.foundation.layout.size

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.notes.data.model.NotesDataModel
import com.example.notes.widget.GetInput
import java.util.Date
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Objects.toString

@Composable
fun InputScreen(
    modifier: Modifier = Modifier,
    title : String,
    description : String,
    onTitleChange : (String) -> Unit,
    onDesChange : (String) -> Unit,
    currNote: NotesDataModel,
    colorIndex: Int = 0,
    saveData : () -> Unit,
    onNoteContentFocus: () -> Unit = {},
    reminder: Long? = null
) {
    val date : String = SimpleDateFormat("dd/MM/YYYY HH:mm").format(currNote?.date)

    val colorOption = com.example.notes.widget.ColorOption.values().getOrElse(colorIndex) { com.example.notes.widget.ColorOption.Default }
    val isDefault = colorIndex == 0
    val backgroundColor = if (isDefault) androidx.compose.material3.MaterialTheme.colorScheme.background else colorOption.darkColor
    val textColor = if (isDefault) androidx.compose.material3.MaterialTheme.colorScheme.onBackground else androidx.compose.ui.graphics.Color.White
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(modifier = modifier.background(backgroundColor)) {
        GetInput(value = title, onValueChange = onTitleChange,
            placeholder = "Title",
            fontWeight = FontWeight.Bold,
            fontSize = 25,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next,
            ),
            saveData = {},
            modifier = Modifier.fillMaxWidth(),
            textColor = textColor,
            onFocus = onNoteContentFocus
        )

        androidx.compose.foundation.layout.Row(
            modifier = Modifier.padding(start = 15.dp, bottom = 5.dp, top = 0.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Text(
                text = "$date  | ",
                fontWeight = FontWeight.W400,
                fontSize = 13.sp,
                color = textColor
            )

            if (reminder != null) {
                androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(start = 10.dp))
                androidx.compose.material3.Icon(
                    imageVector = androidx.compose.material.icons.Icons.Filled.Alarm,
                    contentDescription = "Reminder",
                    tint = textColor,
                    modifier = Modifier.padding(end = 5.dp).size(16.dp)
                )
                Text(
                    text = toString(SimpleDateFormat("dd/MM/YYYY HH:mm").format(Date(reminder))) + "  |  ",
                    fontWeight = FontWeight.W400,
                    fontSize = 13.sp,
                    color = textColor
                )
            }
            Text(
                text = "${description.length} characters",
                fontWeight = FontWeight.W400,
                fontSize = 13.sp,
                color = textColor
            )
        }

        GetInput(value = description, onValueChange = onDesChange,
            placeholder = "Start typing..",
            fontWeight = FontWeight.Normal,
            fontSize = 20,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Default,
            ),
            saveData = { saveData() },
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester),
            textColor = textColor,
            onFocus = onNoteContentFocus
        )


    }
}
