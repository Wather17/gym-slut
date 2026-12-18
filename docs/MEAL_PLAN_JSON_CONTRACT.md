# Contrato JSON de Planos Alimentares (`MealPlanTransferPayload` v1)

Este documento define o contrato JSON portável utilizado pelo **Gym Slut** para importar e exportar planos alimentares na aba **Dieta → Planos**. O botão **Prompt para IA** também gera uma instrução com este contrato e o catálogo local compacto.

## 1. Política de Versionamento e Compatibilidade

- **Versão atual:** `schemaVersion = 1` (`MealPlanTransferPayload.CURRENT_SCHEMA_VERSION`).
- **Independência:** o schema de importação alimentar é totalmente desacoplado da versão do banco Room, do `BackupPayload` e do `PlanTransferPayload` (planos de treino).
- **Validação estrita de versão:** `schemaVersion` é obrigatório e a v1 aceita exclusivamente `schemaVersion == 1`. Versão ausente, `<= 0` ou `> 1` falha na análise antes de qualquer gravação.
- **Formato e limites:**
  - Aceita JSON puro ou bloco cercado por markdown (```` ```json ... ``` ````).
  - Limite máximo de entrada: **1 MB** (`1.048.576` bytes UTF-8).
  - Chaves desconhecidas são ignoradas (`ignoreUnknownKeys = true`), mantendo parsing estrito (`isLenient = false`).
- **Metas por plano:** os quatro campos nutricionais são opcionais e independentes; JSONs v1 antigos que não os incluem continuam importáveis como planos sem metas.

---

## 2. Estrutura do Payload (`schemaVersion = 1`)

### Raiz
| Campo | Tipo | Obrigatório | Descrição |
| --- | --- | --- | --- |
| `schemaVersion` | `Int` | Sim | Deve ser `1`. |
| `plan` | `MealPlanTransferPlanDto` | Sim | Definição do plano, refeições, combinações e itens. |
| `foods` | `List<MealPlanTransferFoodDto>` | Não | Catálogo embutido opcional para alimentos que ainda não existem no dispositivo. |

### `plan`
| Campo | Tipo | Obrigatório | Descrição |
| --- | --- | --- | --- |
| `name` | `String` | Sim | Nome não vazio do plano alimentar (editável na prévia). |
| `notes` | `String?` | Não | Observações gerais do plano. |
| `meals` | `List<MealPlanTransferMealDto>` | Sim | Ao menos 1 refeição. |
| `targetKcal` | `Double?` | Não | Meta diária de energia (`>= 0`), preservada na exportação/importação. |
| `targetProteinGrams` | `Double?` | Não | Meta diária de proteína em gramas (`>= 0`). |
| `targetCarbsGrams` | `Double?` | Não | Meta diária de carboidratos em gramas (`>= 0`). |
| `targetFatGrams` | `Double?` | Não | Meta diária de gordura em gramas (`>= 0`). |

### `meals[]`
| Campo | Tipo | Obrigatório | Descrição |
| --- | --- | --- | --- |
| `mealType` | `MealType` | Sim | `BREAKFAST`, `LUNCH`, `DINNER` ou `SNACK`. |
| `label` | `String` | Sim | Rótulo visível da refeição (ex.: `"Café da manhã"`). |
| `options[]` | `List<MealPlanTransferOptionDto>` | Sim | Ao menos 1 combinação. |

### `options[]`
| Campo | Tipo | Obrigatório | Descrição |
| --- | --- | --- | --- |
| `name` | `String` | Sim | Nome da combinação. |
| `occurrencesPerWeek` | `Int` | Não | Frequência semanal entre `0` e `21` (padrão `0`). |
| `prepTimeMinutes` | `Int?` | Não | Tempo estimado em minutos (`>= 0`). |
| `practicalityLevel` | `MealPracticality?` | Não | `QUICK`, `MODERATE` ou `ELABORATE`. |
| `yieldServings` | `Double?` | Não | Rendimento em porções (`> 0`). |
| `notes` | `String?` | Não | Notas de preparo/substituição. |
| `assignedDays` | `List<Int>?` | Não | Dias ISO `1..7` (segunda a domingo) nos quais a opção está escalada. Em um mesmo slot, não pode haver colisão entre opções. Se qualquer opção do slot enviar o campo, a grade semanal desse slot é criada e a frequência de cada opção passa a ser a quantidade de dias atribuídos; opções sem o campo ficam com zero nesse slot. Se omitido em todas, a frequência manual é preservada como em JSONs v1 anteriores. |
| `items[]` | `List<MealPlanTransferItemDto>` | Sim | Ao menos 1 item com `quantity > 0`. |

### `items[]`
| Campo | Tipo | Obrigatório | Descrição |
| --- | --- | --- | --- |
| `foodKey` | `String?` | Não | `stableKey` portátil (ex.: `"arroz"`, `"frango"`, `"ovo"`, `"tapioca"`, `"banana"`). |
| `foodName` | `String` | Sim | Nome do alimento. |
| `foodVariant` | `String?` | Não | Variante opcional (ex.: `"Integral"`). |
| `quantity` | `Double` | Sim | Quantidade (`> 0`). |
| `unit` | `FoodUnit` | Sim | `GRAM`, `MILLILITER` ou `UNIT`. |
| `prepState` | `FoodPrepState` | Sim | `RAW` ou `PREPARED`. |

### `foods[]` (Opcional)
Permite enviar definições nutricionais completas para alimentos que ainda não existem no catálogo local. Na prévia, eles aparecem como **Novo alimento a cadastrar** (pré-selecionados, com opção de vincular a um alimento local ou ignorar):

| Campo | Tipo | Obrigatório | Descrição |
| --- | --- | --- | --- |
| `stableKey` | `String?` | Não | Chave portátil sugerida. |
| `name` | `String` | Sim | Nome do alimento. |
| `variant` | `String?` | Não | Variante opcional. |
| `category` | `FoodCategory` | Não | `PROTEIN`, `CARB`, `FRUIT`, `VEGETABLE`, `DAIRY`, `REGIONAL`, `BEVERAGE` ou `OTHER` (padrão `OTHER`). |
| `referenceQuantity` | `Double` | Sim | Quantidade base (`> 0`). |
| `referenceUnit` | `FoodUnit` | Sim | `GRAM`, `MILLILITER` ou `UNIT`. |
| `referencePrepState` | `FoodPrepState` | Sim | `RAW` ou `PREPARED`. |
| `kcal`, `proteinGrams`, `carbsGrams`, `fatGrams` | `Double` | Sim | Valores nutricionais (`>= 0`). |
| `gramsPerUnit`, `gramsPerMl`, `preparedPerRawFactor` | `Double?` | Não | Fatores de conversão (`> 0`). |
| `notes` | `String?` | Não | Observações do alimento. |

Ao exportar um plano, o app inclui em `foods[]` a definição completa de cada alimento referenciado pelas combinações. Isso permite restaurar o plano em outro dispositivo mesmo quando o alimento ainda não existe no catálogo local.

---

Exemplo de escala semanal no slot de café da manhã:

```json
{
  "name": "Ovos com fruta",
  "occurrencesPerWeek": 7,
  "assignedDays": [1, 2, 3, 4, 5, 6, 7],
  "items": [
    { "foodKey": "ovo", "foodName": "Ovo", "quantity": 2, "unit": "UNIT", "prepState": "PREPARED" }
  ]
}
```

`assignedDays` é opcional para manter compatibilidade retroativa da v1; valores fora de `1..7` e dias atribuídos a mais de uma opção da mesma refeição são rejeitados antes de salvar.

As metas são aceitas apenas como números finitos maiores ou iguais a zero. O botão **Prompt para IA** lista o catálogo local agrupado por categoria com `stableKey`, porção de referência, macros e preço da embalagem quando cadastrado; ele também inclui o perfil metabólico e as metas do plano ativo, quando disponíveis. O exemplo compacto dentro do prompt usa um alimento novo em `foods[]`; nas respostas, prefira `foodKey` para itens que já existem no catálogo.

## 3. Resolução Determinística (`FoodCatalogMatcher`)

Cada item de `items[]` é resolvido na seguinte ordem:
1. **`foodKey` (`stableKey`)**: se informado e existir localmente, reutiliza o alimento local intacto sem duplicar nem sobrescrever dados.
2. **Par normalizado `(foodName, foodVariant)`** (case-insensitive e sem acentos em PT-BR):
   - Se `foodVariant` for informado: busca correspondência exata normalizada de nome + variante.
   - Se `foodVariant` for omitido: 1 correspondência local → vincula automaticamente; `> 1` correspondências → marca como **Ambíguo** para escolha manual na prévia.
3. **Sem correspondência local**: procura definição correspondente em `foods[]` (`Missing(embeddedFood)`). Se ausente em `foods[]`, exige vinculação manual ou exclusão (`Ignorar`) na prévia antes de confirmar.

---

## 4. Exemplo Completo (Alimentos Base + Novo Alimento)

```json
{
  "schemaVersion": 1,
  "plan": {
    "name": "Plano Base Real",
    "notes": "Combina alimentos do catálogo base e um alimento novo em foods[].",
    "meals": [
      {
        "mealType": "BREAKFAST",
        "label": "Café da manhã",
        "options": [
          {
            "name": "Tapioca com ovos e banana",
            "occurrencesPerWeek": 7,
            "prepTimeMinutes": 10,
            "practicalityLevel": "QUICK",
            "items": [
              { "foodKey": "tapioca", "foodName": "Tapioca", "quantity": 60, "unit": "GRAM", "prepState": "RAW" },
              { "foodKey": "ovo", "foodName": "Ovo", "quantity": 3, "unit": "UNIT", "prepState": "PREPARED" },
              { "foodKey": "banana", "foodName": "Banana", "quantity": 1, "unit": "UNIT", "prepState": "RAW" }
            ]
          }
        ]
      },
      {
        "mealType": "LUNCH",
        "label": "Almoço",
        "options": [
          {
            "name": "Frango com arroz",
            "occurrencesPerWeek": 7,
            "prepTimeMinutes": 20,
            "practicalityLevel": "MODERATE",
            "items": [
              { "foodKey": "frango", "foodName": "Frango", "quantity": 150, "unit": "GRAM", "prepState": "PREPARED" },
              { "foodKey": "arroz", "foodName": "Arroz", "quantity": 180, "unit": "GRAM", "prepState": "PREPARED" }
            ]
          }
        ]
      },
      {
        "mealType": "SNACK",
        "label": "Lanche pós-treino",
        "options": [
          {
            "name": "Shake proteico",
            "occurrencesPerWeek": 5,
            "items": [
              { "foodName": "Whey Protein Isolado", "quantity": 30, "unit": "GRAM", "prepState": "RAW" }
            ]
          }
        ]
      }
    ]
  },
  "foods": [
    {
      "stableKey": "whey_protein_isolado",
      "name": "Whey Protein Isolado",
      "category": "PROTEIN",
      "referenceQuantity": 30,
      "referenceUnit": "GRAM",
      "referencePrepState": "RAW",
      "kcal": 116,
      "proteinGrams": 27,
      "carbsGrams": 1.2,
      "fatGrams": 0.3
    }
  ]
}
```
