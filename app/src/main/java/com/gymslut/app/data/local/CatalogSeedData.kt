package com.gymslut.app.data.local

import android.database.sqlite.SQLiteConstraintException
import com.gymslut.app.data.local.dao.EquipmentDao
import com.gymslut.app.data.local.dao.ExerciseDao
import com.gymslut.app.data.local.dao.PlanDao
import com.gymslut.app.data.local.entity.EquipmentCategory
import com.gymslut.app.data.local.entity.EquipmentEntity
import com.gymslut.app.data.local.entity.ExerciseTrackingType
import com.gymslut.app.data.local.entity.ExerciseEntity
import com.gymslut.app.data.local.entity.MuscleGroup
import com.gymslut.app.data.repository.WorkoutPrescriptionSanitizer

/**
 * Catálogo inicial pré-populado em PT-BR com aparelhos e exercícios comuns de academia.
 */
object CatalogSeedData {

    const val SEED_VERSION: Int = 13

    private val DEPRECATED_WRONG_YOUTUBE_URLS: Map<String, String> = mapOf(
        "Pullover com Halter" to "https://www.youtube.com/watch?v=m4h4jT9patY",
        "Face Pull na Polia" to "https://www.youtube.com/watch?v=v6-QIOY0nW0",
        "Encolhimento com Halteres" to "https://www.youtube.com/watch?v=m4h4jT9patY",
        "Agachamento Pêndulo" to "https://www.youtube.com/watch?v=IGf9fR4Y7Iw",
        "Stiff com Barra" to "https://www.youtube.com/watch?v=thg6cGXSlvY",
        "Elevação de Pernas Suspenso" to "https://www.youtube.com/watch?v=ptK0azwOXwM",
        "Polichinelo" to "https://www.youtube.com/watch?v=ApxlA_sn2yc"
    )

    data class SeedEquipment(
        val name: String,
        val category: EquipmentCategory,
        val notes: String = "",
        val introducedInVersion: Int = 1,
        val defaultImageKey: String? = null
    )

    data class SeedExercise(
        val name: String,
        val primaryMuscle: MuscleGroup,
        val secondaryMuscle: MuscleGroup? = null,
        val equipmentName: String,
        val notes: String = "",
        val introducedInVersion: Int = 1,
        val youtubeUrl: String? = null,
        val defaultImageKey: String? = null,
        val trackingType: ExerciseTrackingType = ExerciseTrackingType.WEIGHT_REPS
    )

    val defaultEquipment: List<SeedEquipment> = listOf(
        SeedEquipment("Supino Reto", EquipmentCategory.BENCH_RACK, defaultImageKey = "eq_supino_reto"),
        SeedEquipment("Supino Inclinado", EquipmentCategory.BENCH_RACK, defaultImageKey = "eq_supino_inclinado"),
        SeedEquipment("Supino Máquina", EquipmentCategory.MACHINE, "Pegadores na linha do meio do peito", introducedInVersion = 2, defaultImageKey = "eq_supino_maquina"),
        SeedEquipment("Supino Inclinado Máquina", EquipmentCategory.MACHINE, introducedInVersion = 2, defaultImageKey = "eq_supino_inclinado_maquina"),
        SeedEquipment("Supino Declinado Máquina", EquipmentCategory.MACHINE, introducedInVersion = 3, defaultImageKey = "eq_supino_declinado_maquina"),
        SeedEquipment("Polia Alta", EquipmentCategory.CABLE, defaultImageKey = "eq_polia_alta"),
        SeedEquipment("Polia Baixa", EquipmentCategory.CABLE, defaultImageKey = "eq_polia_baixa"),
        SeedEquipment("Polia Regulável", EquipmentCategory.CABLE, "Ajuste a altura conforme o ângulo do exercício", introducedInVersion = 3, defaultImageKey = "eq_polia_regulavel"),
        SeedEquipment("Cross Over", EquipmentCategory.CABLE, defaultImageKey = "eq_cross_over"),
        SeedEquipment("Leg Press 45°", EquipmentCategory.MACHINE, defaultImageKey = "eq_leg_press_45"),
        SeedEquipment("Leg Press Horizontal", EquipmentCategory.MACHINE, "Não tire a lombar do banco e não trave o joelho", introducedInVersion = 2, defaultImageKey = "eq_leg_press_horizontal"),
        SeedEquipment("Cadeira Extensora", EquipmentCategory.MACHINE, defaultImageKey = "eq_cadeira_extensora"),
        SeedEquipment("Mesa Flexora", EquipmentCategory.MACHINE, defaultImageKey = "eq_mesa_flexora"),
        SeedEquipment("Cadeira Flexora", EquipmentCategory.MACHINE, defaultImageKey = "eq_cadeira_flexora"),
        SeedEquipment("Hack Machine", EquipmentCategory.MACHINE, defaultImageKey = "eq_hack_machine"),
        SeedEquipment("Agachamento Pêndulo", EquipmentCategory.MACHINE, "Pés firmes na plataforma mantendo a lombar apoiada", introducedInVersion = 3, defaultImageKey = "eq_agachamento_pendulo"),
        SeedEquipment("Smith Machine", EquipmentCategory.MACHINE, defaultImageKey = "eq_smith_machine"),
        SeedEquipment("Peck Deck", EquipmentCategory.MACHINE, defaultImageKey = "eq_peck_deck"),
        SeedEquipment("Crucifixo Inverso Máquina", EquipmentCategory.MACHINE, "Banco ajustado com braços na linha dos ombros", introducedInVersion = 2, defaultImageKey = "eq_crucifixo_inverso_maquina"),
        SeedEquipment("Desenvolvimento Máquina", EquipmentCategory.MACHINE, "Lombar apoiada no encosto do início ao fim", introducedInVersion = 2, defaultImageKey = "eq_desenvolvimento_maquina"),
        SeedEquipment("Elevação Lateral Máquina", EquipmentCategory.MACHINE, "Cotovelos apoiados, subindo até a linha do ombro", introducedInVersion = 2, defaultImageKey = "eq_elevacao_lateral_maquina"),
        SeedEquipment("Puxada Articulada", EquipmentCategory.MACHINE, "Puxe os pegadores trazendo os cotovelos em direção ao tronco", introducedInVersion = 3, defaultImageKey = "eq_puxada_articulada"),
        SeedEquipment("Remada Máquina", EquipmentCategory.MACHINE, "Apoie o peito e puxe juntando as escápulas atrás", introducedInVersion = 2, defaultImageKey = "eq_remada_maquina"),
        SeedEquipment("Remada Cavalinho (T-Bar)", EquipmentCategory.MACHINE, "Mantenha a coluna neutra e puxe até o abdômen", introducedInVersion = 3, defaultImageKey = "eq_remada_cavalinho_t_bar"),
        SeedEquipment("Graviton", EquipmentCategory.MACHINE, "Quanto maior a carga selecionada, maior a assistência", introducedInVersion = 3, defaultImageKey = "eq_graviton"),
        SeedEquipment("Rosca Bíceps Máquina", EquipmentCategory.MACHINE, introducedInVersion = 3, defaultImageKey = "eq_rosca_biceps_maquina"),
        SeedEquipment("Tríceps Máquina", EquipmentCategory.MACHINE, introducedInVersion = 2, defaultImageKey = "eq_triceps_maquina"),
        SeedEquipment("Elevação Pélvica Máquina", EquipmentCategory.MACHINE, "Cinto ajustado sobre o quadril com contração no topo", introducedInVersion = 3, defaultImageKey = "eq_elevacao_pelvica_maquina"),
        SeedEquipment("Glúteo Coice Máquina", EquipmentCategory.MACHINE, introducedInVersion = 3, defaultImageKey = "eq_gluteo_coice_maquina"),
        SeedEquipment("Cadeira Abdutora", EquipmentCategory.MACHINE, defaultImageKey = "eq_cadeira_abdutora"),
        SeedEquipment("Cadeira Adutora", EquipmentCategory.MACHINE, defaultImageKey = "eq_cadeira_adutora"),
        SeedEquipment("Panturrilha em Pé", EquipmentCategory.MACHINE, defaultImageKey = "eq_panturrilha_em_pe"),
        SeedEquipment("Panturrilha Sentada (Gêmeos)", EquipmentCategory.MACHINE, "Amplitude completa pausando 1s no alongamento", introducedInVersion = 3, defaultImageKey = "eq_panturrilha_sentada_gemeos"),
        SeedEquipment("Abdominal Máquina", EquipmentCategory.MACHINE, "Curve o tronco pelo abdômen, não pelo pescoço", introducedInVersion = 2, defaultImageKey = "eq_abdominal_maquina"),
        SeedEquipment("Esteira", EquipmentCategory.MACHINE, "Cardio leve/moderado (caminhada firme ou trote leve)", introducedInVersion = 2, defaultImageKey = "eq_esteira"),
        SeedEquipment("Bicicleta Ergométrica", EquipmentCategory.MACHINE, "Ajuste o selim na altura do quadril", introducedInVersion = 3, defaultImageKey = "eq_bicicleta_ergometrica"),
        SeedEquipment("Elíptico", EquipmentCategory.MACHINE, introducedInVersion = 3, defaultImageKey = "eq_eliptico"),
        SeedEquipment("Simulador de Escada", EquipmentCategory.MACHINE, "Mantenha postura ereta sem apoiar o peso nos corrimãos", introducedInVersion = 3, defaultImageKey = "eq_simulador_de_escada"),
        SeedEquipment("Barra Reta", EquipmentCategory.FREE_WEIGHT, defaultImageKey = "eq_barra_reta"),
        SeedEquipment("Barra W", EquipmentCategory.FREE_WEIGHT, defaultImageKey = "eq_barra_w"),
        SeedEquipment("Barra Hexagonal (Trap Bar)", EquipmentCategory.FREE_WEIGHT, introducedInVersion = 3, defaultImageKey = "eq_barra_hexagonal_trap_bar"),
        SeedEquipment("Halteres", EquipmentCategory.FREE_WEIGHT, defaultImageKey = "eq_halteres"),
        SeedEquipment("Kettlebell", EquipmentCategory.FREE_WEIGHT, introducedInVersion = 3, defaultImageKey = "eq_kettlebell"),
        SeedEquipment("Caneleira", EquipmentCategory.FREE_WEIGHT, introducedInVersion = 3, defaultImageKey = "eq_caneleira"),
        SeedEquipment("Banco Regulável", EquipmentCategory.BENCH_RACK, defaultImageKey = "eq_banco_regulavel"),
        SeedEquipment("Banco Supino Declinado", EquipmentCategory.BENCH_RACK, introducedInVersion = 3, defaultImageKey = "eq_banco_supino_declinado"),
        SeedEquipment("Banco Scott", EquipmentCategory.BENCH_RACK, defaultImageKey = "eq_banco_scott"),
        SeedEquipment("Banco Romano (Lombar)", EquipmentCategory.BENCH_RACK, "Apoio logo abaixo da crista ilíaca", introducedInVersion = 3, defaultImageKey = "eq_banco_romano_lombar"),
        SeedEquipment("Gaiola de Agachamento", EquipmentCategory.BENCH_RACK, "Configure as travas de segurança antes da série", introducedInVersion = 3, defaultImageKey = "eq_gaiola_de_agachamento"),
        SeedEquipment("Barra Fixa", EquipmentCategory.BODYWEIGHT, defaultImageKey = "eq_barra_fixa"),
        SeedEquipment("Paralelas", EquipmentCategory.BODYWEIGHT, defaultImageKey = "eq_paralelas"),
        SeedEquipment("Peso Corporal", EquipmentCategory.BODYWEIGHT, defaultImageKey = "eq_peso_corporal"),
        SeedEquipment("Elástico / Superband", EquipmentCategory.OTHER, introducedInVersion = 3, defaultImageKey = "eq_elastico_superband"),
        SeedEquipment("Roda Abdominal", EquipmentCategory.OTHER, "Mantenha o core contraído sem hiperestender a lombar", introducedInVersion = 3, defaultImageKey = "eq_roda_abdominal"),
        SeedEquipment("Step", EquipmentCategory.OTHER, introducedInVersion = 3, defaultImageKey = "eq_step")
    )

    val defaultExercises: List<SeedExercise> = listOf(
        // Peito
        SeedExercise("Supino Reto com Barra", MuscleGroup.CHEST, MuscleGroup.TRICEPS, "Supino Reto", youtubeUrl = "https://www.youtube.com/watch?v=EZMYCLKuGow", defaultImageKey = "ex_supino_reto_com_barra"),
        SeedExercise("Supino Inclinado com Barra", MuscleGroup.CHEST, MuscleGroup.SHOULDERS, "Supino Inclinado", youtubeUrl = "https://www.youtube.com/watch?v=WP1VLAt8hbM", defaultImageKey = "ex_supino_inclinado_com_barra"),
        SeedExercise("Supino Declinado com Barra", MuscleGroup.CHEST, MuscleGroup.TRICEPS, "Banco Supino Declinado", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=J2g6qPBJfqo", defaultImageKey = "ex_supino_declinado_com_barra"),
        SeedExercise("Supino Máquina", MuscleGroup.CHEST, MuscleGroup.TRICEPS, "Supino Máquina", introducedInVersion = 2, youtubeUrl = "https://www.youtube.com/watch?v=bKSvckCwvh4", defaultImageKey = "ex_supino_maquina"),
        SeedExercise("Supino Inclinado Máquina", MuscleGroup.CHEST, MuscleGroup.SHOULDERS, "Supino Inclinado Máquina", introducedInVersion = 2, youtubeUrl = "https://www.youtube.com/watch?v=WP1VLAt8hbM", defaultImageKey = "ex_supino_inclinado_maquina"),
        SeedExercise("Supino Declinado Máquina", MuscleGroup.CHEST, MuscleGroup.TRICEPS, "Supino Declinado Máquina", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=J2g6qPBJfqo", defaultImageKey = "ex_supino_declinado_maquina"),
        SeedExercise("Supino Reto com Halteres", MuscleGroup.CHEST, MuscleGroup.TRICEPS, "Halteres", youtubeUrl = "https://www.youtube.com/watch?v=Cjh2fIMQHk0", defaultImageKey = "ex_supino_reto_com_halteres"),
        SeedExercise("Supino Inclinado com Halteres", MuscleGroup.CHEST, MuscleGroup.SHOULDERS, "Banco Regulável", youtubeUrl = "https://www.youtube.com/watch?v=WP1VLAt8hbM", defaultImageKey = "ex_supino_inclinado_com_halteres"),
        SeedExercise("Crucifixo com Halteres", MuscleGroup.CHEST, null, "Banco Regulável", youtubeUrl = "https://www.youtube.com/watch?v=uDMmccuPVPQ", defaultImageKey = "ex_crucifixo_com_halteres"),
        SeedExercise("Crucifixo Inclinado com Halteres", MuscleGroup.CHEST, MuscleGroup.SHOULDERS, "Banco Regulável", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=uy9Xk3SVrms", defaultImageKey = "ex_crucifixo_inclinado_com_halteres"),
        SeedExercise("Crucifixo no Cross Over", MuscleGroup.CHEST, null, "Cross Over", youtubeUrl = "https://www.youtube.com/watch?v=jqTlJt3JXzQ", defaultImageKey = "ex_crucifixo_no_cross_over"),
        SeedExercise("Voador (Peck Deck)", MuscleGroup.CHEST, null, "Peck Deck", youtubeUrl = "https://www.youtube.com/watch?v=wjlX-5DTjBQ", defaultImageKey = "ex_voador_peck_deck"),
        SeedExercise("Flexão de Braço", MuscleGroup.CHEST, MuscleGroup.TRICEPS, "Peso Corporal", youtubeUrl = "https://www.youtube.com/watch?v=dHgoYiCraCw", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_flexao_de_braco"),
        SeedExercise("Mergulho para Peito", MuscleGroup.CHEST, MuscleGroup.TRICEPS, "Paralelas", youtubeUrl = "https://www.youtube.com/watch?v=TCVj8cliLNo", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_mergulho_para_peito"),

        // Costas
        SeedExercise("Puxada Frontal Aberta", MuscleGroup.BACK, MuscleGroup.BICEPS, "Polia Alta", youtubeUrl = "https://www.youtube.com/watch?v=pJM_rHhluK8", defaultImageKey = "ex_puxada_frontal_aberta"),
        SeedExercise("Puxada Triângulo", MuscleGroup.BACK, MuscleGroup.BICEPS, "Polia Alta", youtubeUrl = "https://www.youtube.com/watch?v=pJM_rHhluK8", defaultImageKey = "ex_puxada_triangulo"),
        SeedExercise("Puxada Articulada", MuscleGroup.BACK, MuscleGroup.BICEPS, "Puxada Articulada", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=xSSle0N-364", defaultImageKey = "ex_puxada_articulada"),
        SeedExercise("Remada Máquina", MuscleGroup.BACK, MuscleGroup.BICEPS, "Remada Máquina", introducedInVersion = 2, youtubeUrl = "https://www.youtube.com/watch?v=QyvIEdEHzHc", defaultImageKey = "ex_remada_maquina"),
        SeedExercise("Remada Cavalinho", MuscleGroup.BACK, MuscleGroup.BICEPS, "Remada Cavalinho (T-Bar)", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=QyvIEdEHzHc", defaultImageKey = "ex_remada_cavalinho"),
        SeedExercise("Remada Baixa Sentada", MuscleGroup.BACK, MuscleGroup.BICEPS, "Polia Baixa", youtubeUrl = "https://www.youtube.com/watch?v=QyvIEdEHzHc", defaultImageKey = "ex_remada_baixa_sentada"),
        SeedExercise("Remada Curvada com Barra", MuscleGroup.BACK, MuscleGroup.BICEPS, "Barra Reta", youtubeUrl = "https://www.youtube.com/watch?v=TfxJMertfsw", defaultImageKey = "ex_remada_curvada_com_barra"),
        SeedExercise("Remada Unilateral (Serrote)", MuscleGroup.BACK, MuscleGroup.BICEPS, "Halteres", youtubeUrl = "https://www.youtube.com/watch?v=m4h4jT9patY", defaultImageKey = "ex_remada_unilateral_serrote"),
        SeedExercise("Pull-down com Corda", MuscleGroup.BACK, null, "Polia Alta", youtubeUrl = "https://www.youtube.com/watch?v=v6-QIOY0nW0", defaultImageKey = "ex_pull_down_com_corda"),
        SeedExercise("Pullover com Halter", MuscleGroup.BACK, MuscleGroup.CHEST, "Halteres", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=UicU0kXYKTI", defaultImageKey = "ex_pullover_com_halter"),
        SeedExercise("Barra Fixa Pronada", MuscleGroup.BACK, MuscleGroup.BICEPS, "Barra Fixa", youtubeUrl = "https://www.youtube.com/watch?v=thg6cGXSlvY", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_barra_fixa_pronada"),
        SeedExercise("Barra Fixa Supinada", MuscleGroup.BACK, MuscleGroup.BICEPS, "Barra Fixa", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=thg6cGXSlvY", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_barra_fixa_supinada"),
        SeedExercise("Barra Fixa no Graviton", MuscleGroup.BACK, MuscleGroup.BICEPS, "Graviton", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=thg6cGXSlvY", defaultImageKey = "ex_barra_fixa_no_graviton"),
        SeedExercise("Levantamento Terra", MuscleGroup.BACK, MuscleGroup.HAMSTRINGS, "Barra Reta", youtubeUrl = "https://www.youtube.com/watch?v=50AkPBZwACQ", defaultImageKey = "ex_levantamento_terra"),
        SeedExercise("Hiperextensão Lombar", MuscleGroup.BACK, MuscleGroup.GLUTES, "Banco Romano (Lombar)", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=z0rx9swRDR0", defaultImageKey = "ex_hiperextensao_lombar"),

        // Ombros
        SeedExercise("Desenvolvimento Máquina", MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, "Desenvolvimento Máquina", introducedInVersion = 2, youtubeUrl = "https://www.youtube.com/watch?v=eufDL9MmF8A", defaultImageKey = "ex_desenvolvimento_maquina"),
        SeedExercise("Desenvolvimento com Halteres", MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, "Halteres", youtubeUrl = "https://www.youtube.com/watch?v=eufDL9MmF8A", defaultImageKey = "ex_desenvolvimento_com_halteres"),
        SeedExercise("Desenvolvimento Arnold", MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, "Halteres", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=EuQAfhXBEvs", defaultImageKey = "ex_desenvolvimento_arnold"),
        SeedExercise("Desenvolvimento Militar com Barra", MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, "Barra Reta", youtubeUrl = "https://www.youtube.com/watch?v=zaLgQYZUBkU", defaultImageKey = "ex_desenvolvimento_militar_com_barra"),
        SeedExercise("Desenvolvimento no Smith", MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, "Smith Machine", youtubeUrl = "https://www.youtube.com/watch?v=EuQAfhXBEvs", defaultImageKey = "ex_desenvolvimento_no_smith"),
        SeedExercise("Elevação Lateral Máquina", MuscleGroup.SHOULDERS, null, "Elevação Lateral Máquina", introducedInVersion = 2, youtubeUrl = "https://www.youtube.com/watch?v=sKPJdvVvHuI", defaultImageKey = "ex_elevacao_lateral_maquina"),
        SeedExercise("Elevação Lateral com Halteres", MuscleGroup.SHOULDERS, null, "Halteres", youtubeUrl = "https://www.youtube.com/watch?v=sKPJdvVvHuI", defaultImageKey = "ex_elevacao_lateral_com_halteres"),
        SeedExercise("Elevação Lateral na Polia", MuscleGroup.SHOULDERS, null, "Polia Baixa", youtubeUrl = "https://www.youtube.com/watch?v=sKPJdvVvHuI", defaultImageKey = "ex_elevacao_lateral_na_polia"),
        SeedExercise("Elevação Lateral Unilateral na Polia", MuscleGroup.SHOULDERS, null, "Polia Regulável", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=sKPJdvVvHuI", defaultImageKey = "ex_elevacao_lateral_unilateral_na_polia"),
        SeedExercise("Elevação Frontal com Halteres", MuscleGroup.SHOULDERS, null, "Halteres", youtubeUrl = "https://www.youtube.com/watch?v=NxSuojHZa8k", defaultImageKey = "ex_elevacao_frontal_com_halteres"),
        SeedExercise("Remada Alta na Polia", MuscleGroup.SHOULDERS, MuscleGroup.BACK, "Polia Baixa", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=tm0IywBhIYM", defaultImageKey = "ex_remada_alta_na_polia"),
        SeedExercise("Face Pull na Polia", MuscleGroup.SHOULDERS, MuscleGroup.BACK, "Polia Regulável", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=Wv8mD-TahHA", defaultImageKey = "ex_face_pull_polia"),
        SeedExercise("Crucifixo Inverso Máquina", MuscleGroup.SHOULDERS, MuscleGroup.BACK, "Crucifixo Inverso Máquina", introducedInVersion = 2, youtubeUrl = "https://www.youtube.com/watch?v=5HDkxzxe400", defaultImageKey = "ex_crucifixo_inverso_maquina"),
        SeedExercise("Crucifixo Inverso no Cross", MuscleGroup.SHOULDERS, MuscleGroup.BACK, "Cross Over", youtubeUrl = "https://www.youtube.com/watch?v=5HDkxzxe400", defaultImageKey = "ex_crucifixo_inverso_no_cross"),
        SeedExercise("Encolhimento com Halteres", MuscleGroup.SHOULDERS, null, "Halteres", youtubeUrl = "https://www.youtube.com/watch?v=RhGjwIUe16E", defaultImageKey = "ex_encolhimento_com_halteres"),

        // Bíceps
        SeedExercise("Rosca Bíceps Máquina", MuscleGroup.BICEPS, null, "Rosca Bíceps Máquina", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=Q8TqfD8E7BU", defaultImageKey = "ex_rosca_biceps_maquina"),
        SeedExercise("Rosca Direta com Barra Reta", MuscleGroup.BICEPS, null, "Barra Reta", youtubeUrl = "https://www.youtube.com/watch?v=Q8TqfD8E7BU", defaultImageKey = "ex_rosca_direta_com_barra_reta"),
        SeedExercise("Rosca Direta com Barra W", MuscleGroup.BICEPS, null, "Barra W", youtubeUrl = "https://www.youtube.com/watch?v=Q8TqfD8E7BU", defaultImageKey = "ex_rosca_direta_com_barra_w"),
        SeedExercise("Rosca Inversa com Barra", MuscleGroup.BICEPS, null, "Barra Reta", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=jbSr9CzJPmA", defaultImageKey = "ex_rosca_inversa_com_barra"),
        SeedExercise("Rosca Alternada com Halteres", MuscleGroup.BICEPS, null, "Halteres", youtubeUrl = "https://www.youtube.com/watch?v=S1HAcTVQVYE", defaultImageKey = "ex_rosca_alternada_com_halteres"),
        SeedExercise("Rosca Concentrada", MuscleGroup.BICEPS, null, "Halteres", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=EEpvOQAAtRo", defaultImageKey = "ex_rosca_concentrada"),
        SeedExercise("Rosca Inclinada com Halteres", MuscleGroup.BICEPS, null, "Banco Regulável", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=SbAykzCE-xk", defaultImageKey = "ex_rosca_inclinada_com_halteres"),
        SeedExercise("Rosca Martelo", MuscleGroup.BICEPS, null, "Halteres", youtubeUrl = "https://www.youtube.com/watch?v=0qkQy8V2FC0", defaultImageKey = "ex_rosca_martelo"),
        SeedExercise("Rosca Scott", MuscleGroup.BICEPS, null, "Banco Scott", youtubeUrl = "https://www.youtube.com/watch?v=zpTK6eihdSA", defaultImageKey = "ex_rosca_scott"),
        SeedExercise("Rosca na Polia Baixa", MuscleGroup.BICEPS, null, "Polia Baixa", youtubeUrl = "https://www.youtube.com/watch?v=jbSr9CzJPmA", defaultImageKey = "ex_rosca_na_polia_baixa"),

        // Tríceps
        SeedExercise("Tríceps Máquina", MuscleGroup.TRICEPS, null, "Tríceps Máquina", introducedInVersion = 2, youtubeUrl = "https://www.youtube.com/watch?v=dTqDKC0D6P4", defaultImageKey = "ex_triceps_maquina"),
        SeedExercise("Tríceps Pulley (Barra)", MuscleGroup.TRICEPS, null, "Polia Alta", youtubeUrl = "https://www.youtube.com/watch?v=dTqDKC0D6P4", defaultImageKey = "ex_triceps_pulley_barra"),
        SeedExercise("Tríceps Corda na Polia", MuscleGroup.TRICEPS, null, "Polia Alta", youtubeUrl = "https://www.youtube.com/watch?v=re-ILvqD1RE", defaultImageKey = "ex_triceps_corda_na_polia"),
        SeedExercise("Tríceps Unilateral na Polia", MuscleGroup.TRICEPS, null, "Polia Regulável", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=nTTTjbA0TSU", defaultImageKey = "ex_triceps_unilateral_na_polia"),
        SeedExercise("Tríceps Testa com Barra W", MuscleGroup.TRICEPS, null, "Barra W", youtubeUrl = "https://www.youtube.com/watch?v=zznCYBVZOVA", defaultImageKey = "ex_triceps_testa_com_barra_w"),
        SeedExercise("Tríceps Francês com Halter", MuscleGroup.TRICEPS, null, "Halteres", youtubeUrl = "https://www.youtube.com/watch?v=PyKv23F-fVM", defaultImageKey = "ex_triceps_frances_com_halter"),
        SeedExercise("Tríceps Coice com Halter", MuscleGroup.TRICEPS, null, "Halteres", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=PyKv23F-fVM", defaultImageKey = "ex_triceps_coice_com_halter"),
        SeedExercise("Tríceps Banco", MuscleGroup.TRICEPS, MuscleGroup.CHEST, "Banco Regulável", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=PyKv23F-fVM", defaultImageKey = "ex_triceps_banco"),
        SeedExercise("Mergulho nas Paralelas", MuscleGroup.TRICEPS, MuscleGroup.CHEST, "Paralelas", youtubeUrl = "https://www.youtube.com/watch?v=LJz40nTE_sI", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_mergulho_nas_paralelas"),
        SeedExercise("Mergulho no Graviton", MuscleGroup.TRICEPS, MuscleGroup.CHEST, "Graviton", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=TCVj8cliLNo", defaultImageKey = "ex_mergulho_no_graviton"),

        // Quadríceps
        SeedExercise("Agachamento Livre", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Barra Reta", youtubeUrl = "https://www.youtube.com/watch?v=Svwrs2CAcXE", defaultImageKey = "ex_agachamento_livre"),
        SeedExercise("Agachamento na Gaiola", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Gaiola de Agachamento", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=syfDrU220FU", defaultImageKey = "ex_agachamento_na_gaiola"),
        SeedExercise("Agachamento no Smith", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Smith Machine", youtubeUrl = "https://www.youtube.com/watch?v=EiZnx6a0zyw", defaultImageKey = "ex_agachamento_no_smith"),
        SeedExercise("Agachamento Pêndulo", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Agachamento Pêndulo", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=PMEuhRzu28M", defaultImageKey = "ex_agachamento_pendulo"),
        SeedExercise("Hack Squat", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Hack Machine", youtubeUrl = "https://www.youtube.com/watch?v=3tiUvOSz52k", defaultImageKey = "ex_hack_squat"),
        SeedExercise("Leg Press 45°", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Leg Press 45°", youtubeUrl = "https://www.youtube.com/watch?v=nY8UsiAqwds", defaultImageKey = "ex_leg_press_45"),
        SeedExercise("Leg Press Horizontal", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Leg Press Horizontal", introducedInVersion = 2, youtubeUrl = "https://www.youtube.com/watch?v=nY8UsiAqwds", defaultImageKey = "ex_leg_press_horizontal"),
        SeedExercise("Cadeira Extensora", MuscleGroup.QUADS, null, "Cadeira Extensora", youtubeUrl = "https://www.youtube.com/watch?v=el3oHblB5DM", defaultImageKey = "ex_cadeira_extensora"),
        SeedExercise("Agachamento Búlgaro", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Halteres", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=IGf9fR4Y7Iw", defaultImageKey = "ex_agachamento_bulgaro"),
        SeedExercise("Agachamento Taça (Goblet)", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Kettlebell", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=syfDrU220FU", defaultImageKey = "ex_agachamento_taca_goblet"),
        SeedExercise("Afundo com Halteres", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Halteres", youtubeUrl = "https://www.youtube.com/watch?v=Umzor-_g-tQ", defaultImageKey = "ex_afundo_com_halteres"),
        SeedExercise("Passada / Avanço no Step", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Step", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=sQ5RjbpPirY", defaultImageKey = "ex_passada_avanco_no_step"),

        // Posterior de Coxa
        SeedExercise("Mesa Flexora", MuscleGroup.HAMSTRINGS, null, "Mesa Flexora", youtubeUrl = "https://www.youtube.com/watch?v=2-ULaRrQa7c", defaultImageKey = "ex_mesa_flexora"),
        SeedExercise("Cadeira Flexora", MuscleGroup.HAMSTRINGS, null, "Cadeira Flexora", youtubeUrl = "https://www.youtube.com/watch?v=Zss6E3VU6X0", defaultImageKey = "ex_cadeira_flexora"),
        SeedExercise("Flexora em Pé Unilateral", MuscleGroup.HAMSTRINGS, null, "Caneleira", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=KomsEmm5oxA", defaultImageKey = "ex_flexora_em_pe_unilateral"),
        SeedExercise("Stiff com Barra", MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, "Barra Reta", youtubeUrl = "https://www.youtube.com/watch?v=u1E3_u2gJYE", defaultImageKey = "ex_stiff_com_barra"),
        SeedExercise("Stiff com Halteres", MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, "Halteres", youtubeUrl = "https://www.youtube.com/watch?v=u1E3_u2gJYE", defaultImageKey = "ex_stiff_com_halteres"),
        SeedExercise("Levantamento Terra Romeno (RDL)", MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, "Barra Reta", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=50AkPBZwACQ", defaultImageKey = "ex_levantamento_terra_romeno_rdl"),
        SeedExercise("Levantamento Terra na Barra Hexagonal", MuscleGroup.HAMSTRINGS, MuscleGroup.QUADS, "Barra Hexagonal (Trap Bar)", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=50AkPBZwACQ", defaultImageKey = "ex_levantamento_terra_na_barra_hexagonal"),

        // Glúteos
        SeedExercise("Elevação Pélvica com Barra", MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS, "Barra Reta", youtubeUrl = "https://www.youtube.com/watch?v=SXjYxozrJL4", defaultImageKey = "ex_elevacao_pelvica_com_barra"),
        SeedExercise("Elevação Pélvica Máquina", MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS, "Elevação Pélvica Máquina", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=ptK0azwOXwM", defaultImageKey = "ex_elevacao_pelvica_maquina"),
        SeedExercise("Cadeira Abdutora", MuscleGroup.GLUTES, null, "Cadeira Abdutora", youtubeUrl = "https://www.youtube.com/watch?v=e2gmqTG1OgQ", defaultImageKey = "ex_cadeira_abdutora"),
        SeedExercise("Cadeira Adutora", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Cadeira Adutora", youtubeUrl = "https://www.youtube.com/watch?v=Wf602gn_9zU", defaultImageKey = "ex_cadeira_adutora"),
        SeedExercise("Glúteo Coice Máquina", MuscleGroup.GLUTES, null, "Glúteo Coice Máquina", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=JhodVO0l1vw", defaultImageKey = "ex_gluteo_coice_maquina"),
        SeedExercise("Glúteo Coice na Polia", MuscleGroup.GLUTES, null, "Polia Baixa", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=JdHbXlggr6Q", defaultImageKey = "ex_gluteo_coice_na_polia"),
        SeedExercise("Glúteo Coice com Caneleira", MuscleGroup.GLUTES, null, "Caneleira", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=JdHbXlggr6Q", defaultImageKey = "ex_gluteo_coice_com_caneleira"),
        SeedExercise("Kettlebell Swing", MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS, "Kettlebell", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=MB87gQFA_y0", defaultImageKey = "ex_kettlebell_swing"),

        // Panturrilha
        SeedExercise("Panturrilha em Pé na Máquina", MuscleGroup.CALVES, null, "Panturrilha em Pé", youtubeUrl = "https://www.youtube.com/watch?v=BPpM8bq-LqM", defaultImageKey = "ex_panturrilha_em_pe_na_maquina"),
        SeedExercise("Panturrilha Sentada (Gêmeos)", MuscleGroup.CALVES, null, "Panturrilha Sentada (Gêmeos)", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=uKBE0L4IZOA", defaultImageKey = "ex_panturrilha_sentada_gemeos"),
        SeedExercise("Panturrilha no Leg Press", MuscleGroup.CALVES, null, "Leg Press 45°", youtubeUrl = "https://www.youtube.com/watch?v=wCXvfH_-BLg", defaultImageKey = "ex_panturrilha_no_leg_press"),
        SeedExercise("Panturrilha Unilateral no Step", MuscleGroup.CALVES, null, "Step", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=sv-eyvgdruo", defaultImageKey = "ex_panturrilha_unilateral_no_step"),

        // Abdômen / Core e Corpo Inteiro
        SeedExercise("Abdominal Máquina", MuscleGroup.CORE, null, "Abdominal Máquina", introducedInVersion = 2, youtubeUrl = "https://www.youtube.com/watch?v=T-kDIxPlMY8", defaultImageKey = "ex_abdominal_maquina"),
        SeedExercise("Abdominal Supra no Solo", MuscleGroup.CORE, null, "Peso Corporal", youtubeUrl = "https://www.youtube.com/watch?v=7YxVRiATugo", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_abdominal_supra_no_solo"),
        SeedExercise("Abdominal Infra no Solo", MuscleGroup.CORE, null, "Peso Corporal", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=ixJcUH8AlL8", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_abdominal_infra_no_solo"),
        SeedExercise("Abdominal na Polia Alta", MuscleGroup.CORE, null, "Polia Alta", youtubeUrl = "https://www.youtube.com/watch?v=7YxVRiATugo", defaultImageKey = "ex_abdominal_na_polia_alta"),
        SeedExercise("Abdominal na Roda", MuscleGroup.CORE, null, "Roda Abdominal", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=7YxVRiATugo", defaultImageKey = "ex_abdominal_na_roda"),
        SeedExercise("Elevação de Pernas Suspenso", MuscleGroup.CORE, null, "Barra Fixa", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=d9kN1MePflw", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_elevacao_de_pernas_suspenso"),
        SeedExercise("Prancha Isométrica", MuscleGroup.CORE, null, "Peso Corporal", youtubeUrl = "https://www.youtube.com/watch?v=qNRqGqESAWU", trackingType = ExerciseTrackingType.DURATION, defaultImageKey = "ex_prancha_isometrica"),
        SeedExercise("Prancha Lateral", MuscleGroup.CORE, null, "Peso Corporal", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=qNRqGqESAWU", trackingType = ExerciseTrackingType.DURATION, defaultImageKey = "ex_prancha_lateral"),
        SeedExercise("Pallof Press com Elástico", MuscleGroup.CORE, null, "Elástico / Superband", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=GC0NIcCGRvw", defaultImageKey = "ex_pallof_press_com_elastico"),
        SeedExercise("Caminhada / Trote na Esteira", MuscleGroup.FULL_BODY, null, "Esteira", introducedInVersion = 2, youtubeUrl = "https://www.youtube.com/watch?v=msGx6m-Q6Ro", trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE, defaultImageKey = "ex_caminhada_trote_na_esteira"),
        SeedExercise("Bicicleta Ergométrica", MuscleGroup.FULL_BODY, MuscleGroup.QUADS, "Bicicleta Ergométrica", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=JF7P6b94bDs", trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE, defaultImageKey = "ex_bicicleta_ergometrica"),
        SeedExercise("Elíptico", MuscleGroup.FULL_BODY, null, "Elíptico", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=IIMsaR58o6o", trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE, defaultImageKey = "ex_eliptico"),
        SeedExercise("Simulador de Escada", MuscleGroup.FULL_BODY, MuscleGroup.GLUTES, "Simulador de Escada", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=vG9w6agzl6Q", trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE, defaultImageKey = "ex_simulador_de_escada"),
        SeedExercise("Farmer's Walk", MuscleGroup.FULL_BODY, MuscleGroup.CORE, "Halteres", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=4d-4gKn_lKk", defaultImageKey = "ex_farmer_s_walk"),
        SeedExercise("Barra Fixa Assistida com Elástico", MuscleGroup.FULL_BODY, MuscleGroup.BACK, "Elástico / Superband", introducedInVersion = 3, youtubeUrl = "https://www.youtube.com/watch?v=thg6cGXSlvY", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_barra_fixa_assistida_com_elastico"),
        SeedExercise("Burpee", MuscleGroup.FULL_BODY, null, "Peso Corporal", youtubeUrl = "https://www.youtube.com/watch?v=ApxlA_sn2yc", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_burpee"),
        SeedExercise("Agachamento Livre (Peso Corporal)", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Peso Corporal", introducedInVersion = 5, youtubeUrl = "https://www.youtube.com/watch?v=Svwrs2CAcXE", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_agachamento_livre_peso_corporal"),
        SeedExercise("Afundo (Peso Corporal)", MuscleGroup.QUADS, MuscleGroup.GLUTES, "Peso Corporal", introducedInVersion = 5, youtubeUrl = "https://www.youtube.com/watch?v=Umzor-_g-tQ", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_afundo_peso_corporal"),
        SeedExercise("Elevação Pélvica no Solo", MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS, "Peso Corporal", introducedInVersion = 5, youtubeUrl = "https://www.youtube.com/watch?v=SXjYxozrJL4", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_elevacao_pelvica_no_solo"),
        SeedExercise("Panturrilha em Pé (Peso Corporal)", MuscleGroup.CALVES, null, "Peso Corporal", introducedInVersion = 5, youtubeUrl = "https://www.youtube.com/watch?v=sv-eyvgdruo", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_panturrilha_em_pe_peso_corporal"),
        SeedExercise("Flexão Inclinada", MuscleGroup.CHEST, MuscleGroup.TRICEPS, "Peso Corporal", "Mãos apoiadas em banco ou parede — progressão para iniciantes", introducedInVersion = 5, youtubeUrl = "https://www.youtube.com/watch?v=dHgoYiCraCw", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_flexao_inclinada"),
        SeedExercise("Polichinelo", MuscleGroup.FULL_BODY, MuscleGroup.CALVES, "Peso Corporal", introducedInVersion = 5, youtubeUrl = "https://www.youtube.com/watch?v=S2uqQ9zHZMc", trackingType = ExerciseTrackingType.BODYWEIGHT_REPS, defaultImageKey = "ex_polichinelo"),
        SeedExercise("Corrida / Caminhada ao Ar Livre", MuscleGroup.FULL_BODY, MuscleGroup.QUADS, "Peso Corporal", introducedInVersion = 5, youtubeUrl = "https://www.youtube.com/watch?v=msGx6m-Q6Ro", trackingType = ExerciseTrackingType.CARDIO_TIME_DISTANCE, defaultImageKey = "ex_corrida_caminhada_ao_ar_livre")
    )

    /**
     * Popula aparelhos e exercícios de forma incremental e idempotente.
     *
     * Em upgrades a partir de [fromVersion], insere apenas itens introduzidos em versões posteriores,
     * evitando ressuscitar itens padrão removidos ou duplicar itens renomeados pelo usuário.
     */
    suspend fun seedIfNeeded(
        equipmentDao: EquipmentDao,
        exerciseDao: ExerciseDao,
        fromVersion: Int = 0,
        transactionRunner: DatabaseTransactionRunner? = null,
        planDao: PlanDao? = null
    ) {
        if (transactionRunner != null) {
            transactionRunner.runInTransaction {
                seedInternal(equipmentDao, exerciseDao, fromVersion, planDao)
            }
        } else {
            seedInternal(equipmentDao, exerciseDao, fromVersion, planDao)
        }
    }

    private suspend fun seedInternal(
        equipmentDao: EquipmentDao,
        exerciseDao: ExerciseDao,
        fromVersion: Int,
        planDao: PlanDao? = null
    ) {
        val existingEquipment = equipmentDao.getAll()
        val effectiveFromVersion = if (fromVersion == 0 && existingEquipment.isNotEmpty()) {
            1
        } else {
            fromVersion
        }
        if (effectiveFromVersion >= SEED_VERSION) return

        val existingEquipmentByName = existingEquipment
            .associateBy { it.name.trim().lowercase() }
            .toMutableMap()
        val equipmentIdsByName = mutableMapOf<String, Long>()
        existingEquipment.forEach { existing ->
            equipmentIdsByName[existing.name.trim().lowercase()] = existing.id
        }

        for (item in defaultEquipment) {
            val key = item.name.trim().lowercase()
            val existing = existingEquipmentByName[key]
            if (existing != null) {
                if (!existing.isCustom &&
                    existing.defaultImageKey.isNullOrBlank() &&
                    !item.defaultImageKey.isNullOrBlank()
                ) {
                    val updated = existing.copy(defaultImageKey = item.defaultImageKey)
                    equipmentDao.update(updated)
                    existingEquipmentByName[key] = updated
                }
                continue
            }
            if (item.introducedInVersion <= effectiveFromVersion) continue
            if (!equipmentIdsByName.containsKey(key)) {
                val id = try {
                    equipmentDao.insert(
                        EquipmentEntity(
                            name = item.name,
                            category = item.category,
                            notes = item.notes,
                            isCustom = false,
                            defaultImageKey = item.defaultImageKey
                        )
                    )
                } catch (_: SQLiteConstraintException) {
                    equipmentDao.getByNameIgnoreCase(item.name)?.id ?: continue
                }
                equipmentIdsByName[key] = id
            }
        }

        val existingExercisesByKey = exerciseDao.getAll()
            .associateBy { "${it.name.trim().lowercase()}|${it.equipmentId}" }
            .toMutableMap()

        for (exercise in defaultExercises) {
            val equipmentId = equipmentIdsByName[exercise.equipmentName.trim().lowercase()] ?: continue
            val exerciseKey = "${exercise.name.trim().lowercase()}|$equipmentId"
            val existing = existingExercisesByKey[exerciseKey]
            if (existing != null) {
                if (!existing.isCustom) {
                    val deprecatedWrongUrl = DEPRECATED_WRONG_YOUTUBE_URLS[exercise.name]
                    val shouldReplaceYoutube = (
                        existing.youtubeUrl.isNullOrBlank() ||
                            (deprecatedWrongUrl != null && existing.youtubeUrl == deprecatedWrongUrl)
                        ) && !exercise.youtubeUrl.isNullOrBlank()
                    val backfilledYoutube = if (shouldReplaceYoutube) {
                        exercise.youtubeUrl
                    } else {
                        existing.youtubeUrl
                    }
                    val backfilledTracking = if (
                        existing.trackingType == ExerciseTrackingType.WEIGHT_REPS &&
                        exercise.trackingType != ExerciseTrackingType.WEIGHT_REPS
                    ) {
                        exercise.trackingType
                    } else {
                        existing.trackingType
                    }
                    val backfilledImageKey = if (
                        existing.defaultImageKey.isNullOrBlank() &&
                        !exercise.defaultImageKey.isNullOrBlank()
                    ) {
                        exercise.defaultImageKey
                    } else {
                        existing.defaultImageKey
                    }
                    if (backfilledYoutube != existing.youtubeUrl ||
                        backfilledTracking != existing.trackingType ||
                        backfilledImageKey != existing.defaultImageKey
                    ) {
                        val updated = existing.copy(
                            youtubeUrl = backfilledYoutube,
                            trackingType = backfilledTracking,
                            defaultImageKey = backfilledImageKey
                        )
                        exerciseDao.update(updated)
                        existingExercisesByKey[exerciseKey] = updated
                        if (backfilledTracking != existing.trackingType && planDao != null) {
                            val linked = planDao.getWorkoutExercisesForExercise(existing.id)
                            if (linked.isNotEmpty()) {
                                val sanitizedLinked = linked.map { prescription ->
                                    WorkoutPrescriptionSanitizer.sanitizeForTrackingType(
                                        existing = prescription,
                                        newTrackingType = backfilledTracking,
                                        previousTrackingType = existing.trackingType
                                    )
                                }
                                planDao.updateWorkoutExercises(sanitizedLinked)
                            }
                        }
                    }
                }
                continue
            }

            if (exercise.introducedInVersion <= effectiveFromVersion) continue
            val inserted = ExerciseEntity(
                name = exercise.name,
                primaryMuscle = exercise.primaryMuscle,
                secondaryMuscle = exercise.secondaryMuscle,
                equipmentId = equipmentId,
                notes = exercise.notes,
                isCustom = false,
                youtubeUrl = exercise.youtubeUrl,
                defaultImageKey = exercise.defaultImageKey,
                trackingType = exercise.trackingType
            )
            val newId = try {
                exerciseDao.insert(inserted)
            } catch (_: SQLiteConstraintException) {
                continue
            }
            existingExercisesByKey[exerciseKey] = inserted.copy(id = newId)
        }
    }
}
