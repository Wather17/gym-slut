# Gamificação v2 — Especificação Técnica e Funcional

Este documento é a referência canônica da **Gamificação v2** do **Gym Slut**, entregue em três etapas:

- **Core (#261):** `com.gymslut.app.core.gamification` + ProGuard.
- **UI (#262):** `com.gymslut.app.feature.gamification` + card discreto em `Hoje`.
- **Debug Tools & Documentação (#263):** preset `GAMIFICATION_CONSISTENCY_SHOWCASE`, resumo diagnóstico e este guia.

---

## 1. Princípios e Invariantes

- **100% derivada e determinística:** nenhuma nova tabela Room e nenhuma migração. Todo XP, nível, patente, streak, semana consistente e conquista é recalculado por `GamificationEngine.calculate(input)` a partir dos registros reais já existentes no backup (`WorkoutSessionEntity`, `MealCheckInEntity`, `BodyWeightEntity`, `WaistMeasurementEntity`, `AcademyReviewLogEntity` e `WeeklyScheduleEntity`).
- **Zero XP bônus por conquista:** conquistas são marcos puros e não somam XP em `totalXp`.
- **Anti-farming:** deduplicação por data civil local e chave natural, com tetos diários explícitos por domínio. Editar registros, dar replay em eventos ou restaurar o mesmo backup produz exatamente o mesmo resultado.
- **Tempo injetável:** `today: LocalDate` e `zoneId: ZoneId` são sempre injetados via `CurrentDateProvider` (compatível com testes determinísticos e Debug Time Travel), sem acesso direto a `LocalDate.now()`.
- **Opt-out discreto:** controlada por `PreferencesRepository.gamificationEnabled` (default `true`, incluída no backup `schemaVersion = 19`). O acesso global fica no pill compacto de nível (`Nv X` / `Lv X`) na `TopBar` das 4 abas principais — oculto durante carregamento inicial ou quando desativado — além do card discreto em `Hoje`. A rota secundária `AppDestination.Gamification` mantém `←` e `⚙` (atalho para `Configurações`).
- **Organização interna em 3 sub-abas (`GamificationTab`):**
  - **Resumo (`OVERVIEW`):** `LevelHeroCard` (nível, patente atual, próxima patente, XP total/hoje e progresso), faixa de 3 métricas rápidas clicáveis (Sequência, Recorde e Conquistas), até 3 `Próximos marcos` (`Ver todas →`) e atalho para `Constância`.
  - **Constância (`CONSISTENCY`):** 4 cards independentes — *Sequência diária*, *Semanas consistentes (Seg–Dom)*, *XP por domínio (hoje vs teto diário)* e *Dias por domínio* (destacando *Dias completos*).
  - **Conquistas (`ACHIEVEMENTS`):** card de progresso total (`X de Y`, percentual e barra), filtros de status/categoria (`GymSlutFilterChip`) e lista agrupada por categoria (ou estado vazio quando o filtro não retornar itens).

---

## 2. Domínios, XP e Tetos Diários (`GamificationDomain`)

| Domínio (`GamificationDomain`) | Rótulo PT-BR | Regra de deduplicação | XP / evento | Teto diário |
| :--- | :--- | :--- | :---: | :---: |
| `WORKOUT` | Treinos | 1 treino concluído (`finishedAtEpochMs != null`) por dia civil local | `50 XP` | `50 XP` |
| `DIET` | Dieta | `(dateEpochDay, mealSlotId)` único (mantendo o mais recente por `(updatedAtEpochMs, id)`) | `10 XP` | `30 XP` |
| `BODY_MEASUREMENT` | Medidas | 1 peso + 1 cintura por dia civil local | `15 XP` | `30 XP` |
| `ACADEMY` | Gym Academy | `requestKey` não vazio e único (ordem por `reviewedAtEpochMs`, `requestKey`) | `5 XP` | `25 XP` |
| **Total diário máximo** | — | — | — | **`135 XP/dia`** |

---

## 3. Curva de Níveis e Patentes (`GamificationLevelCurve` e `GamificationRankTier`)

- **Nível 1** começa em `0 XP`; `MAX_LEVEL = 10_000`.
- **Custo para avançar de `L` para `L + 1`:** `100 + (L - 1) * 50` XP (`N1→N2`: 100, `N2→N3`: 150, `N3→N4`: 200...).
- **Fórmula fechada acumulada (`Long`, busca binária inteira):**

```text
minXpForLevel(L) = 25 * (L - 1) * (L + 2)
```

| Enum (`GamificationRankTier`) | Rótulo PT-BR | Faixa de níveis |
| :--- | :--- | :---: |
| `BEGINNER` | Iniciante | `1..4` |
| `CONSISTENT` | Consistente | `5..9` |
| `DISCIPLINED` | Disciplinado | `10..19` |
| `VETERAN` | Veterano | `20..34` |
| `REFERENCE` | Referência | `35..49` |
| `LEGEND` | Lenda | `50+` |

---

## 4. Regras de Streak, Semanas ISO, Dieta e Dia Completo

### Dias Ativos e Streak Global (`GamificationStreak`)
- `activeDates = workoutDates + dietRegisteredDates + academyStudyDates`.
- **`BODY_MEASUREMENT` fica fora de `activeDates`**, `Semana Ativa` e `Dia Completo`: medidas continuam gerando XP (até `30 XP/dia`) e progredindo conquistas próprias (`1/7/30` dias), evitando incentivar pesagem diária artificial.
- Dias marcados como **descanso** (`workoutTemplateId == null`) no cronograma semanal do plano ativo preservam a sequência sem inflar `activeDaysCount` ou `currentDays`.
- Se `today` ainda não tem registro, a sequência atual permanece aberta até o fim do dia civil local.

### Semanas Consistentes ISO (`WeekFields.ISO`, Seg–Dom)
Cada semana é ancorada na segunda-feira (`date.with(WeekFields.ISO.dayOfWeek(), 1L)`), evitando bugs em viradas de ano ISO (semanas 52/53).

- **Semana de Treino Firme:** semana ISO com `>= 3` dias distintos de treino concluído (`currentFirmWorkoutWeeks`, `bestFirmWorkoutWeeks`, `totalFirmWorkoutWeeks`).
- **Semana Ativa:** semana ISO com `>= 5` dias distintos em `activeDates` (`currentActiveWeeks`, `bestActiveWeeks`, `totalActiveWeeks`).
- **Semana corrente em aberto:** se a semana ISO de `today` ainda não atingiu o limiar, ela não quebra a sequência vinda da semana anterior; ao atingir o limiar, entra imediatamente em `current`, `best` e `total`.

### Dieta: Dias Registrados vs. Dias Aderentes
- Deduplicação por `(dateEpochDay, mealSlotId)` escolhendo o registro com maior `(updatedAtEpochMs, id)`.
- **`dietRegisteredDaysCount`:** dias `<= today` com pelo menos 1 check-in de qualquer status (inclusive `OFF_PLAN`).
- **`dietAdherentDaysCount`:** dias `<= today` com pelo menos 1 check-in onde **nenhum** slot deduplicado possui `status == MealCheckInStatus.OFF_PLAN` (`FOLLOWED_PLAN` e `SWAPPED_OPTION` são aderentes).

### Dia Completo
- **`completeDaysCount`:** interseção `workoutDates ∩ dietRegisteredDates ∩ academyStudyDates` no mesmo dia civil local (`<= today`), **sem exigir medida corporal**.

---

## 5. Catálogo Completo de 35 Conquistas (`GamificationAchievementId`)

As 8 conquistas originais da v1 foram preservadas com seus nomes de enum estáveis.

### Constância (`CONSISTENCY` — 14)

| ID | Título PT-BR | Métrica | Meta |
| :--- | :--- | :--- | :---: |
| `FIRST_WEEK_STREAK` | Semana consistente | `streak.bestDays` | 7 |
| `STREAK_14_DAYS` | Duas semanas seguidas | `streak.bestDays` | 14 |
| `STREAK_30_DAYS` | Mês de constância | `streak.bestDays` | 30 |
| `STREAK_60_DAYS` | Dois meses no ritmo | `streak.bestDays` | 60 |
| `STREAK_100_DAYS` | Centena ativa | `streak.bestDays` | 100 |
| `STREAK_180_DAYS` | Semestre firme | `streak.bestDays` | 180 |
| `STREAK_365_DAYS` | Um ano de constância | `streak.bestDays` | 365 |
| `ACTIVE_DAYS_30` | 30 dias ativos | `streak.activeDaysCount` | 30 |
| `ACTIVE_DAYS_90` | 90 dias ativos | `streak.activeDaysCount` | 90 |
| `ACTIVE_DAYS_180` | 180 dias ativos | `streak.activeDaysCount` | 180 |
| `ACTIVE_DAYS_365` | 365 dias ativos | `streak.activeDaysCount` | 365 |
| `FIRM_WORKOUT_WEEKS_4` | 4 semanas firmes | `totalFirmWorkoutWeeks` | 4 |
| `FIRM_WORKOUT_WEEKS_12` | 12 semanas firmes | `totalFirmWorkoutWeeks` | 12 |
| `ACTIVE_WEEKS_12` | 12 semanas ativas | `totalActiveWeeks` | 12 |

### Treinos (`WORKOUT` — 5)

| ID | Título PT-BR | Métrica | Meta |
| :--- | :--- | :--- | :---: |
| `FIRST_WORKOUT` | Primeiro treino | `workoutDaysCount` | 1 |
| `TEN_WORKOUTS` | Ritmo firme | `workoutDaysCount` | 10 |
| `TWENTY_FIVE_WORKOUTS` | 25 treinos | `workoutDaysCount` | 25 |
| `FIFTY_WORKOUTS` | 50 treinos | `workoutDaysCount` | 50 |
| `HUNDRED_WORKOUTS` | Centurião do treino | `workoutDaysCount` | 100 |

### Dieta (`DIET` — 6)

| ID | Título PT-BR | Métrica | Meta |
| :--- | :--- | :--- | :---: |
| `FIRST_DIET_CHECK_IN` | Primeiro check-in | Check-ins únicos de dieta | 1 |
| `THIRTY_DIET_CHECK_INS` | Constância na dieta | Check-ins únicos de dieta | 30 |
| `DIET_REGISTERED_DAYS_7` | 7 dias de registro | `dietRegisteredDaysCount` | 7 |
| `DIET_REGISTERED_DAYS_30` | 30 dias de registro | `dietRegisteredDaysCount` | 30 |
| `DIET_ADHERENT_DAYS_7` | 7 dias aderentes | `dietAdherentDaysCount` | 7 |
| `DIET_ADHERENT_DAYS_30` | 30 dias aderentes | `dietAdherentDaysCount` | 30 |

### Medidas (`BODY_MEASUREMENT` — 3)

| ID | Título PT-BR | Métrica | Meta |
| :--- | :--- | :--- | :---: |
| `FIRST_BODY_MEASUREMENT` | Primeira medida | Eventos de peso/cintura (1x/dia cada) | 1 |
| `BODY_MEASUREMENT_DAYS_7` | 7 dias medidos | `bodyMeasurementDaysCount` | 7 |
| `BODY_MEASUREMENT_DAYS_30` | 30 dias medidos | `bodyMeasurementDaysCount` | 30 |

### Gym Academy (`ACADEMY` — 4)

| ID | Título PT-BR | Métrica | Meta |
| :--- | :--- | :--- | :---: |
| `TEN_ACADEMY_REVIEWS` | Aprendiz da Academy | Revisões válidas únicas | 10 |
| `FIFTY_ACADEMY_REVIEWS` | Mestre da técnica | Revisões válidas únicas | 50 |
| `TWO_HUNDRED_ACADEMY_REVIEWS` | Erudito do treino | Revisões válidas únicas | 200 |
| `ACADEMY_STUDY_DAYS_14` | 14 dias de estudo | `academyStudyDaysCount` | 14 |

### Dia Completo (`MULTI_DOMAIN` — 3)

| ID | Título PT-BR | Métrica | Meta |
| :--- | :--- | :--- | :---: |
| `COMPLETE_DAY_1` | Primeiro dia completo | `completeDaysCount` | 1 |
| `COMPLETE_DAY_7` | 7 dias completos | `completeDaysCount` | 7 |
| `COMPLETE_DAY_30` | 30 dias completos | `completeDaysCount` | 30 |

### Próximos Marcos (`nextMilestones`)
Lista determinística de até `3` conquistas bloqueadas (`!unlocked`), ordenada por:
1. maior fração de progresso (`currentValue.toDouble() / targetValue`);
2. menor distância restante (`targetValue - currentValue`);
3. ordem de declaração do enum (`id.ordinal`).

---

## 6. Backup, ProGuard e Debug Tools

- **Backup `.zip` / R2 (`schemaVersion = 19`):** apenas a preferência `gamificationEnabled` é persistida em `UserPreferencesBackupDto.gamificationEnabled` (opcional, preservando compatibilidade com backups `v1..v18`). Todo o restante é derivado das tabelas já incluídas no backup.
- **ProGuard (`app/proguard-rules.pro`):** regras `-keepclassmembers enum` mantidas para `GamificationDomain`, `GamificationAchievementId`, `GamificationRankTier` e `GamificationAchievementCategory`.
- **Debug Tools (`app/src/debug/`):**
  - Preset **`DebugMockPreset.GAMIFICATION_CONSISTENCY_SHOWCASE`** (*"Vitrine Gamificação (Constância)"*): gera deterministicamente 45 dias multi-domínio ancorados em `referenceDate` (com dias de descanso, dias `OFF_PLAN`, 1 domingo apenas com medida corporal, >= 4 semanas firmes, >= 30 dias de streak, patente >= `Consistente` e `nextMilestones` populado).
  - **`DebugDataManager.applyPreset(...)`:** repassa todas as coleções do `DatabaseBackupSnapshot` (incluindo dieta e Academy) para `backupDao.replaceAllData(...)`; `factoryReset()` limpa todos os dados e restaura `gamificationEnabled = true`.
  - **Diagnóstico Debug:** `DebugDiagnosticsRepository` e `DebugToolsScreen` exibem e copiam nível, patente, XP total/hoje, streak atual/recorde, semanas firmes e conquistas `desbloqueadas/total`.
  - **Time Travel:** compatível com `DebugCurrentDateProvider` e `DebugCurrentTimeProvider` sem tocar o relógio real do sistema.
