package com.gymslut.app.debugtools

/**
 * Cenários determinísticos de dados disponíveis exclusivamente na variante Debug.
 */
enum class DebugMockPreset(
    val title: String,
    val subtitle: String,
    val badge: String
) {
    EMPTY_FRESH(
        title = "Usuário Novo (Zerado)",
        subtitle = "Apenas catálogo inicial (55 aparelhos e 118 exercícios), sem planos ou histórico.",
        badge = "0 sessões"
    ),
    THREE_MONTHS_HISTORY(
        title = "3 Meses de Uso",
        subtitle = "3 planos (ABC ativo + Upper/Lower + Full Body), cronograma semanal e 36 sessões com progressão real de carga.",
        badge = "36 sessões"
    ),
    ONE_YEAR_STRESS(
        title = "1 Ano (Stress Test)",
        subtitle = "4 planos, 180 sessões (~2.100 séries), cargas decimais altas e nomes longos para testar scroll e backup grande.",
        badge = "180 sessões"
    ),
    IN_PROGRESS_EDGE_CASES(
        title = "Sessão Aberta + Edge Cases",
        subtitle = "Histórico recente + treino aberto: supino pronto para subir em faixa 6–8 e inclinado abaixo do teto da faixa 8–10.",
        badge = "Em andamento"
    ),
    MIXED_TRACKING_MODES(
        title = "Treino Misto (4 Modos)",
        subtitle = "Plano ativo combinando Carga × Reps, Peso Corporal, Tempo (Prancha) e Cardio (Esteira), com histórico e sessão aberta.",
        badge = "4 modos"
    ),
    GAMIFICATION_CONSISTENCY_SHOWCASE(
        title = "Vitrine Gamificação (Constância)",
        subtitle = "45 dias multi-domínio (Treino, Dieta, Medidas e Academy), dias de descanso, OFF_PLAN e dia só de medida.",
        badge = "Gamificação"
    ),
    FULL_DIET_SHOWCASE(
        title = "Dieta Completa (Compras & Orçamento)",
        subtitle = "Plano alimentar ativo com metas, cardápio semanal, preços preenchidos, lista de compras e check-ins.",
        badge = "Dieta"
    )
}
