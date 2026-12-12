package com.frikimusic.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Medidas y tipografía de Inicio, compartidas con Biblioteca y Buscar para que se vean igual. */
val EditorialInset: Dp = 20.dp
val EditorialCoverRadius: Dp = 10.dp

@Immutable
class EditorialStyle(
    val ink: Color,
    val soft: Color,
    val faint: Color,
    val line: Color,
    val fill: Color,
    val solid: Color,
    val inverse: Color,
    val display: TextStyle,
    val title: TextStyle,
    val label: TextStyle,
    val cardTitle: TextStyle,
    val cardSub: TextStyle,
    val chip: TextStyle,
)

@Composable
fun rememberEditorialStyle(): EditorialStyle {
    val scheme = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val dark = scheme.background.luminance() < 0.5f
    return remember(scheme.background, scheme.onBackground, type) {
        val base = if (dark) Color.White else scheme.onBackground
        EditorialStyle(
            ink = base.copy(alpha = 0.94f),
            soft = base.copy(alpha = 0.58f),
            faint = base.copy(alpha = 0.42f),
            line = base.copy(alpha = 0.14f),
            fill = base.copy(alpha = 0.07f),
            solid = base,
            inverse = if (dark) Color.Black else scheme.background,
            display = type.headlineMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.03).em),
            title = type.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.02).em),
            label = type.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.12.em),
            cardTitle = type.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = (-0.01).em),
            cardSub = type.bodySmall.copy(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
            chip = type.labelLarge.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 16.sp),
        )
    }
}

/** Cabecera como la de Inicio: marca pequeña en mayúsculas, etiqueta y título grande. */
@Composable
fun EditorialHeader(
    label: String,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    inset: Dp = EditorialInset,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val t = rememberEditorialStyle()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = inset, end = 0.dp, top = 8.dp, bottom = 4.dp),
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "FRIKIMUSIC",
                style = t.label.copy(fontSize = 12.sp, letterSpacing = 0.18.em),
                color = t.soft,
            )
            Spacer(Modifier.weight(1f))
            actions()
        }
        Spacer(Modifier.height(14.dp))
        Text(text = label.uppercase(), style = t.label, color = t.faint)
        Spacer(Modifier.height(6.dp))
        Text(text = title, style = t.display, color = t.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(text = subtitle, style = t.cardSub, color = t.soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Barra superior compacta para pantallas internas (botón atrás redondo + título). */
@Composable
fun EditorialTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val t = rememberEditorialStyle()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = t.ink, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.size(6.dp))
        Text(
            text = title,
            style = t.title,
            color = t.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

@Composable
fun EditorialSectionLabel(title: String, modifier: Modifier = Modifier, label: String? = null) {
    val t = rememberEditorialStyle()
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = EditorialInset, vertical = 4.dp)) {
        if (label != null) {
            Text(label.uppercase(), style = t.label, color = t.faint, maxLines = 1)
            Spacer(Modifier.height(2.dp))
        }
        Text(title, style = t.title, color = t.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Chip de Inicio: relleno sólido si está seleccionado, borde fino si no. */
@Composable
fun EditorialChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = rememberEditorialStyle()
    Box(
        modifier = modifier
            .clip(CircleShape)
            .then(if (selected) Modifier.background(t.solid) else Modifier.border(1.dp, t.line, CircleShape))
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = t.chip,
            color = if (selected) t.inverse else t.ink.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Tarjeta plana de Inicio: relleno translúcido, esquinas suaves y borde fino. */
@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val t = rememberEditorialStyle()
    val shape = RoundedCornerShape(EditorialCoverRadius + 4.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(t.fill)
            .border(BorderStroke(1.dp, t.line), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) { content() }
}

@Composable
fun EditorialSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = rememberEditorialStyle()
    val shape = RoundedCornerShape(EditorialCoverRadius + 6.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(t.fill)
            .border(1.dp, t.line, shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Default.Search,
            contentDescription = "Buscar",
            tint = t.soft,
            modifier = Modifier.size(22.dp).clickable(onClick = onSearch),
        )
        Spacer(Modifier.size(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(placeholder, style = t.chip.copy(fontSize = 15.sp), color = t.faint, maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = t.chip.copy(fontSize = 15.sp, color = t.ink),
                cursorBrush = SolidColor(t.ink),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Clear, contentDescription = "Limpiar", tint = t.soft, modifier = Modifier.size(18.dp))
            }
        }
    }
}
