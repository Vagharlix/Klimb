package com.klimb.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.klimb.KlimbApp
import com.klimb.data.ProgramMode
import com.klimb.data.Repository
import com.klimb.data.UserProfile
import com.klimb.domain.Sessions
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Le profil enregistré, en direct : l'accueil des options doit montrer ce que les autres pages viennent d'enregistrer. */
class OptionsViewModel(repo: Repository) : KlimbViewModel(repo) {
    data class State(val loaded: Boolean = false, val profile: UserProfile? = null)

    val state = repo.profile.map { State(true, it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), State())
}

@Composable
fun OptionsScreen(
    onOpenClimbing: () -> Unit,
    onOpenProgram: () -> Unit,
    onOpenEquipment: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit,
    onSetupProfile: () -> Unit,
) {
    val vm = klimbViewModel { OptionsViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val backup by (LocalContext.current.applicationContext as KlimbApp).backups.status.collectAsStateWithLifecycle()
    LazyColumn(Modifier.testTag("options"), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { ScreenHeader("Options", eyebrow = "Your settings") }
        if (s.loaded) {
            item {
                OptionsSection("Training") {
                    val p = s.profile
                    if (p == null) {
                        OptionRow("Create your profile", "Weight, grades, sessions per week and your gym", Accent, first = true, onClick = onSetupProfile)
                    } else {
                        OptionRow("Climbing", climbingSummary(p), Accent, first = true, onClick = onOpenClimbing)
                        OptionRow(
                            "Program & strength",
                            (if (p.programMode == ProgramMode.EVERGREEN) "Evergreen 16-week cycle" else "${p.programWeeks}-week program") + " · ${p.weightKg.fmt(1)} kg",
                            Accent,
                            onClick = onOpenProgram,
                        )
                        OptionRow("Gym equipment", "${p.equipment.size} items · change any time", Accent, onClick = onOpenEquipment)
                    }
                }
            }
        }
        item {
            OptionsSection("App") {
                OptionRow(
                    "Backup & restore",
                    when {
                        backup.error != null -> "Auto-save needs attention"
                        backup.autoFile != null -> "Auto-save on" + if (backup.lastSaved.isNotEmpty()) " · ${backup.lastSaved}" else ""
                        else -> "Save your data to a file, or bring it over from Mango"
                    },
                    if (backup.error != null) Danger else Sky,
                    first = true,
                    onClick = onOpenBackup,
                )
                OptionRow("About & sources", "Research behind the plan · version ${appVersion()}", Sky, onClick = onOpenAbout)
            }
        }
    }
}

@Composable
fun appVersion(): String {
    val context = LocalContext.current
    return remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
}

@Composable
private fun OptionsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel(title, Modifier.padding(start = 4.dp))
        GroupedCard(content)
    }
}

@Composable
private fun OptionRow(label: String, value: String, dot: Color, first: Boolean = false, onClick: () -> Unit) {
    if (!first) HorizontalDivider(color = Hairline)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(14.dp, 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).background(dot, CircleShape))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(value, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Faint)
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val sources = listOf(
        "Sessions & warm-up" to
            "Bechtel, Climb Strong (Effective Warm-Ups; Boulder / Strength / Skill Sessions); Hörst, Training for Climbing, podcast #67; Hanes / Hörst, Limit bouldering (2025); Lattice Training / BMC; TrainingBeta; Gripped footwork drills; Petzl – Charlotte Durif.",
        "Finger training" to
            "López-Rivera & González-Badillo (2012) Sports Technology 5:100; Medernach et al. (2015) J Strength Cond Res 29:3093; Lattice Training; Gilmore et al. (2024) Sports Med Open – low-intensity hangs, observational.",
        "Deload & taper" to
            "Pritchard et al. (2015) Strength Cond J 37:72; Bosquet et al. (2007) Med Sci Sports Exerc 39:1358; Magnusson, Langberg & Kjaer (2010) Nat Rev Rheumatol 6:262.",
        "Max tests" to "Epley (1985); LeSuer et al. (1997) J Strength Cond Res 11:211 – 1RM estimated from a set of up to 10 reps.",
        "Strength & mobility" to "ACSM Progression Models in Resistance Training (2009); Vagy, Climb Injury-Free (2016); Kurz, Stretching Scientifically (2003).",
    )
    LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { BackHeader("About & sources", onBack) }
        item {
            Text(
                "Klimb ${appVersion()} · works fully offline · no account, no AI service, no tracking. Every calculation runs on this device.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            GroupedCard {
                sources.forEachIndexed { i, (title, text) ->
                    if (i > 0) HorizontalDivider(color = Hairline)
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
