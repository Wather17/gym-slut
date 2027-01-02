# Integração com Android Health Connect (Sono, Passos e Hidratação)

Este documento descreve a política de privacidade, o passo a passo de configuração com **Galaxy Fit 3 / Galaxy Watch → Samsung Health → Health Connect → Gym Slut**, o contrato técnico da integração e o guia de teste local nas **Debug Tools**.

---

## 1. Visão Geral e Privacidade (Offline-First)

- **100% on-device:** todos os dados lidos do Android Health Connect são gravados exclusivamente no banco local Room (`daily_health_metrics`) do seu aparelho.
- **Sem servidores do Gym Slut:** o aplicativo não possui backend próprio e não envia dados de saúde para nenhum serviço externo.
- **Somente leitura:** o Gym Slut **nunca** escreve, altera ou apaga registros dentro do Health Connect.
- **Backup sob controle do usuário:** se você exportar manualmente um backup `.zip` ou ativar o backup automático na sua própria conta **Cloudflare R2**, a tabela `daily_health_metrics` acompanha esse backup. As chaves locais `healthConnectLastSyncEpochMs` e `healthConnectInitialBackfillCompleted` **não** são incluídas no backup.
- **Opt-in granular:** você pode conceder apenas parte das permissões (ex.: somente Sono e Passos) e revogá-las a qualquer momento nas configurações do Android / Health Connect.

### Registro manual de hidratação

Como o Samsung Health não envia hidratação ao Health Connect, você também pode registrar água manualmente na tela **Saúde**. Os atalhos de adição rápida, o registro personalizado e o ajuste do total diário aceitam volumes de **1 a 30.000 mL**, inclusive. Valores fora desse intervalo são recusados com uma mensagem de validação e não alteram os registros. Essa regra é para os fluxos manuais; dados importados do Health Connect ou do Samsung Health seguem seus próprios validadores.

---

## 2. Como Conectar (Galaxy Fit 3 / Galaxy Watch → Samsung Health → Health Connect → Gym Slut)

1. **Verifique o Health Connect no celular:**
   - No Android 14+, o Health Connect já vem integrado ao sistema (**Configurações → Segurança e privacidade → Health Connect** ou pela busca do sistema).
   - No Android 13 ou anterior, instale o app **Health Connect (Google)** pela Play Store (`com.google.android.apps.healthdata`).
2. **Ative o compartilhamento no Samsung Health:**
   - Abra o **Samsung Health** no celular emparelhado com seu **Galaxy Fit 3** ou **Galaxy Watch**.
   - Acesse **Menu (≡) → Configurações (⚙) → Health Connect**.
   - Ative o compartilhamento para **Gym Slut** (ou permita que o Samsung Health **grave** **Sono** e **Passos** no Health Connect). *Nota verificada:* o Samsung Health não declara `WRITE_HYDRATION` no Android, portanto registros de água não chegam automaticamente pelo Health Connect.
   - *Dica:* abra o Samsung Health após acordar para garantir que a última sincronização Bluetooth do relógio/pulseira já foi enviada ao Health Connect.
3. **Conceda permissões no Gym Slut:**
   - Abra **Configurações → Saúde (Android Health Connect)** (ou o atalho em **Hoje → Saúde**).
   - Toque em **Conectar Health Connect**.
   - Marque as permissões de leitura desejadas (**Sono**, **Passos**, **Hidratação**).
   - Quando disponível no aparelho, marque também **Ler dados históricos (> 30 dias)** para importar até **180 dias** na primeira sincronização.
4. **Confirme a sincronização:**
   - Ao voltar ao app, a sincronização foreground é executada automaticamente.
   - A tela **Saúde** exibe a tríade (**Sono**, **Passos (NEAT)** e **Hidratação**) nas janelas **7d**, **14d** e **28d**, além da seção **Cruzamentos com sua Rotina**.

---

## 3. Contrato Técnico

### Dependência e Permissões no Manifest
- Dependência: `androidx.health.connect:connect-client:1.1.0` (`gradle/libs.versions.toml` → `healthConnect = "1.1.0"`).
- Permissões declaradas em `app/src/main/AndroidManifest.xml`:
  - `android.permission.health.READ_SLEEP`
  - `android.permission.health.READ_STEPS`
  - `android.permission.health.READ_HYDRATION`
  - `android.permission.health.READ_HEALTH_DATA_HISTORY` (opcional, verificada em runtime via `HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY`)
- Bloco `<queries>`: `<package android:name="com.google.android.apps.healthdata" />`.
- **Rationale Activity** (`feature/health/HealthConnectPrivacyRationaleActivity.kt`):
  - Android 13: intent filter `androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE`.
  - Android 14+: `activity-alias` `ViewPermissionUsageActivity` com permissão `android.permission.START_VIEW_PERMISSION_USAGE`, action `android.intent.action.VIEW_PERMISSION_USAGE` e categoria `android.intent.category.HEALTH_PERMISSIONS`.

### Regras de Leitura e Normalização
- **Sono (`HealthSleepNormalizer.kt`):**
  - Cada sessão é atribuída ao **dia civil local do término** (`endEpochMs`, ou seja, o dia em que você acordou). Noites que cruzam a meia-noite (ex.: `23:30 → 07:10`) pertencem ao dia seguinte.
  - Quando há estágios efetivos de sono (`DEEP`, `REM`, `LIGHT`, `SLEEPING`), `sleepDurationMinutes` usa a **união** desses intervalos (excluindo `AWAKE`, `AWAKE_IN_BED` e `OUT_OF_BED`).
  - Quando não há estágios efetivos, usa `[startEpochMs, endEpochMs]` descontando períodos explicitamente `AWAKE`/`AWAKE_IN_BED`/`OUT_OF_BED`.
  - Múltiplas sessões no mesmo dia são mescladas via união de intervalos para evitar dupla contagem; `sleepStartEpochMs`/`sleepEndEpochMs` preservam a sessão mais longa (noite principal).
  - Média de horário de dormir/acordar usa **média circular** (`HealthInsightsCalculator.circularMeanMinuteOfDay`) para evitar distorção na travessia da meia-noite.
- **Passos e Hidratação (`AndroidHealthConnectGateway.kt`):**
  - Leitura agregada deduplicada por dia civil via `aggregateGroupByPeriod` (`StepsRecord.COUNT_TOTAL` e `HydrationRecord.VOLUME_TOTAL`, `Period.ofDays(1)`).
  - **Restrição obrigatória do SDK:** `TimeRangeFilter.between(...)` em `aggregateGroupByPeriod` exige `LocalDateTime` (não `Instant`).
  - Limites defensivos aplicados na leitura: passos em `0..300_000`, hidratação em `0..30_000 mL`.
- **Permissões parciais (`HealthSyncManager.kt`):**
  - Se o usuário autorizar apenas parte dos domínios (ex.: Sono e Passos, sem Hidratação), colunas de domínios não concedidos **não** são sobrescritas com `null` — valores anteriores gravados no Room são preservados.
- **Janelas de sincronização, backfill e throttle (`HealthSyncManager.kt`):**
  - **Backfill desacoplado do throttle:** a flag local `healthConnectInitialBackfillCompleted` (default `false`) define quando a janela inicial completa (`180 dias` com `READ_HEALTH_DATA_HISTORY`, `30 dias` sem ela) já foi concluída com sucesso (`syncedDaysCount > 0` e sem falhas de domínio). O parâmetro `forceFullBackfill = true` força novamente a janela completa.
  - **Sincronizações incrementais subsequentes:** após o backfill inicial, usa janela deslizante de **`14 dias`**, preservando todo o histórico anterior em `daily_health_metrics`.
  - **Sincronização vazia (`HealthSyncResult.Empty`):** não marca `healthConnectInitialBackfillCompleted = true` e, quando ainda não existem métricas locais no Room, não grava `healthConnectLastSyncEpochMs` para não bloquear tentativas automáticas subsequentes via throttle.
  - **Isolamento por domínio (`HealthSyncResult.PartialSuccess` / `Error`):** `SLEEP`, `STEPS` e `HYDRATION` são lidos em blocos `try/catch` isolados (sempre relançando `CancellationException`). Se parte dos domínios falhar, os dados válidos são persistidos sem sobrescrever colunas dos domínios com erro e sem marcar o backfill inicial como concluído.
  - **Throttle foreground:** **`15 minutos`** (`THROTTLE_WINDOW_MS = 15 * 60_000L`) quando `force = false` e há métricas locais, serializado por `Mutex`.
  - **Observabilidade sem PII:** `HealthSyncManager.lastSyncDiagnostics` e os logs de `HealthSyncManager`/`AndroidHealthConnectGateway` registram apenas metadados técnicos (resultado, janela, contagens de dias por domínio e classe da exceção), nunca valores individuais de saúde.

---

## 4. Persistência, Migração e Backup

- **Entidade Room:** `DailyHealthMetricEntity` (tabela `daily_health_metrics`, `@PrimaryKey val dateEpochDay: Long`) e `HydrationEntryEntity` (tabela `hydration_entries`, índice em `dateEpochDay` e índice único em `externalId` — nunca em `(dateEpochDay, recordedAtEpochMs)`).
  - Precedência diária de hidratação (`HydrationAggregationResolver`): `IMPORTED_SAMSUNG_HEALTH` (soma) > `MANUAL_DAILY_TOTAL` (mais recente) > `MANUAL_LOG` (soma) > `HEALTH_CONNECT`.
  - O `HealthSyncManager` nunca sobrescreve `daily_health_metrics.hydrationMl` de dias que possuam fontes de prioridade superior ao Health Connect.
- **Migração Room:** `GymSlutDatabase.version = 24` (`MIGRATION_22_23` adicionou as 11 colunas extras anuláveis em `daily_health_metrics`: `sleepScore`, `sleepEfficiencyPercent`, gasto/atividade e `minHeartRateBpm`/`avgHeartRateBpm`, após `MIGRATION_21_22` de `hydration_entries`; `MIGRATION_23_24` adicionou `targetRepsMin` em `workout_exercises`).
- **Backup portátil (`.zip` / `.json`):** `BackupPayload.CURRENT_SCHEMA_VERSION = 24`, retrocompatível com backups `v1..v23`. `BackupPayloadValidator` (`validateHealthMetrics` e `validateHydrationEntries`) valida datas válidas, IDs únicos, `externalId` não-vazio/único, valores finitos, intervalos não negativos e limites máximos.
- **Exclusão explícita do backup:** as chaves `healthConnectLastSyncEpochMs` e `healthConnectInitialBackfillCompleted` (`PreferencesRepository` / DataStore) ficam **fora** do `BackupPayload` por representarem apenas o controle local de throttle e backfill inicial daquele dispositivo.

---

## 5. Regras dos 6 Cruzamentos Educativos e Notas na Dieta

Todos os cálculos ficam em `core/health/HealthInsightsCalculator.kt` (função pura determinística, sem I/O e sem acesso direto ao relógio do sistema). Os cruzamentos são exclusivamente informativos: **nunca** alteram metas, porções, cronograma ou dados do usuário.

### Leitura do Cartão de Sono (Fallback de Última Noite)
- Quando hoje não possui `sleepDurationMinutes` registrado, `resolveLastLoggedSleepEntry` (em `feature/health/HealthSleepSection.kt`) exibe a **última noite registrada** com duração até hoje (`<= today`), indicando a data abreviada no subtítulo (ex.: `Última noite · 24/12` ou `HH:mm → HH:mm · 24/12`).
- Quando não há nenhum registro de sono válido até hoje, o cartão exibe `—` (sem prometer valor ausente).

### Limiares e Referências
- **Sono curto:** `< 6h` (`< 360 min`).
- **Sono adequado:** `>= 7h` (`>= 420 min`).
- **Amostra mínima nos cruzamentos em faixas:** `>= 3` dias válidos em **cada** faixa.
- **Comparação semanal de passos (NEAT):** `>= 4` dias com passos nos últimos 7d **e** `>= 4` dias nos 7d anteriores; delta relevante quando `|Δ| >= 20%`.
- **Comparação semanal de gasto estimado:** `>= 4` dias com gasto total estimado (`activeCaloriesKcal + restCaloriesKcal`, ambos presentes no dia) nos últimos 7d **e** `>= 4` dias nos 7d anteriores (`MIN_DAYS_FOR_NEAT_WEEKLY_COMPARISON = 4`).
- **Meta de referência de hidratação:** `35 mL/kg` usando a pesagem mais recente até hoje (arredondada de 50 em 50 mL e limitada a `1.500–5.000 mL`). Sem pesagens, usa fallback **`2.000 mL`**. Baixa hidratação = `< 75%` da referência.

### Os 6 Cruzamentos
1. **Sono × Dieta** (28d): compara aderência média (%) dos check-ins de dieta entre dias com sono `>= 7h` e dias com sono `< 6h` (`>= 3` dias com sono + check-in em cada faixa).
2. **Sono × Treinos** (28d): compara a taxa (%) de dias com treino concluído entre noites `>= 7h` e `< 6h` (`>= 3` noites em cada faixa).
3. **Sono × Oscilação de Peso** (28d): compara a variação média diária de peso (1ª pesagem cronológica do dia vs pesagem anterior) após noites `>= 7h` vs `< 6h` (`>= 3` pares em cada faixa).
4. **Passos (NEAT) × Peso** (14d): compara a média diária de passos dos últimos 7d vs os 7d anteriores (`>= 4` dias em cada semana) junto da variação semanal da média móvel de peso quando disponível.
5. **Hidratação × Rotina** (28d): compara taxa de treino e aderência da dieta (quando há check-ins) entre dias `>= meta` e dias `< 75% da meta` (`>= 3` dias em cada faixa).
6. **Gasto estimado × Tendência de peso** (14d): compara a média diária de gasto total estimado (`activeCaloriesKcal + restCaloriesKcal`, ambos presentes) dos últimos 7d vs os 7d anteriores (`>= 4` dias em cada semana) lado a lado com a variação semanal da média móvel de peso quando disponível.

### Notas Educativas em `DietAdherenceAndReviewCalculator`
`HealthInsightsCalculator.buildDietContextNotes(...)` anexa até 3 observações contextuais em PT-BR à revisão da dieta:
- **Queda ou alta de NEAT (`|Δ| >= 20%`):** recomenda avaliar o gasto fora do treino antes de ajustar calorias.
- **Sono médio `< 6h` nos últimos 7d** (com `>= 4` dias registrados): alerta sobre retenção hídrica e impacto na aderência.
- **Hidratação média `< 75%` da referência nos últimos 7d** (com `>= 4` dias registrados): alerta sobre recuperação, desempenho, saciedade e flutuação de peso.
- **Hidratação defasada (`>= 3 dias` sem registro):** `HydrationFreshness` dispara alerta no card **Hidratação**, no cruzamento **Hidratação × Rotina** e nas notas de `DietAdherenceAndReviewCalculator`.

### Separação Intencional de XP / Streak (v1)
Na v1, métricas do Health Connect **não** geram XP, **não** afetam streak global e **não** criam conquistas na Gamificação v2. O objetivo é manter a tríade como ferramenta educativa de contexto e autoconhecimento sem penalizar quem não usa wearable ou não concede permissões.

---

### Importação Seletiva do Samsung Health (`.zip`, pasta e CSV)
Como o Samsung Health não grava hidratação no Health Connect (e pode interromper a gravação de sono), o app oferece importação seletiva offline via **Configurações → Saúde → Importar Samsung Health (.zip / CSV)** ou **Importar pasta do Samsung Health** (e atalho no estado vazio de **Saúde**):
1. No Samsung Health, acesse **Configurações → Baixar dados pessoais** e aguarde o export.
2. No Gym Slut, selecione o `.zip`, a pasta extraída (`OpenDocumentTree`) ou CSV individual (`water_intake`, `sleep`, `sleep_stage`, `step_daily_trend`).
3. O parser (`SamsungHealthCsvParser`) ignora `jsons/` e `files/` sem descomprimir, remove UTF-8 BOM, ignora a linha 1 de metadados, tolera vírgula extra no final de cada linha de dados, converte UTC + `time_offset` (`UTC-0500`), preserva múltiplos registros no mesmo segundo por `datauuid` e filtra estritamente `source_type == -2` em `step_daily_trend`.
4. No preview (`SamsungHealthImportSheet`), apenas domínios indisponíveis no Health Connect vêm marcados por padrão (`[x] Hidratação`, `[x] Qualidade do sono (score e eficiência)`, `[x] Gasto e Atividade`, `[x] Frequência Cardíaca (diária)`, `[ ] Sono (duração e estágios)`, `[ ] Passos`).
5. `calories_burned.details` + `activity.day_summary` são deduplicados por `day_time`, tempos convertidos de ms para minutos, e `tracker.heart_rate` é agregado em streaming linha a linha em `minHeartRateBpm`/`avgHeartRateBpm` sem persistir leituras brutas.
6. Dados importados são sempre o dono da verdade (`IMPORTED_SAMSUNG_HEALTH`), substituindo lançamentos manuais do mesmo dia de forma idempotente por `datauuid`.

---

## 6. Guia de Teste Local nas Debug Tools

O simulador `DebugHealthSimulator` fica **100% isolado em `app/src/debug/`** (ausente na variante `release`).

1. Abra o app **Gym Slut (Debug)** → **Configurações → Ferramentas Debug**.
2. Na seção **Saúde (Sono, Passos & Hidratação)**, toque em **Popular cenário Saúde — 28 dias**.
   - São gravados 28 dias determinísticos em `daily_health_metrics` ancorados na data efetiva atual (`CurrentDateProvider.today()`):
     - Noites adequadas (`7h20–8h15`) com estágios (`Deep`, `REM`, `Light`, `Awake`) atravessando a meia-noite.
     - `>= 5` noites curtas (`4h50–5h40`), mantendo a média dos últimos 7 dias `< 6h` para acionar a nota de sono curto na dieta.
     - Passos da semana anterior com média exata **`8.500/dia`** e últimos 7 dias com média **`4.500/dia`** (queda de **`-47,1%`**, acima do gatilho de `20%`).
     - Dias com hidratação adequada (`2.500–3.200 mL`) e dias baixos (`1.100–1.400 mL`).
     - **`offset = 4` (4 dias atrás):** noite sem estágios (`sleepDeep/Rem/Light/Awake = null`).
     - **`offset = 3` (3 dias atrás):** registro parcial sem água (`hydrationMl = null`).
3. Para exercitar os 6 cruzamentos na íntegra, combine o cenário de Saúde com um preset que contenha histórico de treinos, dieta e pesagens (ou carregue os simuladores de Peso/Cintura) e navegue até **Saúde** e **Dieta → Reavaliação**.
4. Use **Debug Time Travel** (`+1 dia`, `+7 dias` ou `Hoje real`) para conferir atualização de janelas e diagnósticos.
5. Para inspecionar o estado, use **Atualizar** / **Copiar resumo** no **Inspetor de Banco (Room)** — o relatório inclui `daily_health_metrics`, `hydration_entries` e a seção `Saúde (Health Connect):` (disponibilidade, total de dias, última noite de sono, passos de hoje, água de hoje, contagem de registros de hidratação, dias sem água, última sync, `initialBackfillCompleted`, `lastSyncOutcome` e resumo técnico sem PII).
6. Em **Configurações → Saúde (Health Connect)**, use **Reimportar histórico** para forçar um novo backfill completo (`180d` com `READ_HEALTH_DATA_HISTORY`, `30d` sem ela).
7. Para limpar apenas os dados de Saúde sem afetar treinos, dieta ou catálogo, toque em **Limpar dados de Saúde**. O **Reset completo de fábrica** (`DebugDataManager.factoryReset()`) também limpa `daily_health_metrics`, `hydration_entries`, `healthConnectLastSyncEpochMs`, `healthConnectInitialBackfillCompleted` e o diagnóstico em memória.
