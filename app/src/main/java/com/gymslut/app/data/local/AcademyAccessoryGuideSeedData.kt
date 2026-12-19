package com.gymslut.app.data.local

import com.gymslut.app.data.local.entity.EquipmentCategory

/**
 * Guia verificado de finalidade e uso seguro para equipamentos livres, acessórios e recursos
 * de peso corporal já existentes na tabela `equipment`.
 *
 * Não cria nem duplica registros em `equipment`: cada entrada associa-se ao item real do catálogo
 * por nome normalizado (ou `sourceId` já vinculado), preservando foto própria e histórico FSRS.
 */
data class AcademyAccessoryGuide(
    val stableKey: String,
    val equipmentName: String,
    val expectedCategory: EquipmentCategory,
    val frontCue: String,
    val purpose: String,
    val safetyNote: String
)

/**
 * Tabela local estática de finalidade verificada para a categoria [AcademyCardCategory.ACCESSORY].
 */
object AcademyAccessoryGuideSeedData {

    const val STABLE_KEY_PREFIX: String = "accessory:"

    val ELIGIBLE_CATEGORIES: Set<EquipmentCategory> = setOf(
        EquipmentCategory.FREE_WEIGHT,
        EquipmentCategory.OTHER,
        EquipmentCategory.BODYWEIGHT
    )

    val defaultGuides: List<AcademyAccessoryGuide> = listOf(
        AcademyAccessoryGuide(
            stableKey = "accessory:barra_reta",
            equipmentName = "Barra Reta",
            expectedCategory = EquipmentCategory.FREE_WEIGHT,
            frontCue = "Haste metálica linear usada com anilhas nas extremidades para movimentos bilaterais de força.",
            purpose = "Permite cargas progressivas estáveis em exercícios multiarticulares e isolados bilaterais, como agachamento, levantamento terra, remada curvada e rosca direta.",
            safetyNote = "Utilize presilhas para travar as anilhas e distribua o peso igualmente dos dois lados."
        ),
        AcademyAccessoryGuide(
            stableKey = "accessory:barra_w",
            equipmentName = "Barra W",
            expectedCategory = EquipmentCategory.FREE_WEIGHT,
            frontCue = "Haste metálica com pegadas anguladas em zigue-zague que reduzem o estresse nos punhos.",
            purpose = "Facilita roscas de bíceps e extensões de tríceps com alinhamento mais confortável de punhos e antebraços.",
            safetyNote = "Escolha a angulação de pegada que mantenha os punhos neutros e use presilhas nas anilhas."
        ),
        AcademyAccessoryGuide(
            stableKey = "accessory:barra_hexagonal_trap_bar",
            equipmentName = "Barra Hexagonal (Trap Bar)",
            expectedCategory = EquipmentCategory.FREE_WEIGHT,
            frontCue = "Estrutura metálica fechada em formato de seis lados onde o praticante entra no centro e segura pegadas laterais neutras.",
            purpose = "Aproxima o centro de carga do eixo do corpo em levantamentos de membros inferiores, reduzindo o braço de alavanca sobre a lombar.",
            safetyNote = "Centralize os pés dentro da armação e mantenha a coluna neutra ao iniciar a subida."
        ),
        AcademyAccessoryGuide(
            stableKey = "accessory:halteres",
            equipmentName = "Halteres",
            expectedCategory = EquipmentCategory.FREE_WEIGHT,
            frontCue = "Pesos livres individuais segurados com uma mão cada, permitindo trajetória independente dos braços.",
            purpose = "Permitem amplitude natural, trabalho unilateral e correção de assimetrias entre lados em empurradas, puxadas e movimentos de pernas.",
            safetyNote = "Controle a retirada e a devolução ao suporte, evitando soltar as cargas bruscamente."
        ),
        AcademyAccessoryGuide(
            stableKey = "accessory:kettlebell",
            equipmentName = "Kettlebell",
            expectedCategory = EquipmentCategory.FREE_WEIGHT,
            frontCue = "Peso livre esférico de ferro ou aço com alça superior fixa e centro de massa deslocado.",
            purpose = "Versátil para exercícios de quadril, força funcional e condicionamento, como swing, agachamento taça e carregamentos.",
            safetyNote = "Mantenha o punho alinhado ao antebraço e acione o quadril com core firme nos movimentos balísticos."
        ),
        AcademyAccessoryGuide(
            stableKey = "accessory:caneleira",
            equipmentName = "Caneleira",
            expectedCategory = EquipmentCategory.FREE_WEIGHT,
            frontCue = "Faixa acolchoada com peso interno fixada ao redor do tornozelo com fecho ajustável.",
            purpose = "Adiciona resistência direta em exercícios isolados de membros inferiores, como flexora em pé unilateral e extensão de quadril.",
            safetyNote = "Ajuste o fecho com firmeza sem comprimir a circulação e evite balançar a perna com impulso."
        ),
        AcademyAccessoryGuide(
            stableKey = "accessory:barra_fixa",
            equipmentName = "Barra Fixa",
            expectedCategory = EquipmentCategory.BODYWEIGHT,
            frontCue = "Trave horizontal elevada e rígida onde o praticante se suspende pelas mãos.",
            purpose = "Serve para puxadas verticais com o próprio corpo (pronadas ou supinadas) e exercícios suspensos de abdômen.",
            safetyNote = "Desça de forma controlada sem saltar bruscamente e use pegada firme com ombros ativos."
        ),
        AcademyAccessoryGuide(
            stableKey = "accessory:paralelas",
            equipmentName = "Paralelas",
            expectedCategory = EquipmentCategory.BODYWEIGHT,
            frontCue = "Par de apoios horizontais rígidos lado a lado na altura do quadril ou tronco para sustentar o corpo nos braços.",
            purpose = "Permite mergulhos focados em tríceps ou peitoral (conforme a inclinação do tronco) e elevações de pernas apoiadas.",
            safetyNote = "Controle a profundidade da descida dentro do conforto dos ombros, sem deixar as escápulas colapsarem."
        ),
        AcademyAccessoryGuide(
            stableKey = "accessory:peso_corporal",
            equipmentName = "Peso Corporal",
            expectedCategory = EquipmentCategory.BODYWEIGHT,
            frontCue = "Recurso de treino sem carga externa que utiliza a gravidade e a alavanca do próprio corpo como resistência.",
            purpose = "Permite treinar força relativa, estabilidade do core e condicionamento em qualquer espaço, ajustando a dificuldade pela inclinação ou apoio.",
            safetyNote = "Priorize alinhamento articular e progrida de versões mais simples (como apoio inclinado) antes de variações avançadas."
        ),
        AcademyAccessoryGuide(
            stableKey = "accessory:elastico_superband",
            equipmentName = "Elástico / Superband",
            expectedCategory = EquipmentCategory.OTHER,
            frontCue = "Faixa contínua de borracha de alta resistência cuja tensão aumenta conforme é esticada.",
            purpose = "Usado para resistência variável (como Pallof press), aquecimento articular e assistência progressiva na barra fixa.",
            safetyNote = "Inspecione fissuras ou ressecamento antes do uso e fixe em ponto ancorado seguro que não deslize."
        ),
        AcademyAccessoryGuide(
            stableKey = "accessory:roda_abdominal",
            equipmentName = "Roda Abdominal",
            expectedCategory = EquipmentCategory.OTHER,
            frontCue = "Disco giratório compacto atravessado por um eixo com duas empunhaduras laterais usado no solo.",
            purpose = "Trabalha antiextensão do core com alta demanda de abdômen e estabilizadores de tronco e ombros.",
            safetyNote = "Inicie de joelhos com amplitude curta mantendo a pelve neutra, sem deixar a lombar ceder."
        ),
        AcademyAccessoryGuide(
            stableKey = "accessory:step",
            equipmentName = "Step",
            expectedCategory = EquipmentCategory.OTHER,
            frontCue = "Plataforma retangular baixa e antiderrapante usada como degrau regulável de apoio.",
            purpose = "Aumenta a amplitude em panturrilha unilateral, eleva o pé em avanços/passadas e serve como apoio para subidas controladas.",
            safetyNote = "Verifique se os encaixes de altura estão travados e posicione o pé inteiro ou firme na borda antiderrapante."
        )
    )

    private val guidesByStableKey: Map<String, AcademyAccessoryGuide> =
        defaultGuides.associateBy { it.stableKey }

    fun findByStableKey(stableKey: String): AcademyAccessoryGuide? =
        guidesByStableKey[stableKey]
}
