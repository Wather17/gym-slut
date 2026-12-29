# Especificação Técnica e de Produto — Gym Slut (MVP v1)

> **Documento Histórico (MVP v1):** esta especificação preserva o escopo e as decisões iniciais da v1. Os números de versão citados no corpo deste arquivo são apenas snapshots históricos; para a arquitetura vigente (**Room v23**, **Backup `.zip` v23**, 4 modos de tracking, Cloudflare R2 opcional e timer monotônico via `SystemClock.elapsedRealtime()`), consulte [docs/ARCHITECTURE.md](ARCHITECTURE.md).

> **Evolução de Dieta:** além do cardápio semanal (ISO `1..7`), totais por dia e resumo de hoje, a versão atual oferece perfil metabólico, metas nutricionais independentes por plano, check-ins por refeição e leitura educativa de aderência (7/14/28 dias) com tendências de peso e cintura. A reavaliação é passiva: nunca altera metas, porções ou cronograma. Planos legados sem dias atribuídos preservam a frequência semanal manual. Consulte o [Guia do Usuário](USER_GUIDE.md), [Arquitetura](ARCHITECTURE.md) e o [contrato JSON de planos alimentares](MEAL_PLAN_JSON_CONTRACT.md).

## 1. Visão Geral e Objetivos do MVP v1

**Gym Slut** é um aplicativo Android offline-first em Português (PT-BR) voltado para planejamento de treinos de musculação, controle de cronograma semanal, execução rápida na academia e histórico objetivo de cargas.

### Objetivos do MVP v1
1. **Catálogo de aparelhos e exercícios**: banco local pré-populado em PT-BR com aparelhos/equipamentos e exercícios vinculados, permitindo busca, filtros e CRUD completo de itens customizados.
2. **Planos de treino e fichas**: suporte a múltiplos planos salvos com exatamente 1 plano ativo por vez, contendo treinos (A, B, C...) e prescrição minimalista por exercício.
3. **Cronograma semanal com prévia**: associação fixa de dias da semana (`Seg`–`Dom`) a um treino do plano ativo ou `Descanso`; a faixa da tela **Hoje** permite pré-visualizar qualquer dia sem iniciar acidentalmente e mantém a opção de escolher outro treino para compensações.
4. **Execução ágil na academia**: registro de carga (`kg`) e repetições reais série a série, pré-preenchidos com os valores da sessão concluída mais recente daquele exercício, além de timer de descanso automático por exercício com vibração, notificação e controles rápidos.
5. **Histórico de sessões, cargas e medidas corporais**: listagem cronológica de sessões concluídas, detalhe da sessão, histórico de cargas por exercício usando snapshots imutáveis e acompanhamento de **Peso corporal** (`kg`) e **Cintura** (`cm`) com média móvel de 7 dias em gráfico `Canvas`.
6. **Persistência offline e backup portátil**: armazenamento 100% local em Room/SQLite com exportação e restauração atômica em arquivo JSON versionado (`schemaVersion = 4`, retrocompatível com `v1`, `v2` e `v3`) e seleção de tema (`Escuro` padrão, `Claro`, `Sistema`).

### Não-Escopo explícito do MVP v1
- Login, cadastro de conta, servidor ou sincronização em nuvem (Firebase/Supabase/API remota).
- Estimativa de 1RM, badges de recorde pessoal (PR) ou gráficos de carga por exercício (apenas o hub offline de medidas corporais — peso em `kg` e cintura em `cm` — conta com gráfico próprio de tendência de 7 dias).
- Tipos avançados de série na prescrição da ficha (aquecimento, drop-set, bi-set, falha) ou notas técnicas na prescrição.
- Cronograma por ciclo rotativo (`A -> B -> C` independente do dia da semana) na v1.
- Integrações com Samsung Health, wearables, Health Connect ou importação de terceiros.

---

## 2. Decisões de Produto

- **Identidade e Idioma**: nome do app `Gym Slut`, `applicationId = "com.gymslut.app"`, pacote raiz `com.gymslut.app`, interface 100% em PT-BR.
- **Prescrição e dupla progressão**: cada exercício define `targetSets`, `targetReps` (alvo/teto de reps), `restSeconds` e, opcionalmente, `targetRepsMin` para uma faixa inclusiva `mínimo–teto`. Ao iniciar uma sessão, o app avalia as séries prescritas da última sessão concluída: ao atingir o teto em todas, sugere progressão de carga e inicia no piso da faixa; caso contrário, mantém a carga anterior e orienta continuar buscando o teto. A sugestão é reversível por exercício nas séries ainda não concluídas. Durante a execução, cada série registra os valores reais e permite adicionar ou remover séries extras sem deixar que séries extras influenciem a decisão de progressão das séries prescritas.
- **Calibração de progressão**: decisões usam apenas séries de trabalho concluídas. RIR alto não acelera o avanço; RIR zero em qualquer série de trabalho, desconforto, descanso real excessivo e mudanças grandes na ordem do exercício exigem consolidação ou mantêm o trabalho. O descanso real desconta 45 segundos estimados de execução antes da comparação com o descanso prescrito. A consolidação exige sessões limpas com a mesma carga (tolerância de 0,01 kg); uma pausa de 14 dias reinicia a sequência. Se a pessoa escolher **Manter anterior**, a próxima sessão fica em cooldown e apresenta consolidação nos valores anteriores. O cooldown vive nas preferências locais, é removido quando o exercício progride em outra sessão, quando seus dados são restaurados de backup ou quando a pessoa limpa os dados locais.
- **Múltiplos Planos com 1 Ativo**: o usuário pode manter várias divisões salvas (ex.: `ABC`, `Upper/Lower`) e alternar o plano ativo em transação atômica sem perder as fichas antigas.
- **Cronograma Seg–Dom + Prévia na Tela Hoje**: cada plano mapeia os 7 dias da semana (`1 = Segunda` a `7 = Domingo` segundo ISO-8601) para um `WorkoutTemplate` ou `Descanso` (`null`). Na tela **Hoje**, o dia atual vem selecionado; tocar em outro dia mostra a ficha, exercícios e prescrições ou o descanso em modo somente leitura. **Voltar para hoje** e a seleção do dia atual retomam o fluxo normal de início. A seção **Escolher outro treino** permanece disponível.
- **Sugestão da Última Sessão**: ao iniciar um treino, cada série recebe como sugestão `weightKg` e `reps` do último registro concluído daquele `exerciseId` (ou `0.0 kg` e `targetReps` quando não houver histórico prévio).
- **Timer de Descanso Automático**: ao marcar uma série como concluída (e `restSeconds > 0`), o timer inicia automaticamente com o tempo do exercício, usa timestamp alvo em relógio de parede (mantendo contagem precisa se o app for para segundo plano), oferece controles `-15s`, `+15s`, pausar/retomar e pular, e dispara vibração + notificação ao zerar.
- **Imutabilidade do Histórico**: `workout_sessions` e `session_sets` gravam snapshots de nome do treino, nome do exercício e nome do aparelho para que renomeações ou exclusões futuras no catálogo/fichas não corrompam o histórico.

---

## 3. Stack Técnica e Requisitos de Build

- **Linguagem**: Kotlin (JVM 21 / Kotlin Gradle Plugin).
- **UI**: Jetpack Compose com Material 3 (tema escuro como padrão, com opção `Escuro`, `Claro` e `Sistema` via DataStore Preferences), gráficos customizados em Compose `Canvas` (sem dependências externas de gráficos) e Navigation Compose.
- **Arquitetura**: MVVM unidirecional (`StateFlow` de UI + eventos) com camada de repositórios.
- **Injeção de Dependência**: Hilt (`@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`).
- **Persistência Local**: Room + KSP (`GymSlutDatabase`) e DataStore Preferences.
- **Serialização**: `kotlinx.serialization` (`kotlinx-serialization-json`) para backup/restauração em JSON (`schemaVersion = 4`, mantendo restauração retrocompatível de `schemaVersion = 1`, `2` e `3`).
- **Compatibilidade Android**: `minSdk = 26` (Android 8.0+), `compileSdk` / `targetSdk` alinhados ao SDK instalado (`36`/`37` conforme plataforma estável configurada).
- **Tooling CLI**: Gradle Wrapper (`./gradlew`), OpenJDK 21 (`javac 21`) e Android SDK Command Line Tools (`sdkmanager`, `adb`), sem dependência de Android Studio.

---

## 4. Arquitetura e Estrutura de Pacotes (`com.gymslut.app`)

```text
com.gymslut.app
├── GymSlutApplication.kt
├── MainActivity.kt
├── core
│   ├── designsystem        # GymSlutTheme, Color, Typography, componentes comuns
│   ├── navigation          # Rotas tipadas, BottomNavBar (4 abas) e NavHost
│   ├── preferences         # ThemeMode (DARK, LIGHT, SYSTEM) e PreferencesRepository (DataStore)
│   └── notification        # Controle resiliente do treino, timer, repost anti-loop e restauração pós-boot
├── data
│   ├── local
│   │   ├── GymSlutDatabase.kt
│   │   ├── Converters.kt
│   │   ├── CatalogSeedData.kt
│   │   ├── entity/         # 9 Room entities + enums de domínio (MuscleGroup, EquipmentCategory)
│   │   └── dao/            # EquipmentDao, ExerciseDao, PlanDao, ScheduleDao, SessionDao, BodyWeightDao, BackupDao
│   ├── model/              # Modelos de domínio, projeções/relações e BackupPayload
│   └── repository/         # Implementações de repositório + BackupManager
├── di
│   ├── DatabaseModule.kt
│   └── RepositoryModule.kt
└── feature
    ├── today               # Tela Hoje (aba 1)
    ├── plans               # Planos, detalhe do plano, editor de treino e cronograma (aba 2)
    ├── catalog             # Catálogo de aparelhos e exercícios com filtros e CRUD (aba 3)
    ├── workout             # Execução de treino ativo e controller do timer de descanso
    ├── history             # Histórico de sessões, detalhe da sessão e histórico por exercício (aba 4)
    ├── bodyweight          # Registro de peso corporal, gráfico Canvas e tendência de 7 dias
    └── settings            # Configurações de tema e exportar/importar backup JSON
```

---

## 5. Modelo de Dados Room

Todas as entidades ficam em `com.gymslut.app.data.local.entity`.

### Enums persistidos via `Converters`
- `EquipmentCategory`: `MACHINE`, `FREE_WEIGHT`, `CABLE`, `BODYWEIGHT`, `BENCH_RACK`, `OTHER`
- `MuscleGroup`: `CHEST`, `BACK`, `SHOULDERS`, `BICEPS`, `TRICEPS`, `QUADS`, `HAMSTRINGS`, `GLUTES`, `CALVES`, `CORE`, `FULL_BODY`

### Entidades (9 tabelas, `version = 2` com `Migration(1, 2)`)

1. **`equipment`** (`EquipmentEntity`)
   - `id: Long` (PK, autoGenerate)
   - `name: String` (índice `unique = true`)
   - `category: EquipmentCategory`
   - `notes: String` (default `""`)
   - `isCustom: Boolean` (default `false`)

2. **`exercises`** (`ExerciseEntity`)
   - `id: Long` (PK, autoGenerate)
   - `name: String`
   - `primaryMuscle: MuscleGroup`
   - `secondaryMuscle: MuscleGroup?`
   - `equipmentId: Long` (FK -> `equipment.id`, `ON DELETE RESTRICT`, indexado)
   - `notes: String` (default `""`)
   - `isCustom: Boolean` (default `false`)

3. **`training_plans`** (`TrainingPlanEntity`)
   - `id: Long` (PK, autoGenerate)
   - `name: String`
   - `isActive: Boolean` (default `false`)
   - `createdAtEpochMs: Long`
   - *Regra de negócio*: ao ativar um plano, a operação em transação desativa todos os demais e ativa apenas o escolhido.

4. **`workout_templates`** (`WorkoutTemplateEntity`)
   - `id: Long` (PK, autoGenerate)
   - `planId: Long` (FK -> `training_plans.id`, `ON DELETE CASCADE`, indexado)
   - `name: String` (ex.: `"Treino A — Peito e Tríceps"`)
   - `orderIndex: Int`

5. **`workout_exercises`** (`WorkoutExerciseEntity`)
   - `id: Long` (PK, autoGenerate)
   - `workoutTemplateId: Long` (FK -> `workout_templates.id`, `ON DELETE CASCADE`, indexado)
   - `exerciseId: Long` (FK -> `exercises.id`, `ON DELETE RESTRICT`, indexado)
   - `orderIndex: Int`
   - `targetSets: Int` (>= 1)
   - `targetReps: Int` (>= 1)
   - `restSeconds: Int` (>= 0)

6. **`weekly_schedule`** (`WeeklyScheduleEntity`)
   - Chave primária composta: `(planId, dayOfWeek)` (`dayOfWeek` entre `1` e `7`, ISO-8601 Segunda=1 .. Domingo=7)
   - `planId: Long` (FK -> `training_plans.id`, `ON DELETE CASCADE`)
   - `dayOfWeek: Int`
   - `workoutTemplateId: Long?` (FK -> `workout_templates.id`, `ON DELETE SET NULL`, indexado; `null` representa `Descanso`)

7. **`workout_sessions`** (`WorkoutSessionEntity`)
   - `id: Long` (PK, autoGenerate)
   - `planId: Long?` (FK -> `training_plans.id`, `ON DELETE SET NULL`, indexado)
   - `workoutTemplateId: Long?` (FK -> `workout_templates.id`, `ON DELETE SET NULL`, indexado)
   - `workoutNameSnapshot: String`
   - `startedAtEpochMs: Long`
   - `finishedAtEpochMs: Long?` (`null` enquanto a sessão está em andamento)

8. **`session_sets`** (`SessionSetEntity`)
   - `id: Long` (PK, autoGenerate)
   - `sessionId: Long` (FK -> `workout_sessions.id`, `ON DELETE CASCADE`, indexado)
   - `exerciseId: Long?` (FK -> `exercises.id`, `ON DELETE SET NULL`, indexado)
   - `exerciseNameSnapshot: String`
   - `equipmentNameSnapshot: String`
   - `exerciseOrderIndex: Int`
   - `setNumber: Int`
   - `weightKg: Double`
   - `reps: Int`
   - `completed: Boolean`
   - `completedAtEpochMs: Long?`
   - `restSeconds: Int?` (`nullable` para retrocompatibilidade com sessões pré-v3; persistido ao iniciar ou substituir exercício na sessão)

9. **`body_weights`** (`BodyWeightEntity`)
   - `id: Long` (PK, autoGenerate)
   - `weightKg: Double` (> 0)
   - `measuredAtEpochMs: Long` (indexado)

10. **`waist_measurements`** (`WaistMeasurementEntity`)
    - `id: Long` (PK, autoGenerate)
    - `circumferenceCm: Double` (> 0)
    - `measuredAtEpochMs: Long` (indexado)

---

## 6. Navegação e Fluxos de Tela

### Barra de Navegação Inferior (4 abas principais)
1. **`Hoje`** (`TodayScreen`):
   - Cabeçalho com nome do plano ativo e ícone de engrenagem para `Settings`.
   - Faixa clicável de 7 dias (`Seg`–`Dom`) distinguindo o dia atual do dia selecionado; outro dia abre uma prévia somente leitura com ação **Voltar para hoje**.
   - Banner de retomada caso exista uma `WorkoutSession` em andamento (`finishedAtEpochMs == null`).
   - Card principal do dia selecionado: no dia atual exibe treino/descanso e permite iniciar; nos demais dias mostra prévia da ficha e exercícios ou descanso, sem botão para iniciar.
   - Seletor secundário **Escolher outro treino** listando todos os treinos do plano ativo para compensar faltas.
   - Card compacto **Medidas corporais** com acesso direto ao hub de peso e cintura com resumo da última medida/tendência.
   - Estado vazio orientando a criar/ativar um plano quando não houver plano ativo.
2. **`Planos`** (`PlansScreen`):
   - Lista de planos salvos com indicação do plano ativo, ações para criar, renomear, excluir e ativar.
   - `PlanDetailScreen`: gerencia treinos (`WorkoutTemplate`) do plano (criar, renomear, reordenar, excluir) e o cronograma semanal (`Seg`–`Dom` -> treino ou `Descanso`).
   - `WorkoutEditorScreen`: seleciona exercícios do catálogo e configura `targetSets`, `targetReps`, `restSeconds` e ordem na ficha.
3. **`Catálogo`** (`CatalogScreen`):
   - Segmentos **Exercícios** e **Aparelhos**.
   - Busca por texto e filtros por `MuscleGroup` e `Equipment`.
   - CRUD de aparelhos e exercícios customizados com proteção amigável contra exclusão de itens referenciados.
 4. **`Histórico`** (`HistoryScreen`):
    - Atalho **Medidas corporais** no topo abrindo `BodyWeightScreen`.
    - Resumo de treinos da semana ISO (Seg–Dom), comparativo de volume contra a semana anterior, sessões dos últimos 30 dias e sequência de semanas ativas; distribuição de séries concluídas por grupo muscular com janelas de 7/30 dias. Exercícios sem referência atual no catálogo aparecem como **Outros**.
    - Lista reversa cronológica das sessões concluídas (`finishedAtEpochMs != null`) com data, nome do treino, duração, séries concluídas e volume total (`kg`).
    - `SessionDetailScreen`: detalhe completo dos exercícios e séries executadas, delta de volume/séries contra a sessão concluída anterior da mesma ficha e indicação dos exercícios que estabeleceram PR na sessão.
   - `ExerciseHistoryScreen`: histórico de sessões e séries com resumo de volume/total e badge `PR`; apresenta recordes pessoais datados para o modo de rastreamento do exercício e gráfico cronológico `Canvas` com seletor de métrica. Com menos de duas sessões, mantém a lista e explica como preencher a evolução.

### Rotas Secundárias (fora da barra inferior)
- **`BodyWeightScreen` (Hub Medidas Corporais)**: alternância clara entre **Peso (`kg`)** e **Cintura (`cm`)** via seletor segmentado (com suporte opcional à navegação direta `body_weight/{tab}`), registro manual com vírgula ou ponto, seleção manual de data/hora (padrão `CurrentDateProvider.today()` + hora atual), orientação de medição padronizada para peso e cintura, edição e exclusão com confirmação, série diária baseada na 1ª medição cronológica do dia, média móvel de 7 dias (`[D-6 .. D]`, sem preencher lacunas, exibida a partir de 2 dias válidos na janela, limitada à data efetiva de `CurrentDateProvider.today()`), destaque de variação recente/acumulada na série e gráfico compartilhado em Compose `Canvas`. Cada aba também mantém seu lembrete opt-in independente; peso inicia em dias alternados e cintura semanal no dia atual, ambos às 07:30 e desativados. A elegibilidade considera o dia civil local e pode ser suprimida por medição retroativa/editada para hoje; Settings oferece apenas atalho para este hub.
- **`ActiveWorkoutScreen`**: execução do treino ativo (edição inline de `weightKg` e `reps`, marcação de série concluída, adicionar/remover série extra, referência fixa `Ant:` da série correspondente na sessão concluída anterior, deltas positivos e badge de PR calculados somente sobre sessões concluídas, atalho para o histórico do exercício que preserva a sessão ativa na navegação, botão **+ Adicionar exercício** ao final da sessão com configuração de séries/descanso e opção para anexar à ficha original, menu por exercício para **Substituir exercício** via catálogo com busca/filtro ou **Excluir exercício** com proteção do último exercício restante e opção desmarcada por padrão para propagar à ficha original, barra persistente do timer de descanso com `-15s`, `+15s`, pausar/retomar e pular, finalizar ou descartar sessão).
- **`SettingsScreen`**: seleção de tema (`Escuro` padrão, `Claro`, `Sistema`) e exportação/importação de backup JSON via Storage Access Framework (`ACTION_CREATE_DOCUMENT` / `ACTION_OPEN_DOCUMENT`).

---

## 7. Schema de Backup JSON (`schemaVersion = 4`)

Estrutura serializável via `kotlinx.serialization`:

```kotlin
@Serializable
data class BackupPayload(
    val schemaVersion: Int = 4,
    val exportedAtEpochMs: Long,
    val equipment: List<EquipmentBackupDto> = emptyList(),
    val exercises: List<ExerciseBackupDto> = emptyList(),
    val trainingPlans: List<TrainingPlanBackupDto> = emptyList(),
    val workoutTemplates: List<WorkoutTemplateBackupDto> = emptyList(),
    val workoutExercises: List<WorkoutExerciseBackupDto> = emptyList(),
    val weeklySchedule: List<WeeklyScheduleBackupDto> = emptyList(),
    val workoutSessions: List<WorkoutSessionBackupDto> = emptyList(),
    val sessionSets: List<SessionSetBackupDto> = emptyList(),
    val bodyWeights: List<BodyWeightBackupDto> = emptyList(),
    val waistMeasurements: List<WaistMeasurementBackupDto> = emptyList()
)
```

### Regras de Exportação e Restauração
- **Exportação**: lê todas as 10 tabelas em transação de leitura consistente e grava JSON formatado no URI selecionado pelo usuário (`schemaVersion = 4`, incluindo `restSeconds` em `sessionSets` e `waistMeasurements`).
- **Importação**:
  1. Faz parse do JSON e valida `schemaVersion in 1..4` (`schemaVersion = 1` importa `bodyWeights` e `waistMeasurements` vazios; `v1` e `v2` rejeitam `restSeconds` preenchido; `v1..v3` rejeitam `waistMeasurements` preenchido).
  2. Valida integridade referencial antes de tocar no banco (FKs entre exercícios -> aparelhos, templates -> planos, workout_exercises -> templates/exercícios, weekly_schedule -> planos/templates e `dayOfWeek in 1..7`, session_sets -> sessões, pesagens com `weightKg > 0`, medidas de cintura com `circumferenceCm > 0` e `measuredAtEpochMs >= 0`, além de no máximo 1 plano ativo).
  3. Executa substituição atômica em uma única transação Room (`@Transaction`): limpa as tabelas em ordem segura e insere todos os registros do backup.
  4. Se qualquer validação falhar, aborta sem modificar os dados existentes e exibe mensagem de erro clara em PT-BR.

---

## 8. Roadmap do MVP (Backlog no GitHub)

| Ordem | Issue | Título resumido | Prioridade | Dependências |
| :---: | :---: | :--- | :---: | :--- |
| 1 | `#1` | Scaffold inicial do projeto Android (Kotlin, Compose, Room, Hilt) e CI | `critical` | Nenhuma |
| 2 | `#2` | Camada de dados Room, entidades, DAOs e seed inicial do catálogo em PT-BR | `critical` | `#1` |
| 3 | `#3` | Catálogo de aparelhos e exercícios (listagem, filtros e CRUD customizado) | `high` | `#2` |
| 4 | `#4` | Gerenciamento de planos de treino, fichas (treinos A/B/C) e prescrição minimalista | `high` | `#2`, `#3` |
| 5 | `#5` | Cronograma semanal (Seg–Dom) e tela Hoje com liberdade de escolha | `high` | `#4` |
| 6 | `#6` | Execução de treino ativo com sugestão da última carga e registro de séries | `high` | `#5` |
| 7 | `#7` | Timer de descanso automático com vibração, notificação e controles rápidos | `high` | `#6` |
| 8 | `#8` | Histórico de sessões concluídas e últimas cargas por exercício | `medium` | `#6` |
| 9 | `#9` | Configurações (tema claro/escuro/sistema) e backup/restauração em JSON | `medium` | `#2`, `#8` |
