package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class GenderOption(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
    NON_BINARY("Non-binary"),
    PREFER_NOT_TO_SAY("Prefer not to say");

    companion object {
        fun fromRaw(raw: String?): GenderOption =
            entries.firstOrNull { it.name == raw } ?: PREFER_NOT_TO_SAY
    }
}

enum class FitnessLevel(val label: String) {
    BEGINNER("Beginner"),
    INTERMEDIATE("Intermediate"),
    ADVANCED("Advanced");

    companion object {
        fun fromRaw(raw: String?): FitnessLevel =
            entries.firstOrNull { it.name == raw } ?: BEGINNER
    }
}

enum class WorkoutLocation(val label: String) {
    HOME("Home"),
    GYM("Gym"),
    BOTH("Both");

    companion object {
        fun fromRaw(raw: String?): WorkoutLocation =
            entries.firstOrNull { it.name == raw } ?: HOME
    }
}

enum class DietType(val label: String) {
    VEG("Vegetarian"),
    NON_VEG("Non-Veg"),
    EGG("Eggetarian");

    companion object {
        fun fromRaw(raw: String?): DietType =
            entries.firstOrNull { it.name == raw } ?: VEG
    }
}

enum class AgeBracket(val label: String) {
    UNDER_18("Under 18"),
    ADULT_18_PLUS("18+ (WHO Adult)");

    companion object {
        fun fromRaw(raw: String?): AgeBracket =
            entries.firstOrNull { it.name == raw } ?: ADULT_18_PLUS
    }
}

enum class TemplateMode(val label: String) {
    AI("AI"),
    PREMADE("Premade"),
    CUSTOM("Custom");

    companion object {
        fun fromRaw(raw: String?): TemplateMode =
            entries.firstOrNull { it.name == raw } ?: AI
    }
}

enum class OperationalMode(val label: String, val durationLabel: String) {
    STANDARD("Standard College Day", "175m (2h 55m)"),
    MINIMUM("Minimum Day", "~55m (Valid Day ≥50)"),
    HIGH_PERFORMANCE("High-Performance Day", "Max 4.5h (Weekend)");

    companion object {
        fun fromRaw(raw: String?): OperationalMode =
            entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

enum class BlockTier(val label: String) {
    MUST("MUST (60%)"),
    SHOULD("SHOULD (30%)"),
    OPT("OPT (10%)");

    companion object {
        fun fromRaw(raw: String?): BlockTier =
            entries.firstOrNull { it.name == raw } ?: SHOULD
    }
}

enum class BlockStatus {
    PENDING, DONE, SKIPPED, PAUSED;

    companion object {
        fun fromRaw(raw: String?): BlockStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class EvidenceTier(val code: String, val label: String) {
    A("A", "Activity"),
    P("P", "Practice"),
    Ap("Ap", "Application"),
    C("C", "Competence"),
    M("M", "Mastery");

    companion object {
        fun fromRaw(raw: String?): EvidenceTier =
            entries.firstOrNull { it.name == raw || it.code == raw } ?: A
    }
}

enum class PostVisibility(val label: String) {
    PUBLIC("Public"),
    FRIENDS("Friends"),
    PRIVATE("Private");

    companion object {
        fun fromRaw(raw: String?): PostVisibility =
            entries.firstOrNull { it.name == raw } ?: FRIENDS
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val razaberryId: String = "USER-CIT001",
    val username: String = "cse_builder",
    val displayName: String = "CIT Builder",
    val age: Int = 18,
    val ageBracket: String = AgeBracket.ADULT_18_PLUS.name,
    val collegeCourse: String = "B.E. Computer Science & Engineering (CIT)",
    val academicYear: String = "Year 1",
    val fitnessLevel: String = FitnessLevel.BEGINNER.name,
    val gender: String = GenderOption.PREFER_NOT_TO_SAY.name,
    val primaryGoals: String = "Academic Mastery, DSA & Git, Strength Consistency",
    val fitnessObjectives: String = "Build strength habit & WHO 150m aerobic baseline",
    val physicalLimitations: String = "",
    val wakeTimeMinutes: Int = 6 * 60 + 15,
    val bedTimeMinutes: Int = 22 * 60 + 45,
    val collegeStartMinutes: Int = 8 * 60 + 30,
    val collegeEndMinutes: Int = 16 * 60,
    val commuteMinutesEachWay: Int = 30,
    val freePeriodsPerWeek: Int = 4,
    val breakfastMinutes: Int = 7 * 60 + 10,
    val lunchMinutes: Int = 12 * 60 + 30,
    val dinnerMinutes: Int = 20 * 60 + 30,
    val dailyStudyHours: Double = 2.0,
    val personalDevHours: Double = 1.0,
    val availableFreeTimeHours: Double = 1.5,
    val recurringCommitments: String = "",
    val workoutStartMinutes: Int = 17 * 60,
    val workoutDurationMinutes: Int = 60,
    val workoutLocation: String = WorkoutLocation.HOME.name,
    val availableEquipment: String = "Bodyweight, Backpack, Yoga Mat",
    val preferredWorkoutDays: String = "Mon, Wed, Fri, Sat",
    val preferredRestDays: String = "Sun",
    val enjoyedExercises: String = "",
    val avoidedExercises: String = "",
    val currentSubjectsInput: String = "",
    val sem1Cgpa: String = "8.5",
    val dietType: String = DietType.VEG.name,
    val studyBreakMinutes: Int = 8,
    val recoveryBreakMinutes: Int = 20,
    val templateMode: String = TemplateMode.AI.name,
    val darkTheme: Boolean = true,
    val onboardingComplete: Boolean = false,
    val quietHoursEnabled: Boolean = true,
    val quietHoursStart: String = "22:30",
    val quietHoursEnd: String = "06:15",
    val xpTotal: Int = 0,
    val streakDays: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "razaberryId" to razaberryId,
            "username" to username.take(40),
            "displayName" to displayName.ifBlank { "Builder" }.take(80),
            "age" to age.coerceIn(10, 120),
            "ageBracket" to ageBracket,
            "collegeCourse" to collegeCourse.take(120),
            "academicYear" to academicYear.take(40),
            "fitnessLevel" to fitnessLevel,
            "gender" to gender,
            "primaryGoals" to primaryGoals.take(240),
            "fitnessObjectives" to fitnessObjectives.take(240),
            "physicalLimitations" to physicalLimitations.take(200),
            "wakeTimeMinutes" to wakeTimeMinutes.coerceIn(0, 1439),
            "bedTimeMinutes" to bedTimeMinutes.coerceIn(0, 1439),
            "collegeStartMinutes" to collegeStartMinutes.coerceIn(0, 1439),
            "collegeEndMinutes" to collegeEndMinutes.coerceIn(0, 1439),
            "commuteMinutesEachWay" to commuteMinutesEachWay.coerceIn(0, 300),
            "freePeriodsPerWeek" to freePeriodsPerWeek.coerceIn(0, 30),
            "breakfastMinutes" to breakfastMinutes.coerceIn(0, 1439),
            "lunchMinutes" to lunchMinutes.coerceIn(0, 1439),
            "dinnerMinutes" to dinnerMinutes.coerceIn(0, 1439),
            "dailyStudyHours" to dailyStudyHours.coerceIn(0.0, 12.0),
            "personalDevHours" to personalDevHours.coerceIn(0.0, 12.0),
            "availableFreeTimeHours" to availableFreeTimeHours.coerceIn(0.0, 12.0),
            "recurringCommitments" to recurringCommitments.take(240),
            "workoutStartMinutes" to workoutStartMinutes.coerceIn(0, 1439),
            "workoutDurationMinutes" to workoutDurationMinutes.coerceIn(15, 180),
            "workoutLocation" to workoutLocation,
            "availableEquipment" to availableEquipment.take(200),
            "preferredWorkoutDays" to preferredWorkoutDays.take(100),
            "preferredRestDays" to preferredRestDays.take(100),
            "enjoyedExercises" to enjoyedExercises.take(200),
            "avoidedExercises" to avoidedExercises.take(200),
            "currentSubjectsInput" to currentSubjectsInput.take(300),
            "sem1Cgpa" to sem1Cgpa.take(20),
            "dietType" to dietType,
            "studyBreakMinutes" to studyBreakMinutes.coerceIn(5, 30),
            "recoveryBreakMinutes" to recoveryBreakMinutes.coerceIn(10, 60),
            "templateMode" to templateMode,
            "darkTheme" to darkTheme,
            "onboardingComplete" to onboardingComplete,
            "quietHoursEnabled" to quietHoursEnabled,
            "quietHoursStart" to quietHoursStart,
            "quietHoursEnd" to quietHoursEnd,
            "xpTotal" to xpTotal.coerceAtLeast(0),
            "streakDays" to streakDays.coerceAtLeast(0),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class ScheduleBlock(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val title: String = "",
    val category: String = "Routine",
    val tier: String = BlockTier.SHOULD.name,
    val startMinutes: Int = 420,
    val endMinutes: Int = 450,
    val doneMeans: String = "",
    val status: String = BlockStatus.PENDING.name,
    val xpAwarded: Int = 0,
    val recoveryNote: String = "",
    val hiddenFromFriends: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "date" to date,
            "title" to title.take(160),
            "category" to category.take(40),
            "tier" to tier,
            "startMinutes" to startMinutes.coerceIn(0, 1439),
            "endMinutes" to endMinutes.coerceIn(0, 1440),
            "doneMeans" to doneMeans.take(240),
            "status" to status,
            "xpAwarded" to xpAwarded.coerceIn(0, 100),
            "recoveryNote" to recoveryNote.take(500),
            "hiddenFromFriends" to hiddenFromFriends,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class DayLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val mode: String = OperationalMode.STANDARD.name,
    val mustDone: Int = 0,
    val mustTotal: Int = 0,
    val shouldDone: Int = 0,
    val shouldTotal: Int = 0,
    val optDone: Int = 0,
    val optTotal: Int = 0,
    val minDayCompleted: Boolean = false,
    val pausedDay: Boolean = false,
    val pauseReason: String = "",
    val computedScore: Double = 0.0,
    val validDay: Boolean = false,
    val streakBonusGranted: Boolean = false,
    val xpEarned: Int = 0,
    val smallWin: String = "",
    val tinyLeak: String = "",
    val mustTop3: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "date" to date,
            "mode" to mode,
            "mustDone" to mustDone,
            "mustTotal" to mustTotal,
            "shouldDone" to shouldDone,
            "shouldTotal" to shouldTotal,
            "optDone" to optDone,
            "optTotal" to optTotal,
            "minDayCompleted" to minDayCompleted,
            "pausedDay" to pausedDay,
            "pauseReason" to pauseReason.take(120),
            "computedScore" to computedScore.coerceIn(0.0, 100.0),
            "validDay" to validDay,
            "streakBonusGranted" to streakBonusGranted,
            "xpEarned" to xpEarned,
            "smallWin" to smallWin.take(400),
            "tinyLeak" to tinyLeak.take(400),
            "mustTop3" to mustTop3.take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class AcademicSubject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val code: String = "",
    val scheduleDays: String = "Mon, Wed, Fri",
    val startTime: String = "09:00",
    val endTime: String = "10:00",
    val examDate: String = "",
    val difficulty: Int = 3,
    val confirmed: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "name" to name.take(120),
            "code" to code.take(30),
            "scheduleDays" to scheduleDays.take(60),
            "startTime" to startTime.take(20),
            "endTime" to endTime.take(20),
            "examDate" to examDate.take(20),
            "difficulty" to difficulty.coerceIn(1, 5),
            "confirmed" to confirmed,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class RevisionItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectName: String = "",
    val topic: String = "",
    val lastScore: Int = 3,
    val intervalDays: Int = 1,
    val nextReviewDate: String = "",
    val errorCategory: String = "Concept Gap",
    val errorNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "subjectName" to subjectName.take(120),
            "topic" to topic.take(160),
            "lastScore" to lastScore.coerceIn(0, 5),
            "intervalDays" to intervalDays.coerceIn(1, 90),
            "nextReviewDate" to nextReviewDate.take(20),
            "errorCategory" to errorCategory.take(40),
            "errorNote" to errorNote.take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class WorkoutLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val splitName: String = "",
    val focus: String = "",
    val durationMinutes: Int = 60,
    val rpe: Int = 7,
    val deloadWeek: Boolean = false,
    val exercisesSummary: String = "",
    val xpAwarded: Int = 25,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "date" to date,
            "splitName" to splitName.take(80),
            "focus" to focus.take(120),
            "durationMinutes" to durationMinutes.coerceIn(5, 240),
            "rpe" to rpe.coerceIn(1, 10),
            "deloadWeek" to deloadWeek,
            "exercisesSummary" to exercisesSummary.take(600),
            "xpAwarded" to xpAwarded,
            "notes" to notes.take(500),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class HaradaCell(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pillarIndex: Int = 0, // 0 = center main goal, 1..8 = 8 pillars
    val cellIndex: Int = 0,   // 0 = pillar header, 1..8 = micro-habits
    val title: String = "",
    val fallback2Min: String = "2-min version",
    val dimension: String = "Discipline & EQ",
    val checksSummary: String = "", // encoded "2026-12-21:DONE|2026-12-20:PARTIAL"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "pillarIndex" to pillarIndex.coerceIn(0, 8),
            "cellIndex" to cellIndex.coerceIn(0, 8),
            "title" to title.take(140),
            "fallback2Min" to fallback2Min.take(160),
            "dimension" to dimension.take(60),
            "checksSummary" to checksSummary.take(1000),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class AnnualResolution(
    @DocumentId val id: String = "",
    val userId: String = "",
    val year: Int = 2027,
    val category: String = "Academics",
    val title: String = "",
    val description: String = "",
    val why: String = "",
    val baseline: String = "",
    val targetOutcome: String = "",
    val deadline: String = "",
    val monthlyMilestones: String = "",
    val weeklyActions: String = "",
    val progressPercent: Int = 0,
    val priority: String = "High",
    val status: String = "ACTIVE", // ACTIVE, COMPLETED, DRAFT_AI, ARCHIVED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "year" to year.coerceIn(2024, 2100),
            "category" to category.take(60),
            "title" to title.take(160),
            "description" to description.take(500),
            "why" to why.take(400),
            "baseline" to baseline.take(200),
            "targetOutcome" to targetOutcome.take(200),
            "deadline" to deadline.take(30),
            "monthlyMilestones" to monthlyMilestones.take(600),
            "weeklyActions" to weeklyActions.take(600),
            "progressPercent" to progressPercent.coerceIn(0, 100),
            "priority" to priority.take(20),
            "status" to status,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class SkillEvidence(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dimension: String = "",
    val skillName: String = "",
    val tier: String = EvidenceTier.A.code,
    val level: Int = 1,
    val provisional: Boolean = false,
    val description: String = "",
    val recordedDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "dimension" to dimension.take(60),
            "skillName" to skillName.take(120),
            "tier" to tier,
            "level" to level.coerceIn(0, 5),
            "provisional" to provisional,
            "description" to description.take(500),
            "recordedDate" to recordedDate.take(20),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class JournalEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val entryType: String = "JOURNAL", // JOURNAL, CHARACTER_QS, DILEMMA, READING, SPEAKING, FINTECH, WORKSHEET
    val title: String = "",
    val content: String = "",
    val date: String = "",
    val score: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "entryType" to entryType.take(40),
            "title" to title.take(160),
            "content" to content.take(4000),
            "date" to date.take(20),
            "score" to score.coerceIn(0, 100),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class HerRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val recordType: String = "PERIOD_LOG", // PROFILE, PERIOD_LOG, WELLNESS_LOG, PREFS
    val date: String = "",
    val endDate: String = "",
    val cycleLength: Int = 28,
    val periodDuration: Int = 5,
    val regularCycle: Boolean = true,
    val currentlyMenstruating: Boolean = true,
    val herEnabled: Boolean = true,
    val flowLevel: String = "Medium",
    val cramps: Int = 2,
    val energy: Int = 3,
    val mood: String = "Calm",
    val stress: Int = 2,
    val sleepQuality: Int = 4,
    val exerciseComfort: String = "Light workout",
    val symptoms: String = "",
    val notes: String = "",
    val autoAdjustMode: String = "Keep normal schedule",
    val workoutComfortMode: String = "Normal workout",
    val discreetReminders: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "recordType" to recordType,
            "date" to date.take(20),
            "endDate" to endDate.take(20),
            "cycleLength" to cycleLength.coerceIn(15, 60),
            "periodDuration" to periodDuration.coerceIn(1, 15),
            "regularCycle" to regularCycle,
            "currentlyMenstruating" to currentlyMenstruating,
            "herEnabled" to herEnabled,
            "flowLevel" to flowLevel.take(30),
            "cramps" to cramps.coerceIn(0, 5),
            "energy" to energy.coerceIn(0, 5),
            "mood" to mood.take(40),
            "stress" to stress.coerceIn(0, 5),
            "sleepQuality" to sleepQuality.coerceIn(0, 5),
            "exerciseComfort" to exerciseComfort.take(40),
            "symptoms" to symptoms.take(300),
            "notes" to notes.take(1000),
            "autoAdjustMode" to autoAdjustMode.take(60),
            "workoutComfortMode" to workoutComfortMode.take(60),
            "discreetReminders" to discreetReminders,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val razaberryId: String = "",
    val username: String = "",
    val displayName: String = "",
    val college: String = "",
    val xpTotal: Int = 0,
    val streakDays: Int = 0,
    val doingNow: String = "Active on LifeOS",
    val shareAcademic: Boolean = true,
    val shareWorkout: Boolean = true,
    val shareStudy: Boolean = true,
    val shareExams: Boolean = false,
    val shareFreeTime: Boolean = true,
    val shareBusyOnly: Boolean = false,
    val shareMeals: Boolean = false,
    val sharingEnabled: Boolean = true,
    val sharedDays: String = "Mon,Tue,Wed,Thu,Fri,Sat,Sun",
    val connectNotificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toFirestoreMap(isCreate: Boolean): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "razaberryId" to razaberryId.take(32),
            "username" to username.ifBlank { "user" }.take(40),
            "displayName" to displayName.ifBlank { "Builder" }.take(80),
            "college" to college.take(120),
            "xpTotal" to xpTotal.coerceAtLeast(0),
            "streakDays" to streakDays.coerceAtLeast(0),
            "doingNow" to doingNow.take(120),
            "shareAcademic" to shareAcademic,
            "shareWorkout" to shareWorkout,
            "shareStudy" to shareStudy,
            "shareExams" to shareExams,
            "shareFreeTime" to shareFreeTime,
            "shareBusyOnly" to shareBusyOnly,
            "shareMeals" to shareMeals,
            "sharingEnabled" to sharingEnabled,
            "sharedDays" to sharedDays.take(60),
            "connectNotificationsEnabled" to connectNotificationsEnabled,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) base["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val fromRazaberryId: String = "",
    val toUid: String = "",
    val toName: String = "",
    val toRazaberryId: String = "",
    val status: String = "PENDING",
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val uidA: String = "",
    val uidB: String = "",
    val userAName: String = "",
    val userBName: String = "",
    val userARazaberryId: String = "",
    val userBRazaberryId: String = "",
    val participantUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedBlockSummary(
    val title: String = "",
    val category: String = "",
    val startMinutes: Int = 0,
    val endMinutes: Int = 0
)

@Keep
@IgnoreExtraProperties
data class SharedSchedule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "",
    val friendUids: List<String> = emptyList(),
    val doingNow: String = "",
    val blocks: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SharedActivity(
    @DocumentId val id: String = "",
    val title: String = "",
    val activityType: String = "Group Study",
    val date: String = "",
    val startMinutes: Int = 1020,
    val endMinutes: Int = 1080,
    val description: String = "",
    val location: String = "",
    val creatorUid: String = "",
    val partnerUid: String = "",
    val participantUids: List<String> = emptyList(),
    val creatorApproved: Boolean = true,
    val partnerApproved: Boolean = false,
    val status: String = "PROPOSED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorRazaberryId: String = "",
    val visibility: String = PostVisibility.FRIENDS.name,
    val visibleToUids: List<String> = emptyList(),
    val activityTitle: String = "",
    val doingNow: String = "",
    val milestoneNote: String = "",
    val xpTotal: Int = 0,
    val streakDays: Int = 0,
    val fireCount: Int = 0,
    val clapCount: Int = 0,
    val muscleCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
