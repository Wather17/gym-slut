## Issue & Resumo
Resolves #

<!-- 2–4 linhas: o que mudou e por quê. -->

## Tipo de mudança
- [ ] `feat` (nova funcionalidade)
- [ ] `fix` (correção de bug)
- [ ] `refactor` / `chore` / `docs` / `test`

## Decisões e Riscos
<!-- Decisões não óbvias, trade-offs ou riscos conhecidos. Se não houver, escreva "Nenhum". -->

## Checklist de Invariantes do `gym-slut`
<!-- Marque [x] quando aplicável e feito, ou escreva "N/A — <motivo>" na própria linha. Detalhes na skill `gym-slut-invariants`. -->
- [ ] **Regressão (se `fix`):** teste automatizado adicionado/atualizado falhando no comportamento antigo e passando no novo.
- [ ] **Dados, Backup/R2 & DataStore:** entidade/coluna/preferência/arquivo classificado (`BackupPayload`, compatibilidade `1..N-1`, `ignoreUnknownKeys = false`, `backup_rules.xml`, `corruptionHandler`).
- [ ] **Room, Seeds & Enums/R8:** migração `N -> N+1`, `DatabaseTransactionRunner`, `SEED_VERSION` + `introducedInVersion` e `-keepclassmembers`/fallback em `Converters.kt`.
- [ ] **Debug Tools (`app/src/debug/`):** avaliado preset/simulador/diagnóstico/time-travel e limpeza em `DebugDataManager.factoryReset()` (ou "N/A — sem suporte extra").
- [ ] **UI / Design System / A11y / Snapshots:** `design-quality-gates` aplicada, `verify_design_system.py` verde e snapshots Roborazzi atualizados em mudança visual intencional.
- [ ] **Coroutines / Lembretes / Tempo / Segurança:** `CancellationException` relançada, `ReminderEligibilityChecker` (`@IntoSet`), `CurrentDateProvider`/`CurrentTimeProvider` e limites de parsing/mídia.
- [ ] **Telemetria de uso (`UsageTelemetry`):** nova feature, tela, sub-aba ou sub-recurso instrumentado em `UsageEventType` + `UsageTelemetryCatalog` (zero payload pessoal, dedupe se frequente) ou `N/A — <motivo>`.
- [ ] **Docs (`project-docs`):** `docs/ARCHITECTURE.md` / guias atualizados se versões, contratos ou fluxos mudaram.

## Design & Organização (se tocar UI)
<!-- Se não houver alteração visual/UI, escreva "N/A — <motivo>". Detalhes na skill `design-quality-gates`. -->
- [ ] **Aba/seção lógica & jornada:** (`Hoje` / `Treino` / `Dieta` / `Progresso` / `Configurações`) com entrada e saída claras.
- [ ] **Reutilização:** wrappers `GymSlut*` reaproveitados (ou novo wrapper em `core/designsystem/components/` + showcase).
- [ ] **Estados:** `loading` (`GymSlutLoadingState`), `empty` (`GymSlutEmptyState`), `error` (`GymSlutErrorState`) e `content` cobertos.
- [ ] **A11y, i18n & tom neutro:** alvos `≥ 48.dp`, `heading()`, `tnum`, PT-BR/EN e alertas não-destrutivos sem `colors.error`.
- [ ] **Snapshots & evidências:** Roborazzi Dark/Light (e `1.5f` / EN / estados quando crítico) conferidos ou justificado zero diff.

## Validação
- [ ] Comandos direcionados locais: `...`
- [ ] CI `build-and-test` verde (gate obrigatório; Kover 90% em `core.*`/`data.*`)

## Evidências Visuais (se houver mudança de UI)
<!-- Antes/depois, screenshots ou snapshots Roborazzi alterados. Remova se não aplicar. -->

## Fora de escopo / Follow-ups
<!-- Problemas encontrados fora do escopo que viraram novas issues (ex.: #123), ou "Nenhum". -->
