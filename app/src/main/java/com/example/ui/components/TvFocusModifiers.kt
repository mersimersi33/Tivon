package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.TivonTheme

fun Modifier.tvFocusBorder(
    shape: Shape = RoundedCornerShape(8.dp),
    focusedWidth: Dp = 2.dp,
    focusedColor: Color? = null
): Modifier = composed {
    val resolvedColor = focusedColor ?: TivonTheme.colors.primary
    var isFocused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
        .focusable()
        .then(
            if (isFocused) {
                Modifier.border(BorderStroke(focusedWidth, resolvedColor), shape)
            } else {
                Modifier
            }
        )
}

@Composable
fun rememberFocusState(): Pair<Boolean, (Boolean) -> Unit> {
    var focused by remember { mutableStateOf(false) }
    return focused to { focused = it }
}
