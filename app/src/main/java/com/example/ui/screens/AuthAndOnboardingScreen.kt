package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.LifeOsFormulas
import com.example.data.firebase.GoogleSignInButton
import com.example.data.model.AgeBracket
import com.example.data.model.DietType
import com.example.data.model.FitnessLevel
import com.example.data.model.GenderOption
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutLocation

@Composable
fun AuthGateScreen(
    errorMessage: String?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit
) {
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_dashboard_1797876466094),
                    contentDescription = "Razaberry LifeOS geometric banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(MaterialTheme.shapes.large)
                )
                Spacer(modifier = Modifier.height(24.dp))
                StatusPill("PERSONAL DEVELOPMENT OPERATING SYSTEM", MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "RAZABERRY LIFEOS",
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Evidence-gated growth, conflict-free daily scheduling protecting college & 7.5h sleep, AI timetable ingestion, Harada 64-Chart, and Friend Sync.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                GoogleSignInButton(
                    onAuthSuccess = onAuthSuccess,
                    onAuthError = onAuthError,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Protected by Google OAuth & owner-only Cloud Firestore RLS. Sleep is sacred. No evidence, no level-up.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    initialProfile: UserProfile,
    isEditingExisting: Boolean,
    onComplete: (UserProfile, Boolean) -> Unit,
    onCancelEdit: (() -> Unit)? = null
) {
    var displayName by remember(initialProfile) { mutableStateOf(initialProfile.displayName) }
    var username by remember(initialProfile) { mutableStateOf(initialProfile.username) }
    var ageText by remember(initialProfile) { mutableStateOf(initialProfile.age.toString()) }
    var collegeCourse by remember(initialProfile) { mutableStateOf(initialProfile.collegeCourse) }
    var academicYear by remember(initialProfile) { mutableStateOf(initialProfile.academicYear) }
    var fitnessLevel by remember(initialProfile) { mutableStateOf(FitnessLevel.fromRaw(initialProfile.fitnessLevel)) }
    var gender by remember(initialProfile) { mutableStateOf(GenderOption.fromRaw(initialProfile.gender)) }
    var primaryGoals by remember(initialProfile) { mutableStateOf(initialProfile.primaryGoals) }
    var fitnessObjectives by remember(initialProfile) { mutableStateOf(initialProfile.fitnessObjectives) }
    var limitations by remember(initialProfile) { mutableStateOf(initialProfile.physicalLimitations) }

    var wakeMinutes by remember(initialProfile) { mutableIntStateOf(initialProfile.wakeTimeMinutes) }
    var bedMinutes by remember(initialProfile) { mutableIntStateOf(initialProfile.bedTimeMinutes) }
    var collegeStart by remember(initialProfile) { mutableIntStateOf(initialProfile.collegeStartMinutes) }
    var collegeEnd by remember(initialProfile) { mutableIntStateOf(initialProfile.collegeEndMinutes) }
    var commuteText by remember(initialProfile) { mutableStateOf(initialProfile.commuteMinutesEachWay.toString()) }
    var freePeriodsText by remember(initialProfile) { mutableStateOf(initialProfile.freePeriodsPerWeek.toString()) }
    var breakfastMinutes by remember(initialProfile) { mutableIntStateOf(initialProfile.breakfastMinutes) }
    var lunchMinutes by remember(initialProfile) { mutableIntStateOf(initialProfile.lunchMinutes) }
    var dinnerMinutes by remember(initialProfile) { mutableIntStateOf(initialProfile.dinnerMinutes) }
    var workoutStart by remember(initialProfile) { mutableIntStateOf(initialProfile.workoutStartMinutes) }
    var workoutDurText by remember(initialProfile) { mutableStateOf(initialProfile.workoutDurationMinutes.toString()) }
    var studyHoursText by remember(initialProfile) { mutableStateOf(initialProfile.dailyStudyHours.toString()) }
    var personalDevHoursText by remember(initialProfile) { mutableStateOf(initialProfile.personalDevHours.toString()) }
    var freeTimeHoursText by remember(initialProfile) { mutableStateOf(initialProfile.availableFreeTimeHours.toString()) }
    var recurringCommitments by remember(initialProfile) { mutableStateOf(initialProfile.recurringCommitments) }

    var workoutLocation by remember(initialProfile) { mutableStateOf(WorkoutLocation.fromRaw(initialProfile.workoutLocation)) }
    var equipment by remember(initialProfile) { mutableStateOf(initialProfile.availableEquipment) }
    var workoutDays by remember(initialProfile) { mutableStateOf(initialProfile.preferredWorkoutDays) }
    var restDays by remember(initialProfile) { mutableStateOf(initialProfile.preferredRestDays) }
    var enjoyedExercises by remember(initialProfile) { mutableStateOf(initialProfile.enjoyedExercises) }
    var avoidedExercises by remember(initialProfile) { mutableStateOf(initialProfile.avoidedExercises) }

    var currentSubjectsInput by remember(initialProfile) { mutableStateOf(initialProfile.currentSubjectsInput) }
    var sem1Cgpa by remember(initialProfile) { mutableStateOf(initialProfile.sem1Cgpa) }
    var dietType by remember(initialProfile) { mutableStateOf(DietType.fromRaw(initialProfile.dietType)) }
    var ageBracket by remember(initialProfile) { mutableStateOf(AgeBracket.fromRaw(initialProfile.ageBracket)) }
    var seedStarter by remember { mutableStateOf(!isEditingExisting) }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (isEditingExisting) "Edit Lifestyle & Intake" else "Lifestyle Onboarding",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Routine generates only after you confirm your personal timings and fitness bounds.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (onCancelEdit != null) {
                        OutlinedButton(onClick = onCancelEdit, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Back")
                        }
                    }
                }

                // A. Basic Personal Info
                SectionCard("A. Basic Personal Information", "College, fitness level & optional gender preference") {
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Display Name") },
                        modifier = Modifier.fillMaxWidth().testTag("onboarding_name_input")
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it.lowercase().replace(" ", "_") },
                            label = { Text("Username") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = ageText,
                            onValueChange = { ageText = it.filter(Char::isDigit) },
                            label = { Text("Age") },
                            modifier = Modifier.weight(0.5f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = collegeCourse,
                        onValueChange = { collegeCourse = it },
                        label = { Text("College / Course") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = academicYear,
                        onValueChange = { academicYear = it },
                        label = { Text("Academic Year") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Fitness Level", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FitnessLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = fitnessLevel == lvl,
                                onClick = { fitnessLevel = lvl },
                                label = { Text(lvl.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Gender Preference (RAZABERRY HER mounts ONLY if Female)", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        GenderOption.entries.take(2).forEach { g ->
                            FilterChip(
                                selected = gender == g,
                                onClick = { gender = g },
                                label = { Text(g.label) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("gender_${g.name.lowercase()}")
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        GenderOption.entries.drop(2).forEach { g ->
                            FilterChip(
                                selected = gender == g,
                                onClick = { gender = g },
                                label = { Text(g.label) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("gender_${g.name.lowercase()}")
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = primaryGoals,
                        onValueChange = { primaryGoals = it },
                        label = { Text("Primary Development Goals") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = limitations,
                        onValueChange = { limitations = it },
                        label = { Text("Physical Limitations / Medical Considerations (Optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // B. Daily Lifestyle Info
                SectionCard("B. Daily Lifestyle Timings", "Protected college hours, meals & sacred 7.5h sleep") {
                    TimeAdjustRow("Wake-up Time", wakeMinutes) { wakeMinutes = it }
                    TimeAdjustRow("Preferred Bedtime", bedMinutes) { bedMinutes = it }
                    TimeAdjustRow("College Start", collegeStart) { collegeStart = it }
                    TimeAdjustRow("College End", collegeEnd) { collegeEnd = it }
                    TimeAdjustRow("Breakfast Time", breakfastMinutes) { breakfastMinutes = it }
                    TimeAdjustRow("Lunch Time", lunchMinutes) { lunchMinutes = it }
                    TimeAdjustRow("Dinner Time", dinnerMinutes) { dinnerMinutes = it }
                    TimeAdjustRow("Evening Workout", workoutStart) { workoutStart = it }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = commuteText,
                            onValueChange = { commuteText = it.filter(Char::isDigit) },
                            label = { Text("Commute (min each way)") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = workoutDurText,
                            onValueChange = { workoutDurText = it.filter(Char::isDigit) },
                            label = { Text("Workout (min)") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = freePeriodsText,
                            onValueChange = { freePeriodsText = it.filter(Char::isDigit) },
                            label = { Text("Free Periods/Wk") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = studyHoursText,
                            onValueChange = { studyHoursText = it },
                            label = { Text("Daily Study (hrs)") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = personalDevHoursText,
                            onValueChange = { personalDevHoursText = it },
                            label = { Text("Personal Dev (hrs)") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = freeTimeHoursText,
                            onValueChange = { freeTimeHoursText = it },
                            label = { Text("Free Time (hrs)") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = recurringCommitments,
                        onValueChange = { recurringCommitments = it },
                        label = { Text("Recurring Commitments (Clubs, Labs, Tuition)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // C. Fitness Preferences
                SectionCard("C. Fitness Preferences", "WHO 2020 safe progression") {
                    Text("Workout Location", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WorkoutLocation.entries.forEach { loc ->
                            FilterChip(
                                selected = workoutLocation == loc,
                                onClick = { workoutLocation = loc },
                                label = { Text(loc.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = equipment,
                        onValueChange = { equipment = it },
                        label = { Text("Available Equipment") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = workoutDays,
                            onValueChange = { workoutDays = it },
                            label = { Text("Workout Days") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = restDays,
                            onValueChange = { restDays = it },
                            label = { Text("Rest Days") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = enjoyedExercises,
                        onValueChange = { enjoyedExercises = it },
                        label = { Text("Enjoyed / Preferred Exercises") },
                        placeholder = { Text("e.g. Squats, Rows, Brisk Walk") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = avoidedExercises,
                        onValueChange = { avoidedExercises = it },
                        label = { Text("Avoided / Restricted Exercises") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // D. Academic Baseline & Diet
                SectionCard("D. Academic Baseline & WHO Bracket", "Subjects, baseline metrics & diet") {
                    OutlinedTextField(
                        value = currentSubjectsInput,
                        onValueChange = { currentSubjectsInput = it },
                        label = { Text("Current Subjects (comma-separated)") },
                        placeholder = { Text("e.g. Engineering Physics, C Programming, Linear Algebra") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sem1Cgpa,
                            onValueChange = { sem1Cgpa = it },
                            label = { Text("Sem 1 CGPA / Marks") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = fitnessObjectives,
                            onValueChange = { fitnessObjectives = it },
                            label = { Text("Fitness Objective") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Diet Type", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DietType.entries.forEach { d ->
                            FilterChip(
                                selected = dietType == d,
                                onClick = { dietType = d },
                                label = { Text(d.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Age Bracket (WHO Guideline)", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AgeBracket.entries.forEach { ab ->
                            FilterChip(
                                selected = ageBracket == ab,
                                onClick = { ageBracket = ab },
                                label = { Text(ab.label) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                    if (!isEditingExisting) {
                        Spacer(Modifier.height(8.dp))
                        FilterChip(
                            selected = seedStarter,
                            onClick = { seedStarter = !seedStarter },
                            label = { Text("Seed starter CIT CSE Harada 64-Chart & 2027 Goal") },
                            leadingIcon = if (seedStarter) {
                                { Icon(Icons.Default.Check, contentDescription = null) }
                            } else null,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val updated = initialProfile.copy(
                            displayName = displayName.ifBlank { "CIT Builder" },
                            username = username.ifBlank { "cit_builder" },
                            age = ageText.toIntOrNull() ?: 18,
                            ageBracket = ageBracket.name,
                            collegeCourse = collegeCourse,
                            academicYear = academicYear,
                            fitnessLevel = fitnessLevel.name,
                            gender = gender.name,
                            primaryGoals = primaryGoals,
                            fitnessObjectives = fitnessObjectives,
                            physicalLimitations = limitations,
                            wakeTimeMinutes = wakeMinutes,
                            bedTimeMinutes = bedMinutes,
                            collegeStartMinutes = collegeStart,
                            collegeEndMinutes = collegeEnd,
                            commuteMinutesEachWay = commuteText.toIntOrNull() ?: 30,
                            freePeriodsPerWeek = freePeriodsText.toIntOrNull() ?: 4,
                            breakfastMinutes = breakfastMinutes,
                            lunchMinutes = lunchMinutes,
                            dinnerMinutes = dinnerMinutes,
                            dailyStudyHours = studyHoursText.toDoubleOrNull() ?: 2.0,
                            personalDevHours = personalDevHoursText.toDoubleOrNull() ?: 1.0,
                            availableFreeTimeHours = freeTimeHoursText.toDoubleOrNull() ?: 1.5,
                            recurringCommitments = recurringCommitments,
                            workoutStartMinutes = workoutStart,
                            workoutDurationMinutes = workoutDurText.toIntOrNull() ?: 60,
                            workoutLocation = workoutLocation.name,
                            availableEquipment = equipment,
                            preferredWorkoutDays = workoutDays,
                            preferredRestDays = restDays,
                            enjoyedExercises = enjoyedExercises,
                            avoidedExercises = avoidedExercises,
                            currentSubjectsInput = currentSubjectsInput,
                            sem1Cgpa = sem1Cgpa,
                            dietType = dietType.name
                        )
                        onComplete(updated, seedStarter)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("complete_onboarding_button")
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isEditingExisting) "Save & Recalculate Schedule" else "Complete Onboarding & Generate Plan")
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun TimeAdjustRow(
    label: String,
    minutes: Int,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                LifeOsFormulas.formatMinutes(minutes),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { onChange((minutes - 15).coerceAtLeast(0)) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("-15m")
            }
            OutlinedButton(
                onClick = { onChange((minutes + 15).coerceAtMost(1425)) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("+15m")
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}
