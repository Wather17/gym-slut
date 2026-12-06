---
name: workout-plan-builder
description: Cria novos planos de treino ou revisa/evolui fichas exportadas em JSON do Gym Slut usando metodologia segura de treinamento e o contrato PlanTransferPayload v1 alinhado ao catálogo real do app.
---

# Workout Plan Builder

## 1. Quando Usar e Aviso de Responsabilidade

Use esta skill quando o usuário pedir para:

- montar um novo plano de treino personalizado para o Gym Slut;
- adaptar sua ficha atual por frequência semanal, tempo ou restrições;
- revisar, equilibrar ou evoluir um plano exportado em JSON do aplicativo.

> **Aviso de responsabilidade:** esta skill auxilia na estruturação e organização de treinos recreativos e educacionais. Ela **não substitui** avaliação médica ou orientação de profissional de Educação Física em caso de dor, lesão, patologia ou condição clínica pré-existente.

## 2. Entrevista Rápida Antes de Prescrever

Antes de gerar o JSON, colete apenas o que o usuário ainda não informou (em perguntas curtas e diretas):

1. **Objetivo principal:** adaptação iniciante, hipertrofia, força ou condicionamento.
2. **Nível de experiência:** iniciante, intermediário ou avançado.
3. **Frequência semanal e tempo por sessão:** quantos dias na semana e quantos minutos por treino.
4. **Restrições ou preferências:** desconfortos articulares, aparelhos indisponíveis ou foco muscular.
5. **Catálogo ou plano atual:** se possui exercícios customizados (lista do botão **Prompt para IA**) ou um JSON exportado em `PlanDetailScreen`.

## 3. Metodologia de Criação e Revisão de Treinos

### Escolha de Divisão por Frequência Semanal

- **2–3 dias/semana:** `Full Body` ou `ABC`, garantindo recuperação ≥ 48h para os mesmos grupos musculares.
- **4 dias/semana:** `Upper / Lower` ou `AB 2x`.
- **5–6 dias/semana:** `Push / Pull / Legs` ou `ABCDE`, evitando sobreposição excessiva de ombro anterior e lombar em dias seguidos.

### Volume Semanal Seguro por Nível

- **Iniciante:** ~8–12 séries semanais por grupo muscular grande e ~6–8 séries para grupos pequenos, priorizando técnica e constância.
- **Intermediário/Avançado:** ~12–16+ séries semanais por grupo grande, evitando "junk volume" (muitas séries com baixa qualidade no mesmo treino) e sessões excessivamente longas.

### Ordem e Equilíbrio Biomecânico

1. **Compostos / multiarticulares** no início da sessão.
2. **Máquinas guiadas e acessórios** no meio.
3. **Isoladores, panturrilha e core** ao final.
4. Manter equilíbrio entre **empurrar e puxar** (peito/ombro anterior vs costas/posterior de ombro) e entre **cadeia anterior e posterior** de pernas (quadríceps vs posteriores/glúteos).

### Prescrição Coerente (`sets`, `reps`, `restSeconds`)

- **Compostos pesados:** `6–10` reps, descanso `90–120s`.
- **Multiarticulares em máquina ou halter:** `8–12` reps, descanso `60–90s`.
- **Isoladores, panturrilha e core:** `12–15+` reps, descanso `45–60s`.

### Revisão de Plano Exportado

Quando o usuário colar o JSON exportado de `PlanDetailScreen`:

1. Analise volume semanal por músculo, redundâncias no mesmo treino e equilíbrio empurrar/puxar e anterior/posterior.
2. Preserve os exercícios e preferências que já funcionam bem para o usuário.
3. Entregue um novo bloco ` ```json ... ``` ` pronto para importação aditiva no app.

## 4. Contrato Técnico (`PlanTransferPayload` v1) e Catálogo Real

- **Nunca invente nomes de exercícios ou aparelhos.** Antes de escrever o JSON:
  1. Use a lista enviada pelo usuário via **Prompt para IA**, **ou**
  2. Leia `app/src/main/java/com/gymslut/app/data/local/CatalogSeedData.kt` diretamente no repositório.
- O JSON deve ser válido para `PlanTransferPayload` (`schemaVersion = 1`):
  - `schemaVersion`: `1`
  - `planName`: string não vazia
  - `workouts`: lista com ≥ 1 treino, cada um com `name` único (normalizado) e `exercises` com ≥ 1 item
  - `exercises[]`: `name` (não vazio), `equipmentName` (opcional, recomendado para desambiguar), `sets` (≥ 1), `reps` (≥ 1), `restSeconds` (≥ 0, padrão `60`)
  - `weeklySchedule`: mapa opcional com chaves `MON`, `TUE`, `WED`, `THU`, `FRI`, `SAT`, `SUN` (ou `SEG`..`DOM` / `"1"`..`"7"`) apontando exatamente para um `workouts[].name`, ou `null`/omitido para descanso.

### Exemplo Mínimo Válido (`PlanTransferPayload` v1)

```json
{
  "schemaVersion": 1,
  "planName": "ABC Iniciante — Equilibrado",
  "workouts": [
    {
      "name": "Treino A — Empurrar",
      "exercises": [
        { "name": "Supino Máquina", "equipmentName": "Supino Máquina", "sets": 3, "reps": 10, "restSeconds": 90 },
        { "name": "Desenvolvimento com Halteres", "equipmentName": "Halteres", "sets": 3, "reps": 10, "restSeconds": 75 },
        { "name": "Tríceps Corda na Polia", "equipmentName": "Polia Alta", "sets": 3, "reps": 12, "restSeconds": 60 }
      ]
    },
    {
      "name": "Treino B — Puxar",
      "exercises": [
        { "name": "Puxada Frontal Aberta", "equipmentName": "Polia Alta", "sets": 3, "reps": 10, "restSeconds": 90 },
        { "name": "Remada Baixa Sentada", "equipmentName": "Polia Baixa", "sets": 3, "reps": 10, "restSeconds": 75 },
        { "name": "Rosca Alternada com Halteres", "equipmentName": "Halteres", "sets": 3, "reps": 12, "restSeconds": 60 }
      ]
    },
    {
      "name": "Treino C — Pernas",
      "exercises": [
        { "name": "Leg Press 45°", "equipmentName": "Leg Press 45°", "sets": 3, "reps": 10, "restSeconds": 90 },
        { "name": "Mesa Flexora", "equipmentName": "Mesa Flexora", "sets": 3, "reps": 12, "restSeconds": 60 },
        { "name": "Panturrilha em Pé na Máquina", "equipmentName": "Panturrilha em Pé", "sets": 3, "reps": 15, "restSeconds": 45 }
      ]
    }
  ],
  "weeklySchedule": {
    "MON": "Treino A — Empurrar",
    "WED": "Treino B — Puxar",
    "FRI": "Treino C — Pernas"
  }
}
```

## 5. Checklist de Autoverificação Antes de Responder

- [ ] Todos os `name` e `equipmentName` existem exatamente no catálogo real do usuário ou em `CatalogSeedData.kt`.
- [ ] `schemaVersion` é `1`, `sets >= 1`, `reps >= 1`, `restSeconds >= 0`.
- [ ] Todos os valores não nulos de `weeklySchedule` correspondem exatamente a `workouts[].name`.
- [ ] Volume semanal e descansos estão coerentes com o nível e restrições informados.
