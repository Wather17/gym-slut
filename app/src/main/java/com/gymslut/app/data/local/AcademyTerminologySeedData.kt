package com.gymslut.app.data.local

/**
 * Entrada estática curada de terminologia de musculação em pt-BR para a Gym Academy.
 *
 * [stableKey] segue o padrão fixo `term:<slug>` e nunca depende de índice de lista,
 * garantindo idempotência e preservação do histórico FSRS entre versões do app.
 */
data class AcademyTerminologyEntry(
    val stableKey: String,
    val term: String,
    val question: String,
    val definition: String,
    val practicalExample: String? = null
)

/**
 * Dataset local 100% offline com termos essenciais de musculação em pt-BR.
 */
object AcademyTerminologySeedData {

    const val STABLE_KEY_PREFIX: String = "term:"

    val defaultTerms: List<AcademyTerminologyEntry> = listOf(
        AcademyTerminologyEntry(
            stableKey = "term:serie",
            term = "Série",
            question = "O que é uma série na musculação?",
            definition = "Conjunto contínuo de repetições executadas sem interrupção antes de iniciar um intervalo de descanso.",
            practicalExample = "Fazer 10 repetições de supino reto, guardar a barra e descansar 90 segundos completa 1 série."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:repeticao",
            term = "Repetição",
            question = "O que é uma repetição em um exercício resistido?",
            definition = "Um ciclo completo do movimento do exercício, partindo da posição inicial até retornar a ela com controle.",
            practicalExample = "Na rosca direta, subir a barra flexionando os cotovelos e descer controladamente até a extensão inicial conta como 1 repetição."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:cadencia",
            term = "Cadência",
            question = "O que significa cadência em uma série de treino?",
            definition = "Ritmo controlado de duração de cada fase da repetição: excêntrica, pausa no alongamento, concêntrica e pausa no encurtamento.",
            practicalExample = "Cadência 3-0-1-0 no agachamento indica descer em 3 segundos, sem pausa embaixo, subir em 1 segundo e iniciar a próxima sem pausa."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:falha_concentrica",
            term = "Falha concêntrica",
            question = "O que é falha concêntrica (falha momentânea)?",
            definition = "Ponto da série em que, mesmo com esforço máximo e técnica adequada, não é mais possível completar a fase de levantamento da carga.",
            practicalExample = "Na última repetição da cadeira extensora, a plataforma interrompe a subida apesar do esforço máximo aplicado."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:volume_semanal",
            term = "Volume semanal",
            question = "O que é volume semanal de treino para um grupo muscular?",
            definition = "Total de séries válidas (de trabalho) realizadas para um mesmo grupo muscular ao longo de 7 dias.",
            practicalExample = "Fazer 6 séries de peito na segunda e 6 na quinta resulta em um volume semanal de 12 séries para peitoral."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:descanso_entre_series",
            term = "Descanso entre séries",
            question = "Qual é a função do intervalo de descanso entre séries?",
            definition = "Permitir a recuperação parcial de energia (ATP-CP) e do sistema nervoso para sustentar carga, repetições e técnica na série seguinte.",
            practicalExample = "Descansar de 2 a 3 minutos no agachamento livre ajuda a manter a qualidade e o número de repetições entre as séries."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:bi_set",
            term = "Bi-set",
            question = "O que é um bi-set na musculação?",
            definition = "Execução sequencial de dois exercícios diferentes sem pausa relevante entre eles, descansando apenas após concluir ambos.",
            practicalExample = "Executar uma série de rosca direta seguida imediatamente de tríceps corda, e só então descansar 90 segundos."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:drop_set",
            term = "Drop-set",
            question = "Como funciona a técnica de drop-set?",
            definition = "Após atingir fadiga elevada em uma série, reduz-se imediatamente a carga e continuam-se as repetições sem descanso relevante.",
            practicalExample = "Fazer elevação lateral com halteres de 10 kg até próximo da falha e seguir imediatamente com halteres de 6 kg."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:rest_pause",
            term = "Rest-pause",
            question = "O que é a técnica de rest-pause?",
            definition = "Método em que se realiza uma série próxima à falha, faz-se uma pausa curta (cerca de 10 a 20 segundos) e executam-se mais repetições com a mesma carga.",
            practicalExample = "Fazer 10 repetições no leg press, descansar 15 segundos mantendo o peso e completar mais 3 ou 4 repetições."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:rir",
            term = "RIR (Repetições na Reserva)",
            question = "O que indica a escala RIR (Repetições na Reserva)?",
            definition = "Estimativa de quantas repetições adicionais ainda poderiam ser feitas com boa técnica antes de atingir a falha concêntrica.",
            practicalExample = "Encerrar uma série de remada em RIR 2 significa parar sentindo que conseguiria fazer no máximo mais 2 repetições limpas."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:rpe",
            term = "RPE (Percepção Subjetiva de Esforço)",
            question = "O que mede a escala RPE no treino de força?",
            definition = "Percepção subjetiva da intensidade do esforço de uma série, normalmente de 1 a 10, onde 10 representa esforço máximo (RIR 0).",
            practicalExample = "Uma série classificada como RPE 8 equivale a esforço alto, com cerca de 2 repetições ainda na reserva (RIR 2)."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:sobrecarga_progressiva",
            term = "Sobrecarga progressiva",
            question = "O que é o princípio da sobrecarga progressiva?",
            definition = "Aumento gradual da demanda imposta aos músculos ao longo do tempo — por meio de carga, repetições, séries ou controle técnico — para gerar adaptação contínua.",
            practicalExample = "Subir a carga do supino de 40 kg para 42 kg após conseguir completar todas as séries no topo da faixa de repetições."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:amplitude_de_movimento",
            term = "Amplitude de movimento (ADM)",
            question = "O que significa amplitude de movimento (ADM) em um exercício?",
            definition = "Extensão angular completa percorrida pela articulação durante a repetição, do alongamento seguro até a contração final sem compensações.",
            practicalExample = "Na panturrilha no step, descer o calcanhar até alongar totalmente e subir até a contração máxima sem quicar."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:dupla_progressao",
            term = "Dupla progressão",
            question = "Como funciona o modelo de dupla progressão?",
            definition = "Primeiro aumentam-se as repetições até atingir o limite superior de uma faixa prescrita; só então eleva-se a carga e retorna-se à base da faixa.",
            practicalExample = "Em 3×8–12 com 20 kg, progride-se até fazer 3×12 com controle e, na sessão seguinte, sobe-se para 22 kg buscando 3×8."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:deload",
            term = "Deload (Semana regenerativa)",
            question = "Para que serve uma semana de deload?",
            definition = "Redução planejada e temporária de volume e/ou intensidade para dissipar fadiga acumulada sem perder as adaptações conquistadas.",
            practicalExample = "Reduzir o número de séries pela metade e manter cargas moderadas por uma semana após 6 a 8 semanas de treino intenso."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:hipertrofia",
            term = "Hipertrofia muscular",
            question = "O que é hipertrofia muscular?",
            definition = "Aumento da área de secção transversa das fibras musculares em resposta ao estímulo mecânico recorrente, nutrição adequada e recuperação.",
            practicalExample = "Treinar com séries próximas da fadiga, ingestão proteica suficiente e sono regular ao longo de meses promove hipertrofia."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:execucao_excentrica",
            term = "Fase excêntrica",
            question = "O que caracteriza a fase excêntrica de uma repetição?",
            definition = "Momento em que o músculo produz força enquanto se alonga controladamente para frear a resistência.",
            practicalExample = "Descer a barra em direção ao peito no supino ou controlar a descida do peso na cadeira extensora."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:execucao_concentrica",
            term = "Fase concêntrica",
            question = "O que caracteriza a fase concêntrica de uma repetição?",
            definition = "Momento em que o músculo se encurta produzindo força maior que a resistência para vencer a carga.",
            practicalExample = "Puxar a barra em direção ao peito na puxada frontal ou estender os joelhos ao empurrar a plataforma do leg press."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:isometria",
            term = "Isometria",
            question = "O que é contração isométrica na musculação?",
            definition = "Produção de tensão muscular sem variação visível no comprimento do músculo nem movimento articular.",
            practicalExample = "Sustentar o corpo alinhado na prancha isométrica por 45 segundos ou pausar 2 segundos no ponto mais difícil de uma remada."
        ),
        AcademyTerminologyEntry(
            stableKey = "term:serie_de_aquecimento",
            term = "Séries de aquecimento",
            question = "Qual é o objetivo das séries de aquecimento antes das séries válidas?",
            definition = "Preparar articulações, padrão motor e ativação neuromuscular com cargas progressivamente menores, sem gerar fadiga excessiva.",
            practicalExample = "Antes de 3×8 com 80 kg no agachamento, fazer 1×10 com 40 kg e 1×5 com 60 kg sem chegar perto da falha."
        )
    )

    private val entriesByStableKey: Map<String, AcademyTerminologyEntry> =
        defaultTerms.associateBy { it.stableKey }

    fun findByStableKey(stableKey: String): AcademyTerminologyEntry? =
        entriesByStableKey[stableKey]
}
