# Arquitetura — Gym Slut

Este documento descreve a arquitetura implementada no **Gym Slut** (Android offline-first em Kotlin + Jetpack Compose).

---

## 1. Visão Geral

O aplicativo segue **MVVM unidirecional (UDF)** com camada de repositórios sobre **Room** e **DataStore Preferences**, injetados via **Hilt**:

```text
Jetpack Compose Screens (UI)
        │  observa StateFlow<UiState> / envia eventos
        ▼
   ViewModels (@HiltViewModel)
        │  chama casos de uso / operações suspend e Flow
        ▼
  Repositories (Catalog, Plan, Session, Backup, Preferences)
        │
        ├──► Room Database (gym_slut.db — DAOs + Entities)
        └──► DataStore Preferences (preferências de tema)
```

---

## 2. Estrutura de Pacotes (`com.gymslut.app`)

```text
com.gymslut.app
├── core
│   ├── academy        # Motor FSRS-6 puro Kotlin (SpacedRepetitionScheduler, Fsrs6Scheduler, Fsrs6Parameters, AcademyModels)
│   ├── cloud          # Cliente Cloudflare R2 leve (AwsSigV4Signer, R2S3Client, R2Config, SecretCipher, R2CredentialsStore)
│   ├── debug          # Contratos e entry points de ferramentas Debug/no-op Release
│   ├── designsystem   # Tema Material 3 (escuro padrão, claro, tipografia e cores)
│   ├── gamification   # Motor puro v2 (GamificationEngine, GamificationLevelCurve, patentes, semanas ISO e 35 conquistas)
│   ├── health         # Android Health Connect (gateway, normalizador de sono, sync manager e HealthInsightsCalculator)
│   ├── locale         # AppLanguage e AppLocaleHelper (PT-BR / EN)
│   ├── meals          # Cálculos nutricionais, aderência/reavaliação e conversões de medidas de dieta
│   ├── media          # CatalogMediaStorage, CatalogImageResolver, CatalogBitmapMemoryCache e YouTubeLinkHelper
│   ├── navigation     # Rotas e NavHost da navegação principal e fluxos secundários
│   ├── notification   # Controle do treino, parser RemoteInput, estado e ForegroundService unificado
│   ├── preferences    # ThemeMode, WorkoutPreferences, AcademyPreferences e DataStorePreferencesRepository
│   ├── telemetry      # Telemetria local opt-in (UsageTelemetryCatalog, exportação CSV/JSON e analytics)
│   ├── time           # CurrentDateProvider, CurrentTimeProvider e rótulos de dias da semana (Seg–Dom)
│   └── workout        # ExerciseMetricsFormatter e helpers de execução
├── data
│   ├── local
│   │   ├── dao        # 17 DAOs (Equipment, Exercise, Plan, Schedule, Session, BodyWeight, WaistMeasurement, Food, FoodPrice, MealPlan, Shopping, Backup, Reminder, Academy, HealthMetric, UsageEvent, HydrationEntry)
│   │   ├── entity     # 28 entidades Room + Enums (EquipmentCategory, MuscleGroup, ExerciseTrackingType)
│   │   ├── CatalogSeedData.kt   # Seed idempotente versionado (SEED_VERSION = 13)
│   │   ├── Converters.kt        # TypeConverters para enums
│   │   └── GymSlutDatabase.kt   # @Database(version = 24, exportSchema = true) + MIGRATION_1_2..23_24
│   ├── model          # DTOs de leitura, exceções de domínio e BackupPayload (JSON)
│   └── repository     # Implementações Room*Repository e BackupManager
├── di                 # DatabaseModule, RepositoryModule, CloudBackupModule e BuildVariantModule (debug/release)
└── feature
    ├── today          # Tela Hoje (treino agendado do dia + acesso rápido a outros treinos e medidas corporais)
    ├── training       # Hub da aba Treino (Planos, Biblioteca/Catálogo e Gym Academy)
    ├── plans          # Planos, fichas de treino, editor de ficha e cronograma semanal
    ├── catalog        # Biblioteca de aparelhos/exercícios, guia rápido (`ExerciseReferenceSheet`) e picker compartilhado (`ExerciseCatalogPickerDialog`)
    ├── workout        # Execução de treino ativo (substituição/exclusão na sessão), sugestão de carga e RestTimerController
    ├── meals          # Hub da aba Dieta (Planos alimentares, alimentos, lista de compras e check-ins)
    ├── progress       # Hub da aba Progresso (Histórico, Medidas, Saúde e Gamificação)
    ├── history        # Histórico de sessões concluídas, detalhes e evolução por exercício
    ├── bodyweight     # Hub Medidas Corporais (Peso e Cintura): série diária, MeasurementTrendCalculator e gráfico Canvas
    ├── gamification   # Tela Progresso & Conquistas (patentes, constância, próximos marcos, filtros) e card discreto em Hoje
    ├── health         # Tela Saúde (tríade Sono/Passos/Hidratação, gráficos, cruzamentos, HealthTodayCard e Rationale Activity)
    ├── telemetry      # Tela local de insights e exportação de telemetria de uso
    └── settings       # Preferência de tema e exportação/restauração de backup JSON
```

### Arquitetura de Informação — Navegação Inferior em 4 Abas (`BottomNavTabs`)

O shell principal (`GymSlutAppShell`) expõe exatamente **4 abas lógicas** orientadas à intenção do usuário. Todas as rotas anteriores (`plans`, `catalog`, `academy`, `history`, `body_weight`, `body_weight/{tab}`, `health`, `gamification`) permanecem registradas no `NavHost` para compatibilidade total com deep links, lembretes e notificações.

| Aba | Pergunta central | O que entra | O que **não** entra |
|---|---|---|---|
| **Hoje** (`today`) | *"O que eu faço agora?"* | Hero do treino do dia (ou sessão ativa), resumo rápido de dieta, saúde, cards vencidos da Academy e atalho discreto de sequência. | Cadastros, listas completas ou configurações. |
| **Treino** (`training`) | *"Meus treinos e biblioteca"* | `TrainingHubScreen`: Planos (ativo, divisões, editor, import JSON), Biblioteca (antigo Catálogo) e Gym Academy. | Métricas de saúde, medidas corporais ou dieta. |
| **Dieta** (`meals`) | *"Minha alimentação"* | `MealsHubScreen`: Planos, Compras, Orçamento e Alimentos. | Treinos, fichas ou histórico de cargas. |
| **Progresso** (`progress`) | *"Estou evoluindo?"* | `ProgressHubScreen`: Histórico (sessões, PRs, evolução por exercício), Medidas (peso/cintura) e Saúde (sono/passos/hidratação). | Edição de fichas ou cadastros de dieta. |

- `Configurações` (`settings`) permanece no ícone `⚙` da `TopBar` (e também fica acessível na `TopBar` de `Gamification`).
- **XP & Gamificação** (`gamification`) é exposto como pill compacto de nível (`Nv X` / `Lv X`) ao lado de `⚙` na `TopBar` das 4 abas principais (oculto enquanto carrega ou quando `gamificationEnabled = false`), além do card discreto opcional em `Hoje`.
- **Regra para novas features:** toda funcionalidade visível deve declarar explicitamente a qual das 4 abas (ou `Configurações`) pertence, evitando telas soltas ou abas extras.
- **Telemetria:** `TrainingHubScreen` e `ProgressHubScreen` preservam os eventos `UsageEventType` originais ao alternar sub-abas.

---

## 3. Persistência e Integridade de Dados

O motor puro `ProgressionSuggestionEngine` usa sessões agrupadas por exercício e só considera séries de trabalho concluídas. Sinais de RIR baixo, desconforto, descanso efetivo (intervalo menos 45 s estimados de execução), mudança de posição e lacunas longas limitam a progressão. Quando a pessoa mantém os valores anteriores, `PreferencesRepository` guarda o par exercício/sessão em DataStore para a sessão seguinte; esse cooldown é efêmero, não entra em backup e é apagado na restauração e na limpeza explícita pelas ferramentas Debug.

Para auditar as mesmas regras em um backup exportado, rode `python3 -B scripts/analyze_progression.py backup.zip --format md` (ou passe o `backup.json` extraído). A ferramenta usa apenas a biblioteca padrão do Python, aceita ZIPs com `backup.json` na raiz até 10 MiB e também oferece `--format table|json`, `--tz`, `--now`, `--exercise` e `--only-next`; a saída JSON é determinística. O relatório mostra os sinais da Fase B, o replay por sessão concluída e a previsão do plano ativo. Como o backup não registra a prescrição de cada sessão, o replay usa a prescrição exportada no template vinculado; cooldowns do DataStore são locais e também não são simulados. Valide alterações com `python3 -B -m unittest discover -s scripts -p test_analyze_progression.py`.

### Banco Room (`gym_slut.db`, `version = 24`)
- **Entidades (28, 17 DAOs):** `EquipmentEntity`, `ExerciseEntity`, `TrainingPlanEntity`, `WorkoutTemplateEntity`, `WorkoutExerciseEntity`, `WeeklyScheduleEntity`, `WorkoutSessionEntity`, `SessionSetEntity`, `BodyWeightEntity`, `WaistMeasurementEntity`, `FoodItemEntity`, `MealPlanEntity`, `MealSlotEntity`, `MealOptionEntity`, `MealOptionItemEntity`, `MealDayScheduleEntity`, `MealCheckInEntity`, `FoodPriceEntity`, `FoodShoppingPreferenceEntity`, `ShoppingManualItemEntity`, `ShoppingCheckedStateEntity`, `ReminderEntity`, `MetabolicProfileEntity`, `AcademyCardEntity`, `AcademyReviewLogEntity`, `DailyHealthMetricEntity`, `UsageEventEntity` e `HydrationEntryEntity`.
- **Migração `1 -> 2` (`GymSlutDatabase.MIGRATION_1_2`):** cria a tabela `body_weights` com índice em `measuredAtEpochMs`, preservando integralmente todos os dados de treino, planos e catálogo pré-existentes.
- **Migração `2 -> 3` (`GymSlutDatabase.MIGRATION_2_3`):** adiciona a coluna `restSeconds INTEGER` (anulável) em `session_sets` para preservar o tempo de descanso por exercício na sessão mesmo quando um exercício é substituído no treino ativo.
- **Migração `3 -> 4` (`GymSlutDatabase.MIGRATION_3_4`):** cria a tabela `waist_measurements` com índice em `measuredAtEpochMs`, preservando todos os dados pré-existentes de treino, catálogo e pesagens.
- **Migração `4 -> 5` (`GymSlutDatabase.MIGRATION_4_5`):** adiciona a coluna `youtubeUrl TEXT DEFAULT NULL` na tabela `exercises` para suporte a links de execução no YouTube, preservando todos os registros existentes.
- **Migração `5 -> 6` (`GymSlutDatabase.MIGRATION_5_6`):** adiciona as colunas `defaultImageKey TEXT DEFAULT NULL` e `customImagePath TEXT DEFAULT NULL` nas tabelas `equipment` e `exercises` para suporte a fotos locais e ilustrações embutidas.
- **Migração `6 -> 7` (`GymSlutDatabase.MIGRATION_6_7`):** adiciona `trackingType` (`ExerciseTrackingType`, padrão `WEIGHT_REPS`) em `exercises`, `targetDurationSeconds`/`targetDistanceKm` em `workout_exercises`, e `trackingTypeSnapshot`/`durationSeconds`/`distanceKm` em `session_sets`.
- **Telemetria local de uso (`usage_events`, migração `20 -> 21`):** persiste somente IDs fixos permitidos (`UsageEventType`, catalogados em `UsageTelemetryCatalog` com `CATALOG_VERSION = 3`) e timestamps UTC em milissegundos para telas, sub-abas, sessões foreground (`ForegroundSessionTracker`, debounce monotônico de 30 min em `MainActivity.onStart()`) e ações concluídas. Não guarda texto digitado, conteúdo de saúde, IDs de registros, falhas ou payloads; não envia dados pela rede. Ações de alta frequência usam dedupe em memória por sessão ou dia. A preferência `telemetry_collection_enabled` vem ativada por padrão e pode ser desligada em Configurações; desativar interrompe novos eventos e preserva os existentes. Nota de compatibilidade: `BackupPayloadValidator` rejeita `eventId` desconhecido ao restaurar um backup **mais novo** em uma versão **antiga** do app.
- **Mutações atômicas na sessão ativa:** `RoomSessionRepository.replaceSessionExercise` e `removeSessionExercise` executam em transação (`DatabaseTransactionRunner` / `withTransaction`), preservando `restSeconds` ao substituir com fallback do catálogo/última carga, reindexando `exerciseOrderIndex` de forma contígua ao excluir e propagando opcionalmente para a ficha original somente quando o usuário opta explicitamente. O `RestTimerSessionManager` mantém dono `(ownerSessionId, ownerExerciseOrderIndex)` para cancelar apenas o timer do card substituído/excluído e ajustar o índice quando um exercício anterior é removido.
- **Notificação unificada do treino:** `ActiveWorkoutNotificationController` observa sessão, séries, preferências e `RestTimerSessionManager` e resolve `INACTIVE`, `WORKOUT_SET`, `REST_TIMER` ou `ALL_COMPLETED`. O `RestTimerForegroundService` apenas publica esse estado e encaminha ações. A conclusão vinda da tela ou da notificação passa por `WorkoutSetCompletionHandler`, que serializa a gravação e o início opcional do descanso; ações remotas incluem sessão e série esperadas para ignorar intents antigos.
- **Resiliência da notificação contínua:** após uma falha transitória de início do serviço, o controlador tenta novamente até três vezes e reavalia ao voltar a foreground ou ao conceder `POST_NOTIFICATIONS`. Em cold-start/`START_STICKY`, o serviço publica primeiro um estado de sincronização e só encerra depois de `awaitInitialState()`. O `deleteIntent` republica o último estado ativo, limitado a três repetições em cinco segundos; permissões do sistema continuam sendo respeitadas.
- **Restauração pós-boot:** `WorkoutNotificationBootReceiver` agenda `WorkoutNotificationRestoreWorker` para `BOOT_COMPLETED` e `MY_PACKAGE_REPLACED`. O worker verifica a sessão e a preferência antes de tentar iniciar o Foreground Service; se o sistema bloquear a inicialização em background, publica a notificação como fallback. As ações usam intents explícitos de Foreground Service para funcionar após esse fallback.
- **Diagnóstico Debug:** a tela Debug mostra tentativas/falhas de início, estado estimado do serviço e republicações, e permite simular o `deleteIntent` ou enfileirar a restauração pós-boot sem reiniciar o aparelho.
- **Resposta rápida:** `WorkoutNotificationQuickReplyParser` valida entradas PT-BR para os quatro `ExerciseTrackingType` antes de alterar a série. O `RemoteInput` usa Intent explícito e `FLAG_MUTABLE`; as outras ações usam intents imutáveis. O atalho da notificação navega para a sessão pelo evento consumível de `MainActivity`, sem empilhar novamente a mesma sessão ativa.
- **Tela de bloqueio:** o canal `active_workout_ongoing_channel` usa importância baixa, sem badge e visibilidade pública. `setAuthenticationRequired(false)` permite que o sistema considere ações sem desbloqueio, mas a política de privacidade do Android ou do fabricante ainda pode exigir autenticação.
- **Snapshots históricos:** `WorkoutSessionEntity` e `SessionSetEntity` armazenam snapshots de nome do treino, exercício e aparelho no momento da execução, preservando o histórico mesmo se planos ou fichas forem renomeados ou removidos.
- **Regras de integridade:** exclusão de aparelhos ou exercícios em uso lança `ResourceInUseException`; nomes duplicados (case-insensitive) lançam `DuplicateResourceException`.
- **Tendência de peso corporal e cintura:** `MeasurementTrendCalculator` (reutilizado por `BodyWeightTrendCalculator` e pela aba de cintura) calcula a série diária considerando apenas a primeira medição cronológica de cada dia (respeitando o limite `<= CurrentDateProvider.today()`) e a média móvel de 7 dias na janela calendário `[D - 6 .. D]` sem preencher lacunas, exibida a partir de 2 dias válidos no gráfico customizado em Compose `Canvas` (`MeasurementTrendChart`). No build `debug`, `DebugWeightSimulator` e `DebugWaistSimulator` rastreiam IDs simulados isoladamente em `DEBUG_PREFS_NAME`.
- **Schemas exportados:** KSP exporta os JSONs de schema em `app/schemas/` para rastreamento seguro de migrações e validação local com base nos schemas exportados.

### Seed Versionado em Upgrades
- Dois seeds independentes são coordenados por `CatalogSeedCoordinator` (`gym_slut_seed_prefs`): `CatalogSeedData` (`SEED_VERSION = 13`) para aparelhos/exercícios e `FoodSeedData` (`SEED_VERSION = 2`) para alimentos.
- Cada item de `CatalogSeedData.defaultEquipment` e `defaultExercises` usa `introducedInVersion` para o seed incremental; a versão atual do catálogo é `SEED_VERSION = 13`. `FoodSeedData` mantém seu contador independente (`SEED_VERSION = 2`).
- `CatalogSeedData.seedIfNeeded(..., fromVersion)` é **incremental e idempotente**: em upgrades, insere apenas itens com `introducedInVersion > effectiveFromVersion` (detectando bancos v1 pré-existentes sem preferência gravada), evitando ressuscitar itens padrão apagados ou duplicar itens renomeados pelo usuário.
- Em `DatabaseModule`, o callback `RoomDatabase.Callback.onOpen` serializa o seed via `Mutex` e só atualiza a versão em `SharedPreferences` (`commit()`, não `apply()`) quando a transação conclui com sucesso.

### Backup e Restauração Portátil (`.zip` `schemaVersion = 24` e `.json` legado)
- Serializado com `kotlinx.serialization` (`BackupPayload`).
- Exporta pacote `.zip` padrão (`java.util.zip`) contendo `backup.json` (`schemaVersion = 24`, com catálogo incluindo `loadIncrementKg` por aparelho, planos, histórico incluindo `readiness` por sessão e `rir`/`setType`/`hasDiscomfort` por série, medidas corporais, dieta, compras, lembretes, perfil metabólico, metas nutricionais por plano, check-ins de dieta, Gym Academy, métricas diárias de saúde, registros detalhados de hidratação, preferências de tema/treino/Academy/gamificação/telemetria, políticas de backup na nuvem e eventos de telemetria opcionais) e `media/{equipment|exercises}/...` com as fotos locais referenciadas (sanitizando referências ausentes no disco).
- A restauração detecta automaticamente `.zip` vs `.json` legado (`schemaVersion in 1..24`, compatível com payloads `v1–v23`), extrai em diretório `staging` com proteção contra **Zip Slip** e **Zip Bomb** (limites de entradas e tamanho), rejeita nomes repetidos entre entradas de arquivo, valida integridade referencial e realiza swap reversível da pasta de mídia junto da transação atômica no Room (`BackupDao`). Preferências ausentes em backups antigos são preservadas; quando presentes, são aplicadas somente depois que os dados Room foram substituídos com sucesso.
- A telemetria (introduzida no marco histórico `schemaVersion = 21`) exporta apenas IDs allowlisted e timestamps UTC quando `includeTelemetryInBackup` está ligado (padrão); desligado, `telemetryEvents` fica ausente/nulo, então JSON, ZIP e R2 omitem os eventos. Restaurar um payload com lista substitui eventos locais, inclusive quando vazia; payload sem a lista, inclusive `v1–v20`, preserva os eventos e preferências locais. Configurações oferece resumo in-app (`Configurações → Telemetria de uso → Ver resumo de uso`, com janelas `30d`/`90d`/`180d`/`Tudo` no fuso local e classificação `FREQUENT`/`OCCASIONAL`/`RARE`/`UNUSED`/`TOO_EARLY`), limpeza manual com confirmação e exportação CSV UTF-8 (`v1`) ou JSON `v2` (retrocompatível com `events`/`monthlyCounts` UTC + `monthlyCountsLocal`, `catalogVersion`, `timeZoneId` e `windowSummaries` incluindo zeros). Análise offline: `python3 -B scripts/analyze_telemetry.py <arquivo.json|csv> --window-days 90 --tz America/Sao_Paulo --format md`.
- O backup inclui `ThemeMode`, as cinco opções `WorkoutPreferences` e `CloudBackupSettings` (`autoBackupEnabled`, `wifiOnly`, `retentionCount`). Credenciais R2, status local de sincronização e versões de seed/cache não são exportados nem restaurados.
- `validateJson` também protege a compatibilidade dos dados de alimentos (schema 7), dieta (8), preços (9), lista de compras (10), cronograma alimentar (12) e sinais avançados de progressão (schema 24: `loadIncrementKg` finito e `> 0`, `rir` nulo ou em `0..4`, `setType` e `hasDiscomfort`), validando unicidade, domínio e referências antes da confirmação da restauração. O resumo pré-restauração exibe contagens de treino, alimentos, planos alimentares, pesagens, medidas de cintura e fotos; os presets de `DebugMockDatasetGenerator` passam pelo mesmo validador nos testes.
- O schema 16 adiciona o perfil metabólico singleton e quatro metas opcionais em cada plano alimentar. Backups até o schema 15 continuam restauráveis com perfil ausente e metas nulas; validações recusam esses campos em versões anteriores e verificam limites do perfil e valores finitos/não negativos das metas.
- **Migração Room `23 -> 24` (`MIGRATION_23_24`):** adiciona `session_sets.rir` (`INTEGER`), `session_sets.setType` (`TEXT NOT NULL DEFAULT 'WORKING'`, `SessionSetType`), `session_sets.hasDiscomfort` (`INTEGER NOT NULL DEFAULT 0`), `equipment.loadIncrementKg` (`REAL`) e `workout_sessions.readiness` (`TEXT`, `SessionReadiness`).
- **Cliente Cloudflare R2 (`core/cloud`):** implementação leve em Kotlin puro de assinatura S3 SigV4 (`AwsSigV4Signer`, `region = "auto"`, `service = "s3"`) e streaming HTTP (`R2S3Client`), sem AWS SDK. Credenciais são criptografadas com `AndroidKeyStore` (`AES/GCM/NoPadding` em `AndroidKeyStoreCipher`) no arquivo `gym_slut_r2_credentials.xml`, explicitamente excluído (junto de `catalog_media/`) do Android Auto Backup via `data_extraction_rules.xml` e `backup_rules.xml`. O uso de rede (`INTERNET`, `ACCESS_NETWORK_STATE`) é estritamente opcional e só ocorre quando configurado pelo usuário.
- **Orquestração e Agendamento em Nuvem (`core/cloud`):** `CloudBackupManager` serializa uploads via `Mutex`, exporta `.zip` temporário em `cacheDir/cloud_backup/`, envia para `<prefix>gym-slut-backup-<timestamp>.zip`, executa rotação dos excedentes acima de `retentionCount` **somente após upload bem-sucedido** e delega restauração ao `BackupRepository.prepareRestore`. `CloudBackupWorker` (`@HiltWorker`, com `WorkManagerInitializer` desabilitado no manifest e `Configuration.Provider` em `GymSlutApplication`) retenta falhas transitórias (`NETWORK`/`SERVER`) e falha em erros de configuração/autenticação (`AUTH`/`INVALID_CONFIG`/`NOT_FOUND`). `CloudBackupScheduler` agenda disparo pós-treino (`ActiveWorkoutViewModel.finishWorkout`) e rede de segurança periódica de 24h respeitando `wifiOnly`.

### Lembretes recorrentes locais
- `ReminderEntity` é persistida em Room (migração `14 -> 15`, com coluna `suppressIfSatisfiedToday` na migração `15 -> 16`) e exportada como lista opcional no backup schema `13+`, mantendo compatibilidade com backups anteriores.
- `ReminderScheduleCalculator` calcula ocorrências por data e horário civis na zona atual; atrasos no mesmo dia mantêm a ocorrência e atrasos de dias anteriores avançam sem deslocar a data-âncora.
- `AlarmManagerReminderScheduler` agenda alarmes inexatos `RTC_WAKEUP`; receivers de boot, atualização, ajuste de relógio e fuso delegam a reagendamento ao WorkManager. `ReminderDispatchWorker` consulta `ReminderEligibilityChecker`, verifica permissão de notificações e utiliza canal próprio sem compartilhar IDs do timer de descanso.
- `ReminderManager` concentra salvar, desativar, remover, reagendar e verificação manual. A restauração do backup também solicita reagendamento após persistir o snapshot.
- Detalhes do contrato e recorrências aceitas: [`REMINDERS.md`](REMINDERS.md).

### Importação e Exportação Aditiva de Planos (`PlanTransferPayload`, `schemaVersion = 2`)
- `PlanTransferManager` extrai blocos JSON (incluindo ` ```json ``` `), valida estrutura/cronograma (`MON..SUN`, `SEG..DOM`, `1..7`), faz matching tolerante no catálogo (`ExerciseCatalogMatcher`), suporta `schemaVersion` `1..2` (incluindo `durationSeconds` / `durationMinutes` / `distanceKm`) e persiste via `PlanDao.importPlanTransactional` sem afetar planos existentes ou histórico; `WorkoutHistoryAiSummaryBuilder` (`core/workout`) agrega sessões finalizadas em resumo factual e anti-viés (janela via `CurrentDateProvider`, separação `WORKING`/`WARMUP` e músculo primário/secundário, faixas/medianas, últimas 5 sessões e notas explícitas de lacunas), e `PlanAiPromptBuilder` combina catálogo, plano ativo prescrito opcional e esse resumo sob controle de `AiPromptSheet` (`GymSlutBottomSheet` em `PlansScreen`).

### Gamificação v2 — Motor Determinístico, Constância e Preferência (marco histórico: backup v19)
- **Motor puro (`core/gamification/`):** calcula XP, níveis, patentes (`GamificationRankTier`), streaks, semanas ISO (`GamificationConsistencyStats`), `nextMilestones` e **35 conquistas em 6 categorias** (`GamificationAchievementCategory`) de forma 100% determinística a partir do histórico existente (`WorkoutSessionEntity`, `MealCheckInEntity`, `BodyWeightEntity`, `WaistMeasurementEntity`, `AcademyReviewLogEntity` e `WeeklyScheduleEntity`) com `today: LocalDate` e `zoneId: ZoneId` injetados — zero nova tabela Room, zero migração e zero XP bônus por conquista.
- **Anti-farming e balanceamento:** deduplicação por data civil local / chave natural e tetos diários explícitos (`WORKOUT` 50, `DIET` 30, `BODY_MEASUREMENT` 30, `ACADEMY` 25; total `135 XP/dia`). `BODY_MEASUREMENT` soma XP e conquistas próprias, mas fica fora de `activeDates`, streak global, `Semana Ativa` e `Dia Completo`.
- **Curva de níveis, semanas ISO e dieta:** `minXpForLevel(L) = 25 * (L - 1) * (L + 2)` em `Long` (busca binária inteira até `MAX_LEVEL = 10_000`) com 6 patentes discretas. Semanas firmes (`>= 3` treinos) e ativas (`>= 5` dias ativos) usam `WeekFields.ISO` (Seg–Dom). Dieta separa dias registrados (inclui `OFF_PLAN`) de dias aderentes (sem `OFF_PLAN` após deduplicação por `(updatedAtEpochMs, id)`).
- **Preferência, ProGuard e Debug Tools:** `gamificationEnabled` (default `true`, opt-out) é salva em `DataStore` e `UserPreferencesBackupDto.gamificationEnabled` (introduzida no marco histórico de backup schema `v19`; atual `v24`). Novos enums (`GamificationRankTier`, `GamificationAchievementCategory`) estão mantidos em `app/proguard-rules.pro`. O preset `GAMIFICATION_CONSISTENCY_SHOWCASE` e o resumo em `DebugDiagnosticsRepository` / `DebugToolsScreen` permanecem isolados em `app/src/debug/`.
- **Especificação completa:** [`GAMIFICATION.md`](GAMIFICATION.md).

### Gym Academy — Núcleo FSRS-6 (marco histórico: Room v19 e backup v18)
- **Motor FSRS-6 (`core/academy/fsrs`):** port puro Kotlin sem dependências Android baseado em `open-spaced-repetition/FSRS-Kotlin` (aviso legal MIT em `docs/licenses/FSRS_KOTLIN_MIT.txt`) e na especificação FSRS-6 de 21 parâmetros (`SCHEDULER_VERSION = "fsrs-6"`). Isolado atrás de `SpacedRepetitionScheduler`, com agendamento determinístico (sem fuzzing aleatório) para garantir paridade exata entre `predictIntervals` e `review` sem mutação de estado.
- **Relógio injetável (`CurrentTimeProvider`):** fornece `nowInstant()` / `nowEpochMs()` sem quebrar `CurrentDateProvider`. No build `debug`, `DebugCurrentTimeProvider` aplica o override de data de `DebugDateOverrideStore` preservando o horário civil atual; no build `release`, `SystemCurrentTimeProvider` usa o relógio do sistema.
- **Persistência (marco histórico: migração Room `18 -> 19`, `MIGRATION_18_19`):** cria `academy_cards` (índice único em `stableKey`, `sourceId` anulável **sem FK `CASCADE`** para preservar histórico se um item de catálogo for excluído) e `academy_review_logs` (FK `ON DELETE CASCADE` para `academy_cards.id`, índice único em `requestKey`). `RoomAcademyRepository.recordReview` executa em transação (`DatabaseTransactionRunner`) com idempotência por `requestKey` contra duplo toque.
- **Preferências e Backup (marco histórico: schema `v18`; atual `v24`):** `AcademyPreferences` em `PreferencesRepository` (`dailyNewLimit = 5` em `[1..100]`, `desiredRetention = 0.90` em `[0.70..0.97]`, `reminderEnabled = false`, `reminderTimeLocal = "20:00"`) valida entradas na escrita e aplica fallback seguro na leitura. `BackupPayload` (introduzido no schema `v18`, atual `v24`) exporta/restaura `academyCards`, `academyReviewLogs` e `academyPreferences` com limpeza/inserção respeitando FK em `BackupDao`, validação estrita em `BackupManager.validateJson` e retrocompatibilidade total com backups `v1–v17`.
- **Gerador idempotente, Fila e UI (`core/academy`, `feature/academy`):** `AcademyCardGenerator` e `AcademyCatalogSynchronizer` sincronizam as 6 categorias (`EQUIPMENT`, `EXERCISE`, `MUSCLE_GROUP`, `ACCESSORY`, `ANATOMY`, `TERMINOLOGY`) por `stableKey` determinística sem índice de lista (`(sourceType, sourceId, category)` para o catálogo; `accessory:<slug>`, `anatomy:<MuscleGroup>` e `term:<slug>` para conteúdos curados), preservando progresso FSRS em renomeações e arquivando itens excluídos (`ARCHIVED`) sem perder `academy_review_logs`. `AcademyFallbackPromptBuilder` usa `CatalogImageResolver.resolveEquipment` / `resolveExerciseOwnOrNull`, nunca renderiza placeholders nem foto herdada de aparelho em cartões de exercício e sanitiza pistas textuais para não vazar o nome do item na frente. `AcademyQueueBuilder` ordena revisões devidas (inclusive intradiárias) antes de novos (respeitando `dailyNewLimit` descontado por revisões de novos no dia civil local) e prioriza novos pela próxima ficha do plano ativo e histórico de séries sem alterar `dueEpochMs`. As rotas `Academy`, `AcademyStudy` e `AcademySettings` integram-se sem adicionar uma nova aba à navegação inferior de 4 abas, com atalho no topo do `CatalogScreen` e card compacto condicional em `TodayScreen` (apenas quando `academyDueCount > 0`).
- **Conteúdos curados offline (`data/local/Academy*SeedData.kt`):** `AcademyTerminologySeedData` (20 termos essenciais de musculação em pt-BR), `AcademyAccessoryGuideSeedData` (12 guias de finalidade e uso seguro associados sem duplicação aos itens existentes de `equipment` nas categorias `FREE_WEIGHT`, `BODYWEIGHT` e `OTHER`, reutilizando foto própria via `CatalogImageResolver.resolveEquipment` ou fallback textual) e `AcademyAnatomySeedData` (todos os 11 valores de `MuscleGroup` em modo textual com exemplos reais do catálogo e ponto de extensão `optionalAssetKey` integrado ao `CatalogAssetRegistry` para SVGs licenciados futuros).

### Android Health Connect (Sono, Passos & Hidratação)
- **Integração somente leitura (`core/health`, `feature/health`):** utiliza `androidx.health.connect:connect-client:1.1.0` com `READ_SLEEP`, `READ_STEPS`, `READ_HYDRATION` e `READ_HEALTH_DATA_HISTORY` (opcional), além de `HealthConnectPrivacyRationaleActivity` compatível com Android 13 e 14+.
- **Normalização, sync e importador Samsung Health:** `HealthSleepNormalizer` atribui sessões ao dia civil de acordar e mescla estágios via união de intervalos; `AndroidHealthConnectGateway` agrega passos e hidratação com `LocalDateTime` em `aggregateGroupByPeriod`; `HealthSyncManager` desacopla backfill inicial (`healthConnectInitialBackfillCompleted`) do throttle de 15 min, não trava throttle em sync vazia sem métricas locais, isola falhas por domínio (`Empty`/`PartialSuccess`/`Success`/`Error`), preserva colunas não autorizadas ou com falha e expõe diagnóstico técnico em memória sem PII. `SamsungHealthCsvParser` e `SamsungHealthImportManager` importam `.zip`, pasta (`DocumentsContract`) ou CSV individual (`water_intake`, `sleep`+`sleep_stage`, `step_daily_trend`) com idempotência por `datauuid`, seleção padrão apenas para domínios ausentes no HC e proteções contra Zip Slip/Zip Bomb.
- **Persistência, cruzamentos e Debug Tools:** `DailyHealthMetricEntity` (`daily_health_metrics`, incluindo colunas extras anuláveis de qualidade do sono, gasto calórico/atividade e FC mínima/média diária), `HydrationEntryEntity` (`hydration_entries` com precedência `IMPORTED_SAMSUNG_HEALTH > MANUAL_DAILY_TOTAL > MANUAL_LOG > HEALTH_CONNECT`, Room `version = 24`, `MIGRATION_22_23` e `MIGRATION_23_24`) e `BackupPayload` (`schemaVersion = 24`, mantendo `healthConnectLastSyncEpochMs` e `healthConnectInitialBackfillCompleted` fora do backup). `HealthInsightsCalculator` calcula os 6 cruzamentos educativos (incluindo Gasto estimado × Tendência de peso), `HydrationFreshness` (alerta de defasagem `>= 3` dias) e anexa notas contextuais ao `DietAdherenceAndReviewCalculator` sem afetar XP/streak na v1. O simulador de 28 dias (`DebugHealthSimulator`) e diagnósticos ficam isolados em `app/src/debug/`.
- **Contrato completo e guia Samsung Health / Galaxy Fit 3:** [`HEALTH_CONNECT.md`](HEALTH_CONNECT.md).

---

## 4. Builds e Identidade

| Build Type | `applicationId` | Nome na Launcher | R8 / Shrink |
| :--- | :--- | :--- | :--- |
| `debug` | `com.gymslut.app.debug` | `Gym Slut (Debug)` | Desativado |
| `release` | `com.gymslut.app` | `Gym Slut` | Ativado (`isMinifyEnabled = true`, `isShrinkResources = true`) |

O `namespace` permanece `com.gymslut.app` em ambos os builds, permitindo coexistência de `debug` e `release` no mesmo dispositivo sem alterar pacotes Kotlin ou regras de ProGuard. Os utilitários de simulação e diagnóstico de mídia (`DebugMediaSimulator`, métricas de mídia em `DebugDiagnosticsRepository` e vitrine em `DebugUiShowcaseScreen`) ficam isolados em `app/src/debug/`.

---

## 5. Estratégia de Testes e Qualidade

- **Testes unitários e de integração local:** JUnit 4, `kotlinx-coroutines-test` e **Robolectric** (`@Config(sdk = [35])`) testando DAOs/Room em memória, repositórios, ViewModels, `BackupManager`, `RestTimerController`, notificações e DataStore.
- **Orientações EXIF:** `CatalogMediaStorageTest.applyExifOrientation_handlesAllOrientations` usa `@GraphicsMode(GraphicsMode.Mode.NATIVE)` no método para conferir dimensões e pixels após a transformação real do bitmap. No PR #150, as asserções de pixels falharam no modo padrão; habilitar gráficos nativos na classe inteira fez os testes de importação JPEG e redimensionamento falharem. Mantenha o modo nativo restrito ao teste de orientação.
- **Cobertura de código (Kover):** plugin JetBrains Kover configurado em `app/build.gradle.kts` com gate global de `85%` para linhas. O pacote `com.gymslut.app.debugtools` fica excluído da métrica, assim como classes geradas pelo Android/Hilt/Room/Compose e bindings Android específicos como `MainActivity`, `GymSlutApplication`, `RestTimerForegroundService` e `AndroidKeyStoreKeyProvider`. Um verificador sobre o XML gerado pelo Kover também exige cobertura mínima de `90%` em `com.gymslut.app.core.*` e `com.gymslut.app.data.*`; ele é executado junto com `koverVerifyDebug` para que o CI aplique ambos os limites. O verificador conta os contadores `LINE` das classes nos pacotes-alvo e falha se o relatório estiver ausente, inválido ou não contiver nenhuma linha-alvo. Para inspecionar manualmente um relatório já gerado, execute `python3 scripts/verify_kover_core_data.py app/build/reports/kover/reportDebug.xml`.
- **Lint e R8:** `lintDebug` e `assembleRelease` (com R8) rodam em todo PR para detectar regressões de recursos, regras de ProGuard e compatibilidade.
- **Localização PT-BR/EN:** recursos em `res/values/` e `res/values-en/`, catálogos traduzidos sem migração Room nem mudança em `BackupPayload`, e enforcement automático via `lintDebug` + `verifyLocalization`. Ver [`LOCALIZATION.md`](LOCALIZATION.md).
- **Android CI (`.github/workflows/android-ci.yml`):** testes/Kover/Roborazzi, lint/APK debug e R8 rodam em jobs paralelos; o job `build-and-test` é o gate canônico e só passa quando os três terminam com `success`. Roborazzi filtra `*ScreenshotTest` após a suíte completa para evitar repetir os testes não visuais. O empacotamento de release continua condicional a mudanças relevantes em PRs. Apenas `tests-and-coverage` no push à `main` grava o cache Gradle; PRs e os outros jobs paralelos usam cache read-only para evitar gravações concorrentes. Os relatórios de falha são publicados com nomes de artefato distintos por job, e o APK debug de PR permanece em `android-debug-apk`.
- **Heap do APK debug na CI:** o job `lint-and-debug-apk` usa `-Dorg.gradle.jvmargs="-Xmx3584m -Dfile.encoding=UTF-8"` somente no runner. O limite de 2048 MiB de `gradle.properties` causou `OutOfMemoryError: Java heap space` no compressor ZIP de `:app:packageDebug` em duas execuções do PR #234; o limite local é mantido para poupar memória do notebook.
