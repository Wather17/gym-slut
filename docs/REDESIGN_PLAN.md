# Gym Slut — Plano de Reestruturação Visual (Jornadas & Redesign)

> **Issue de referência:** `#289` (`[Design] Planejar a reestruturação visual completa do Gym Slut`)
> **Commit base:** `3d0becb` (`v1.14.0`, `main...origin/main`)
> **Arquivo Penpot oficial:** [`gym-slut-development`](https://design.penpot.app/?screen=workspace&team-id=8c927302-d076-8020-8007-fecfe71c4aed&file-id=8c927302-d076-8020-8007-fed16be7696b&page-id=8c927302-d076-8020-8007-fed16be7696c&layout=layers) (`id: 8c927302-d076-8020-8007-fed16be7696b`)
> **Identidade visual vigente:** [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) — **Cold Monochrome + Razor Pink** (`#050608`, `#0E1116`, `#FF1F7D`, `#64748B`). *Nota histórica:* na data da issue `#289`, este plano citava a paleta anterior **Industrial Neon**, posteriormente substituída no commit `6a59c57`.

Este documento consolida o planejamento da reestruturação visual do Gym Slut com foco na **jornada real do usuário** (em vez de apenas espelhar telas atuais isoladas), definindo inspirações de UX, arquitetura de páginas no Penpot, inventário rastreável de rotas/estados, achados técnicos no código, avaliação de acessibilidade e Debug Tools, e o roadmap de implementação em **Ondas 0–6**.

> **Escopo:** planejamento puro. Nenhum código de produção, navegação, schema ou snapshot foi alterado na Issue `#289`. Issues filhas das ondas **não** serão abertas automaticamente antes da revisão deste plano.

---

## 1. Inspirações & Direção do Novo Redesign

A reestruturação original da `#289` partiu da identidade anterior **Industrial Neon** (`#000000`, `#121212`, `#F5F2F4`, `#FF0A78`, `#8A3FFC`) — *substituída por **Cold Monochrome + Razor Pink** na Onda 0* — e evoluiu a ergonomia e hierarquia com base em referências complementares:

| Referência | Domínio Principal | Princípios Adotados no Redesign |
|---|---|---|
| **Geist / Vercel** | Superfícies, ritmo e tipografia | Fundos planos (`#000000` / `#121212`), bordas hairline `1 dp`, `Geist Sans` + `Geist Mono` (`tnum`), zero ruído decorativo, gradientes ou glows. |
| **Hevy** | Hoje & Treino Ativo (`J1`) | Matriz linear de séries com referência anterior inline, check de 1 toque (`≥ 48 dp`) que dispara descanso automático e `RestTimerBar` persistente na zona do polegar (`-15s` / `+15s` / `Pular`). |
| **MacroFactor** | Nutrição & Medidas (`J3`, `J5`) | Aderência **neutra** (sem vermelho punitivo ao sair da dieta), separação visual de **peso bruto vs tendência 7d**, barras horizontais limpas e reavaliação conversacional. |
| **Anki / FSRS** | Gym Academy (`J4`) | Foco total no flashcard, CTA único *Mostrar Resposta*, 4 botões de avaliação com intervalo previsto em `Geist Mono` (`tnum`) e fila discreta sem distrações. |
| **WHOOP / Oura** | Saúde & Recuperação (`J5`) | Métricas escaneáveis (Sono, Passos, Hidratação, FC/Energia), janela selecionável (`7d / 14d / 30d`) e alertas de fonte/stale data calmos e transparentes. |

### Direção Técnica de UI (Android-only, desacoplada do Material 3)

O app permanece **exclusivamente Android** (Jetpack Compose), mas adota uma arquitetura de Design System mais independente do Material 3 para manter estética autoral sem lutar contra defaults genéricos:

- **Tokens próprios via `CompositionLocal`:** expor `GymSlutTheme.colors`, `GymSlutTheme.typography`, `GymSlutTheme.shapes` e `GymSlutTheme.spacing` como API principal das telas, mantendo `MaterialTheme(...)` alimentado por baixo apenas como ponte de compatibilidade durante a transição.
- **Componentes visuais em Compose Foundation:** priorizar `Box`/`Row`/`Column` + `border` + `clip` + `clickable` para botões (`GymSlutButtons`), cards (`GymSlutCard` / `GymSlutAccentCard`), `GymSlutTopBar` / `GymSlutBottomBar`, `GymSlutSegmentedTabs`, `GymSlutFilterChip`, `GymSlutStatusBadge` e estados (`Empty` / `Error` / `Loading`).
- **M3 / Foundation restrito à infraestrutura:** manter física de overlays/acessibilidade de `Dialog` e `ModalBottomSheet` (foco TalkBack, gesto de arraste, scrim, `BackHandler`, `imePadding`), `BasicTextField` em `GymSlutTextField` (IME, seleção, autofill) e wrappers finos para `SnackbarHost`, `Switch` e `Checkbox`.
- **Guarda automatizada anti-regressão:** adicionar na Onda 0 um teste de verificação estática (no estilo da checagem de `#C8FF3D` em `ColorContrastTest.kt`) bloqueando uso de widgets M3 crus (`Button`, `OutlinedButton`, `TextButton`, `AlertDialog`, `FilterChip`, `ModalBottomSheet`) fora de `core/designsystem/`. <!-- ds-ignore: histórico #289 -->

---

## 2. Organização do Arquivo Penpot (`gym-slut-development`)

O arquivo contém **51 Design Tokens** na biblioteca local (originalmente `Industrial Neon`, atualizada para **Cold Monochrome + Razor Pink**), **11 Library Colors** e **9 páginas** estruturadas com fontes nativas `Geist` e `Geist Mono`: <!-- ds-ignore: histórico #289 -->

| Página Penpot | Conteúdo | Relação com Ondas |
|---|---|---|
| `00 · Jornadas & Mapa de Rotas` | Visão geral, 5 inspirações, mapa das 6 jornadas, achados do código e matriz completa das rotas | Geral |
| `01 · Fundamentos (Industrial Neon)` <!-- ds-ignore: nome histórico da página Penpot #289 --> | Swatches das 5 cores-base, regras WCAG AA (`DO` / `DO NOT`), tipografia, wordmark `gymslut.` / `gs.`, grid `4 dp` e paridade Light AA | Onda 0 |
| `02 · Componentes & Padrões` | Componentes existentes (`GymSlut*`), novos wrappers propostos (`GymSlutBottomSheet`, `Empty/Error/LoadingState`) e shell (`TopBar` + 5 abas) | Onda 0 |
| `03 · J1 — Hoje & Treino Ativo` | Jornada *Chegar e Treinar* + telas conceituais `Hoje` (hero dominante), `Treino Ativo + RestTimer`, estados `Retomar/Vazio/Erro` e modais | Onda 1 |
| `04 · J2 — Planejar & Editar Treino` | Jornada *Planejar e Evoluir Ficha* + `plans`, `plan_detail`, `workout_editor` e `PlanImportSheet` / erros | Onda 2 |
| `05 · J3 — Nutrição, Compras & Orçamento` | Jornada *Seguir Dieta sem Atrito* + `meals` (4 abas), `meal_plan_detail`, `meal_option_editor` e `IngredientSubstituteSheet` | Onda 3 |
| `06 · J4 — Catálogo & Gym Academy` | Jornada *Aprender e Revisar* + `catalog` (2 abas), `Equipment/ExerciseReferenceSheet`, `academy_study` (FSRS) e `academy`/`settings` | Onda 4 |
| `07 · J5 — Evolução, Medidas & Saúde` | Jornada *Medir Progresso & Saúde* + `history`/`session_detail`, `body_weight` (tendência 7d), `health` e `PrivacyRationaleActivity` | Onda 5 |
| `08 · J6 — Gamificação & Configurações` | Jornada *Constância & Dados* + `gamification`, `settings`, `CloudBackupDialogs` e resumo visual das Ondas 0–6 | Onda 6 |

---

## 3. Diagnóstico do Código Base (`3d0becb`)

### Pontos Positivos Confirmados
- **Zero cores hardcoded** (`Color(0x...)`) em `app/src/main/java/com/gymslut/app/feature/**`.
- **Zero resquício do verde-lima legado (`#C8FF3D`)** fora do próprio teste de regressão `ColorContrastTest.kt`. <!-- ds-ignore: histórico #289 -->
- Todos os destinos de `AppDestination.kt` estão concentrados em `GymSlutNavHost.kt` com telemetria mapeada por rota.

### Inconsistências & Lacunas a Resolver nas Ondas
1. **Comentário no shell vs IA futura:** `GymSlutNavHost.kt:83` diz `"barra de navegação inferior de 4 abas"`, enquanto `BottomNavTabs` (`AppDestination.kt`) ainda possui **5 abas** (`Hoje`, `Planos`, `Catálogo`, `Dieta`/`meals`, `Histórico`). Na **Onda 0.5 (`#298`)** o menu será reorganizado para **4 abas lógicas** (`Hoje`, `Treino`, `Dieta`, `Progresso`), tornando o comentário real e eliminando a aba fixa exclusiva de `Catálogo`.
2. **Ausência de wrapper `GymSlutBottomSheet`:** `EquipmentDetailSheet.kt` e `ExerciseReferenceSheet.kt` usam `ModalBottomSheet` cru do Material 3; criar `GymSlutBottomSheet` na Onda 0.
3. **Widgets M3 crus fora dos wrappers `GymSlut*`:**
   - `feature/meals/MealTodaySummary.kt`: `AlertDialog` (×1), `TextButton` (×2)
   - `feature/academy/AcademyStudyScreen.kt`: `Button` (×1), `OutlinedButton` (×2)
   - `feature/catalog/CatalogMediaComponents.kt`: `OutlinedButton` (×3)
   - `feature/bodyweight/BodyWeightScreen.kt`: `FilterChip` (×2)
   - `feature/health/HealthConnectPrivacyRationaleActivity.kt`: `Button` (×1)
4. **Falta de componentes padronizados de estado:** não há `GymSlutEmptyState`, `GymSlutErrorState` e `GymSlutLoadingState` (skeleton flat em `#1A1A1C`) compartilhados em `core/designsystem/components`.
5. **Lacunas de snapshots Roborazzi (`ScreensScreenshotTest.kt`):**
   - **Sem snapshot dedicado:** `MealOptionEditorScreen`, as 3 abas embutidas de Refeições (`ShoppingListScreen`, `MealBudgetScreen`, `FoodCatalogScreen`) e `HealthConnectPrivacyRationaleActivity`.
   - **Cobertura parcial de abas:** `CatalogScreen` só captura aba `EXERCISES` (falta `EQUIPMENT`); `MealsHubScreen` só captura aba `PLANS`; `MealPlanDetailScreen` foca em metas.
   - **Estados pouco cobertos:** os testes atuais capturam majoritariamente o estado populado; faltam estados `loading`, `empty`, `error` e modais/sheets abertos.

---

## 4. Inventário Rastreável de Rotas, Sub-telas e Estados

Fonte de verdade: `app/src/main/java/com/gymslut/app/core/navigation/AppDestination.kt` e `GymSlutNavHost.kt`.

| # | Rota / Destino | Tipo / Aba | Arquivo Principal | Abas / Sub-telas Internas | Diálogos / Sheets | Estados Mapeados | Snapshot Atual | Jornada / Onda |
|---|---|---|---|---|---|---|---|---|
| 1 | `today` | Aba 1 (Home) | `feature/today/TodayScreen.kt` | Cards dinâmicos (Treino, Dieta, Medidas, Academy, Gamificação, Saúde) | `GymSlutDialog` (×2), `GymSlutConfirmDialog` (×3), `AlertDialog` (`MealTodaySummary`) | `loading`, `empty` (sem plano), `error`, `content`, `inProgress`, `confirm` | Dark/Light + Gamif. + Saúde | J1 / Onda 1 |
| 2 | `plans` | Aba 2 | `feature/plans/PlansScreen.kt` | — | `PlanNameDialog`, `PlanImportDialog` (`PlanImportSheet.kt`), confirm exclusão | `empty`, `content`, `edit`, `importPreview`, `importError`, `confirm` | Dark/Light | J2 / Onda 2 |
| 3 | `catalog` | Aba 3 | `feature/catalog/CatalogScreen.kt` | `EXERCISES`, `EQUIPMENT` | `EquipmentFormDialog`, `ExerciseFormDialog`, `EquipmentDetailSheet`, `ExerciseReferenceSheet`, `FullScreenMediaDialog`, confirms (×3) | `empty`, `content`, `search/filter`, `edit`, `sheet`, `error`, `confirm` | Dark/Light (só `EXERCISES`) | J4 / Onda 4 |
| 4 | `meals` | Aba 4 | `feature/meals/MealsHubScreen.kt` | `PLANS`, `SHOPPING` (`ShoppingListScreen`), `BUDGET` (`MealBudgetScreen`), `FOODS` (`FoodCatalogScreen`) | `MealPlanEditorDialog`, `MealPlanImportDialog`, `FoodDetailDialog`, `FoodPriceEditorDialog`, `FoodEditorDialog`, confirms | `empty`, `content`, `search/filter`, `edit`, `importPreview`, `importError`, `confirm` | Dark/Light (só `PLANS`) | J3 / Onda 3 |
| 5 | `history` | Aba 5 | `feature/history/HistoryScreen.kt` | — | `GymSlutDialog` (×2) | `empty`, `content`, `confirm` | Dark/Light | J5 / Onda 5 |
| 6 | `active_workout/{sessionId}` | Secundária | `feature/workout/ActiveWorkoutScreen.kt` + `RestTimerBar.kt` | 4 modos (`ExerciseTrackingType`) | `ExerciseCatalogPickerDialog`, `ExerciseActionConfirmDialog`, `AddSessionExerciseConfirmDialog`, `ExerciseReferenceSheet` | `content`, `timerActive/paused`, `editSet`, `sheet`, `confirmFinish/discard` | Dark/Light + compacto `1.5f` + misto `1.3f` | J1 / Onda 1 |
| 7 | `plan_detail/{planId}` | Secundária | `feature/plans/PlanDetailScreen.kt` | Cronograma semanal + lista de fichas | `GymSlutDialog` (×2), `GymSlutConfirmDialog` (×2) | `loading`, `empty`, `content`, `edit`, `error`, `confirm` | Dark/Light | J2 / Onda 2 |
| 8 | `workout_editor/{workoutTemplateId}` | Secundária | `feature/plans/WorkoutEditorScreen.kt` | — | `PrescriptionDialog`, `ExerciseCatalogPickerDialog` | `loading`, `empty`, `content`, `edit`, `error` | Dark/Light | J2 / Onda 2 |
| 9 | `session_detail/{sessionId}` | Secundária | `feature/history/SessionDetailScreen.kt` | — | `GymSlutConfirmDialog` (×2) | `content`, `confirmDelete` | Dark/Light | J5 / Onda 5 |
| 10 | `exercise_history/{exerciseId}` | Secundária | `feature/history/ExerciseHistoryScreen.kt` | Seletor de métrica de gráfico | — | `empty`, `content`, `metricSelect` | Dark/Light | J5 / Onda 5 |
| 11 | `body_weight` e `body_weight/{tab}` | Secundária | `feature/bodyweight/BodyWeightScreen.kt` | `WEIGHT`, `WAIST` | `ReminderSettingsDialog`, `MeasurementFormDialog`, `GymSlutConfirmDialog` (×2) | `empty`, `content`, `filter`, `edit`, `error`, `confirm` | Dark/Light (Peso e Cintura) | J5 / Onda 5 |
| 12 | `meal_plan_detail/{mealPlanId}` | Secundária | `feature/meals/MealPlanDetailScreen.kt` | Seletor de dia | `MealPlanTargetsDialog`, `IngredientSubstituteSheet`, `GymSlutDialog` (×6), confirms (×3) | `empty`, `content`, `edit`, `sheet`, `confirm` | Dark/Light (metas) | J3 / Onda 3 |
| 13 | `meal_option_editor/{mealSlotId}/{optionId}` | Secundária | `feature/meals/MealOptionEditorScreen.kt` | Criação e edição | `GymSlutDialog` (×2) | `content`, `edit`, `picker`, `error` | **Faltando** | J3 / Onda 3 |
| 14 | `academy` | Secundária | `feature/academy/AcademyDashboardScreen.kt` | — | — | `loading`, `empty`, `error`, `content` | Dark/Light | J4 / Onda 4 |
| 15 | `academy_study` | Secundária | `feature/academy/AcademyStudyScreen.kt` | Frente / Verso revelado | `AssetFeedbackDialog` | `loading`, `empty` (fila zerada), `error`, `front`, `revealed`, `dialog` | Dark/Light + frente + `1.5f` | J4 / Onda 4 |
| 16 | `academy_settings` | Secundária | `feature/academy/AcademySettingsScreen.kt` | — | `GymSlutDialog` (×2) | `content`, `edit`, `feedback`, `error` | Dark/Light | J4 / Onda 4 |
| 17 | `gamification` | Secundária | `feature/gamification/GamificationScreen.kt` | — | — | `loading`, `disabled`, `content` | Dark/Light | J6 / Onda 6 |
| 18 | `health` | Secundária | `feature/health/HealthScreen.kt` | Janelas `7d / 14d / 30d` | `CustomHydrationDialog`, `DailyTotalHydrationDialog`, `SamsungHealthImportSheet` | `loading`, `unavailable`, `noPermission`, `empty`, `stale`, `content`, `syncing`, `sheet` | Dark/Light | J5 / Onda 5 |
| 19 | `settings` | Secundária (TopBar) | `feature/settings/SettingsScreen.kt` | — | `CloudBackupConfigDialog`, `CloudRestoreListDialog`, `SamsungHealthImportSheet`, confirms (×2) | `content`, `syncing`, `error`, `restoreList` (loading/empty/error/list), `confirm` | Dark/Light | J6 / Onda 6 |
| 20 | *(Activity externa)* | Rationale | `feature/health/HealthConnectPrivacyRationaleActivity.kt` | — | — | `content` | **Faltando** | J5 / Onda 5 |

**Fora do escopo de produto (exclusivas de Debug, usadas apenas para apoio/validação):**
- `debug_tools` (`app/src/debug/java/com/gymslut/app/debugtools/DebugToolsScreen.kt`)
- `debug_ui_showcase` (`app/src/debug/java/com/gymslut/app/debugtools/DebugUiShowcaseScreen.kt`)

---

## 5. Avaliação de Acessibilidade & Invariantes (`gym-slut-invariants`)

- **Contraste WCAG AA:** preservado via `ColorContrastTest` em Dark e Light (proibido texto `#FFFFFF` sobre `#FF0A78`, proibido `#8A3FFC` como texto pequeno sobre `#000000`/`#121212`, proibido `#C8FF3D`).
- **Tipografia e escala:** `Geist Sans` / `Geist Mono` (`fontFeatureSettings = "tnum"` em cargas, reps, volume, kcal, preços, timers e intervalos FSRS), sempre em `sp`, validada com `fontScale = 1.5f` nas telas críticas (`ActiveWorkout`, `AcademyStudy`).
- **Alvos de toque:** mínimo `48.dp` em botões, checks de série, ações do `RestTimerBar` e opções de diálogo (incluindo o novo diálogo unificado de `MealTodaySummary`).
- **TalkBack:** `contentDescription` claros sem duplicação de label, e uso de `GymSlutStatusBadge` para rótulos não clicáveis.
- **Aderência neutra (saúde mental / UX):** evitar vermelho de erro (`#FF5C6C`) para variações normais de dieta, peso ou dias sem treino; reservar `error` exclusivamente para falhas técnicas ou ações destrutivas.
- **Invariantes não aplicáveis nesta etapa:** dados/Backup/R2, Room/migrations, enums/R8, DataStore/KeyStore, coroutines e notificações (`N/A` — nenhum código de produção foi alterado).

---

## 6. Avaliação de Recursos de Debug Necessários

Recursos já existentes (`app/src/debug/java/com/gymslut/app/debugtools/`):
- Presets em `DebugMockPreset`: `EMPTY_FRESH`, `THREE_MONTHS_HISTORY`, `ONE_YEAR_STRESS`, `IN_PROGRESS_EDGE_CASES`, `MIXED_TRACKING_MODES`, `GAMIFICATION_CONSISTENCY_SHOWCASE`.
- Simuladores/overrides: `DebugHealthSimulator`, `DebugWeightSimulator`, `DebugWaistSimulator`, `DebugMediaSimulator`, `DebugCloudBackupOverrideStore`, `DebugDateOverrideStore`, `DebugTimerOverrideStore`.
- Vitrine: `DebugUiShowcaseScreen`.

Suporte adicional recomendado **por onda** (a implementar junto de cada onda futura, isolado em `app/src/debug/`):
- **Onda 0:** atualizar `DebugUiShowcaseScreen` com `GymSlutBottomSheet`, `GymSlutEmptyState`, `GymSlutErrorState` e `GymSlutLoadingState` (Dark/Light).
- **Onda 1:** toggle rápido ou preset de dieta vazia para validar o `Card Dieta` e estado sem plano em `Hoje` junto com `IN_PROGRESS_EDGE_CASES` / `MIXED_TRACKING_MODES`.
- **Onda 2:** nenhum recurso extra necessário (coberto por `EMPTY_FRESH` e `THREE_MONTHS_HISTORY`).
- **Onda 3:** novo `DebugMockPreset` de **Dieta Completa** (plano ativo, metas, lista de compras, preços preenchidos para orçamento e opções editáveis) para acelerar revisão visual e snapshots.
- **Onda 4:** atalho no `DebugTools` para gerar/redefinir cards vencidos da Gym Academy (reusando `DebugMediaSimulator` para o Catálogo).
- **Onda 5:** toggle de simulação de permissão negada / `unavailable` / `stale data` no `DebugHealthSimulator` para revisar estados calmos de `HealthScreen`.
- **Onda 6:** nenhum recurso extra obrigatório (`GAMIFICATION_CONSISTENCY_SHOWCASE` e `DebugCloudBackupOverrideStore` já cobrem os cenários).

---

## 7. Roadmap de Implementação em Ondas

Cada onda abaixo deve virar uma issue independente (ou lote pequeno) **após revisão deste plano**, com PR próprio e gate obrigatório `build-and-test` no GitHub Actions.

| Onda | Escopo | Justificativa de Prioridade | Dependências | Validação Visual & Automatizada |
|---|---|---|---|---|
| **Onda 0 — Fundamentos & Wrappers (`#291`)** | `core/designsystem` (paleta **Cold Monochrome + Razor Pink**, `GymSlutTheme.colors`, componentes Compose Foundation, `GymSlutBottomSheet`, `Empty/Error/LoadingState`, teste anti-widget M3 cru em `feature/**`), assets de marca/launcher, `DebugUiShowcaseScreen`, `docs/DESIGN_SYSTEM.md` | Desbloqueia todas as ondas, desacopla o visual do M3 e entrega o primeiro APK com a nova IDV | Nenhuma | `ColorContrastTest`, `DesignSystemGuardTest`, `ComponentsScreenshotTest`, `ThemeFoundationScreenshotTest`, `recordRoborazziDebug` |
| **Onda 0.5 — Navegação 4 Abas (`#298`)** | `BottomNavTabs` em **4 abas lógicas** (`Hoje`, `Treino`, `Dieta`, `Progresso`), hubs finos (`Treino`: Planos/Biblioteca/Academy; `Progresso`: Histórico/Medidas/Saúde/Gamificação), preservação de rotas antigas e documentação explícita do sentido de cada aba (`AppDestination.kt`, `docs/ARCHITECTURE.md`, `docs/USER_GUIDE.md`) | Elimina aba fixa exclusiva de Catálogo e evita que as Ondas 1–6 disputem `GymSlutNavHost.kt` | Onda 0 (`#291`) | `AppDestinationTest`, `ActiveWorkoutDeepLinkTest`, `GymSlutBottomBarSemanticsTest`, snapshots `navigationShellDark`/`Light` |
| **Onda 1 — J1: Hoje & Treino Ativo (`#292`)** | `TodayScreen`, `ActiveWorkoutScreen`, `RestTimerBar`, migração de `AlertDialog`/`TextButton` em `MealTodaySummary` | Fluxo diário crítico de maior uso e ergonomia com 1 mão | `#291`, `#298` | Snapshots Dark/Light + `fontScale=1.5` + revisão TalkBack de timer/séries |
| **Onda 2 — J2: Planos & Editor (`#293`)** | `PlansScreen`, `PlanDetailScreen`, `WorkoutEditorScreen`, `PlanImportSheet` | Fluxo principal de criação/importação que alimenta `Hoje` e `Treino Ativo` | `#291`, `#298` | Snapshots Dark/Light + estados vazio/erro de importação JSON |
| **Onda 3 — J3: Nutrição, Compras & Orçamento (`#294`)** | `MealsHubScreen` (4 abas), `ShoppingListScreen`, `MealBudgetScreen`, `FoodCatalogScreen`, `MealPlanDetailScreen`, `MealOptionEditorScreen`, `IngredientSubstituteSheet` + novo `DebugMockPreset` de *Dieta Completa* | Maior volume de UI (`~4,3k` linhas) e maior lacuna de snapshots | `#291`, `#298` | Novos snapshots das 3 abas faltantes e `MealOptionEditor`; validar aderência neutra |
| **Onda 4 — J4: Catálogo & Gym Academy (`#295`)** | `CatalogScreen` (2 abas), `EquipmentDetailSheet`, `ExerciseReferenceSheet`, `CatalogMediaComponents`, `AcademyDashboardScreen`, `AcademyStudyScreen`, `AcademySettingsScreen` + atalho Debug de cards vencidos | Compartilham mídia e sheets; remove `Button`/`OutlinedButton`/`ModalBottomSheet` crus | `#291`, `#298` | Snapshot aba `EQUIPMENT` + frente/revelado + `fontScale=1.5` |
| **Onda 5 — J5: Evolução, Medidas & Saúde (`#296`)** | `HistoryScreen`, `SessionDetailScreen`, `ExerciseHistoryScreen`, `BodyWeightScreen` (migrar `FilterChip` cru), `HealthScreen`, `SamsungHealthImportSheet`, `HealthConnectPrivacyRationaleActivity` (migrar `Button` cru) + toggles em `DebugHealthSimulator` | Fluxos analíticos com gráficos e estados de permissão/stale data | `#291`, `#298` | Novo snapshot `HealthConnectPrivacyRationaleActivity` + gráficos/tendência 7d + estado sem permissão |
| **Onda 6 — J6: Gamificação & Configurações (`#297`)** | `GamificationScreen`, `SettingsScreen`, `CloudBackupDialogs` | Menor frequência de acesso; consolida polimento final, backup/R2 e preferências | `#291`, `#298` (pode rodar em paralelo com 4–5) | Snapshots Dark/Light + estados loading/empty/error do restore em nuvem |

---

## 8. Critérios de Pronto da Issue #289

- [x] Inventário rastreável de todas as rotas de produção (`19` rotas + `1` Activity externa + `3` sub-telas embutidas + `2` Debug sinalizadas fora do escopo).
- [x] Estados relevantes mapeados por tela/fluxo (`loading`, `empty`, `error`, `content`, `edit`, `confirm`, `sheet`).
- [x] Fluxos agrupados pelas **6 jornadas do usuário** e priorizados em **Ondas 0–6**.
- [x] Arquivo Penpot oficial (`gym-slut-development`) estruturado em **9 páginas** (`00`–`08`) com tokens, componentes e propostas conceituais por jornada.
- [x] Alinhamento explícito com `docs/DESIGN_SYSTEM.md` (Industrial Neon, Dark AMOLED padrão + Light AA, WCAG AA, `tnum`, zero `#C8FF3D`).
- [x] Avaliação explícita de Debug Tools necessários por onda.
- [x] Nenhuma issue filha aberta automaticamente e nenhum código de produção alterado.
- [x] Plano versionado em `docs/REDESIGN_PLAN.md` e ligado ao Penpot e à Issue `#289`.
