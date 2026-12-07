---
name: workout-plan-builder
description: Cria novos planos de treino ou revisa/evolui fichas exportadas em JSON do Gym Slut usando metodologia segura de treinamento e o contrato PlanTransferPayload v2 (retrocompatível com v1) alinhado ao catálogo real do app.
---

# Workout Plan Builder

## 1. Quando Usar e Aviso de Responsabilidade

Use esta skill quando o usuário pedir para:

- montar um novo plano de treino personalizado para o Gym Slut (musculação, peso corporal, isometria e cardio);
- adaptar sua ficha atual por frequência semanal, tempo ou restrições;
- revisar, equilibrar ou evoluir um plano exportado em JSON do aplicativo.

> **Aviso de responsabilidade:** esta skill auxilia na estruturação e organização de treinos recreativos e educacionais. Ela **não substitui** avaliação médica ou orientação de profissional de Educação Física em caso de dor, lesão, patologia ou condição clínica pré-existente.

## 2. Entrevista Rápida Antes de Prescrever

Antes de gerar o JSON, colete apenas o que o usuário ainda não informou (em perguntas curtas e diretas):

1. **Objetivo principal:** adaptação iniciante, hipertrofia, força, emagrecimento ou condicionamento.
2. **Nível de experiência:** iniciante, intermediário ou avançado.
3. **Frequência semanal e tempo por sessão:** quantos dias na semana e quantos minutos por treino (incluindo cardio, se desejar).
4. **Restrições ou preferências:** desconfortos articulares, aparelhos indisponíveis ou preferência por treinar com peso corporal.
5. **Catálogo ou plano atual:** se possui exercícios customizados (lista do botão **Prompt para IA**) ou um JSON exportado em `PlanDetailScreen`.

## 3. Metodologia de Criação e Revisão de Treinos

### Escolha de Divisão por Frequência Semanal

- **2–3 dias/semana:** `Full Body` ou `ABC`, garantindo recuperação ≥ 48h para os mesmos grupos musculares.
- **4 dias/semana:** `Upper / Lower` ou `AB 2x`.
- **5–6 dias/semana:** `Push / Pull / Legs` ou `ABCDE`, evitando sobreposição excessiva de ombro anterior e lombar em dias seguidos.

### Volume Semanal Seguro por Nível

- **Iniciante:** ~8–12 séries semanais por grupo muscular grande e ~6–8 séries para grupos pequenos, priorizando técnica e constância.
- **Intermediário/Avançado:** ~12–16+ séries semanais por grupo grande, evitando "junk volume" e sessões excessivamente longas.

### Ordem, Equilíbrio e Tipos de Exercício

1. **Compostos / multiarticulares** no início da sessão.
2. **Máquinas guiadas, halteres e peso corporal** no meio (`WEIGHT_REPS` / `BODYWEIGHT_REPS`).
3. **Isoladores, core/isometria** (`DURATION`, ex.: prancha `30–60s`) ao final da parte de força.
4. **Cardio** (`CARDIO_TIME_DISTANCE`, ex.: esteira `15–30 min`) ao final do treino ou em dias alternados, respeitando `restSeconds: 0`.
5. Manter equilíbrio entre **empurrar e puxar** e entre **cadeia anterior e posterior** de pernas.

### Prescrição Coerente por Modo de Rastreamento

- **`WEIGHT_REPS` / `BODYWEIGHT_REPS`:** usa `sets` (≥ 1), `reps` (≥ 1) e `restSeconds` (`90–120s` compostos pesados, `60–90s` multiarticulares, `45–60s` isoladores/peso corporal).
- **`DURATION` (isometria/tempo):** usa `sets` (≥ 1), `durationSeconds` (≥ 1, ex.: `45`) e `restSeconds` (`45–60s`).
- **`CARDIO_TIME_DISTANCE`:** usa `sets` (`1` por padrão), `durationMinutes` (inteiro ≥ 1, ex.: `20`) ou `durationSeconds`, `distanceKm` opcional (≥ `0.0`, ex.: `2.5`) e `restSeconds: 0`.

### Revisão de Plano Exportado

Quando o usuário colar o JSON exportado de `PlanDetailScreen`:

1. Analise volume semanal por músculo, redundâncias, equilíbrio biomecânico e coerência do cardio/isometria.
2. Preserve os exercícios e preferências que já funcionam bem para o usuário.
3. Entregue um novo bloco ` ```json ... ``` ` pronto para importação aditiva no app.

## 4. Contrato Técnico (`PlanTransferPayload` v2) e Catálogo Real

- **Nunca invente nomes de exercícios ou aparelhos.** Antes de escrever o JSON:
  1. Use a lista enviada pelo usuário via **Prompt para IA**, **ou**
  2. Leia `app/src/main/java/com/gymslut/app/data/local/CatalogSeedData.kt` diretamente no repositório e respeite o `trackingType` de cada exercício.
- O JSON deve ser válido para `PlanTransferPayload` (`schemaVersion = 2`, retrocompatível com `1`):
  - `schemaVersion`: `2`
  - `planName`: string não vazia
  - `workouts`: lista com ≥ 1 treino, cada um com `name` único (normalizado) e `exercises` com ≥ 1 item
  - `exercises[]`: `name` (não vazio), `equipmentName` (opcional, recomendado para desambiguar), `sets` (1..50, padrão `1`), `reps` (obrigatório em `WEIGHT_REPS`/`BODYWEIGHT_REPS`, 1..1000), `durationSeconds` (obrigatório em `DURATION`, 1..86400), `durationMinutes` (inteiro 1..1440) ou `durationSeconds` (obrigatório em `CARDIO_TIME_DISTANCE`), `distanceKm` (opcional em cardio, `0.0`..`1000.0`), `restSeconds` (0..3600, padrão `0` para cardio, `60` para os demais)
  - `weeklySchedule`: mapa opcional com chaves `MON`..`SUN` (ou `SEG`..`DOM` / `"1"`..`"7"`) apontando exatamente para um `workouts[].name`, ou `null`/omitido para descanso.

### Exemplo Mínimo Válido (`PlanTransferPayload` v2 — 4 Modos)

```json
{
  "schemaVersion": 2,
  "planName": "ABC Misto Iniciante — 4 Modos",
  "workouts": [
    {
      "name": "Treino A — Empurrar + Core",
      "exercises": [
        { "name": "Supino Máquina", "equipmentName": "Supino Máquina", "sets": 3, "reps": 10, "restSeconds": 90 },
        { "name": "Flexão de Braço", "equipmentName": "Peso Corporal", "sets": 3, "reps": 15, "restSeconds": 60 },
        { "name": "Prancha Isométrica", "equipmentName": "Peso Corporal", "sets": 3, "durationSeconds": 45, "restSeconds": 45 }
      ]
    },
    {
      "name": "Treino B — Puxar + Cardio",
      "exercises": [
        { "name": "Puxada Frontal Aberta", "equipmentName": "Polia Alta", "sets": 3, "reps": 10, "restSeconds": 90 },
        { "name": "Remada Baixa Sentada", "equipmentName": "Polia Baixa", "sets": 3, "reps": 10, "restSeconds": 75 },
        { "name": "Caminhada / Trote na Esteira", "equipmentName": "Esteira", "sets": 1, "durationMinutes": 20, "distanceKm": 2.5, "restSeconds": 0 }
      ]
    },
    {
      "name": "Treino C — Pernas",
      "exercises": [
        { "name": "Leg Press 45°", "equipmentName": "Leg Press 45°", "sets": 3, "reps": 10, "restSeconds": 90 },
        { "name": "Agachamento Livre (Peso Corporal)", "equipmentName": "Peso Corporal", "sets": 3, "reps": 15, "restSeconds": 60 },
        { "name": "Panturrilha em Pé na Máquina", "equipmentName": "Panturrilha em Pé", "sets": 3, "reps": 15, "restSeconds": 45 }
      ]
    }
  ],
  "weeklySchedule": {
    "MON": "Treino A — Empurrar + Core",
    "WED": "Treino B — Puxar + Cardio",
    "FRI": "Treino C — Pernas"
  }
}
```

## 5. Checklist de Autoverificação Antes de Responder

- [ ] Todos os `name` e `equipmentName` existem exatamente no catálogo real do usuário ou em `CatalogSeedData.kt`.
- [ ] Cada exercício usa os campos compatíveis com seu `ExerciseTrackingType` (`reps`, `durationSeconds`, `durationMinutes`/`distanceKm`).
- [ ] `schemaVersion` é `2`, `sets >= 1`, `restSeconds >= 0`.
- [ ] Todos os valores não nulos de `weeklySchedule` correspondem exatamente a `workouts[].name`.
- [ ] Volume semanal e descansos estão coerentes com o nível e restrições informados.
