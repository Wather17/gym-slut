---
name: gym-slut-invariants
description: Checklist orientado a gatilhos com os invariantes arquiteturais, contratos implícitos e armadilhas recorrentes do gym-slut. Use ao planejar, refinar issues ou implementar mudanças envolvendo bugs, dados do usuário, backup/R2, Room, seeds, enums/R8, DataStore, coroutines, lembretes, tempo/data, UI/a11y/snapshots, i18n/localização (PT-BR & EN), telemetria de uso ou Debug Tools.
---

# Skill: Invariantes de Desenvolvimento do `gym-slut`

Consulte apenas os gatilhos aplicáveis à tarefa atual. Quando um item **não** se aplicar, registre explicitamente `N/A — <motivo>` na issue ou no PR.

## Matriz de Gatilhos ("Quando mexer em X → verifique Y")

### 1. Bug corrigido → Teste de regressão
- Adicione ou atualize um teste automatizado que **falharia no comportamento antigo** e passa após a correção.
- Quando for impossível automatizar, registre o motivo e o passo manual de verificação na issue/PR.

### 2. Dados do usuário → Backup `.zip`, Cloudflare R2, Auto Backup e Transfers
- Para toda nova `@Entity` Room, coluna, preferência `DataStore` ou arquivo persistido em disco, decida explicitamente: **entra no backup ou fica excluído?**
- Se entrar no backup:
  - Atualize `BackupPayload` (`CURRENT_SCHEMA_VERSION`, em `app/src/main/java/com/gymslut/app/data/model/BackupPayload.kt`) e `BackupDao`.
  - Lembre que `BackupManager` (`app/src/main/java/com/gymslut/app/data/repository/BackupManager.kt`) usa **`ignoreUnknownKeys = false`** e valida versões `1..N-1` (preservando a regra legada `schemaVersion < 7` para reseed de alimentos vazios).
  - Mantenha limites Zip Slip/Zip Bomb, swap reversível de mídia e chamada a `reminderScheduler?.rescheduleAll()` após commit do restore.
  - O Cloudflare R2 reutiliza o mesmo `.zip` — teste round-trip completo.
- Se ficar excluído (ex.: segredos, caches, status local de sync):
  - Registre o motivo na issue/PR.
  - Confira exclusão em `app/src/main/res/xml/backup_rules.xml` e `app/src/main/res/xml/data_extraction_rules.xml` quando for arquivo/`SharedPreferences`.
- Para contratos de import/export separados (`PlanTransferManager` e `MealPlanTransferManager`):
  - Mantenha `isLenient = false`, `MAX_IMPORT_BYTES = 1 MB` e `ignoreUnknownKeys = true`.
  - Em `FoodCatalogMatcher`, priorize `stableKey` exata antes de normalização e trate colisões como `Ambiguous`.

### 3. Room, Transações & Seeds
- Ao alterar schema em `app/src/main/java/com/gymslut/app/data/local/GymSlutDatabase.kt` (`version = 24`), incremente `version`, escreva `Migration(N, N+1)` explícita e cubra migração + integridade referencial em teste.
- Escritas multi-DAO devem usar `DatabaseTransactionRunner` (`app/src/main/java/com/gymslut/app/data/local/DatabaseTransactionRunner.kt`), nunca depender de construtores no-op fora de testes.
- Os dois seeds são independentes e coordenados por `CatalogSeedCoordinator` (`app/src/main/java/com/gymslut/app/data/local/CatalogSeedCoordinator.kt`):
  - `CatalogSeedData.SEED_VERSION` (aparelhos/exercícios)
  - `FoodSeedData.SEED_VERSION` (alimentos)
  - Marque novos itens com `introducedInVersion`, incremente a versão correspondente e garanta `commit()` (não `apply()`) apenas após sucesso da transação.
- *(Gate soft — catálogo visual)* Ao adicionar novos aparelhos ou exercícios em `CatalogSeedData.kt`, avalie incluir ilustração embutida (`defaultImageKey`) seguindo `docs/assets/STYLE_GUIDE.md` (WebP transparente em `drawable-nodpi`, registro estático em `CatalogAssetRegistry.kt`). Não é exigido por teste automático: se não gerar no momento por escopo/quota, mantenha `defaultImageKey = null` e registre o motivo/follow-up no PR.

### 4. Enums, Persistência & R8/ProGuard
- Todo enum persistido em Room (`Converters.kt`), DataStore ou lido via `.valueOf(String)` precisa de `-keepclassmembers enum <fqn> { public static **[] values(); public static ** valueOf(java.lang.String); }` em `app/proguard-rules.pro`.
- Em `app/src/main/java/com/gymslut/app/data/local/Converters.kt`, use `runCatching { ... }.getOrDefault(...)` ou `.getOrNull()` — nunca `.valueOf(raw)` sem fallback.

### 5. DataStore & Segredos (KeyStore / R2)
- Todo `preferencesDataStore(...)` deve incluir `ReplaceFileCorruptionHandler { emptyPreferences() }` e `.catch { if (it is IOException) emit(emptyPreferences()) else throw it }`.
- `R2CredentialsStore` não deve apagar credenciais em erros transitórios de KeyStore (apenas em erros permanentes de criptografia/formato).
- Classes de configuração contendo segredos (ex.: `R2Config`) devem mascarar credenciais em `toString()` e validar esquema/endpoint.

### 6. Coroutines, Cloud & I/O Seguro
- Sempre relance `CancellationException` em blocos `runCatching` ou `catch (t: Throwable)` dentro de funções `suspend` / coroutines. Use `withContext(NonCancellable)` para cleanup crítico de estado.
- Em `CloudBackupManager`, preserve `uploadMutex`, confira `credentialsStore.getConfig() == config` antes de gravar status ou rotacionar backups, e rotacione **somente após** upload bem-sucedido.
- Em parsing externo e mídia (`S3ListXmlParser`, `YouTubeLinkHelper`, `CatalogMediaStorage`), mantenha limites de tamanho, bloqueio de DTD/XXE/path traversal, orientação EXIF, `recycle()` de bitmaps em `finally` e limpeza de arquivos temporários.

### 7. Domínio (Treino, Nutrição, PT-BR e Tempo)
- `ExerciseTrackingType`: ao tocar em prescrições, histórico, quick reply ou importação de planos, cubra os 4 modos via `WorkoutPrescriptionSanitizer.sanitizeForTrackingType(...)`.
- Campos numéricos editáveis: formate `Double` com `BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.', ',')` para não perder precisão ao re-salvar.
- Normalização PT-BR (helpers em `app/src/main/java/com/gymslut/app/data/model/CatalogModels.kt`):
  - Use `normalizePtBrSearch()` para busca/slugs (sem acento).
  - Use `normalizePtBrUniqueKey()` para unicidade (preserva acentos, ignora caixa/espaços em `pt-BR`).
- Tempo e data:
  - Use `ElapsedTimeProvider` para timers monotônicos (`RestTimerController` sob `synchronized(lock)` preservando ownership `(ownerSessionId, ownerExerciseOrderIndex)`).
  - Use `CurrentDateProvider` / `CurrentTimeProvider` para datas e timestamps de negócio (mantendo compatibilidade com testes e Debug Time Travel).

### 8. Notificações, Lembretes, Navegação & WorkManager
- Ao adicionar `@HiltWorker`, mantenha `WorkManagerInitializer` removido em `app/src/main/AndroidManifest.xml` (`tools:node="remove"`) e `Configuration.Provider` com `HiltWorkerFactory` em `GymSlutApplication`.
- Ao adicionar um novo domínio de lembrete, registre o `ReminderEligibilityChecker` correspondente via `@Binds @IntoSet` em `app/src/main/java/com/gymslut/app/di/RepositoryModule.kt` (sem isso `ReminderDispatchWorker` avalia `eligible = false` em silêncio).
- Verifique permissão `POST_NOTIFICATIONS` no momento do disparo (não apenas no agendamento).
- Deep links e intents de notificação devem usar `launchSingleTop` e limpar extras após consumo.
- Estado pendente de Storage Access Framework (SAF: `CreateDocument`/`OpenDocument`) deve ficar no `ViewModel`, não em `remember`.

### 9. Debug Tools (`app/src/debug/...`)
- Ao planejar ou implementar feature, avalie presets, simuladores, resets isolados, diagnósticos e atalhos de time-travel; mantenha tudo isolado da variante `release`.
- Ao adicionar novo store persistido, scheduler ou client de teste/sync, garanta limpeza em `DebugDataManager.factoryReset()` (`app/src/debug/java/com/gymslut/app/debugtools/DebugDataManager.kt`).

### 10. UI, Design System, A11y & Snapshots
- **Obrigatório:** ao planejar, refinar ou implementar qualquer mudança com impacto visual/UI/navegação, leia e aplique a skill **`design-quality-gates`** (`.agents/skills/design-quality-gates/SKILL.md`).
- Respeite `ColorContrastTest`, `scripts/verify_design_system.py` e `docs/DESIGN_SYSTEM.md`: paleta **Cold Monochrome + Razor Pink** (Dark) / **Cold Porcelain + Razor Pink** (Light), proibidos `#C8FF3D`, `#8A3FFC` e `#FF0A78`, e uso de `GeistSansFontFamily` / `GymSlutTheme.numericTypography` (`tnum`) em números/timers/cargas.
- Revise semântica TalkBack (`contentDescription`, `heading()`, labels sem duplicação) e alvos `≥ 48.dp`.
- Atualize snapshots Roborazzi (`./gradlew recordRoborazziDebug`) apenas quando houver mudança visual intencional.

### 11. Build, CI, Kover & Docs
- A cobertura Kover tem dois níveis: **85%** global (`koverVerifyDebug`) e **90%** para `com.gymslut.app.core.*` e `com.gymslut.app.data.*` (`scripts/verify_kover_core_data.py`).
- Scripts Python invocados pelo Gradle devem usar `python3 -B` para não gerar `__pycache__`.
- Preserve separação estrita `Gym Slut` (`com.gymslut.app`) vs `Gym Slut (Debug)` (`com.gymslut.app.debug`) e keystores distintas.
- Atualize `docs/ARCHITECTURE.md` e `docs/REMINDERS.md` sempre que versões de Room, `BackupPayload`, seeds ou contratos mudarem (seguindo a skill `project-docs`).

### 12. Arquitetura de Informação & Jornada do Usuário (Features Novas)
- Toda nova feature visível deve nascer acoplada a **uma das 4 seções lógicas** do menu inferior (ou `Configurações` no `⚙` da `TopBar`) — nunca como tela solta, card órfão ou nova aba fixa sem revisão explícita:
  - **`Hoje`** (*"O que eu faço agora?"*): ação imediata do dia e resumos curtos clicáveis (não hospedar cadastros, listas completas ou configurações).
  - **`Treino`** (*"Meus treinos e biblioteca"*): planos, fichas, editor, biblioteca de exercícios/aparelhos (antigo Catálogo) e Gym Academy.
  - **`Dieta`** (*"Minha alimentação"*): planos alimentares, lista de compras, orçamento e catálogo de alimentos.
  - **`Progresso`** (*"Estou evoluindo?"*): histórico de sessões, PRs, medidas corporais, saúde e gamificação.
  - **`Configurações`** (`TopBar`): tema, preferências, lembretes, backup/R2, privacidade e acesso Debug.
- Antes de implementar uma feature nova (ou liberar `status:ready`), cumpra o gate pré-implementação da skill **`design-quality-gates`** definindo explicitamente na issue/PR: **(1)** em qual seção lógica ela mora, **(2)** como o usuário chega até ela a partir do fluxo principal, e **(3)** qual é a saída/retorno esperado (evitando acúmulo de funcionalidades desconexas).

### 13. Localização (PT-BR & EN) & Proibição de Strings Hardcoded
- O app **não usa strings visíveis hardcoded** em Compose ou notificações: sempre adicione/atualize chaves simultaneamente em `app/src/main/res/values/` (PT-BR, padrão) e `app/src/main/res/values-en/` (EN), seguindo `docs/LOCALIZATION.md`.
- Em Compose use `stringResource(R.string.*)` / `pluralStringResource(R.plurals.*)`; em Services, BroadcastReceivers, Workers e Notificações (compatibilidade API 26–32) use `AppLocaleHelper.localizedContext(context).getString(...)`.
- Mantenha placeholders posicionais (`%1$s`, `%2$d`) idênticos nos dois idiomas, use `<plurals>` para quantidades (`one`/`other` em `values-en/`) e **não** concatene fragmentos traduzidos.
- Ao remover um texto da UI, remova as chaves órfãs em **ambos** os arquivos (`values/` e `values-en/`).
- Novos itens de seed/catálogo/enums exibidos ao usuário devem manter cobertura nos helpers de localização (`CatalogLocalization`, `FoodLocalization`, `AcademyLocalization`, `EnumLocalization`) e busca bilíngue sem alterar dados persistidos no Room.
- Exceções genuinamente não traduzíveis usam `// i18n-ignore: <motivo curto>` apenas na linha específica (nunca desabilitar lint globalmente).
- Valide localmente com `./gradlew verifyLocalization` (ou `python3 -B scripts/verify_localization.py`) e `LocalizationCompletenessTest` — ambos fazem parte do gate de CI (`lintDebug` também barra `MissingTranslation`, `ExtraTranslation`, `StringFormatInvalid`, `StringFormatMatches`, `ImpliedQuantity` e `HardcodedText`).

### 14. Telemetria de Uso (`UsageTelemetry`)
- Ao planejar, refinar ou implementar qualquer nova feature, tela, sub-aba ou sub-recurso relevante ao usuário, avalie explicitamente se ela está coberta pela telemetria local (`app/src/main/java/com/gymslut/app/core/telemetry/UsageTelemetry.kt`). Se não precisar de evento novo (ex.: refactor interno sem interação nova), registre `N/A — <motivo>` na issue ou no PR.
- Quando adicionar um novo evento em `UsageEventType`:
  - Registre os metadados correspondentes em `UsageTelemetryCatalog` (`featureGroup`, `kind`, `trackedSinceIsoDate` em formato ISO `YYYY-MM-DD`, e `isHighFrequencyDeduplicated` quando aplicável), incrementando `CATALOG_VERSION` quando fizer sentido para análises comparativas.
  - Mantenha o invariante **zero payload pessoal**: persista apenas o `storageKey` allowlisted + timestamp UTC em milissegundos (nunca texto digitado, cargas, repetições, valores de saúde, RIR ou IDs de registros).
  - Para ações de alta frequência (ex.: concluir séries, marcar itens de compra, alternar filtros), aplique **dedupe em memória por sessão ou dia** para evitar inflar `usage_events`.
  - Mantenha defaults `NoOpUsageTelemetry` em construtores secundários de ViewModels usados por testes e cubra o novo evento com teste unitário no catálogo e no ponto instrumentado.
  - Preserve a compatibilidade com `BackupPayloadValidator` (`app/src/main/java/com/gymslut/app/data/repository/BackupPayloadValidator.kt`): ao remover uma feature, **não** apague imediatamente um `storageKey` histórico sem decidir compatibilidade com backups antigos (prefira manter ou deprecar no catálogo para não quebrar restore).
  - Lembre que `-keepclassmembers enum com.gymslut.app.core.telemetry.UsageEventType` já está registrado em `app/proguard-rules.pro`.

