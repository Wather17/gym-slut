---
name: design-quality-gates
description: Gate de UX, organização visual e revisão de Design System do gym-slut. Use ao planejar ou refinar qualquer issue com impacto visual (UI/UX/navegação) e antes de abrir PR alterando feature/, core/designsystem/ ou core/navigation/.
---

# Skill: Design Quality Gates — Gym Slut

Esta skill existe para impedir que mudanças de UI sejam implementadas "no automático", sem pensar em **onde a feature mora na IA**, **como ela é apresentada**, **quais componentes `GymSlut*` ela reutiliza** e **como se comporta em todos os estados**.

> Não substitui `gym-slut-invariants` (que cobre dados, Room, backup, i18n, coroutines etc.); complementa os itens **10 (UI/DS/A11y/Snapshots)** e **12 (IA & Jornada)**.

---

## 1. Gate de Pré-Implementação (Planejamento / Refinamento de Issue de UI)

Antes de marcar uma issue com impacto visual como `status:ready` (ou antes de começar a codar), responda de forma curta e verificável:

1. **Pertencimento na IA (4 abas lógicas + Configurações):**
   - Qual seção hospeda a mudança: **`Hoje`**, **`Treino`**, **`Dieta`**, **`Progresso`** ou **`Configurações`**?
   - Como o usuário chega até ela a partir do fluxo principal e qual é a saída/retorno esperado?
   - Evite telas órfãs, atalhos duplicados ou novas abas fixas sem aprovação explícita.
2. **Hierarquia & Jornada (em 1–2 frases):**
   - Qual é a **ação primária** (1 foco/CTA principal)?
   - O que é secundário e o que fica recolhido em sheet, diálogo ou tela de detalhe?
3. **Reutilização de Componentes (`core/designsystem/components`):**
   - Quais wrappers `GymSlut*` serão reutilizados (`GymSlutCard`, `GymSlutPrimaryButton`, `GymSlutTextField`, `GymSlutBottomSheet`, `GymSlutDialog`, `GymSlutSectionHeader`, `GymSlutEmptyState`, `GymSlutErrorState`, `GymSlutLoadingState`, `GymSlutFilterChip`, `GymSlutStatusBadge`)?
   - Se precisar criar um novo componente reutilizável, crie em `core/designsystem/components/` e avalie adicioná-lo ao `DebugUiShowcaseScreen`.
   - **Padrão definido para sub-abas de hubs:** usar um futuro `GymSlutSubTabBar` unificado (modo *segmented* para 2–3 abas curtas; modo *scrollable chips* para 4+ abas / `fontScale = 1.5f`). Não inventar um terceiro padrão.
4. **Matriz de Estados:**
   - Como a tela se comporta em: `loading` (`GymSlutLoadingState`), `empty` (`GymSlutEmptyState`), `error` (`GymSlutErrorState`), `parcial/stale` (quando aplicável) e `content`?
   - Nunca use `GymSlutEmptyState` para representar um erro real.
5. **Acessibilidade, i18n & Tom Neutro:**
   - Alvos de toque `≥ 48.dp`; `semantics { heading() }` nos títulos de seção; `GymSlutTheme.numericTypography` (`tnum`) para números/timers/cargas/preços/datas.
   - Textos em `res/values/` e `res/values-en/` (zero strings hardcoded); pensar em truncamento/quebra em EN e `fontScale = 1.5f`.
   - **Rigor Cold Monochrome:** alertas informativos/incompletos não-destrutivos (ex.: item sem preço, aderência fora da meta) usam `secondaryContainer` + borda `outline` — **nunca** `colors.error` e sem criar novo token `warning` sem decisão explícita.
6. **Plano de Snapshot Roborazzi & Debug Tools:**
   - Quais snapshots Dark/Light (e `fontScale = 1.5f` / EN / estados, se crítico) serão criados ou atualizados?
   - Se for apenas refatoração estrutural, registrar explicitamente que o diff visual esperado é zero.
   - Avaliar suporte em `app/src/debug/` (preset/simulador/showcase) quando ajudar a validar estados difíceis.

> Se faltar definição nos itens 1–4 para uma feature nova, mantenha a issue em `status:needs-refinement` com a menor pergunta objetiva.

---

## 2. Gate Pós-Implementação (Checklist Antes de Abrir PR)

Execute antes de fazer push de qualquer mudança em `feature/`, `core/designsystem/` ou `core/navigation/`:

- [ ] **Identidade oficial:** **Cold Monochrome + Razor Pink** (Dark padrão) / **Cold Porcelain + Razor Pink** (Light). Zero `Industrial Neon`, `#C8FF3D`, `#8A3FFC`, `#FF0A78`, gradientes, glows ou sombras elevadas.
- [ ] **Tokens próprios:** sem `Color(0x...)`, sem `fontSize = X.sp`, sem `RoundedCornerShape(...)`, sem `MaterialTheme.colorScheme` direto; preferir `GymSlutTheme.spacing` (grid `4.dp`) e `GymSlutTheme.numericTypography`.
- [ ] **Wrappers oficiais:** sem widgets Material 3 crus bloqueados; qualquer exceção genuína usa `// ds-ignore: <motivo curto>` na mesma linha.
- [ ] **Estados completos:** `loading` usa `GymSlutLoadingState` (não spinner fullscreen cru), `error` usa `GymSlutErrorState` e `empty` usa `GymSlutEmptyState`.
- [ ] **TalkBack & Escala:** ícones decorativos com `contentDescription = null`, controles interativos com rótulo sem duplicação, `≥ 48.dp` e cabeçalhos com `heading()` quando introduzir novas seções.
- [ ] **Verificadores automáticos locais:**
  - `python3 -B -m unittest discover -s scripts -p test_verify_design_system.py`
  - `python3 -B scripts/verify_design_system.py`
  - `python3 -B scripts/verify_localization.py` (se alterou textos/UI)
  - `./gradlew verifyRoborazziDebug --tests '*ScreenshotTest'` (se alterou UI)
- [ ] **Baseline ratchet:** se o verificador reportar `[IMPROVED]`, considere apertar `scripts/design_system_baseline.json` no mesmo PR (`python3 -B scripts/verify_design_system.py --write-baseline`).
- [ ] **Template de PR preenchido:** bloco **Design & Organização (se tocar UI)** com justificativa clara ou `N/A — <motivo>`.
