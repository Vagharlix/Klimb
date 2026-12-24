package com.klimb.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.klimb.data.Discipline
import com.klimb.data.Equipment
import com.klimb.data.ProgramMode
import com.klimb.data.Repository
import com.klimb.data.UserProfile
import com.klimb.domain.Grades
import com.klimb.domain.GymScale
import com.klimb.domain.Periodization
import com.klimb.domain.Sessions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Brouillon du profil modifié par les pages de réglages ; enregistré par un bouton, sauf le matériel. */
class ProfileViewModel(repo: Repository) : KlimbViewModel(repo) {
    private val _draft = MutableStateFlow(UserProfile())
    val draft = _draft.asStateFlow()
    private var isNew = true

    init {
        viewModelScope.launch {
            repo.profile.collect { stored ->
                if (stored == null) return@collect
                if (isNew) {
                    // Premier chargement, ou profil arrivé d'ailleurs (sauvegarde restaurée).
                    _draft.value = stored
                    isNew = false
                } else {
                    // Le matériel s'enregistre dès qu'il est coché, depuis plusieurs écrans : le brouillon doit suivre.
                    _draft.update { it.copy(equipment = stored.equipment) }
                }
            }
        }
    }

    fun toggleEquipment(e: Equipment) {
        val current = _draft.value.equipment
        val next = if (e in current) current - e else current + e
        update { it.copy(equipment = next) }
        if (!isNew) launchSafe { repo.updateEquipment(next) }
    }

    fun update(transform: (UserProfile) -> UserProfile) = _draft.update(transform)

    fun save(onDone: () -> Unit = {}) = launchSafe {
        val p = _draft.value
        require(p.weightKg in 30.0..200.0) { "Weight must be 30-200 kg" }
        repo.saveProfile(p)
        _draft.value = repo.profile.first() ?: p
        isNew = false
        toast("Saved – your plan is up to date")
        onDone()
    }

    fun restartProgram() {
        update { it.copy(programStartEpochDay = repo.today()) }
        save()
    }
}

/** Cadre commun des pages de réglages : retour, contenu défilant, messages, bouton d'enregistrement fixe. */
@Composable
private fun SettingsPage(title: String, vm: ProfileViewModel, onBack: () -> Unit, saveLabel: String = "Save", onSave: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.clearMessage()
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BackHeader(title, onBack)
                content()
            }
            BottomActionBar { PrimaryButton(saveLabel, onSave, Modifier.testTag("save-settings"), icon = null) }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp))
    }
}

/** Premier lancement : le peu que le programme ne peut pas deviner. Tout se change ensuite dans les options. */
@Composable
fun WelcomeScreen(onBack: () -> Unit, onRestore: () -> Unit) {
    val vm = klimbViewModel { ProfileViewModel(it) }
    val p by vm.draft.collectAsStateWithLifecycle()
    SettingsPage(title = "Welcome to Klimb", vm = vm, onBack = onBack, saveLabel = "Create my plan", onSave = { vm.save(onBack) }) {
        Text(
            "Your sessions are built from these answers, entirely on this device. Everything can be changed later in Options.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onRestore) { Text("Coming from Mango, or a new phone? Restore a backup") }
        BodyWeight(p, vm::update)
        ClimbingSettings(p, vm::update)
        EquipmentSettings(p.equipment, vm::toggleEquipment)
    }
}

@Composable
fun ClimbingSettingsScreen(onBack: () -> Unit) {
    val vm = klimbViewModel { ProfileViewModel(it) }
    val p by vm.draft.collectAsStateWithLifecycle()
    SettingsPage(title = "Climbing", vm = vm, onBack = onBack, onSave = { vm.save(onBack) }) {
        ClimbingSettings(p, vm::update)
        WeakPointSettings(p, vm::update)
    }
}

@Composable
fun ProgramSettingsScreen(onBack: () -> Unit) {
    val vm = klimbViewModel { ProfileViewModel(it) }
    val p by vm.draft.collectAsStateWithLifecycle()
    SettingsPage(title = "Program & strength", vm = vm, onBack = onBack, onSave = { vm.save(onBack) }) {
        ProgramSettings(p, vm::update, vm::restartProgram)
        BodyWeight(p, vm::update)
        StrengthBaselineSettings(p, vm::update)
    }
}

/** Enregistré dès qu'une puce est touchée : pas de bouton. */
@Composable
fun EquipmentSettingsScreen(onBack: () -> Unit) {
    val vm = klimbViewModel { ProfileViewModel(it) }
    val p by vm.draft.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BackHeader("Gym equipment", onBack)
        EquipmentSettings(p.equipment, vm::toggleEquipment)
        Text("Changes are saved straight away.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BodyWeight(p: UserProfile, update: ((UserProfile) -> UserProfile) -> Unit) {
    SectionLabel("Body weight")
    NumberField("Weight", p.weightKg, { v -> update { it.copy(weightKg = v) } }, Modifier.fillMaxWidth(), suffix = "kg")
    Text("Hangs, pull-ups and dips are loaded as a % of your body weight plus the added weight.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClimbingSettings(p: UserProfile, update: ((UserProfile) -> UserProfile) -> Unit) {
    SectionLabel("Climbing sessions per week")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (Sessions.MIN_DAYS..Sessions.MAX_DAYS).forEach { n ->
            FilterChip(
                selected = p.climbingDays == n,
                onClick = { update { it.copy(climbingDays = n) } },
                label = { Text("$n") },
                modifier = Modifier.testTag("climbing-days-$n"),
            )
        }
    }
    Text(
        "Climbing sessions last 1 h 30 – 2 h 30, hard ones never on back-to-back days. The other days get strength, " +
            "recovery or mobility sessions of up to an hour, with one full rest day.",
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    SectionLabel("I climb", Modifier.padding(top = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Discipline.entries.forEach { d ->
            FilterChip(
                selected = d in p.disciplines,
                onClick = {
                    update {
                        val next = if (d in it.disciplines) it.disciplines - d else it.disciplines + d
                        if (next.isEmpty()) it else it.copy(disciplines = Discipline.entries.filter { e -> e in next })
                    }
                },
                label = { Text(d.label) },
            )
        }
    }
    if (p.disciplines.size == 2) {
        Text("Strength and power on boulders, technique and endurance on routes.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    SectionLabel("Your grades", Modifier.padding(top = 4.dp))
    // Les cotations de bloc comptent toujours : les jours de force passent par le bloc limite, même en voie (Hörst).
    var keptScale by remember { mutableStateOf(p.gymScale) }
    Text("Boulders at your gym are graded in", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
            selected = p.gymScale.isEmpty(),
            onClick = {
                if (p.gymScale.isNotEmpty()) keptScale = p.gymScale
                update { it.copy(gymScale = emptyList()) }
            },
            label = { Text("Font (6A, 7A…)") },
        )
        FilterChip(
            selected = p.gymScale.isNotEmpty(),
            onClick = { if (p.gymScale.isEmpty()) update { it.copy(gymScale = keptScale.ifEmpty { GymScale.EXAMPLE }) } },
            label = { Text("The gym's own scale (colours…)") },
        )
    }
    if (p.gymScale.isEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                Dropdown("Boulder max", p.boulderMax, Grades.FONT.map { it to it }) { g -> update { it.copy(boulderMax = g) } }
            }
            Box(Modifier.weight(1f)) {
                Dropdown("Boulder flash", p.boulderFlash, Grades.FONT.map { it to it }) { g -> update { it.copy(boulderFlash = g) } }
            }
        }
    } else {
        GymScaleEditor(p.gymScale) { levels -> update { it.copy(gymScale = levels) } }
        val scale = GymScale(p.gymScale)
        if (scale.isUsable) {
            val names = scale.levels.map { it.name }
            val max = p.gymMax.takeIf { it in names } ?: names[scale.levelOf(p.boulderMax)]
            val flash = p.gymFlash.takeIf { it in names } ?: names[scale.levelOf(p.boulderFlash)]
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    Dropdown("Boulder max", max, names.map { it to it }) { g -> update { it.copy(gymMax = g, gymFlash = flash) } }
                }
                Box(Modifier.weight(1f)) {
                    Dropdown("Boulder flash", flash, names.map { it to it }) { g -> update { it.copy(gymFlash = g, gymMax = max) } }
                }
            }
        } else {
            Text("Add at least two levels.", fontSize = 12.sp, color = Warn)
        }
    }
    if (Discipline.ROUTES in p.disciplines) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) {
                Dropdown("Route redpoint", p.routeMax, Grades.FRENCH.map { it to it }) { g -> update { it.copy(routeMax = g) } }
            }
            Box(Modifier.weight(1f)) {
                Dropdown("Route onsight", p.routeOnsight, Grades.FRENCH.map { it to it }) { g -> update { it.copy(routeOnsight = g) } }
            }
        }
    }
    Text(
        "Hardest climbed in the last few months and hardest done first go: every session's grades follow from " +
            "these (warm-up ladder, limit problems, 4×4, routes…)" +
            if (p.gymScale.isNotEmpty()) ", in your gym's levels. Routes stay on the French scale." else ".",
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeakPointSettings(p: UserProfile, update: ((UserProfile) -> UserProfile) -> Unit) {
    SectionLabel("Weak points", Modifier.padding(top = 4.dp))
    WeakPointPicker(p.weakPoints, routes = Discipline.ROUTES in p.disciplines) { list ->
        update { it.copy(weakPoints = list, weakPointsCheckedOn = java.time.LocalDate.now().toEpochDay()) }
    }
    Text("Ask me again every", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(4, 6, 8, 12).forEach { n ->
            FilterChip(selected = p.weakPointsEveryWeeks == n, onClick = { update { it.copy(weakPointsEveryWeeks = n) } }, label = { Text("$n weeks") })
        }
    }
}

@Composable
private fun ProgramSettings(p: UserProfile, update: ((UserProfile) -> UserProfile) -> Unit, onRestart: () -> Unit) {
    SectionLabel("Program")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = p.programMode == ProgramMode.EVERGREEN, onClick = { update { it.copy(programMode = ProgramMode.EVERGREEN) } }, label = { Text("Evergreen") })
        FilterChip(selected = p.programMode == ProgramMode.FIXED, onClick = { update { it.copy(programMode = ProgramMode.FIXED) } }, label = { Text("Fixed length") })
    }
    if (p.programMode == ProgramMode.FIXED) {
        NumberField("Program length", p.programWeeks.toDouble(), { v -> update { it.copy(programWeeks = v.toInt()) } }, suffix = "weeks")
        Text(
            Periodization.allocateWeeks(p.programWeeks).entries.joinToString(" · ") { "${it.key.label}: ${it.value} wk" },
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Text("Endless 16-week cycle: Base → Max Strength → Power → Peak.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    TextButton(onClick = onRestart) { Text("Restart program from today") }
}

@Composable
private fun EquipmentSettings(selected: List<Equipment>, onToggle: (Equipment) -> Unit) {
    SectionLabel("Equipment at your gym", Modifier.padding(top = 4.dp))
    EquipmentPicker(selected, onToggle)
    Text("Anything missing is replaced by the closest alternative.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StrengthBaselineSettings(p: UserProfile, update: ((UserProfile) -> UserProfile) -> Unit) {
    SectionLabel("Strength baseline (1RM, added kg)", Modifier.padding(top = 4.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("20 mm edge", p.fingerMaxAddedKg, { v -> update { it.copy(fingerMaxAddedKg = v) } }, Modifier.weight(1f), allowNegative = true, suffix = "kg")
        NumberField("Pull-up", p.pullUpMaxAddedKg, { v -> update { it.copy(pullUpMaxAddedKg = v) } }, Modifier.weight(1f), allowNegative = true, suffix = "kg")
    }
    Text(
        "Starting estimates – negative = assisted. Loads are a % of total system load (bodyweight + added). " +
            "Test days at the end of every deload week (and in week 1 for anything never tested) measure these plus dips, press, push-ups, pull-ups and the front lever; the program adapts from the next day.",
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
