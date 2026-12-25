package com.gymslut.app.data.local.localization

import com.gymslut.app.core.locale.AppLocaleHelper
import com.gymslut.app.data.local.CatalogSeedData
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.model.ExerciseWithEquipment
import com.gymslut.app.data.model.normalizePtBrSearch
import java.util.Locale

/**
 * Traduções de apresentação para aparelhos e exercícios padrão do [CatalogSeedData].
 *
 * Invariantes:
 * - Os registros persistidos no Room permanecem em PT-BR e sem mudança de schema/backup.
 * - Itens criados pela pessoa (`isCustom == true`) ou renomeados/editados manualmente NUNCA
 *   são traduzidos automaticamente, mesmo que coincidam em nome com um item padrão.
 * - Notas só são traduzidas quando ainda correspondem exatamente à nota padrão do seed.
 */
object CatalogLocalization {

    data class LocalizedEntry(
        val ptName: String,
        val enName: String,
        val ptNotes: String = "",
        val enNotes: String = "",
        val imageKey: String? = null
    )

    val equipmentEntries: List<LocalizedEntry> = listOf(
        LocalizedEntry("Supino Reto", "Flat Bench Press", imageKey = "eq_supino_reto"),
        LocalizedEntry("Supino Inclinado", "Incline Bench Press", imageKey = "eq_supino_inclinado"),
        LocalizedEntry("Supino Máquina", "Chest Press Machine", "Pegadores na linha do meio do peito", "Handles aligned with mid-chest", "eq_supino_maquina"),
        LocalizedEntry("Supino Inclinado Máquina", "Incline Chest Press Machine", imageKey = "eq_supino_inclinado_maquina"),
        LocalizedEntry("Supino Declinado Máquina", "Decline Chest Press Machine", imageKey = "eq_supino_declinado_maquina"),
        LocalizedEntry("Polia Alta", "High Cable Pulley", imageKey = "eq_polia_alta"),
        LocalizedEntry("Polia Baixa", "Low Cable Pulley", imageKey = "eq_polia_baixa"),
        LocalizedEntry("Polia Regulável", "Adjustable Cable Pulley", "Ajuste a altura conforme o ângulo do exercício", "Adjust the pulley height to match the exercise angle", "eq_polia_regulavel"),
        LocalizedEntry("Cross Over", "Cable Crossover", imageKey = "eq_cross_over"),
        LocalizedEntry("Leg Press 45°", "45° Leg Press", imageKey = "eq_leg_press_45"),
        LocalizedEntry("Leg Press Horizontal", "Horizontal Leg Press", "Não tire a lombar do banco e não trave o joelho", "Keep your lower back on the pad and do not lock your knees", "eq_leg_press_horizontal"),
        LocalizedEntry("Cadeira Extensora", "Leg Extension Machine", imageKey = "eq_cadeira_extensora"),
        LocalizedEntry("Mesa Flexora", "Lying Leg Curl Machine", imageKey = "eq_mesa_flexora"),
        LocalizedEntry("Cadeira Flexora", "Seated Leg Curl Machine", imageKey = "eq_cadeira_flexora"),
        LocalizedEntry("Hack Machine", "Hack Squat Machine", imageKey = "eq_hack_machine"),
        LocalizedEntry("Agachamento Pêndulo", "Pendulum Squat Machine", "Pés firmes na plataforma mantendo a lombar apoiada", "Keep feet planted firmly on the platform with lower back supported", "eq_agachamento_pendulo"),
        LocalizedEntry("Smith Machine", "Smith Machine", imageKey = "eq_smith_machine"),
        LocalizedEntry("Peck Deck", "Pec Deck Machine", imageKey = "eq_peck_deck"),
        LocalizedEntry("Crucifixo Inverso Máquina", "Rear Delt Fly Machine", "Banco ajustado com braços na linha dos ombros", "Adjust seat so arms align with shoulder height", "eq_crucifixo_inverso_maquina"),
        LocalizedEntry("Desenvolvimento Máquina", "Shoulder Press Machine", "Lombar apoiada no encosto do início ao fim", "Keep lower back pressed against the backrest throughout", "eq_desenvolvimento_maquina"),
        LocalizedEntry("Elevação Lateral Máquina", "Lateral Raise Machine", "Cotovelos apoiados, subindo até a linha do ombro", "Keep elbows supported and lift up to shoulder height", "eq_elevacao_lateral_maquina"),
        LocalizedEntry("Puxada Articulada", "Lever Pulldown Machine", "Puxe os pegadores trazendo os cotovelos em direção ao tronco", "Pull the handles down driving your elbows toward your torso", "eq_puxada_articulada"),
        LocalizedEntry("Remada Máquina", "Seated Row Machine", "Apoie o peito e puxe juntando as escápulas atrás", "Brace your chest on the pad and pull by squeezing your shoulder blades together", "eq_remada_maquina"),
        LocalizedEntry("Remada Cavalinho (T-Bar)", "T-Bar Row Machine", "Mantenha a coluna neutra e puxe até o abdômen", "Keep a neutral spine and pull toward your abdomen", "eq_remada_cavalinho_t_bar"),
        LocalizedEntry("Graviton", "Assisted Pull-Up / Dip Machine", "Quanto maior a carga selecionada, maior a assistência", "The higher the selected weight, the greater the assistance", "eq_graviton"),
        LocalizedEntry("Rosca Bíceps Máquina", "Biceps Curl Machine", imageKey = "eq_rosca_biceps_maquina"),
        LocalizedEntry("Tríceps Máquina", "Triceps Extension Machine", imageKey = "eq_triceps_maquina"),
        LocalizedEntry("Elevação Pélvica Máquina", "Hip Thrust Machine", "Cinto ajustado sobre o quadril com contração no topo", "Belt secured over the hips with a full squeeze at the top", "eq_elevacao_pelvica_maquina"),
        LocalizedEntry("Glúteo Coice Máquina", "Glute Kickback Machine", imageKey = "eq_gluteo_coice_maquina"),
        LocalizedEntry("Cadeira Abdutora", "Hip Abduction Machine", imageKey = "eq_cadeira_abdutora"),
        LocalizedEntry("Cadeira Adutora", "Hip Adduction Machine", imageKey = "eq_cadeira_adutora"),
        LocalizedEntry("Panturrilha em Pé", "Standing Calf Raise Machine", imageKey = "eq_panturrilha_em_pe"),
        LocalizedEntry("Panturrilha Sentada (Gêmeos)", "Seated Calf Raise Machine", "Amplitude completa pausando 1s no alongamento", "Use full range of motion with a 1s pause in the stretch", "eq_panturrilha_sentada_gemeos"),
        LocalizedEntry("Abdominal Máquina", "Ab Crunch Machine", "Curve o tronco pelo abdômen, não pelo pescoço", "Flex your trunk through your abs, not your neck", "eq_abdominal_maquina"),
        LocalizedEntry("Esteira", "Treadmill", "Cardio leve/moderado (caminhada firme ou trote leve)", "Light to moderate cardio (brisk walk or easy jog)", "eq_esteira"),
        LocalizedEntry("Bicicleta Ergométrica", "Stationary Bike", "Ajuste o selim na altura do quadril", "Adjust the saddle to hip height", "eq_bicicleta_ergometrica"),
        LocalizedEntry("Elíptico", "Elliptical", imageKey = "eq_eliptico"),
        LocalizedEntry("Simulador de Escada", "Stair Climber", "Mantenha postura ereta sem apoiar o peso nos corrimãos", "Keep an upright posture without leaning weight on the handrails", "eq_simulador_de_escada"),
        LocalizedEntry("Barra Reta", "Straight Barbell", imageKey = "eq_barra_reta"),
        LocalizedEntry("Barra W", "EZ Curl Bar", imageKey = "eq_barra_w"),
        LocalizedEntry("Barra Hexagonal (Trap Bar)", "Hex / Trap Bar", imageKey = "eq_barra_hexagonal_trap_bar"),
        LocalizedEntry("Halteres", "Dumbbells", imageKey = "eq_halteres"),
        LocalizedEntry("Kettlebell", "Kettlebell", imageKey = "eq_kettlebell"),
        LocalizedEntry("Caneleira", "Ankle Weights", imageKey = "eq_caneleira"),
        LocalizedEntry("Banco Regulável", "Adjustable Bench", imageKey = "eq_banco_regulavel"),
        LocalizedEntry("Banco Supino Declinado", "Decline Bench", imageKey = "eq_banco_supino_declinado"),
        LocalizedEntry("Banco Scott", "Preacher Curl Bench", imageKey = "eq_banco_scott"),
        LocalizedEntry("Banco Romano (Lombar)", "Roman Chair (Hyperextension)", "Apoio logo abaixo da crista ilíaca", "Position the pad just below the hip bones", "eq_banco_romano_lombar"),
        LocalizedEntry("Gaiola de Agachamento", "Power Rack / Squat Rack", "Configure as travas de segurança antes da série", "Set the safety pins before starting your set", "eq_gaiola_de_agachamento"),
        LocalizedEntry("Barra Fixa", "Pull-Up Bar", imageKey = "eq_barra_fixa"),
        LocalizedEntry("Paralelas", "Dip Bars / Parallel Bars", imageKey = "eq_paralelas"),
        LocalizedEntry("Peso Corporal", "Bodyweight", imageKey = "eq_peso_corporal"),
        LocalizedEntry("Elástico / Superband", "Resistance Band / Superband", imageKey = "eq_elastico_superband"),
        LocalizedEntry("Roda Abdominal", "Ab Roller Wheel", "Mantenha o core contraído sem hiperestender a lombar", "Keep your core braced without hyperextending your lower back", "eq_roda_abdominal"),
        LocalizedEntry("Step", "Aerobic Step Platform", imageKey = "eq_step")
    )

    val exerciseEntries: List<LocalizedEntry> = listOf(
        // Chest
        LocalizedEntry("Supino Reto com Barra", "Barbell Flat Bench Press", imageKey = "ex_supino_reto_com_barra"),
        LocalizedEntry("Supino Inclinado com Barra", "Barbell Incline Bench Press", imageKey = "ex_supino_inclinado_com_barra"),
        LocalizedEntry("Supino Declinado com Barra", "Barbell Decline Bench Press", imageKey = "ex_supino_declinado_com_barra"),
        LocalizedEntry("Supino Máquina", "Machine Chest Press", imageKey = "ex_supino_maquina"),
        LocalizedEntry("Supino Inclinado Máquina", "Machine Incline Chest Press", imageKey = "ex_supino_inclinado_maquina"),
        LocalizedEntry("Supino Declinado Máquina", "Machine Decline Chest Press", imageKey = "ex_supino_declinado_maquina"),
        LocalizedEntry("Supino Reto com Halteres", "Dumbbell Flat Bench Press", imageKey = "ex_supino_reto_com_halteres"),
        LocalizedEntry("Supino Inclinado com Halteres", "Dumbbell Incline Bench Press", imageKey = "ex_supino_inclinado_com_halteres"),
        LocalizedEntry("Crucifixo com Halteres", "Dumbbell Chest Fly", imageKey = "ex_crucifixo_com_halteres"),
        LocalizedEntry("Crucifixo Inclinado com Halteres", "Dumbbell Incline Fly", imageKey = "ex_crucifixo_inclinado_com_halteres"),
        LocalizedEntry("Crucifixo no Cross Over", "Cable Crossover Fly", imageKey = "ex_crucifixo_no_cross_over"),
        LocalizedEntry("Voador (Peck Deck)", "Pec Deck Fly", imageKey = "ex_voador_peck_deck"),
        LocalizedEntry("Flexão de Braço", "Push-Up", imageKey = "ex_flexao_de_braco"),
        LocalizedEntry("Mergulho para Peito", "Chest Dip", imageKey = "ex_mergulho_para_peito"),

        // Back
        LocalizedEntry("Puxada Frontal Aberta", "Wide-Grip Lat Pulldown", imageKey = "ex_puxada_frontal_aberta"),
        LocalizedEntry("Puxada Triângulo", "Close-Grip V-Bar Pulldown", imageKey = "ex_puxada_triangulo"),
        LocalizedEntry("Puxada Articulada", "Machine Lever Pulldown", imageKey = "ex_puxada_articulada"),
        LocalizedEntry("Remada Máquina", "Machine Seated Row", imageKey = "ex_remada_maquina"),
        LocalizedEntry("Remada Cavalinho", "T-Bar Row", imageKey = "ex_remada_cavalinho"),
        LocalizedEntry("Remada Baixa Sentada", "Seated Cable Row", imageKey = "ex_remada_baixa_sentada"),
        LocalizedEntry("Remada Curvada com Barra", "Barbell Bent-Over Row", imageKey = "ex_remada_curvada_com_barra"),
        LocalizedEntry("Remada Unilateral (Serrote)", "Single-Arm Dumbbell Row", imageKey = "ex_remada_unilateral_serrote"),
        LocalizedEntry("Pull-down com Corda", "Straight-Arm Rope Pulldown", imageKey = "ex_pull_down_com_corda"),
        LocalizedEntry("Pullover com Halter", "Dumbbell Pullover", imageKey = "ex_pullover_com_halter"),
        LocalizedEntry("Barra Fixa Pronada", "Pull-Up (Overhand Grip)", imageKey = "ex_barra_fixa_pronada"),
        LocalizedEntry("Barra Fixa Supinada", "Chin-Up (Underhand Grip)", imageKey = "ex_barra_fixa_supinada"),
        LocalizedEntry("Barra Fixa no Graviton", "Assisted Pull-Up", imageKey = "ex_barra_fixa_no_graviton"),
        LocalizedEntry("Levantamento Terra", "Conventional Deadlift", imageKey = "ex_levantamento_terra"),
        LocalizedEntry("Hiperextensão Lombar", "Back Extension (Hyperextension)", imageKey = "ex_hiperextensao_lombar"),

        // Shoulders
        LocalizedEntry("Desenvolvimento Máquina", "Machine Shoulder Press", imageKey = "ex_desenvolvimento_maquina"),
        LocalizedEntry("Desenvolvimento com Halteres", "Dumbbell Shoulder Press", imageKey = "ex_desenvolvimento_com_halteres"),
        LocalizedEntry("Desenvolvimento Arnold", "Arnold Press", imageKey = "ex_desenvolvimento_arnold"),
        LocalizedEntry("Desenvolvimento Militar com Barra", "Barbell Overhead Press", imageKey = "ex_desenvolvimento_militar_com_barra"),
        LocalizedEntry("Desenvolvimento no Smith", "Smith Machine Shoulder Press", imageKey = "ex_desenvolvimento_no_smith"),
        LocalizedEntry("Elevação Lateral Máquina", "Machine Lateral Raise", imageKey = "ex_elevacao_lateral_maquina"),
        LocalizedEntry("Elevação Lateral com Halteres", "Dumbbell Lateral Raise", imageKey = "ex_elevacao_lateral_com_halteres"),
        LocalizedEntry("Elevação Lateral na Polia", "Cable Lateral Raise", imageKey = "ex_elevacao_lateral_na_polia"),
        LocalizedEntry("Elevação Lateral Unilateral na Polia", "Single-Arm Cable Lateral Raise", imageKey = "ex_elevacao_lateral_unilateral_na_polia"),
        LocalizedEntry("Elevação Frontal com Halteres", "Dumbbell Front Raise", imageKey = "ex_elevacao_frontal_com_halteres"),
        LocalizedEntry("Remada Alta na Polia", "Cable Upright Row", imageKey = "ex_remada_alta_na_polia"),
        LocalizedEntry("Face Pull na Polia", "Cable Face Pull", imageKey = "ex_face_pull_polia"),
        LocalizedEntry("Crucifixo Inverso Máquina", "Reverse Pec Deck Fly", imageKey = "ex_crucifixo_inverso_maquina"),
        LocalizedEntry("Crucifixo Inverso no Cross", "Cable Rear Delt Fly", imageKey = "ex_crucifixo_inverso_no_cross"),
        LocalizedEntry("Encolhimento com Halteres", "Dumbbell Shrug", imageKey = "ex_encolhimento_com_halteres"),

        // Biceps
        LocalizedEntry("Rosca Bíceps Máquina", "Machine Biceps Curl", imageKey = "ex_rosca_biceps_maquina"),
        LocalizedEntry("Rosca Direta com Barra Reta", "Barbell Biceps Curl", imageKey = "ex_rosca_direta_com_barra_reta"),
        LocalizedEntry("Rosca Direta com Barra W", "EZ-Bar Biceps Curl", imageKey = "ex_rosca_direta_com_barra_w"),
        LocalizedEntry("Rosca Inversa com Barra", "Barbell Reverse Curl", imageKey = "ex_rosca_inversa_com_barra"),
        LocalizedEntry("Rosca Alternada com Halteres", "Alternating Dumbbell Curl", imageKey = "ex_rosca_alternada_com_halteres"),
        LocalizedEntry("Rosca Concentrada", "Concentration Curl", imageKey = "ex_rosca_concentrada"),
        LocalizedEntry("Rosca Inclinada com Halteres", "Incline Dumbbell Curl", imageKey = "ex_rosca_inclinada_com_halteres"),
        LocalizedEntry("Rosca Martelo", "Hammer Curl", imageKey = "ex_rosca_martelo"),
        LocalizedEntry("Rosca Scott", "Preacher Curl", imageKey = "ex_rosca_scott"),
        LocalizedEntry("Rosca na Polia Baixa", "Low Cable Biceps Curl", imageKey = "ex_rosca_na_polia_baixa"),

        // Triceps
        LocalizedEntry("Tríceps Máquina", "Machine Triceps Extension", imageKey = "ex_triceps_maquina"),
        LocalizedEntry("Tríceps Pulley (Barra)", "Cable Triceps Pushdown (Bar)", imageKey = "ex_triceps_pulley_barra"),
        LocalizedEntry("Tríceps Corda na Polia", "Cable Rope Triceps Pushdown", imageKey = "ex_triceps_corda_na_polia"),
        LocalizedEntry("Tríceps Unilateral na Polia", "Single-Arm Cable Triceps Extension", imageKey = "ex_triceps_unilateral_na_polia"),
        LocalizedEntry("Tríceps Testa com Barra W", "EZ-Bar Skull Crusher", imageKey = "ex_triceps_testa_com_barra_w"),
        LocalizedEntry("Tríceps Francês com Halter", "Overhead Dumbbell Triceps Extension", imageKey = "ex_triceps_frances_com_halter"),
        LocalizedEntry("Tríceps Coice com Halter", "Dumbbell Triceps Kickback", imageKey = "ex_triceps_coice_com_halter"),
        LocalizedEntry("Tríceps Banco", "Bench Dip", imageKey = "ex_triceps_banco"),
        LocalizedEntry("Mergulho nas Paralelas", "Parallel Bar Dip", imageKey = "ex_mergulho_nas_paralelas"),
        LocalizedEntry("Mergulho no Graviton", "Assisted Triceps Dip", imageKey = "ex_mergulho_no_graviton"),

        // Quads
        LocalizedEntry("Agachamento Livre", "Squat (Barbell Back Squat)", imageKey = "ex_agachamento_livre"),
        LocalizedEntry("Agachamento na Gaiola", "Squat Rack Back Squat", imageKey = "ex_agachamento_na_gaiola"),
        LocalizedEntry("Agachamento no Smith", "Smith Machine Squat", imageKey = "ex_agachamento_no_smith"),
        LocalizedEntry("Agachamento Pêndulo", "Pendulum Squat", imageKey = "ex_agachamento_pendulo"),
        LocalizedEntry("Hack Squat", "Hack Squat", imageKey = "ex_hack_squat"),
        LocalizedEntry("Leg Press 45°", "45° Leg Press", imageKey = "ex_leg_press_45"),
        LocalizedEntry("Leg Press Horizontal", "Horizontal Leg Press", imageKey = "ex_leg_press_horizontal"),
        LocalizedEntry("Cadeira Extensora", "Leg Extension", imageKey = "ex_cadeira_extensora"),
        LocalizedEntry("Agachamento Búlgaro", "Bulgarian Split Squat", imageKey = "ex_agachamento_bulgaro"),
        LocalizedEntry("Agachamento Taça (Goblet)", "Goblet Squat", imageKey = "ex_agachamento_taca_goblet"),
        LocalizedEntry("Afundo com Halteres", "Dumbbell Lunge", imageKey = "ex_afundo_com_halteres"),
        LocalizedEntry("Passada / Avanço no Step", "Step-Up Lunge", imageKey = "ex_passada_avanco_no_step"),

        // Hamstrings
        LocalizedEntry("Mesa Flexora", "Lying Leg Curl", imageKey = "ex_mesa_flexora"),
        LocalizedEntry("Cadeira Flexora", "Seated Leg Curl", imageKey = "ex_cadeira_flexora"),
        LocalizedEntry("Flexora em Pé Unilateral", "Single-Leg Standing Leg Curl", imageKey = "ex_flexora_em_pe_unilateral"),
        LocalizedEntry("Stiff com Barra", "Barbell Stiff-Leg Deadlift", imageKey = "ex_stiff_com_barra"),
        LocalizedEntry("Stiff com Halteres", "Dumbbell Stiff-Leg Deadlift", imageKey = "ex_stiff_com_halteres"),
        LocalizedEntry("Levantamento Terra Romeno (RDL)", "Romanian Deadlift (RDL)", imageKey = "ex_levantamento_terra_romeno_rdl"),
        LocalizedEntry("Levantamento Terra na Barra Hexagonal", "Trap Bar Deadlift", imageKey = "ex_levantamento_terra_na_barra_hexagonal"),

        // Glutes
        LocalizedEntry("Elevação Pélvica com Barra", "Barbell Hip Thrust", imageKey = "ex_elevacao_pelvica_com_barra"),
        LocalizedEntry("Elevação Pélvica Máquina", "Machine Hip Thrust", imageKey = "ex_elevacao_pelvica_maquina"),
        LocalizedEntry("Cadeira Abdutora", "Hip Abduction", imageKey = "ex_cadeira_abdutora"),
        LocalizedEntry("Cadeira Adutora", "Hip Adduction", imageKey = "ex_cadeira_adutora"),
        LocalizedEntry("Glúteo Coice Máquina", "Machine Glute Kickback", imageKey = "ex_gluteo_coice_maquina"),
        LocalizedEntry("Glúteo Coice na Polia", "Cable Glute Kickback", imageKey = "ex_gluteo_coice_na_polia"),
        LocalizedEntry("Glúteo Coice com Caneleira", "Ankle Weight Glute Kickback", imageKey = "ex_gluteo_coice_com_caneleira"),
        LocalizedEntry("Kettlebell Swing", "Kettlebell Swing", imageKey = "ex_kettlebell_swing"),

        // Calves
        LocalizedEntry("Panturrilha em Pé na Máquina", "Standing Machine Calf Raise", imageKey = "ex_panturrilha_em_pe_na_maquina"),
        LocalizedEntry("Panturrilha Sentada (Gêmeos)", "Seated Calf Raise", imageKey = "ex_panturrilha_sentada_gemeos"),
        LocalizedEntry("Panturrilha no Leg Press", "Leg Press Calf Raise", imageKey = "ex_panturrilha_no_leg_press"),
        LocalizedEntry("Panturrilha Unilateral no Step", "Single-Leg Step Calf Raise", imageKey = "ex_panturrilha_unilateral_no_step"),

        // Core & Full Body
        LocalizedEntry("Abdominal Máquina", "Machine Ab Crunch", imageKey = "ex_abdominal_maquina"),
        LocalizedEntry("Abdominal Supra no Solo", "Floor Crunch", imageKey = "ex_abdominal_supra_no_solo"),
        LocalizedEntry("Abdominal Infra no Solo", "Reverse Crunch (Floor)", imageKey = "ex_abdominal_infra_no_solo"),
        LocalizedEntry("Abdominal na Polia Alta", "Cable Rope Crunch", imageKey = "ex_abdominal_na_polia_alta"),
        LocalizedEntry("Abdominal na Roda", "Ab Wheel Rollout", imageKey = "ex_abdominal_na_roda"),
        LocalizedEntry("Elevação de Pernas Suspenso", "Hanging Leg Raise", imageKey = "ex_elevacao_de_pernas_suspenso"),
        LocalizedEntry("Prancha Isométrica", "Plank", imageKey = "ex_prancha_isometrica"),
        LocalizedEntry("Prancha Lateral", "Side Plank", imageKey = "ex_prancha_lateral"),
        LocalizedEntry("Pallof Press com Elástico", "Banded Pallof Press", imageKey = "ex_pallof_press_com_elastico"),
        LocalizedEntry("Caminhada / Trote na Esteira", "Treadmill Walk / Jog", imageKey = "ex_caminhada_trote_na_esteira"),
        LocalizedEntry("Bicicleta Ergométrica", "Stationary Cycling", imageKey = "ex_bicicleta_ergometrica"),
        LocalizedEntry("Elíptico", "Elliptical Training", imageKey = "ex_eliptico"),
        LocalizedEntry("Simulador de Escada", "Stair Climber", imageKey = "ex_simulador_de_escada"),
        LocalizedEntry("Farmer's Walk", "Farmer's Walk", imageKey = "ex_farmer_s_walk"),
        LocalizedEntry("Barra Fixa Assistida com Elástico", "Band-Assisted Pull-Up", imageKey = "ex_barra_fixa_assistida_com_elastico"),
        LocalizedEntry("Burpee", "Burpee", imageKey = "ex_burpee"),
        LocalizedEntry("Agachamento Livre (Peso Corporal)", "Bodyweight Squat", imageKey = "ex_agachamento_livre_peso_corporal"),
        LocalizedEntry("Afundo (Peso Corporal)", "Bodyweight Lunge", imageKey = "ex_afundo_peso_corporal"),
        LocalizedEntry("Elevação Pélvica no Solo", "Glute Bridge (Floor)", imageKey = "ex_elevacao_pelvica_no_solo"),
        LocalizedEntry("Panturrilha em Pé (Peso Corporal)", "Bodyweight Standing Calf Raise", imageKey = "ex_panturrilha_em_pe_peso_corporal"),
        LocalizedEntry("Flexão Inclinada", "Incline Push-Up", "Mãos apoiadas em banco ou parede — progressão para iniciantes", "Hands on a bench or wall — beginner-friendly progression", "ex_flexao_inclinada"),
        LocalizedEntry("Polichinelo", "Jumping Jack", imageKey = "ex_polichinelo"),
        LocalizedEntry("Corrida / Caminhada ao Ar Livre", "Outdoor Run / Walk", imageKey = "ex_corrida_caminhada_ao_ar_livre")
    )

    private val equipmentByImageKey: Map<String, LocalizedEntry> =
        equipmentEntries.filter { it.imageKey != null }.associateBy { it.imageKey!! }
    private val equipmentByPtNorm: Map<String, LocalizedEntry> =
        equipmentEntries.associateBy { it.ptName.normalizePtBrSearch() }

    private val exerciseByImageKey: Map<String, LocalizedEntry> =
        exerciseEntries.filter { it.imageKey != null }.associateBy { it.imageKey!! }
    private val exerciseByPtNorm: Map<String, LocalizedEntry> =
        exerciseEntries.associateBy { it.ptName.normalizePtBrSearch() }

    /**
     * Encontra a entrada de tradução de um aparelho somente se ele for um item padrão
     * não customizado e ainda com o nome canônico original.
     */
    fun findEquipmentEntry(
        name: String,
        isCustom: Boolean,
        defaultImageKey: String? = null
    ): LocalizedEntry? {
        if (isCustom) return null
        val normalized = name.normalizePtBrSearch()
        val byKey = defaultImageKey?.let { equipmentByImageKey[it] }
        if (byKey != null) {
            return byKey.takeIf { it.ptName.normalizePtBrSearch() == normalized }
        }
        return equipmentByPtNorm[normalized]
    }

    /**
     * Encontra a entrada de tradução de um exercício somente se ele for um item padrão
     * não customizado e ainda com o nome canônico original.
     */
    fun findExerciseEntry(
        name: String,
        isCustom: Boolean,
        defaultImageKey: String? = null
    ): LocalizedEntry? {
        if (isCustom) return null
        val normalized = name.normalizePtBrSearch()
        val byKey = defaultImageKey?.let { exerciseByImageKey[it] }
        if (byKey != null) {
            return byKey.takeIf { it.ptName.normalizePtBrSearch() == normalized }
        }
        return exerciseByPtNorm[normalized]
    }

    /**
     * Localiza nome de aparelho padrão para snapshots (ex.: plano/histórico), usando
     * somente correspondência canônica quando não houver indicação de item customizado.
     */
    fun localizeEquipmentSnapshotName(
        name: String,
        isCustom: Boolean = false,
        defaultImageKey: String? = null,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): String {
        if (!AppLocaleHelper.isEnglish(locale)) return name
        return findEquipmentEntry(name, isCustom, defaultImageKey)?.enName ?: name
    }

    /**
     * Localiza nome de exercício padrão para snapshots (ex.: plano/histórico), preservando
     * nomes personalizados ou editados.
     */
    fun localizeExerciseSnapshotName(
        name: String,
        isCustom: Boolean = false,
        defaultImageKey: String? = null,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): String {
        if (!AppLocaleHelper.isEnglish(locale)) return name
        return findExerciseEntry(name, isCustom, defaultImageKey)?.enName ?: name
    }

    fun localizeEquipmentName(
        equipment: EquipmentEntity,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): String = localizeEquipmentSnapshotName(
        name = equipment.name,
        isCustom = equipment.isCustom,
        defaultImageKey = equipment.defaultImageKey,
        locale = locale
    )

    fun localizeEquipmentNotes(
        equipment: EquipmentEntity,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): String {
        if (!AppLocaleHelper.isEnglish(locale)) return equipment.notes
        val entry = findEquipmentEntry(equipment.name, equipment.isCustom, equipment.defaultImageKey)
            ?: return equipment.notes
        return if (entry.ptNotes.isNotEmpty() && equipment.notes.trim() == entry.ptNotes) {
            entry.enNotes
        } else {
            equipment.notes
        }
    }

    fun localizeExerciseName(
        exercise: ExerciseEntity,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): String = localizeExerciseSnapshotName(
        name = exercise.name,
        isCustom = exercise.isCustom,
        defaultImageKey = exercise.defaultImageKey,
        locale = locale
    )

    fun localizeExerciseNotes(
        exercise: ExerciseEntity,
        locale: Locale = AppLocaleHelper.activeLocale()
    ): String {
        if (!AppLocaleHelper.isEnglish(locale)) return exercise.notes
        val entry = findExerciseEntry(exercise.name, exercise.isCustom, exercise.defaultImageKey)
            ?: return exercise.notes
        return if (entry.ptNotes.isNotEmpty() && exercise.notes.trim() == entry.ptNotes) {
            entry.enNotes
        } else {
            exercise.notes
        }
    }

    /**
     * Aliases de busca normalizados (PT e EN) para um aparelho padrão.
     * Itens customizados ou renomeados buscam apenas pelo próprio nome persistido.
     */
    fun equipmentSearchTerms(equipment: EquipmentEntity): List<String> {
        val base = listOf(equipment.name.normalizePtBrSearch())
        val entry = findEquipmentEntry(equipment.name, equipment.isCustom, equipment.defaultImageKey)
            ?: return base
        return listOf(base[0], entry.enName.normalizePtBrSearch()).distinct()
    }

    /**
     * Aliases de busca normalizados (PT e EN) para um exercício padrão e seu aparelho.
     * Inclui sinônimo comum "squat" ↔ "agachamento" automaticamente via nome EN.
     */
    fun exerciseSearchTerms(item: ExerciseWithEquipment): List<String> {
        val terms = mutableListOf(
            item.exercise.name.normalizePtBrSearch(),
            item.equipmentName.normalizePtBrSearch()
        )
        findExerciseEntry(
            name = item.exercise.name,
            isCustom = item.exercise.isCustom,
            defaultImageKey = item.exercise.defaultImageKey
        )?.let { entry ->
            terms += entry.enName.normalizePtBrSearch()
        }
        findEquipmentEntry(
            name = item.equipmentName,
            isCustom = item.equipmentIsCustom,
            defaultImageKey = item.equipmentDefaultImageKey
        )?.let { entry ->
            terms += entry.enName.normalizePtBrSearch()
        }
        return terms.distinct()
    }

    /**
     * Verifica se um aparelho do seed possui tradução registrada (usado por testes de completude).
     */
    fun verifySeedCoverage(): Pair<List<String>, List<String>> {
        val missingEquipment = CatalogSeedData.defaultEquipment
            .filter { findEquipmentEntry(it.name, isCustom = false, defaultImageKey = it.defaultImageKey) == null }
            .map { it.name }
        val missingExercises = CatalogSeedData.defaultExercises
            .filter { findExerciseEntry(it.name, isCustom = false, defaultImageKey = it.defaultImageKey) == null }
            .map { it.name }
        return missingEquipment to missingExercises
    }
}
