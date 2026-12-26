# Documentação — Gym Slut

Mapa rápido dos guias, contratos técnicos, assets e licenças mantidos em `docs/`.

---

## Usuário

| Documento | Descrição |
| :--- | :--- |
| [USER_GUIDE.md](USER_GUIDE.md) | Guia prático de uso do app no dia a dia (treinos, dieta, medidas, Saúde e gamificação). |
| [HEALTH_CONNECT.md](HEALTH_CONNECT.md) | Configuração com Galaxy Fit 3 / Samsung Health / Health Connect, privacidade, os 6 cruzamentos e simulador Debug. |

---

## Desenvolvimento e Arquitetura

| Documento | Descrição |
| :--- | :--- |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Arquitetura offline-first, pacotes, Room `v23`, seeds versionados, backup `.zip` `v23` e estratégia de testes. |
| [DESIGN_SYSTEM.md](DESIGN_SYSTEM.md) | Tokens **Cold Monochrome + Razor Pink**, tipografia Geist, componentes e guarda anti-M3. |
| [GAMIFICATION.md](GAMIFICATION.md) | Especificação técnica do motor determinístico v2, XP, níveis, patentes, semanas ISO e 35 conquistas. |
| [LOCALIZATION.md](LOCALIZATION.md) | Guia de localização PT-BR/EN, busca bilíngue e verificações estáticas na CI. |

---

## Contratos

| Documento | Descrição |
| :--- | :--- |
| [MEAL_PLAN_JSON_CONTRACT.md](MEAL_PLAN_JSON_CONTRACT.md) | Contrato JSON portável (`MealPlanTransferPayload` v1) para importar/exportar planos alimentares. |
| [REMINDERS.md](REMINDERS.md) | Contrato de recorrência local dos lembretes, fuso horário e `ReminderEligibilityChecker`. |

---

## Operação e Release

| Documento | Descrição |
| :--- | :--- |
| [RELEASE.md](RELEASE.md) | Separação Release vs Debug de distribuição, assinatura, GitHub Secrets, tags SemVer e SHA-256. |

---

## Assets, Planejamento e Histórico

| Documento / Arquivo | Descrição |
| :--- | :--- |
| [assets/STYLE_GUIDE.md](assets/STYLE_GUIDE.md) | Guia de estilo e orçamento das ilustrações embutidas do catálogo (`drawable-nodpi/`). |
| [brand/gymslut-mark.svg](brand/gymslut-mark.svg) | Marca vetorial oficial do Gym Slut. |
| [brand/gymslut-wordmark-dark.svg](brand/gymslut-wordmark-dark.svg) | Wordmark vetorial para fundo escuro. |
| [brand/gymslut-wordmark-light.svg](brand/gymslut-wordmark-light.svg) | Wordmark vetorial para fundo claro. |
| [REDESIGN_PLAN.md](REDESIGN_PLAN.md) | *Planejamento:* plano de jornadas do redesign visual e inventário Penpot. |
| [SPEC.md](SPEC.md) | *Histórico (MVP v1):* especificação original de produto; consulte [ARCHITECTURE.md](ARCHITECTURE.md) para versões vigentes. |

---

## Licenças e Proveniência

| Arquivo | Descrição |
| :--- | :--- |
| [licenses/AI_GENERATED_ASSETS.md](licenses/AI_GENERATED_ASSETS.md) | Proveniência técnica e cuidados aplicáveis às ilustrações geradas por IA em `drawable-nodpi/`. |
| [licenses/FSRS_KOTLIN_MIT.txt](licenses/FSRS_KOTLIN_MIT.txt) | Aviso legal MIT do port FSRS-6 (`core/academy/fsrs`). |
| [licenses/GEIST_OFL.txt](licenses/GEIST_OFL.txt) | Licença SIL Open Font License (OFL) da fonte Geist. |
