package com.klimb.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.klimb.data.ExerciseCategory
import com.klimb.domain.Phase

// Briques communes pour que tous les onglets parlent le même langage visuel : surtitre + grand titre, intitulés en
// capitales, cartes à 16 dp, une seule action principale par écran.

val Pink = Color(0xFFFF8FAB)
val Faint = Color(0xFF6B707A)
val Hairline = Color(0xFF1F2228)

fun phaseColor(phase: Phase): Color = when (phase) {
    Phase.BASE -> Sky
    Phase.MAX_STRENGTH -> Accent
    Phase.POWER_ENDURANCE -> Pink
    Phase.PEAK -> Leaf
}

fun categoryColor(category: ExerciseCategory): Color = when (category) {
    ExerciseCategory.FINGERBOARD -> Accent
    ExerciseCategory.CLIMBING, ExerciseCategory.PULL -> Sky
    ExerciseCategory.PUSH -> Pink
    ExerciseCategory.CORE -> Leaf
    ExerciseCategory.BENCHMARK -> Warn
    ExerciseCategory.MOBILITY_LOWER, ExerciseCategory.MOBILITY_UPPER, ExerciseCategory.COOL_DOWN, ExerciseCategory.RECOVERY -> Color(0xFFB4B8C0)
    ExerciseCategory.WARM_UP -> Warn
    ExerciseCategory.TECHNIQUE -> Leaf
}

@Composable
fun ScreenHeader(title: String, eyebrow: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            eyebrow?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(title, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

@Composable
fun RoundIconButton(icon: ImageVector, description: String, onClick: () -> Unit, tint: Color = MaterialTheme.colorScheme.onSurface) {
    OutlinedIconButton(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) { Icon(icon, contentDescription = description, tint = tint) }
}

/** Rangée avec la flèche de retour, et un repère facultatif à droite (« 1 of 4 »). */
@Composable
fun BackBar(onBack: () -> Unit, trailing: String? = null, icon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.padding(start = 0.dp)) { Icon(icon, contentDescription = "Back") }
        Spacer(Modifier.weight(1f))
        trailing?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Flèche de retour et grand titre, pour les listes et les réglages. */
@Composable
fun BackHeader(title: String, onBack: () -> Unit) {
    Column {
        BackBar(onBack)
        Text(title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Text(text.uppercase(), modifier = modifier, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = color)
}

/** La carte mise en avant de l'écran (la séance du jour…). */
@Composable
fun HeroCard(label: String, title: String, subtitle: String? = null, labelColor: Color = Accent, content: @Composable ColumnScope.() -> Unit = {}) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionLabel(label, color = labelColor)
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 26.sp)
        subtitle?.let { Text(it, fontSize = 14.sp, color = Color(0xFFD9D3F2)) }
        content()
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = Icons.Filled.PlayArrow, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF111111)),
    ) {
        icon?.let {
            Icon(it, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
    }
}

/** Couleurs des boutons secondaires : le contour suffit à les distinguer, le texte garde l'accent pour ne pas paraître désactivé. */
@Composable
fun outlinedAccent() = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)

/** Bas d'écran fixe qui porte l'action principale. */
@Composable
fun BottomActionBar(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = Hairline)
        Column(Modifier.padding(16.dp, 12.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    Column(
        modifier
            .background(if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(label.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (highlight) Accent else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = if (highlight) Accent else MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}

@Composable
fun NumberBadge(text: String, color: Color, size: Int = 36) {
    Box(
        Modifier.size(size.dp).background(color.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = color, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center) }
}

/** Petite étiquette de valeur, par exemple une charge « +6.5 kg ». */
@Composable
fun Tag(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, emphasized: Boolean = false) {
    Text(
        text,
        modifier = Modifier
            .background(if (emphasized) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        color = if (emphasized) Accent else color,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
    )
}

/** Une ligne qui se déplie : l'information secondaire ne gêne pas. */
@Composable
fun ExpandableRow(title: String, trailing: String? = null, initiallyOpen: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            trailing?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.padding(end = 8.dp)) }
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = Faint)
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
        }
    }
}

/** Carte qui regroupe plusieurs [ExpandableRow] séparées par un filet. */
@Composable
fun GroupedCard(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)), content = content)
}
