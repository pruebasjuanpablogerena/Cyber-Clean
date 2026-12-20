package com.cybercleaner.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Panel(modifier: Modifier = Modifier, accent: Color = Accent, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(PanelShape)
            .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.08f), Glass.copy(alpha = 0.9f))))
            .border(1.dp, accent.copy(alpha = 0.25f), PanelShape)
            .padding(18.dp),
        content = content,
    )
}

@Composable
fun Header(title: String, subtitle: String) {
    Column {
        Text(title.uppercase(), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White, letterSpacing = 1.sp)
        Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun Label(text: String) =
    Text(text.uppercase(), fontSize = 11.sp, letterSpacing = 0.8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun Muted(text: String, modifier: Modifier = Modifier) =
    Text(text, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier)

@Composable
fun Btn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false) {
    val brush = when {
        !enabled -> Brush.horizontalGradient(listOf(Color.White.copy(0.08f), Color.White.copy(0.08f)))
        danger -> Brush.horizontalGradient(listOf(Color(0xFF9F1239), Color(0xFFDC2626)))
        else -> Brush.horizontalGradient(listOf(AccentDeep, AccentMid))
    }
    Box(
        modifier.clip(ButtonShape).background(brush)
            .then(if (enabled) Modifier.clickable { onClick() }.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text.uppercase(), color = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 0.6.sp)
    }
}

@Composable
fun GhostBtn(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier.clip(ButtonShape).border(1.dp, Accent.copy(alpha = if (enabled) 0.5f else 0.15f), ButtonShape)
            .then(if (enabled) Modifier.clickable { onClick() }.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (enabled) Accent else MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.clip(shape)
            .background(if (selected) Accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.04f))
            .border(1.dp, if (selected) Accent else Color.White.copy(alpha = 0.10f), shape)
            .clickable { onClick() }.pointerHoverIcon(PointerIcon.Hand)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(label, fontSize = 13.sp, color = if (selected) Accent else MaterialTheme.colorScheme.onSurface) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceRow(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Label(title)
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o -> Choice(label(o), o == selected) { onSelect(o) } }
        }
    }
}

@Composable
fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String, onChange: (Float) -> Unit) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label(title); Text(valueText, fontSize = 13.sp, color = Accent, fontWeight = FontWeight.Bold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, confirmText: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmText.uppercase(), color = Danger) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCELAR") } },
    )
}

@Composable
fun Banner(text: String, color: Color = Warning) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.12f))
        .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(14.dp)).padding(14.dp)) {
        Text(text, color = color, fontSize = 13.sp)
    }
}
