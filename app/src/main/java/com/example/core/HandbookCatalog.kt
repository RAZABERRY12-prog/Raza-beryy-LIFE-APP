package com.example.core

data class ExerciseGuide(
    val name: String,
    val muscleGroup: String,
    val plainExplanation: String,
    val formCues: String,
    val commonMistakes: String,
    val beginnerModification: String,
    val equipment: String,
    val safetyNote: String
)

data class WorkoutDayTemplate(
    val dayLabel: String,
    val focus: String,
    val muscleGroups: String,
    val exercises: List<String>,
    val estimatedMinutes: Int,
    val restDay: Boolean = false
)

data class HaradaStarterPillar(
    val pillarIndex: Int,
    val title: String,
    val dimension: String,
    val starterHabits: List<Pair<String, String>> // title to 2-min fallback
)

data class WorksheetSpec(
    val code: String,
    val title: String,
    val prompt: String
)

data class HerPhaseInfo(
    val name: String,
    val typicalDays: String,
    val summary: String,
    val gentleNote: String
)

object HandbookCatalog {

    val twelveDimensions = listOf(
        "Academic Mastery",
        "Technical & DSA",
        "Fintech & Finance",
        "Entrepreneurship",
        "Communication",
        "Social Confidence",
        "Physical Fitness",
        "Sleep & Recovery",
        "Environment & Order",
        "Discipline & EQ",
        "Ethics & Character",
        "Reading & Synthesis"
    )

    val fourteenResolutionCategories = listOf(
        "Academics",
        "Programming/Tech",
        "AI & Emerging Tech",
        "Fintech & Entrepreneurship",
        "Financial Literacy",
        "Communication & Public Speaking",
        "Fitness & Health",
        "Reading & Intellectual Dev",
        "Discipline & Consistency",
        "Social Skills & Relationships",
        "Personal Ethics & Morality",
        "Creativity & Hobbies",
        "Leadership & Networking",
        "General Life Experiences"
    )

    val fitnessSafetyRule =
        "Never prescribe advanced training to beginners. Never train through sharp joint pain, chest pain, dizziness, or unusual breathlessness. WHO 2020 adults guideline: 150–300 min moderate aerobic + 2+ strength days/wk. Train at RPE 7–8 (2–3 clean reps left in tank). Every 4th week is a Deload Week (half sets)."

    val beginnerBodyweightStrengthA = listOf(
        "Bodyweight Squat: 3×8–12 (60s rest)",
        "Incline Push-up: 3×6–12 (60s rest)",
        "Glute Bridge: 3×12–15 (45s rest)",
        "Backpack Row: 3×8–12 (60s rest)",
        "Plank: 3×20–40s (45s rest)",
        "Bird Dog: 2×8/side (30s rest)"
    )

    val beginnerBodyweightStrengthB = listOf(
        "Reverse Lunge: 3×8/leg (60s rest)",
        "Push-up (knees/full): 3×(max-2) (60s rest)",
        "Single-leg Hip Hinge: 3×10/leg (45s rest)",
        "Dead Bug: 3×8/side (30s rest)",
        "Side Plank: 2×20s/side (30s rest)",
        "Calf Raise: 3×15 (30s rest)"
    )

    val dailyMobility8Min = listOf(
        "Cat-Cow (60s)",
        "Hip Flexor Lunge Stretch (60s/side)",
        "Chin Tucks (10 reps)",
        "Hamstring Stretch (60s/side)",
        "Thoracic Rotations (8/side)",
        "Wall Angels (10 slow reps)"
    )

    val cardio12WeekProgression = listOf(
        "Weeks 1–4: Brisk walk 25–30 min (nasal breathing pace)",
        "Weeks 5–8: Walk–jog intervals (1m easy jog / 2m walk × 8)",
        "Weeks 9–12: Continuous easy jog 15–20 min (conversational pace)"
    )

    val splitNames = listOf(
        "Beginner 3-Day (A/B Home)",
        "Full-Body (3-Day)",
        "Upper / Lower (4-Day)",
        "Push / Pull / Legs (PPL)",
        "Balanced 4-Day Aesthetic"
    )

    fun generateWeeklySplit(splitName: String, isDeloadWeek: Boolean = false): List<WorkoutDayTemplate> {
        val factorNote = if (isDeloadWeek) " [DELOAD: Half Sets, RPE 6]" else " [RPE 7–8, 5m Warm-Up & Cool-Down]"
        return when (splitName) {
            "Full-Body (3-Day)" -> listOf(
                WorkoutDayTemplate("Mon", "Full Body A$factorNote", "Legs, Chest, Back, Core", beginnerBodyweightStrengthA, 55),
                WorkoutDayTemplate("Tue", "Active Walk & 8m Mobility", "Aerobic + Mobility", dailyMobility8Min, 30, restDay = true),
                WorkoutDayTemplate("Wed", "Full Body B$factorNote", "Legs, Chest, Posterior, Core", beginnerBodyweightStrengthB, 55),
                WorkoutDayTemplate("Thu", "Active Rest & Mobility", "Recovery", dailyMobility8Min, 15, restDay = true),
                WorkoutDayTemplate("Fri", "Full Body A+$factorNote", "Legs, Chest, Back, Core", beginnerBodyweightStrengthA, 60),
                WorkoutDayTemplate("Sat", "Cardio Progression + Core", "Aerobic + Core", cardio12WeekProgression, 40),
                WorkoutDayTemplate("Sun", "Sacred Rest Day", "Recovery", listOf("Full recovery walk + stretching"), 20, restDay = true)
            )
            "Upper / Lower (4-Day)" -> listOf(
                WorkoutDayTemplate("Mon", "Upper Strength$factorNote", "Chest, Back, Shoulders, Arms", listOf("Push-ups / Bench Press 3×8–12", "Seated / Backpack Rows 3×8–12", "Shoulder Press 3×8–12", "Bicep Curls 2×12"), 60),
                WorkoutDayTemplate("Tue", "Lower Strength$factorNote", "Legs, Glutes, Calves, Core", listOf("Squats 3×8–12", "Reverse Lunges 3×8/leg", "Single-leg Hip Hinge 3×10/leg", "Plank 3×30s"), 60),
                WorkoutDayTemplate("Wed", "Cardio & 8m Mobility", "Aerobic + Recovery", dailyMobility8Min, 35, restDay = true),
                WorkoutDayTemplate("Thu", "Upper Hypertrophy$factorNote", "Chest, Back, Shoulders, Triceps", listOf("Incline Push-ups 3×10–15", "Lat Pulldowns / Assisted Pull-ups 3×8–12", "Lateral Raises 3×12–15", "Triceps Pushdowns 2×12"), 60),
                WorkoutDayTemplate("Fri", "Lower & Core$factorNote", "Quads, Hamstrings, Core", listOf("Leg Press / Split Squat 3×10", "Leg Curls 3×12", "Calf Raises 3×15", "Dead Bug + Bird Dog 3×10"), 55),
                WorkoutDayTemplate("Sat", "Zone-2 Cardio", "Aerobic", cardio12WeekProgression, 35),
                WorkoutDayTemplate("Sun", "Sacred Rest Day", "Recovery", listOf("Light walk & mobility"), 20, restDay = true)
            )
            "Push / Pull / Legs (PPL)" -> listOf(
                WorkoutDayTemplate("Mon", "Push$factorNote", "Chest, Shoulders, Triceps", listOf("Dumbbell Chest Press 3×8–12", "Incline Push-ups 3×10", "Shoulder Press 3×8–12", "Lateral Raises 3×12", "Overhead Extensions 2×12"), 60),
                WorkoutDayTemplate("Tue", "Pull$factorNote", "Back, Rear Delts, Biceps", listOf("Lat Pulldowns 3×8–12", "Seated Rows 3×10", "Rear Delt Raises 3×12", "Hammer Curls 3×12"), 60),
                WorkoutDayTemplate("Wed", "Legs & Core$factorNote", "Quads, Hamstrings, Calves, Core", listOf("Squats 3×8–12", "Lunges 3×8/leg", "Leg Curls 3×12", "Calf Raises 3×15", "Planks 3×35s"), 60),
                WorkoutDayTemplate("Thu", "Rest & 8m Mobility", "Recovery", dailyMobility8Min, 20, restDay = true),
                WorkoutDayTemplate("Fri", "Push / Upper Mix$factorNote", "Chest, Shoulders, Arms", listOf("Machine Chest Press 3×10", "Assisted Dips 3×8", "Front Raises 2×12"), 55),
                WorkoutDayTemplate("Sat", "Pull & Cardio$factorNote", "Back, Biceps, Aerobic", listOf("Dumbbell Rows 3×10/side", "Cable Curls 3×12", "25m Brisk Walk / Intervals"), 55),
                WorkoutDayTemplate("Sun", "Sacred Rest Day", "Recovery", listOf("Sleep & light mobility"), 20, restDay = true)
            )
            "Balanced 4-Day Aesthetic" -> listOf(
                WorkoutDayTemplate("Mon", "Upper Aesthetic (Chest/Back)$factorNote", "Chest, Back, Rear Delts", listOf("Incline Push-ups / Press 3×8–12", "Lat Pulldowns 3×8–12", "Dumbbell Flyes 3×12", "Seated Rows 3×10"), 60),
                WorkoutDayTemplate("Tue", "Lower & Core$factorNote", "Quads, Glutes, Core", listOf("Squats 3×8–12", "Glute Bridges 3×15", "Calf Raises 3×15", "Dead Bug 3×10/side"), 55),
                WorkoutDayTemplate("Wed", "8m Mobility + Zone 2", "Aerobic", cardio12WeekProgression, 35, restDay = true),
                WorkoutDayTemplate("Thu", "Shoulders & Arms$factorNote", "Shoulders, Biceps, Triceps", listOf("Shoulder Press 3×8–12", "Lateral Raises 3×12–15", "Dumbbell Curls 3×10", "Triceps Pushdowns 3×12"), 55),
                WorkoutDayTemplate("Fri", "Full-Body Conditioning$factorNote", "Full Body + Core", listOf("Step-ups 3×10/leg", "Push-ups 3×(max-2)", "Backpack Rows 3×10", "Side Plank 2×25s/side"), 55),
                WorkoutDayTemplate("Sat", "Aerobic + Flexibility", "Cardio & Mobility", dailyMobility8Min + cardio12WeekProgression.take(1), 40),
                WorkoutDayTemplate("Sun", "Sacred Rest Day", "Recovery", listOf("Restorative walk"), 15, restDay = true)
            )
            else -> listOf( // Beginner 3-Day (A/B Home)
                WorkoutDayTemplate("Mon", "Strength A (Home)$factorNote", "Legs, Push, Pull, Core", beginnerBodyweightStrengthA, 50),
                WorkoutDayTemplate("Tue", "12-Wk Cardio + 8m Mobility", "Aerobic + Mobility", cardio12WeekProgression.take(1) + dailyMobility8Min.take(3), 30, restDay = true),
                WorkoutDayTemplate("Wed", "Strength B (Home)$factorNote", "Legs, Push, Hinge, Core", beginnerBodyweightStrengthB, 50),
                WorkoutDayTemplate("Thu", "8m Daily Mobility", "Joint Health", dailyMobility8Min, 15, restDay = true),
                WorkoutDayTemplate("Fri", "Strength A (Home)$factorNote", "Legs, Push, Pull, Core", beginnerBodyweightStrengthA, 50),
                WorkoutDayTemplate("Sat", "Brisk Walk / Jog Intervals", "WHO Aerobic Base", cardio12WeekProgression, 30),
                WorkoutDayTemplate("Sun", "Sacred Rest Day", "Recovery", listOf("Full rest & sleep protection"), 15, restDay = true)
            )
        }
    }

    val exerciseLibraryGroups = listOf("All", "Chest", "Back", "Shoulders", "Arms", "Legs", "Core", "Full Body")

    val exerciseLibrary = listOf(
        // Chest
        ExerciseGuide("Push-ups", "Chest", "Classic horizontal push building chest, front shoulders, and triceps.", "Hands slightly wider than shoulders, glutes squeezed, elbows ~45° back, chest touches 2cm above floor.", "Sagging lower back or flaring elbows to 90°.", "Elevate hands on desk/wall (Incline Push-up) or perform from knees.", "Bodyweight", "Stop immediately if sharp wrist or front shoulder pain occurs."),
        ExerciseGuide("Incline push-ups", "Chest", "Beginner-friendly push-up pressing off a sturdy elevated bench or desk.", "Maintain straight head-to-heel line, brace core, lower chest to bench edge.", "Sliding feet back too far or shrugging shoulders up.", "Use higher wall angle first, then lower surface gradually.", "Sturdy bench or desk", "Verify surface cannot slide before loading."),
        ExerciseGuide("Dumbbell chest press", "Chest", "Controlled dumbbell press on bench/floor for balanced chest strength.", "Pin shoulder blades down/back, press evenly without clanking weights.", "Bouncing elbows off floor or arching lower back excessively.", "Use floor press to limit shoulder hyperextension.", "Dumbbells + bench/mat", "Keep wrists neutral and use manageable weight (RPE 7–8)."),
        ExerciseGuide("Machine chest press", "Chest", "Guided seated press offering stability for beginners learning chest recruitment.", "Adjust seat so handles align with mid-chest, push smoothly.", "Letting shoulders roll forward at lockout.", "Start with light pin weight for 12 clean reps.", "Chest press machine", "Adjust seat height before sitting."),
        ExerciseGuide("Dumbbell flyes", "Chest", "Chest isolation arc focusing on controlled stretch and squeeze.", "Soft 15° elbow bend maintained throughout arc; open until gentle chest stretch.", "Straightening elbows completely or dropping weights too deep.", "Perform floor flyes so elbows stop safely on mat.", "Dumbbells + bench", "Never overstretch front shoulder capsule."),
        // Back
        ExerciseGuide("Lat pulldowns", "Back", "Vertical pull targeting lats and upper back posture.", "Lean back 10°, pull bar to upper chest by driving elbows down.", "Swinging torso or pulling behind neck.", "Use neutral grip or lighter weight with 2s pause at bottom.", "Cable lat pulldown", "Avoid behind-the-neck pulldowns."),
        ExerciseGuide("Seated rows", "Back", "Horizontal pull strengthening mid-back and countering desk slouch.", "Sit tall, retract shoulder blades first, pull handle to lower ribs.", "Rounding lumbar spine or shrugging traps.", "Pause 1 second at chest before slow 2-second return.", "Cable row / resistance band", "Keep torso upright, no jerking."),
        ExerciseGuide("Assisted pull-ups", "Back", "Vertical bodyweight pull scaled via machine or band assistance.", "Start from dead hang with active shoulders, pull chest toward bar.", "Half-reps or kicking legs for momentum.", "Use heavier band or eccentric slow lowering (3–4s).", "Pull-up bar + band/machine", "Discontinue if elbow tendon feels sharp pinch."),
        ExerciseGuide("Dumbbell rows", "Back", "Unilateral row (or backpack row at home) for lats and core anti-rotation.", "Hinge hips flat, pull weight toward hip pocket, keep neck neutral.", "Twisting torso excessively to heave weight.", "Brace opposite hand firmly on bench/chair.", "Dumbbell or loaded backpack", "Keep lower back flat, never rounded."),
        // Shoulders
        ExerciseGuide("Shoulder press", "Shoulders", "Overhead press developing deltoid strength and scapular stability.", "Brace abs and glutes, press slightly forward of ears without rib flare.", "Hyperextending lower back to finish the rep.", "Perform seated with back support or light dumbbells.", "Dumbbells / water bottles", "Stop if overhead impingement occurs."),
        ExerciseGuide("Lateral raises", "Shoulders", "Side-delt raise improving shoulder width and posture.", "Lead softly with elbows up to shoulder height, pinkies slightly lower than thumbs.", "Swinging hips or lifting above shoulder height with traps.", "Use 2–3kg or resistance band with slow tempo.", "Light dumbbells / band", "Use light load; keep neck relaxed."),
        ExerciseGuide("Front raises", "Shoulders", "Controlled anterior deltoid raise.", "Raise weight to eye level with straight braced core, lower slowly.", "Using body momentum to swing weights up.", "Alternate arms to reduce lower-back fatigue.", "Light dumbbells", "Avoid heavy loads if front shoulder feels tender."),
        ExerciseGuide("Rear delt exercises", "Shoulders", "Reverse fly / face-pull patterns correcting rounded desk shoulders.", "Hinge forward or pull band to forehead, squeeze upper back.", "Shrugging upper traps instead of squeezing rear shoulders.", "Use light resistance band or bodyweight Y-T-W raises.", "Light dumbbells / band", "Focus on mind-muscle control over weight."),
        // Arms
        ExerciseGuide("Dumbbell curls", "Arms", "Bicep curl with elbows pinned gently by ribs.", "Supinate palms up smoothly, lower with 2-second control.", "Swinging elbows forward or leaning back.", "Sit upright or brace back against wall.", "Dumbbells / loaded bag", "Avoid locking elbows aggressively."),
        ExerciseGuide("Hammer curls", "Arms", "Neutral-grip curl targeting biceps and forearms.", "Palms face each other throughout; lift without wrist bending.", "Dropping weights rapidly on eccentric.", "Perform alternating reps for better focus.", "Dumbbells", "Keep wrists straight."),
        ExerciseGuide("Cable curls", "Arms", "Constant-tension bicep curl using pulley stack.", "Stand tall 1 step back, curl smoothly toward shoulders.", "Pulling elbows backward.", "Start with light cable plate.", "Cable machine / band", "Control return path."),
        ExerciseGuide("Triceps pushdowns", "Arms", "Elbow-extension pressdown targeting triceps cleanly.", "Pin elbows to sides, extend forearms fully, return to 90°.", "Letting shoulders hunch forward.", "Use rope attachment for wrist comfort.", "Cable / high band anchor", "Keep elbows stationary."),
        ExerciseGuide("Overhead extensions", "Arms", "Long-head triceps stretch and extension overhead.", "Keep upper arms tucked near ears, extend smoothly.", "Flaring elbows wide or arching lower back.", "Perform single-arm seated for control.", "Dumbbell / band", "Stop if elbow joint aches."),
        ExerciseGuide("Assisted dips", "Arms", "Compound triceps and lower-chest press with machine/band support.", "Lean slightly forward, lower until upper arms parallel floor.", "Dropping shoulders deep past comfortable mobility.", "Start with bench dips (feet bent) first.", "Dip station / sturdy chair", "Never drop below comfortable shoulder depth."),
        // Legs
        ExerciseGuide("Squats", "Legs", "Foundational lower-body pattern for quads, glutes, and bone density.", "Feet shoulder-width, knees track over toes, chest proud, sit back/down.", "Knees caving inward (valgus) or heels lifting.", "Squat to a chair (Box Squat) to master depth safely.", "Bodyweight / goblet dumbbell", "Keep heels grounded; stop on knee pain."),
        ExerciseGuide("Lunges", "Legs", "Single-leg strength & balance builder (Reverse Lunge preferred for knees).", "Step back softly, drop back knee toward floor, drive through front heel.", "Front knee shooting far past toes with heel lift.", "Hold wall or chair lightly for balance.", "Bodyweight / dumbbells", "Prefer reverse lunges if knees are sensitive."),
        ExerciseGuide("Leg press", "Legs", "Machine lower-body press supporting heavy load without spinal shear.", "Place feet mid-sled, lower until 90° knee bend, press through full foot.", "Letting tailbone curl off seat pad at bottom.", "Keep range strictly where lower back stays glued to pad.", "Leg press machine", "NEVER lock knees hard at top."),
        ExerciseGuide("Leg curls", "Legs", "Isolated hamstring curl balancing quad-dominant sitting.", "Keep hips pressed into pad, curl smoothly, 2s lower.", "Lifting hips off pad to cheat rep.", "Single-leg slow tempo with light pin.", "Leg curl machine / slider", "Control stretch at bottom."),
        ExerciseGuide("Calf raises", "Legs", "Ankle stability and lower-leg endurance builder.", "Pause 1s at bottom stretch and 1s at top squeeze.", "Bouncing quickly through Achilles tendon.", "Hold wall on two feet before progressing to single-leg.", "Step edge / floor", "Avoid bouncing."),
        // Core
        ExerciseGuide("Planks", "Core", "Anti-extension core brace protecting spine.", "Forearms under shoulders, squeeze glutes & quads, breathe steadily.", "Hips sagging toward floor or piking high.", "Drop to knees or elevate forearms on bench.", "Yoga mat", "Stop if lower back aches rather than abs."),
        ExerciseGuide("Dead bugs", "Core", "Deep core stability drill teaching neutral spine under limb motion.", "Press lower back flat into floor; exhale as opposite arm & leg extend.", "Letting lower back arch off the mat.", "Keep knees bent and tap heel closer to glutes.", "Yoga mat", "Maintain flat lumbar contact throughout."),
        ExerciseGuide("Bird dogs", "Core", "Posterior-chain and anti-rotation spinal stabilizer.", "On all fours, reach opposite arm & leg long without twisting hips.", "Swinging leg too high and arching lumbar.", "Extend leg only first, then add arm.", "Yoga mat", "Move slowly for 2s hold."),
        ExerciseGuide("Crunches", "Core", "Controlled upper-abdominal flexion without neck pull.", "Fingertips lightly by ears, curl ribs toward pelvis, exhale.", "Yanking neck forward with hands.", "Slide hands up thighs instead of behind head.", "Yoga mat", "Zero neck strain; keep chin off chest."),
        // Full Body
        ExerciseGuide("Bodyweight squats", "Full Body", "Accessible whole-lower-body movement usable anytime as an energy reset.", "Smooth tempo 2s down, 1s up, brace core.", "Rushing reps with shallow depth.", "Use chair touch-and-go.", "None", "Pain-free depth only."),
        ExerciseGuide("Step-ups", "Full Body", "Unilateral stair/box climb building athletic balance and glute power.", "Plant whole foot on step, drive up without pushing off back toes.", "Pushing strongly off back foot.", "Use low stair step first.", "Sturdy step / bench", "Ensure box cannot tip."),
        ExerciseGuide("Beginner-friendly full-body circuits", "Full Body", "2–3 rounds of Squat + Incline Push-up + Row + Plank with 60s rest.", "Prioritize crisp form on every rep over speed (RPE 7–8).", "Turning circuit into sloppy exhaustion.", "Take 90s rest between stations.", "Bodyweight / backpack", "Hydrate and stop if dizzy.")
    )

    val haradaStarterPillars = listOf(
        HaradaStarterPillar(1, "P1 Academic Excellence", "Academic Mastery", listOf(
            "15m same-day blank-page recall" to "Write 3 key concepts from memory",
            "Log 1 entry in 3m Error Notebook" to "Note 1 mistake cause (gap/careless)",
            "5m preview before lecture" to "Skim today's heading list",
            "Cornell 2-col notes + sketch" to "Add 1 margin question",
            "30m closed-note PYQ/problem set" to "Solve 1 past question closed-note",
            "Clear 1 SM-2 spaced review" to "Review 2 flashcards",
            "Mark 1 faculty doubt to ask" to "Write 1 clear question",
            "Start assignments 48h+ early" to "Create file & outline"
        )),
        HaradaStarterPillar(2, "P2 Technical Mastery", "Technical & DSA", listOf(
            "Code 5 days/week (UMPIRE)" to "Read problem & list 2 edge cases",
            "Respect 20-min struggle timer" to "Write pseudocode for 5 min",
            "Push 1 meaningful Git commit" to "Stage & document 1 small change",
            "Advance 1 active CSE project" to "Complete 1 tiny subtask",
            "Redo hinted problems D+1 / D+7" to "Dry-run previous solution",
            "Read official docs (15m)" to "Read 1 API reference section",
            "Linux/Git CLI fluency drill" to "Run 2 git/shell commands",
            "Rubber-duck explain aloud" to "Explain Big-O in 30 seconds"
        )),
        HaradaStarterPillar(3, "P3 Fintech & Finance", "Fintech & Finance", listOf(
            "Study 1 Varsity/RBI module" to "Read 1 financial concept card",
            "Track daily rupees honestly" to "Log today's spend in 30s",
            "Analyze 1 UPI/NPCI flow" to "Trace 1 payment step",
            "Verify monthly budget check" to "Check remaining weekly allowance",
            "Review RBI/SEBI/DPDP guideline" to "Read 1 safety bullet",
            "Paper P&L simulation only" to "Zero debt/leverage/F&O check",
            "Compute 1 unit economics case" to "Check CAC vs LTV formula",
            "Zero OTP/PIN sharing vigilance" to "Verify 2FA & scam awareness"
        )),
        HaradaStarterPillar(4, "P4 Entrepreneurship", "Entrepreneurship", listOf(
            "Log 1 real campus/user problem" to "Note 1 daily friction point",
            "Run Mom Test user conversation" to "Ask 1 past-behavior question",
            "Write 1 testable hypothesis" to "Define 1 assumption",
            "Scope MVP (<4 weeks rule)" to "Cut 1 unnecessary feature",
            "Read 10p business/product book" to "Read 2 pages",
            "Check contribution margin math" to "List variable cost items",
            "Practice 2-min crisp pitch" to "Say 1-sentence value prop",
            "Pre-mortem failure reflection" to "List 1 top project risk"
        )),
        HaradaStarterPillar(5, "P5 Communication & Social", "Communication", listOf(
            "Daily 15m speaking drill" to "60s PREP impromptu out loud",
            "Cut filler openers (um/like)" to "3-second pause before replying",
            "Name the feeling, not accusation" to "Use 'I noticed...' framing",
            "Verbally confirm key takeaways" to "Recap 1 action item",
            "Greet service staff warmly" to "Say thank you by name/eye contact",
            "Pass spotlight when interrupted" to "Invite quieter peer back in",
            "Send 1 zero-ask appreciation" to "Send 1 genuine thank-you text",
            "Close doors quietly / warmth" to "Mindful shared-space courtesy"
        )),
        HaradaStarterPillar(6, "P6 Health & Recovery", "Physical Fitness", listOf(
            "Evening 5:00 PM workout / walk" to "8-min daily mobility sequence",
            "Protect 7.5h sleep window" to "Digital sunset 15m before bed",
            "Hydrate 2.5L+ through day" to "Drink 1 glass on waking",
            "Protein & whole-food meals" to "Add 1 fruit/veg serving",
            "Post-college 15m NSDR unwind" to "5 deep physiological sighs",
            "Train RPE 7–8 (never pain)" to "Do 10 bodyweight squats",
            "Morning sunlight within 30m" to "Step to window/balcony 2m",
            "Weekly Deload / rest respect" to "Mark planned rest guilt-free"
        )),
        HaradaStarterPillar(7, "P7 Discipline & EQ", "Discipline & EQ", listOf(
            "Pick up 1 stray item crossing rooms" to "Align shoes & bag at door",
            "Wipe phone/keyboard daily" to "Clear 1 digital clutter item",
            "Arrive 5 min early to class" to "Leave 5 min earlier",
            "Nightly 1 Small Win + 1 Tiny Leak" to "Write 1 honest sentence",
            "90-second emotional pause" to "Breathe 90s before reacting",
            "20-second friction reduction" to "Prep study desk the night before",
            "Non-punitive 5-step recovery" to "Pick 2-min start on missed task",
            "Zero shame streak mindset" to "Log Planned Pause when ill/busy"
        )),
        HaradaStarterPillar(8, "P8 Character & Knowledge", "Ethics & Character", listOf(
            "Pick up 1 piece of litter daily" to "Leave space cleaner than found",
            "Doorway posture check" to "Roll shoulders back at doorway",
            "Answer 5 daily character Qs" to "Answer Q1 honestly (Y/P/N)",
            "Practice monthly focus virtue" to "Apply virtue in 1 interaction",
            "Steelman opposing viewpoint" to "State opponent's best point",
            "Read 15p non-textbook book" to "Read 1 page + 1 note",
            "Saturday ethical dilemma check" to "Identify stakeholders affected",
            "Support peer without credit" to "Share 1 helpful resource"
        ))
    )

    val cse4YearRoadmap = listOf(
        "Year 1 — Foundation" to "C, Python, Git, Linux. Projects: P1 Student Record Manager, P2 Expense Tracker CLI, P3 Personal Portfolio.",
        "Year 2 — Skill Acquisition" to "DSA, OOP, DBMS/SQL, OS/CN, Web. Projects: P4 Budget App, P5 Mock UPI Simulator, P6 Campus Problem Solver.",
        "Year 3 — Specialisation" to "Backend / Cloud / Fintech, AI/ML, or Security. Projects: P7 Capstone System, P8 Open Source / Research Paper.",
        "Year 4 — Launch" to "Interview DSA, System Design, Tax/ITR literacy, 6-month Emergency Fund."
    )

    val academic8StepProtocol = listOf(
        "1. 5m Preview (headings, objectives, summary before reading)",
        "2. Cornell 2-Column Notes + Dual Coding sketches",
        "3. 15m Same-Day Blank-Page Recall (close book, reconstruct)",
        "4. 30m Closed-Note Practice Problems",
        "5. 3m Error Notebook (tag: Concept Gap / Careless / Time / Memory)",
        "6. SM-2 / Leitner Spaced Review (Day 1 → 3 → 7 → 14 → 30; score ≤3 resets to Day 1)",
        "7. Saturday 60m Interleaving (mix 3 distinct topics)",
        "8. Exam Rehearsal (T-21 Green/Amber/Red map + 5-Pass Method)"
    )

    val umpireProtocolSteps = listOf(
        "U — Understand: Restate constraints + write 2 edge cases before coding",
        "M — Match: Identify underlying pattern (Two Pointers, BFS, DP, Stack, etc.)",
        "P — Plan: Write clean pseudocode + start 20-minute struggle timer",
        "I — Implement: Code cleanly with meaningful variable names",
        "R — Review: Dry-run with sample input, Rubber-Duck Debug, verify Time/Space Big-O",
        "E — Evaluate: Git commit + schedule D+1 & D+7 redo if any hint was used (Max 2 active tech tracks & 1 active project)"
    )

    val commDailyDrills = mapOf(
        "Mon" to "PREP Impromptu (Point → Reason → Example → Point) — 15m",
        "Tue" to "Read Aloud + 5 Precision Vocabulary Words — 15m",
        "Wed" to "2-Minute Technical Concept Explain (zero jargon) — 15m",
        "Thu" to "90-Second Personal/Project Story (SCQA arc) — 15m",
        "Fri" to "Professional Email & Crisp Summary Rewrite — 15m",
        "Sat" to "Recorded Speaking Challenge + 7-Point Rubric Self-Audit — 15m",
        "Sun" to "Rest / Casual Active Listening & Feedback"
    )

    val socialConfidenceLadder = listOf(
        "Step 1: Warm eye contact & greeting with staff/peers (advance after 3×)",
        "Step 2: Ask 1 clarifying question in class or lab",
        "Step 3: Initiate a 2-minute conversation with a classmate",
        "Step 4: Share an opinion in a small study group (3–5 people)",
        "Step 5: Give a structured 2-minute technical explanation",
        "Step 6: Conduct a Mom-Test user interview with a stranger",
        "Step 7: Present a project demo or 5-min talk to an audience"
    )

    val daily5CharacterQuestions = listOf(
        "1. Did I keep my word to myself and others today?",
        "2. Did I treat everyone—especially support staff and peers—with dignity?",
        "3. Did I face a difficult task honestly instead of hiding in distraction?",
        "4. Did I admit a mistake quickly without shifting blame?",
        "5. Did I leave my physical & digital space slightly cleaner than I found it?"
    )

    val fintechSafetyBanner =
        "EDUCATIONAL & HYPOTHETICAL ONLY: Zero borrowed money, zero leverage, zero F&O or crypto speculation (SEBI reports ~9/10 individual F&O traders lose money). Never share OTPs or UPI PINs."

    val entrepreneurship7Gates = listOf(
        "1. Idea (1 real problem logged)",
        "2. Research (JTBD / Mom Test interviews)",
        "3. Validation (Willingness / usage signal)",
        "4. Prototype (MVP < 4 weeks)",
        "5. Testing (Real user feedback + Pre-Mortem)",
        "6. Iteration (Unit economics CAC/LTV check)",
        "7. Launch (Public ship + ethical review)"
    )

    val printableWorksheets = listOf(
        WorksheetSpec("WS 1", "Personal Mission", "Why do I exist as a builder, learner, and human? Draft your 3-sentence North Star."),
        WorksheetSpec("WS 2", "Four-Year Vision", "Where do you want your B.E. CSE skills, health, finances, and character by graduation?"),
        WorksheetSpec("WS 3", "Ultimate Goal & WOOP Contract", "Wish, Outcome, Obstacle, Plan (If-Then implementation intention)."),
        WorksheetSpec("WS 4", "Current-State Assessment", "Honest baseline across all 12 development dimensions (0–5, mark Provisional if untested)."),
        WorksheetSpec("WS 5", "Strengths & Weaknesses", "Top 3 repeatable strengths and top 3 bottlenecks with 20-sec friction fixes."),
        WorksheetSpec("WS 6", "Harada 64-Chart (Starter)", "1 central goal + 8 handbook pillars + 64 concrete micro-actions."),
        WorksheetSpec("WS 6b", "Harada 64-Chart (Blank)", "Custom blank 9×9 Open Window 64 grid for any new focus domain."),
        WorksheetSpec("WS 7", "Annual Objectives (Max 6)", "Select at most 6 core SMART annual objectives for the year."),
        WorksheetSpec("WS 8", "Quarterly Goals & Reset (Max 3 OKRs)", "Focus on 3 Objectives & Key Results for the next 90 days."),
        WorksheetSpec("WS 9", "Monthly Plan", "Key exams, projects, workout progression week (including Week 4 Deload), and virtue."),
        WorksheetSpec("WS 10", "Weekly Plan", "Fixed commitments, 7-day workout split, Saturday interleaving & ethical dilemma."),
        WorksheetSpec("WS 11", "Daily Timetable / MUSTs / Character", "17-block A-to-Z plan, 3 MUST outcomes, and 5 character questions."),
        WorksheetSpec("WS 12", "Daily Habit Monthly Grid", "30-day matrix tracking ✓ (+10 XP), △ 2-min fallback (+5 XP), ×, and P (Paused)."),
        WorksheetSpec("WS 13", "Academic Tracker", "Subjects, exam countdowns, SM-2 review dates (D1/D3/D7/D14/D30), Error Notebook."),
        WorksheetSpec("WS 14", "Technical / UMPIRE Tracker", "Active tech tracks (max 2), active project (max 1), UMPIRE logs & D+1/D+7 redos."),
        WorksheetSpec("WS 15", "Communication Tracker", "Mon–Sat 15m drills, WPM (120–160), fillers/min, 7-point rubric scores."),
        WorksheetSpec("WS 16", "Fitness Tracker & 4-Wk Baseline Retest", "RPE 7–8 sessions, double progression, Week 4 Deload, 4-week retest metrics."),
        WorksheetSpec("WS 17", "Financial Literacy & Monthly Budget", "Rupee expense log, zero-debt check, hypothetical compounding & budgeting."),
        WorksheetSpec("WS 18", "Entrepreneurial Idea & Experiment Log", "Daily problem log, Mom Test interviews, hypothesis & 7-stage gate."),
        WorksheetSpec("WS 19", "Reading & Knowledge Journal", "Books/articles read, Cornell takeaways, and Steelman synthesis."),
        WorksheetSpec("WS 20", "Ethics & Character Reflection", "Daily 5 Qs (Y/P/N, no moral score), monthly virtue, Saturday 8-field dilemma."),
        WorksheetSpec("WS 21", "Failure Journal & Missed-Task Recovery", "5-Step Recovery Protocol logs without shame or guilt."),
        WorksheetSpec("WS 22", "Weekly Review", "Valid days / non-paused days, 14-day Momentum trend, next week adjustment."),
        WorksheetSpec("WS 23", "Monthly Performance Review", "Dimension evidence upgrades, stale skill check (60+ days), deload reflection."),
        WorksheetSpec("WS 24", "Evidence Log", "Verified A / P / Ap / C / M evidence records unlocking level-ups.")
    )

    val herNonMedicalDisclaimer = "For personal tracking & planning only—not medical advice."

    val herCyclePhases = listOf(
        HerPhaseInfo("Menstrual Phase", "Approx. Days 1–5", "Shedding of the uterine lining; energy and physical comfort vary widely.", "Prioritize comfort, hydration, and rest if fatigued. Never push through pain."),
        HerPhaseInfo("Follicular Phase", "Approx. Days 6–13", "Estrogen rises gradually; many feel steady focus and recovery capacity.", "Good window for normal study blocks and progressive workouts if feeling well."),
        HerPhaseInfo("Ovulatory Window", "Approx. Days 14–16", "Mid-cycle window around ovulation; energy varies by individual.", "Listen to your actual reported energy and sleep quality."),
        HerPhaseInfo("Luteal Phase", "Approx. Days 17–28", "Progesterone rises then dips before the next period; sleep and mood sensitivity can occur.", "Optional lighter buffers (+15–20m), extra wind-down, and comfortable movement.")
    )
}
