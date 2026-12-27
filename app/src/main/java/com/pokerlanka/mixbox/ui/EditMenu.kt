package com.pokerlanka.mixbox.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Text

private val DialogShape = RoundedCornerShape(16.dp)

@Composable
fun EditMenu(
    title: String,
    isFavorite: Boolean,
    hasCustomBanner: Boolean,
    position: String,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMove: (Int) -> Unit,
    onRename: () -> Unit,
    onPickBanner: () -> Unit,
    onRemoveBanner: () -> Unit,
    onHide: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit,
) {
    val first = remember { FocusRequester() }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.width(460.dp).background(Pal.surface, DialogShape).verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(Modifier.padding(start = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Pal.text, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                Text("   $position", fontSize = 15.sp, color = Pal.textDim)
            }
            MenuRow(Modifier.focusRequester(first), onClick = onToggleFavorite, compact = true) {
                RowText(if (isFavorite) "Remove from Favourites" else "Add to Favourites")
            }
            MenuRow(onClick = { onMove(-1) }, compact = true) { RowText("Move left") }
            MenuRow(onClick = { onMove(1) }, compact = true) { RowText("Move right") }
            MenuRow(onClick = onRename, compact = true) { RowText("Rename") }
            MenuRow(onClick = onPickBanner, compact = true) { RowText("Set custom banner…") }
            if (hasCustomBanner) MenuRow(onClick = onRemoveBanner, compact = true) { RowText("Remove custom banner") }
            MenuRow(onClick = onHide, compact = true) { RowText("Hide app") }
            MenuRow(onClick = onAppInfo, compact = true) { RowText("App info") }
            MenuRow(onClick = onUninstall, compact = true) { RowText("Uninstall") }
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
}

@Composable
fun RenameDialog(original: String, current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val state = rememberTextFieldState(current)
    val field = remember { FocusRequester() }
    var fieldFocused by remember { mutableStateOf(false) }
    val accent = LocalAccent.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.width(520.dp).background(Pal.surface, DialogShape).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Rename", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Pal.text)
            BasicTextField(
                state = state,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = TextStyle(color = Pal.text, fontSize = 20.sp),
                cursorBrush = SolidColor(accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { onSave(state.text.toString()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(field)
                    .onFocusChanged { fieldFocused = it.isFocused }
                    .background(Pal.surfaceHi, RoundedCornerShape(10.dp))
                    .border(BorderStroke(2.dp, if (fieldFocused) accent else Pal.surfaceHi), RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            )
            Text("Original name: $original", fontSize = 15.sp, color = Pal.textDim)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MenuRow(Modifier.weight(1f), onClick = { onSave(state.text.toString()) }) { RowText("Save") }
                MenuRow(Modifier.weight(1f), onClick = { onSave(original) }) { RowText("Reset") }
                MenuRow(Modifier.weight(1f), onClick = onDismiss) { RowText("Cancel") }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { field.requestFocus() } }
}
