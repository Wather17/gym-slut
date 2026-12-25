package com.gymslut.app.data.local.localization

import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.data.local.AcademyAccessoryGuide
import com.gymslut.app.data.local.AcademyAccessoryGuideSeedData
import com.gymslut.app.data.local.AcademyAnatomyEntry
import com.gymslut.app.data.local.AcademyAnatomySeedData
import com.gymslut.app.data.local.AcademyTerminologyEntry
import com.gymslut.app.data.local.AcademyTerminologySeedData
import java.util.Locale

/**
 * Traduções em inglês para os conteúdos estáticos curados da Gym Academy
 * (acessórios, anatomia funcional e terminologia), indexados por `stableKey`.
 */
object AcademyLocalization {

    data class LocalizedAccessoryText(
        val frontCue: String,
        val purpose: String,
        val safetyNote: String
    )

    data class LocalizedAnatomyText(
        val locationSummary: String,
        val primaryFunction: String,
        val keyMuscles: String,
        val exampleExercises: List<String>
    )

    data class LocalizedTerminologyText(
        val term: String,
        val question: String,
        val definition: String,
        val practicalExample: String?
    )

    private val accessoryByStableKey: Map<String, LocalizedAccessoryText> = mapOf(
        "accessory:barra_reta" to LocalizedAccessoryText(
            frontCue = "Straight metal rod loaded with weight plates on both ends for bilateral strength movements.",
            purpose = "Allows stable progressive loading on compound and isolation bilateral exercises such as squats, deadlifts, bent-over rows, and barbell curls.",
            safetyNote = "Use collars to secure the plates and distribute weight evenly on both sides."
        ),
        "accessory:barra_w" to LocalizedAccessoryText(
            frontCue = "Metal bar with angled zig-zag grips designed to reduce stress on the wrists.",
            purpose = "Supports biceps curls and triceps extensions with more comfortable wrist and forearm alignment.",
            safetyNote = "Pick the grip angle that keeps your wrists neutral and secure the plates with collars."
        ),
        "accessory:barra_hexagonal_trap_bar" to LocalizedAccessoryText(
            frontCue = "Closed six-sided metal frame that you step inside to hold neutral side handles.",
            purpose = "Brings the load center closer to the body's axis on lower-body pulls, reducing lever stress on the lower back.",
            safetyNote = "Center your feet inside the frame and keep a neutral spine as you initiate the lift."
        ),
        "accessory:halteres" to LocalizedAccessoryText(
            frontCue = "Individual free weights held one in each hand, allowing independent arm paths.",
            purpose = "Allow natural range of motion, unilateral work, and balancing left/right asymmetries on presses, pulls, and leg movements.",
            safetyNote = "Control picking them up and returning them to the rack; avoid dropping weights abruptly."
        ),
        "accessory:kettlebell" to LocalizedAccessoryText(
            frontCue = "Round cast-iron or steel weight with a fixed top handle and offset center of mass.",
            purpose = "Versatile for hip-hinge work, functional strength, and conditioning such as swings, goblet squats, and carries.",
            safetyNote = "Keep the wrist aligned with the forearm and drive through the hips with a braced core on ballistic moves."
        ),
        "accessory:caneleira" to LocalizedAccessoryText(
            frontCue = "Padded weighted strap secured around the ankle with an adjustable fastener.",
            purpose = "Adds direct resistance to lower-body isolation moves such as standing leg curls and hip extensions.",
            safetyNote = "Fasten snugly without restricting circulation and avoid swinging the leg with momentum."
        ),
        "accessory:barra_fixa" to LocalizedAccessoryText(
            frontCue = "Rigid elevated horizontal bar from which you hang by your hands.",
            purpose = "Used for vertical bodyweight pulls (overhand or underhand) and hanging core exercises.",
            safetyNote = "Lower yourself under control rather than jumping off abruptly, keeping your grip firm and shoulders active."
        ),
        "accessory:paralelas" to LocalizedAccessoryText(
            frontCue = "Pair of rigid horizontal side-by-side rails around hip or torso height to support your body on your arms.",
            purpose = "Enables triceps- or chest-focused dips (depending on torso lean) and supported leg raises.",
            safetyNote = "Control your descent depth within shoulder comfort without letting your shoulder blades collapse."
        ),
        "accessory:peso_corporal" to LocalizedAccessoryText(
            frontCue = "No-equipment training method using gravity and your own body leverage as resistance.",
            purpose = "Builds relative strength, core stability, and conditioning anywhere by adjusting leverage, angle, or support.",
            safetyNote = "Prioritize joint alignment and progress from simpler regressions (like incline push-ups) before harder variations."
        ),
        "accessory:elastico_superband" to LocalizedAccessoryText(
            frontCue = "Continuous heavy-duty rubber loop whose tension increases as it stretches.",
            purpose = "Used for variable resistance (like Pallof presses), joint warm-ups, and progressive pull-up assistance.",
            safetyNote = "Inspect for cracks or drying before use and anchor to a secure point that cannot slip."
        ),
        "accessory:roda_abdominal" to LocalizedAccessoryText(
            frontCue = "Compact rolling wheel on an axle with two side handles used on the floor.",
            purpose = "Trains core anti-extension with high demand on the abs, torso stabilizers, and shoulders.",
            safetyNote = "Start from your knees with a short range of motion and neutral pelvis, avoiding lower-back sag."
        ),
        "accessory:step" to LocalizedAccessoryText(
            frontCue = "Low rectangular non-slip platform used as an adjustable step.",
            purpose = "Increases range of motion on single-leg calf raises, elevates the foot for lunges, and supports controlled step-ups.",
            safetyNote = "Check that height risers are locked and plant your foot firmly on the non-slip surface."
        )
    )

    private val anatomyByStableKey: Map<String, LocalizedAnatomyText> = mapOf(
        "anatomy:CHEST" to LocalizedAnatomyText(
            locationSummary = "Upper front of the torso, stretching from the sternum and collarbone to the upper arm (humerus).",
            primaryFunction = "Horizontal adduction and shoulder flexion, bringing the arms forward across the body during pushing movements.",
            keyMuscles = "Pectoralis major (clavicular and sternocostal heads) and pectoralis minor.",
            exampleExercises = listOf("Barbell Flat Bench Press", "Dumbbell Incline Bench Press", "Pec Deck Fly")
        ),
        "anatomy:BACK" to LocalizedAnatomyText(
            locationSummary = "Posterior side of the torso, spanning from the base of the neck and shoulder blades down to the lower back.",
            primaryFunction = "Pulls loads toward the torso, adducts and retracts the shoulder blades, and extends the spine.",
            keyMuscles = "Latissimus dorsi, trapezius, rhomboids, teres major, and erector spinae.",
            exampleExercises = listOf("Wide-Grip Lat Pulldown", "Seated Cable Row", "Barbell Bent-Over Row")
        ),
        "anatomy:SHOULDERS" to LocalizedAnatomyText(
            locationSummary = "Upper shoulder girdle surrounding the junction of the scapula, clavicle, and humeral head.",
            primaryFunction = "Raises the arms forward, laterally, and backward while stabilizing the glenohumeral joint.",
            keyMuscles = "Deltoid (anterior, lateral, and posterior heads) and rotator cuff.",
            exampleExercises = listOf("Dumbbell Shoulder Press", "Dumbbell Lateral Raise", "Cable Face Pull")
        ),
        "anatomy:BICEPS" to LocalizedAnatomyText(
            locationSummary = "Front of the upper arm, between the shoulder joint and the elbow crease.",
            primaryFunction = "Flexes the elbow and supinates the forearm (turns the palm upward).",
            keyMuscles = "Biceps brachii (long and short heads), assisted by brachialis and brachioradialis.",
            exampleExercises = listOf("Barbell Biceps Curl", "Alternating Dumbbell Curl", "Hammer Curl")
        ),
        "anatomy:TRICEPS" to LocalizedAnatomyText(
            locationSummary = "Back of the upper arm, making up roughly two-thirds of the upper arm's volume.",
            primaryFunction = "Extends the elbow, pushing loads away from the body or overhead.",
            keyMuscles = "Triceps brachii (long, lateral, and medial heads).",
            exampleExercises = listOf("Cable Rope Triceps Pushdown", "EZ-Bar Skull Crusher", "Parallel Bar Dip")
        ),
        "anatomy:QUADS" to LocalizedAnatomyText(
            locationSummary = "Front of the thigh, running from the hip and femur down to the kneecap and tibia.",
            primaryFunction = "Extends the knee during squats, step-ups, and leg extensions, and assists hip flexion.",
            keyMuscles = "Rectus femoris, vastus lateralis, vastus medialis, and vastus intermedius.",
            exampleExercises = listOf("Squat (Barbell Back Squat)", "45° Leg Press", "Leg Extension")
        ),
        "anatomy:HAMSTRINGS" to LocalizedAnatomyText(
            locationSummary = "Back of the thigh, connecting the base of the pelvis (ischium) to the back of the lower leg bones.",
            primaryFunction = "Flexes the knee and assists hip extension in hinge movements.",
            keyMuscles = "Biceps femoris, semitendinosus, and semimembranosus.",
            exampleExercises = listOf("Lying Leg Curl", "Seated Leg Curl", "Barbell Stiff-Leg Deadlift")
        ),
        "anatomy:GLUTES" to LocalizedAnatomyText(
            locationSummary = "Back and side of the hip, linking the pelvis to the upper femur.",
            primaryFunction = "Extends, abducts, and externally rotates the hip while stabilizing the pelvis when walking and squatting.",
            keyMuscles = "Gluteus maximus, gluteus medius, and gluteus minimus.",
            exampleExercises = listOf("Barbell Hip Thrust", "Hip Abduction", "Cable Glute Kickback")
        ),
        "anatomy:CALVES" to LocalizedAnatomyText(
            locationSummary = "Lower back of the leg, running from behind the knee down to the Achilles tendon.",
            primaryFunction = "Performs ankle plantarflexion (lifting the heel off the floor) when walking, running, and jumping.",
            keyMuscles = "Gastrocnemius (medial and lateral heads) and soleus.",
            exampleExercises = listOf("Standing Machine Calf Raise", "Seated Calf Raise", "Leg Press Calf Raise")
        ),
        "anatomy:CORE" to LocalizedAnatomyText(
            locationSummary = "Central torso wrapping the anterior, lateral, and deep walls between the ribs and pelvis.",
            primaryFunction = "Stabilizes the spine against excess extension, rotation, and side-bending while flexing the trunk.",
            keyMuscles = "Rectus abdominis, internal and external obliques, transverse abdominis, and deep stabilizers.",
            exampleExercises = listOf("Floor Crunch", "Plank", "Cable Rope Crunch")
        ),
        "anatomy:FULL_BODY" to LocalizedAnatomyText(
            locationSummary = "Simultaneous integration of lower body, trunk, and upper body in a single motor task.",
            primaryFunction = "Coordinates large muscle chains for locomotion, loaded carries, and high systemic energy expenditure.",
            keyMuscles = "Integrated anterior and posterior chains, stabilizing core, and cardiorespiratory system.",
            exampleExercises = listOf("Treadmill Walk / Jog", "Farmer's Walk", "Burpee")
        )
    )

    private val terminologyByStableKey: Map<String, LocalizedTerminologyText> = mapOf(
        "term:serie" to LocalizedTerminologyText(
            term = "Set",
            question = "What is a set in strength training?",
            definition = "A continuous group of repetitions performed without stopping before taking a rest interval.",
            practicalExample = "Doing 10 reps of flat bench press, racking the bar, and resting 90 seconds completes 1 set."
        ),
        "term:repeticao" to LocalizedTerminologyText(
            term = "Repetition (Rep)",
            question = "What is a repetition in a resistance exercise?",
            definition = "One complete cycle of an exercise's motion, from the starting position and back under control.",
            practicalExample = "On a barbell curl, lifting the bar by bending the elbows and lowering smoothly back to the start counts as 1 rep."
        ),
        "term:cadencia" to LocalizedTerminologyText(
            term = "Tempo (Cadence)",
            question = "What does tempo mean in a training set?",
            definition = "The controlled duration of each phase of a rep: eccentric (lowering), stretched pause, concentric (lifting), and contracted pause.",
            practicalExample = "A 3-0-1-0 squat tempo means lowering in 3 seconds, no pause at the bottom, rising in 1 second, and starting the next rep immediately."
        ),
        "term:falha_concentrica" to LocalizedTerminologyText(
            term = "Concentric failure",
            question = "What is concentric (momentary muscular) failure?",
            definition = "The point in a set where, despite maximal effort and proper form, you can no longer complete the lifting phase.",
            practicalExample = "On the last rep of a leg extension, the pad stops moving upward even with maximum effort."
        ),
        "term:volume_semanal" to LocalizedTerminologyText(
            term = "Weekly volume",
            question = "What is weekly training volume for a muscle group?",
            definition = "The total number of hard working sets performed for the same muscle group across 7 days.",
            practicalExample = "Doing 6 sets of chest on Monday and 6 on Thursday gives a weekly volume of 12 sets for the chest."
        ),
        "term:descanso_entre_series" to LocalizedTerminologyText(
            term = "Rest between sets",
            question = "What is the purpose of resting between sets?",
            definition = "Allows partial recovery of energy (ATP-CP) and the nervous system so you can maintain load, reps, and form on the next set.",
            practicalExample = "Resting 2 to 3 minutes on barbell squats helps sustain rep quality and strength across sets."
        ),
        "term:bi_set" to LocalizedTerminologyText(
            term = "Superset (Bi-set)",
            question = "What is a superset (bi-set) in strength training?",
            definition = "Performing two different exercises back-to-back with minimal rest between them, resting only after completing both.",
            practicalExample = "Performing a set of barbell curls immediately followed by rope triceps pushdowns, then resting 90 seconds."
        ),
        "term:drop_set" to LocalizedTerminologyText(
            term = "Drop set",
            question = "How does the drop set technique work?",
            definition = "After reaching high fatigue on a set, you immediately reduce the load and continue performing reps with minimal rest.",
            practicalExample = "Doing lateral raises with 10 kg dumbbells near failure and immediately continuing with 6 kg dumbbells."
        ),
        "term:rest_pause" to LocalizedTerminologyText(
            term = "Rest-pause",
            question = "What is the rest-pause technique?",
            definition = "A method where you take a set close to failure, pause briefly (about 10–20 seconds), and perform additional reps with the same load.",
            practicalExample = "Doing 10 reps on the leg press, resting 15 seconds with the weight still loaded, and completing 3 or 4 more reps."
        ),
        "term:rir" to LocalizedTerminologyText(
            term = "RIR (Reps in Reserve)",
            question = "What does the RIR (Reps in Reserve) scale indicate?",
            definition = "An estimate of how many more reps you could still perform with good form before hitting concentric failure.",
            practicalExample = "Stopping a row set at RIR 2 means finishing while feeling you could do at most 2 more clean reps."
        ),
        "term:rpe" to LocalizedTerminologyText(
            term = "RPE (Rate of Perceived Exertion)",
            question = "What does the RPE scale measure in strength training?",
            definition = "Your subjective perception of effort intensity for a set, usually from 1 to 10, where 10 is maximal effort (RIR 0).",
            practicalExample = "A set rated RPE 8 represents high effort, leaving roughly 2 reps in reserve (RIR 2)."
        ),
        "term:sobrecarga_progressiva" to LocalizedTerminologyText(
            term = "Progressive overload",
            question = "What is the principle of progressive overload?",
            definition = "Gradually increasing the demand placed on muscles over time — via weight, reps, sets, or technical control — to drive ongoing adaptation.",
            practicalExample = "Increasing your bench press from 40 kg to 42 kg after completing all sets at the top of your target rep range."
        ),
        "term:amplitude_de_movimento" to LocalizedTerminologyText(
            term = "Range of motion (ROM)",
            question = "What does range of motion (ROM) mean in an exercise?",
            definition = "The full angular distance a joint moves through during a rep, from a safe stretch to peak contraction without compensating.",
            practicalExample = "On step calf raises, lowering the heel to a full stretch and rising to peak contraction without bouncing."
        ),
        "term:dupla_progressao" to LocalizedTerminologyText(
            term = "Double progression",
            question = "How does the double progression model work?",
            definition = "First increase reps until hitting the top of a prescribed range; only then raise the load and drop back to the bottom of the range.",
            practicalExample = "At 3×8–12 with 20 kg, build up to 3×12 with good control, then move to 22 kg aiming for 3×8 next session."
        ),
        "term:deload" to LocalizedTerminologyText(
            term = "Deload (Recovery week)",
            question = "What is the purpose of a deload week?",
            definition = "A planned, temporary reduction in training volume and/or intensity to clear accumulated fatigue without losing built adaptations.",
            practicalExample = "Cutting sets in half and using moderate loads for one week after 6 to 8 weeks of hard training."
        ),
        "term:hipertrofia" to LocalizedTerminologyText(
            term = "Muscle hypertrophy",
            question = "What is muscle hypertrophy?",
            definition = "An increase in the cross-sectional size of muscle fibers in response to repeated mechanical tension, adequate nutrition, and recovery.",
            practicalExample = "Training close to fatigue with sufficient protein intake and consistent sleep over months drives hypertrophy."
        ),
        "term:execucao_excentrica" to LocalizedTerminologyText(
            term = "Eccentric phase",
            question = "What defines the eccentric phase of a repetition?",
            definition = "The phase where the muscle produces force while lengthening under control to resist the load.",
            practicalExample = "Lowering the barbell toward your chest on a bench press or controlling the weight down on a leg extension."
        ),
        "term:execucao_concentrica" to LocalizedTerminologyText(
            term = "Concentric phase",
            question = "What defines the concentric phase of a repetition?",
            definition = "The phase where the muscle shortens, producing more force than the resistance to lift the load.",
            practicalExample = "Pulling the bar down toward your chest on a lat pulldown or extending your knees to press the leg press sled."
        ),
        "term:isometria" to LocalizedTerminologyText(
            term = "Isometric contraction",
            question = "What is an isometric contraction in strength training?",
            definition = "Generating muscle tension without a visible change in muscle length or joint movement.",
            practicalExample = "Holding a straight-body plank for 45 seconds or pausing 2 seconds at the hardest point of a row."
        ),
        "term:serie_de_aquecimento" to LocalizedTerminologyText(
            term = "Warm-up sets",
            question = "What is the goal of warm-up sets before working sets?",
            definition = "Prepare joints, movement pattern, and neuromuscular activation with progressively lighter loads without creating excessive fatigue.",
            practicalExample = "Before 3×8 at 80 kg on squats, perform 1×10 at 40 kg and 1×5 at 60 kg far from failure."
        )
    )

    fun localize(
        guide: AcademyAccessoryGuide,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): AcademyAccessoryGuide {
        if (!AppLocaleHelper.isEnglish(locale)) return guide
        val tr = accessoryByStableKey[guide.stableKey] ?: return guide
        return guide.copy(
            frontCue = tr.frontCue,
            purpose = tr.purpose,
            safetyNote = tr.safetyNote
        )
    }

    fun localize(
        entry: AcademyAnatomyEntry,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): AcademyAnatomyEntry {
        if (!AppLocaleHelper.isEnglish(locale)) return entry
        val tr = anatomyByStableKey[entry.stableKey] ?: return entry
        return entry.copy(
            locationSummary = tr.locationSummary,
            primaryFunction = tr.primaryFunction,
            keyMuscles = tr.keyMuscles,
            catalogExampleExercises = tr.exampleExercises
        )
    }

    fun localize(
        entry: AcademyTerminologyEntry,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): AcademyTerminologyEntry {
        if (!AppLocaleHelper.isEnglish(locale)) return entry
        val tr = terminologyByStableKey[entry.stableKey] ?: return entry
        return entry.copy(
            term = tr.term,
            question = tr.question,
            definition = tr.definition,
            practicalExample = tr.practicalExample
        )
    }

    fun verifySeedCoverage(): Triple<List<String>, List<String>, List<String>> {
        val missingAccessories = AcademyAccessoryGuideSeedData.defaultGuides
            .filter { it.stableKey !in accessoryByStableKey }
            .map { it.stableKey }
        val missingAnatomy = AcademyAnatomySeedData.defaultEntries
            .filter { it.stableKey !in anatomyByStableKey }
            .map { it.stableKey }
        val missingTerms = AcademyTerminologySeedData.defaultTerms
            .filter { it.stableKey !in terminologyByStableKey }
            .map { it.stableKey }
        return Triple(missingAccessories, missingAnatomy, missingTerms)
    }
}
