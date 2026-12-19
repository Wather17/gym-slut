package com.gymslut.app.data.local

import com.gymslut.app.data.local.entity.MuscleGroup

/**
 * Entrada estática de anatomia funcional textual em pt-BR para cada [MuscleGroup].
 *
 * [optionalAssetKey] permanece `null` no MVP textual e prepara o ponto de extensão para
 * ilustrações SVG/drawable próprias ou licenciadas registradas no `CatalogAssetRegistry`.
 */
data class AcademyAnatomyEntry(
    val stableKey: String,
    val muscleGroup: MuscleGroup,
    val locationSummary: String,
    val primaryFunction: String,
    val keyMuscles: String,
    val catalogExampleExercises: List<String>,
    val optionalAssetKey: String? = null
)

/**
 * Dataset local 100% offline cobrindo todos os 11 valores de [MuscleGroup] em modo textual.
 */
object AcademyAnatomySeedData {

    const val STABLE_KEY_PREFIX: String = "anatomy:"

    val defaultEntries: List<AcademyAnatomyEntry> = listOf(
        AcademyAnatomyEntry(
            stableKey = "anatomy:${MuscleGroup.CHEST.name}",
            muscleGroup = MuscleGroup.CHEST,
            locationSummary = "Região anterior superior do tronco, estendendo-se do esterno e da clavícula até o úmero.",
            primaryFunction = "Adução horizontal e flexão do ombro, aproximando os braços à frente do corpo em movimentos de empurrar.",
            keyMuscles = "Peitoral maior (feixes clavicular e esternocostal) e peitoral menor.",
            catalogExampleExercises = listOf(
                "Supino Reto com Barra",
                "Supino Inclinado com Halteres",
                "Voador (Peck Deck)"
            )
        ),
        AcademyAnatomyEntry(
            stableKey = "anatomy:${MuscleGroup.BACK.name}",
            muscleGroup = MuscleGroup.BACK,
            locationSummary = "Região posterior do tronco, distribuída da base do pescoço e escápulas até a região lombar.",
            primaryFunction = "Puxar cargas em direção ao tronco, realizar adução e retração escapular e estender a coluna.",
            keyMuscles = "Latíssimo do dorso, trapézio, romboides, redondo maior e eretores da espinha.",
            catalogExampleExercises = listOf(
                "Puxada Frontal Aberta",
                "Remada Baixa Sentada",
                "Remada Curvada com Barra"
            )
        ),
        AcademyAnatomyEntry(
            stableKey = "anatomy:${MuscleGroup.SHOULDERS.name}",
            muscleGroup = MuscleGroup.SHOULDERS,
            locationSummary = "Cintura articular superior que envolve a junção entre escápula, clavícula e cabeça do úmero.",
            primaryFunction = "Elevar os braços à frente, lateralmente e para trás, além de estabilizar a articulação glenoumeral.",
            keyMuscles = "Deltoide (porções anterior, lateral e posterior) e manguito rotador.",
            catalogExampleExercises = listOf(
                "Desenvolvimento com Halteres",
                "Elevação Lateral com Halteres",
                "Face Pull na Polia"
            )
        ),
        AcademyAnatomyEntry(
            stableKey = "anatomy:${MuscleGroup.BICEPS.name}",
            muscleGroup = MuscleGroup.BICEPS,
            locationSummary = "Face anterior do braço, entre a articulação do ombro e a dobra do cotovelo.",
            primaryFunction = "Flexionar o cotovelo e realizar a supinação do antebraço (girar a palma da mão para cima).",
            keyMuscles = "Bíceps braquial (cabeças longa e curta), com auxílio do braquial e braquiorradial.",
            catalogExampleExercises = listOf(
                "Rosca Direta com Barra Reta",
                "Rosca Alternada com Halteres",
                "Rosca Martelo"
            )
        ),
        AcademyAnatomyEntry(
            stableKey = "anatomy:${MuscleGroup.TRICEPS.name}",
            muscleGroup = MuscleGroup.TRICEPS,
            locationSummary = "Face posterior do braço, ocupando cerca de dois terços do volume total do segmento.",
            primaryFunction = "Estender o cotovelo, empurrando cargas para longe do corpo ou acima da cabeça.",
            keyMuscles = "Tríceps braquial (cabeças longa, lateral e medial).",
            catalogExampleExercises = listOf(
                "Tríceps Corda na Polia",
                "Tríceps Testa com Barra W",
                "Mergulho nas Paralelas"
            )
        ),
        AcademyAnatomyEntry(
            stableKey = "anatomy:${MuscleGroup.QUADS.name}",
            muscleGroup = MuscleGroup.QUADS,
            locationSummary = "Face anterior da coxa, estendendo-se do quadril e do fêmur até a patela e a tíbia.",
            primaryFunction = "Estender o joelho em agachamentos, subidas e extensões, além de auxiliar na flexão do quadril.",
            keyMuscles = "Reto femoral, vasto lateral, vasto medial e vasto intermédio.",
            catalogExampleExercises = listOf(
                "Agachamento Livre",
                "Leg Press 45°",
                "Cadeira Extensora"
            )
        ),
        AcademyAnatomyEntry(
            stableKey = "anatomy:${MuscleGroup.HAMSTRINGS.name}",
            muscleGroup = MuscleGroup.HAMSTRINGS,
            locationSummary = "Face traseira da coxa, ligando a base da pelve (ísquio) à parte de trás dos ossos da perna.",
            primaryFunction = "Flexionar o joelho e auxiliar na extensão do quadril em movimentos de dobradiça.",
            keyMuscles = "Bíceps femoral, semitendíneo e semimembranáceo.",
            catalogExampleExercises = listOf(
                "Mesa Flexora",
                "Cadeira Flexora",
                "Stiff com Barra"
            )
        ),
        AcademyAnatomyEntry(
            stableKey = "anatomy:${MuscleGroup.GLUTES.name}",
            muscleGroup = MuscleGroup.GLUTES,
            locationSummary = "Região posterior e lateral do quadril, conectando a pelve à parte superior do fêmur.",
            primaryFunction = "Estender, abduzir e rotacionar externamente o quadril, além de estabilizar a pelve na marcha e nos agachamentos.",
            keyMuscles = "Glúteo máximo, glúteo médio e glúteo mínimo.",
            catalogExampleExercises = listOf(
                "Elevação Pélvica com Barra",
                "Cadeira Abdutora",
                "Glúteo Coice na Polia"
            )
        ),
        AcademyAnatomyEntry(
            stableKey = "anatomy:${MuscleGroup.CALVES.name}",
            muscleGroup = MuscleGroup.CALVES,
            locationSummary = "Região posterior inferior da perna, estendendo-se da parte de trás do joelho até o tendão calcâneo.",
            primaryFunction = "Realizar a flexão plantar do tornozelo (elevar o calcanhar do chão) na caminhada, corrida e saltos.",
            keyMuscles = "Gastrocnêmio (cabeças medial e lateral) e sóleo.",
            catalogExampleExercises = listOf(
                "Panturrilha em Pé na Máquina",
                "Panturrilha Sentada (Gêmeos)",
                "Panturrilha no Leg Press"
            )
        ),
        AcademyAnatomyEntry(
            stableKey = "anatomy:${MuscleGroup.CORE.name}",
            muscleGroup = MuscleGroup.CORE,
            locationSummary = "Região central do tronco que envolve a parede anterior, lateral e profunda entre as costelas e a pelve.",
            primaryFunction = "Estabilizar a coluna contra extensão, rotação e inclinação excessivas, além de flexionar o tronco.",
            keyMuscles = "Reto abdominal, oblíquos interno e externo, transverso do abdômen e estabilizadores profundos.",
            catalogExampleExercises = listOf(
                "Abdominal Supra no Solo",
                "Prancha Isométrica",
                "Abdominal na Polia Alta"
            )
        ),
        AcademyAnatomyEntry(
            stableKey = "anatomy:${MuscleGroup.FULL_BODY.name}",
            muscleGroup = MuscleGroup.FULL_BODY,
            locationSummary = "Integração simultânea de membros inferiores, tronco e membros superiores em uma mesma tarefa motora.",
            primaryFunction = "Coordenar grandes cadeias musculares para locomoção, transporte de carga e alto gasto energético sistêmico.",
            keyMuscles = "Cadeias anterior e posterior integradas, core estabilizador e sistema cardiorrespiratório.",
            catalogExampleExercises = listOf(
                "Caminhada / Trote na Esteira",
                "Farmer's Walk",
                "Burpee"
            )
        )
    )

    private val entriesByStableKey: Map<String, AcademyAnatomyEntry> =
        defaultEntries.associateBy { it.stableKey }

    fun findByStableKey(stableKey: String): AcademyAnatomyEntry? =
        entriesByStableKey[stableKey]
}
