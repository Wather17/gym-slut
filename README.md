<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/brand/gymslut-wordmark-dark.svg" />
  <source media="(prefers-color-scheme: light)" srcset="docs/brand/gymslut-wordmark-light.svg" />
  <img src="docs/brand/gymslut-wordmark-dark.svg" alt="Gym Slut" width="260" />
</picture>

<p><strong>Treino, dieta, saúde e aprendizado em um único app Android offline-first.</strong><br/>
Sem login · Sem anúncios · PT-BR &amp; English · 100% no seu aparelho (com backup opcional no seu Cloudflare R2).</p>

<p>
  <a href="https://github.com/Wather17/gym-slut/actions/workflows/android-ci.yml"><img src="https://github.com/Wather17/gym-slut/actions/workflows/android-ci.yml/badge.svg" alt="Android CI" /></a>
  <a href="https://github.com/Wather17/gym-slut/releases/latest"><img src="https://img.shields.io/github/v/release/Wather17/gym-slut?style=flat-square&label=release&color=FF1F7D" alt="Latest Release" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026--36)-0E1116?style=flat-square&logo=android&logoColor=3DDC84" alt="Android 8.0+ (API 26–36)" />
  <img src="https://img.shields.io/badge/Kotlin-2.1.10-0E1116?style=flat-square&logo=kotlin&logoColor=7F52FF" alt="Kotlin 2.1.10" />
  <img src="https://img.shields.io/badge/Room-v23-0E1116?style=flat-square" alt="Room v23" />
  <img src="https://img.shields.io/badge/i18n-PT--BR%20%7C%20EN-0E1116?style=flat-square" alt="Localização PT-BR e EN" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-0E1116?style=flat-square" alt="License MIT" /></a>
</p>

<p>
  <a href="#download-e-instalação">Download</a> ·
  <a href="#capturas">Capturas</a> ·
  <a href="#navegação-em-4-abas">Navegação</a> ·
  <a href="#funcionalidades">Funcionalidades</a> ·
  <a href="#stack-técnica">Stack</a> ·
  <a href="#documentação">Docs</a> ·
  <a href="#desenvolvimento-local">Dev Local</a> ·
  <a href="#cicd-e-fluxo-de-issues">CI/CD</a>
</p>

</div>

---

## Download e Instalação

Escolha a trilha adequada para o seu uso — ambas têm chaves persistentes independentes e podem coexistir lado a lado no mesmo aparelho:

| Trilha | App / Pacote | Canal | Retenção | Finalidade |
| :--- | :--- | :--- | :--- | :--- |
| **Produção (Release Oficial)** | **Gym Slut**<br/>`com.gymslut.app` | **[GitHub Releases](https://github.com/Wather17/gym-slut/releases/latest)**<br/>`gym-slut-<tag>.apk` + `.sha256` | Permanente | Uso diário real (R8 + shrink, assinatura de produção). |
| **Debug de Distribuição** | **Gym Slut (Debug)**<br/>`com.gymslut.app.debug` | **Actions → `android-debug-dist-apk`**<br/>`gym-slut-debug-YYYYMMDD-<sha>.apk` + `.sha256` | 30 dias | Verificação manual sob demanda (`workflow_dispatch`), com Debug Tools, dados isolados e update in-place. |

> **Artifact efêmero de PR:** cada pull request em `main` também publica `android-debug-apk` (7 dias, chave efêmera do runner) para inspeção rápida — ele **não** substitui nem atualiza in-place o Debug de Distribuição. Detalhes, assinaturas e motivos da separação em [docs/RELEASE.md](docs/RELEASE.md).

<details>
<summary><strong>Comandos rápidos: verificar SHA-256 e instalar via ADB</strong></summary>

```bash
# Release oficial (produção) — atualiza preservando dados
sha256sum -c gym-slut-vX.Y.Z.apk.sha256
adb install -r gym-slut-vX.Y.Z.apk

# Debug de distribuição (gerado via workflow_dispatch em main ou branch)
gh run download <run-id> -n android-debug-dist-apk -D ./debug-apk
cd ./debug-apk
sha256sum -c gym-slut-debug-*.apk.sha256
adb install -r gym-slut-debug-*.apk
```

</details>

---

## Capturas

Interface **Cold Monochrome + Razor Pink** (Dark, padrão) e **Cold Porcelain + Razor Pink** (Light), com tipografia **Geist Sans** e **Geist Mono** (`tnum`). *As capturas abaixo se adaptam automaticamente ao tema claro/escuro do GitHub.*

<div align="center">

| Hoje | Treino Ativo | Gym Academy | Saúde |
| :---: | :---: | :---: | :---: |
| <picture><source media="(prefers-color-scheme: dark)" srcset="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.todayScreenDark.png" /><source media="(prefers-color-scheme: light)" srcset="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.todayScreenLight.png" /><img src="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.todayScreenDark.png" alt="Tela Hoje" width="210" /></picture> | <picture><source media="(prefers-color-scheme: dark)" srcset="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.activeWorkoutScreenDark.png" /><source media="(prefers-color-scheme: light)" srcset="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.activeWorkoutScreenLight.png" /><img src="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.activeWorkoutScreenDark.png" alt="Tela Treino Ativo" width="210" /></picture> | <picture><source media="(prefers-color-scheme: dark)" srcset="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.academyDashboardScreenDark.png" /><source media="(prefers-color-scheme: light)" srcset="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.academyDashboardScreenLight.png" /><img src="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.academyDashboardScreenDark.png" alt="Tela Gym Academy" width="210" /></picture> | <picture><source media="(prefers-color-scheme: dark)" srcset="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.healthScreenDark.png" /><source media="(prefers-color-scheme: light)" srcset="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.healthScreenLight.png" /><img src="app/src/test/snapshots/com.gymslut.app.feature.ScreensScreenshotTest.healthScreenDark.png" alt="Tela Saúde" width="210" /></picture> |

<sub>Snapshots reais gerados pela suíte Roborazzi em <code>app/src/test/snapshots/</code>.</sub>

</div>

---

## Navegação em 4 Abas

A barra inferior foi desenhada pela intenção real de uso, com **Configurações** acessíveis no ícone `⚙` do topo:

| Aba | Pergunta central | O que entra |
| :--- | :--- | :--- |
| **Hoje** | *"O que eu faço agora?"* | Treino do dia (ou sessão ativa), resumo de dieta, saúde, revisões devidas da Academy e atalho da sequência. |
| **Treino** | *"Meus treinos e biblioteca"* | Planos, divisões, editor, importação JSON, Biblioteca (aparelhos e exercícios) e **Gym Academy**. |
| **Dieta** | *"Minha alimentação"* | Planos alimentares, compras, orçamento e catálogo de alimentos. |
| **Progresso** | *"Estou evoluindo?"* | Histórico de sessões, PRs, medidas (peso/cintura), saúde (sono/passos/hidratação) e nível (XP/conquistas). |

---

## Funcionalidades

### Treino, Planos & Biblioteca
- **Catálogo local pré-populado:** **55 aparelhos** e **118 exercícios** com busca bilíngue (PT-BR e EN), filtros por grupo muscular/aparelho, fotos offline (Galeria/Câmera), links do YouTube e CRUD completo para itens customizados.
- **Múltiplos planos e fichas (`JSON v2`):** crie divisões (`ABC`, `PPL`, `Upper/Lower`), mantenha 1 plano ativo, defina o cronograma semanal (Seg–Dom) e importe/exporte fichas em JSON (`schemaVersion = 2`, retrocompatível com `v1`) — com **Prompt para IA** integrado.
- **4 modos de execução:** `WEIGHT_REPS`, `BODYWEIGHT_REPS`, `DURATION` e `CARDIO_TIME_DISTANCE`, com dupla progressão, referência `Ant:` inline, detecção de PRs, séries extras e substituição/adição/exclusão durante a sessão.
- **Timer e notificação contínua:** descanso automático com `ForegroundService`, vibração e ações rápidas (`-15s`, `+15s`, pausar/retomar, pular) além de controle e resposta rápida da série direto na barra de notificações.

### Dieta, Orçamento & Compras
- **Planos alimentares e metas (`JSON v1`):** cardápio semanal (ISO `1..7`), perfil metabólico, metas independentes por plano, check-ins por refeição (`Segui`, `Troquei`, `Fora`) e aderência/reavaliação educativa (7/14/28d) sem alterações punitivas ou automáticas.
- **Catálogo, orçamento e compras:** **25 alimentos** de referência (editáveis, inspirados em TACO/TBCA), controle de preços, lista de compras integrada e exportação/importação via `MealPlanTransferPayload` (`schemaVersion = 1`).

### Progresso, Saúde & Gamificação
- **Histórico e medidas corporais:** sessões concluídas com snapshots preservados, evolução por exercício e hub de **Peso (kg)** e **Cintura (cm)** com tendência de 7 dias em gráfico `Canvas` e histórico recolhível por mês.
- **Android Health Connect + Samsung Health:** leitura 100% local de **Sono** (duração, estágios, escore/eficiência), **Passos (NEAT)**, **Hidratação**, calorias e FC diária em 7d/14d/28d, com cruzamentos educativos e **importador seletivo de `.zip`/pasta/`.csv` do Samsung Health**.
- **Gamificação opcional (v2):** XP determinístico derivado dos dados reais (teto de `135 XP/dia`), níveis e patentes, streak com respeito a dias de descanso, semanas ISO e **35 conquistas em 6 categorias** — opt-out em Configurações e sem tabelas extras no banco.

### Gym Academy (FSRS)
- **Estudo por repetição espaçada offline:** motor **FSRS** sobre seu próprio catálogo de aparelhos, exercícios e grupos musculares, complementado por seeds de **12 guias de acessórios**, **11 itens de anatomia** e **20 termos**.
- **Priorização inteligente e metas diárias:** prioriza itens dos próximos treinos, permite configurar retenção desejada e limite de novos cartões, e oferece lembrete diário opcional.

### Experiência, Privacidade & Idiomas
- **Localização PT-BR e English (`en`):** segue o idioma do sistema por padrão ou permite troca em **Configurações → Idioma** (sincronizado com per-app language no Android 13+), com busca bilíngue no catálogo mesmo sem alterar o banco.
- **Lembretes locais independentes:** `ONCE`, `DAILY`, `WEEKLY_DAYS` e `EVERY_N_DAYS` com snooze e supressão automática ao registrar hoje (peso, cintura e revisões da Academy).
- **Backup portátil (`.zip` / `.json`) e Cloudflare R2:** exportação/restauração atômica (`schemaVersion = 23`, compatível com backups legados `v1..v23`) incluindo fotos e preferências, além de sincronização automática opcional no seu próprio bucket R2 (único uso de `INTERNET` no app).

---

## Stack Técnica

| Camada | Tecnologia |
| :--- | :--- |
| **Linguagem & Toolchain** | Kotlin `2.1.10` · JVM `21` · AGP `8.9.2` · KSP `2.1.10-1.0.31` |
| **UI & Design System** | Jetpack Compose (BOM `2025.04.01`) · Navigation Compose `2.8.9` · Foundation wrappers + Material 3 bridge · Adaptive Icon + Monochrome |
| **Arquitetura & DI** | MVVM + Repositories · Hilt `2.56.1` · WorkManager `2.10.0` (`HiltWorker`) |
| **Persistência & Dados** | Room `2.7.1` (**`version = 23`**, 22 migrações, `exportSchema = true`) · DataStore Preferences `1.1.4` · `kotlinx.serialization` `1.8.0` |
| **Saúde & Compatibilidade** | Android Health Connect `1.1.0` · Android 8.0+ (`minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`) |
| **Qualidade & Gates** | JUnit `4.13.2` · Robolectric `4.14.1` · Roborazzi `1.46.1` · Kover `0.9.1` (**≥ 85%** global · **≥ 90%** `core/`+`data/`) · Lint + `verifyLocalization` |

---

## Documentação

Para o mapa completo da documentação (incluindo assets de marca e licenças em `docs/licenses/`), veja [docs/README.md](docs/README.md).

| Documento | Conteúdo |
| :--- | :--- |
| [docs/USER_GUIDE.md](docs/USER_GUIDE.md) | Guia prático de uso do app no dia a dia |
| [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md) | Tokens **Cold Monochrome + Razor Pink**, tipografia Geist, componentes e guarda anti-M3 |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Arquitetura implementada, pacotes, Room, seeds versionados e estratégia de testes |
| [docs/LOCALIZATION.md](docs/LOCALIZATION.md) | Localização PT-BR/EN, busca bilíngue e verificações estáticas na CI |
| [docs/GAMIFICATION.md](docs/GAMIFICATION.md) | Motor determinístico v2, XP, patentes, semanas ISO e catálogo das 35 conquistas |
| [docs/HEALTH_CONNECT.md](docs/HEALTH_CONNECT.md) | Health Connect, privacidade, importador Samsung Health, cruzamentos e simulador Debug |
| [docs/MEAL_PLAN_JSON_CONTRACT.md](docs/MEAL_PLAN_JSON_CONTRACT.md) | Contrato JSON de planos alimentares (`MealPlanTransferPayload` v1) |
| [docs/REMINDERS.md](docs/REMINDERS.md) | Contrato técnico dos lembretes locais e `ReminderEligibilityChecker` |
| [docs/RELEASE.md](docs/RELEASE.md) | Desacoplamento Release vs Debug, keystores, GitHub Secrets, tags SemVer e verificação SHA-256 |
| [docs/assets/STYLE_GUIDE.md](docs/assets/STYLE_GUIDE.md) | Guia de estilo para ilustrações embutidas do catálogo (`drawable-nodpi/`) |
| [docs/REDESIGN_PLAN.md](docs/REDESIGN_PLAN.md) | *Planejamento:* plano de jornadas do redesign e inventário Penpot |
| [docs/SPEC.md](docs/SPEC.md) | *Histórico (MVP v1):* especificação original de produto |

---

## Desenvolvimento Local

### Pré-requisitos
- **JDK 21** (`javac 21`)
- **Android SDK Command Line Tools** com `ANDROID_HOME` configurado (`platform-tools`, `platforms;android-36`, `build-tools;35.0.0`)

### Comandos principais

```bash
# Testes unitários (JUnit + Robolectric)
./gradlew testDebugUnitTest

# Cobertura Kover (gates: >= 85% global e >= 90% em core/ + data/)
./gradlew koverVerifyDebug koverLogDebug koverHtmlReportDebug

# Snapshots visuais Roborazzi
./gradlew verifyRoborazziDebug

# Paridade de traduções PT-BR / EN e strings hardcoded
./gradlew verifyLocalization

# Android Lint
./gradlew lintDebug

# Builds Debug (com.gymslut.app.debug) e Release com R8 (com.gymslut.app)
./gradlew assembleDebug
./gradlew assembleRelease
```

<details>
<summary><strong>Scripts auxiliares (empacotamento de release e backlog)</strong></summary>

```bash
# Validação local do empacotamento, versões e assinaturas isoladas
bash scripts/test-release-packaging.sh

# Sincroniza cache local de issues em ./issues/
./scripts/sync-issues.sh
```

</details>

---

## CI/CD e Fluxo de Issues

| Workflow | Gatilho | Responsabilidade |
| :--- | :--- | :--- |
| **[android-ci.yml](.github/workflows/android-ci.yml)** | Push / PR em `main` | Jobs `tests-and-coverage` (JUnit, Kover, Roborazzi), `lint-and-debug-apk` (`verifyLocalization`, `lintDebug`, `assembleDebug` → artifact efêmero 7d em PRs) e `release-r8-check` (`assembleRelease` + `test-release-packaging.sh` condicional), agregados no gate **`build-and-test`**. |
| **[android-release.yml](.github/workflows/android-release.yml)** | Tag SemVer `vX.Y.Z*` | Resolve versão monotônica, roda testes/snapshots/lint, assina apenas `com.gymslut.app` (R8) com `KEYSTORE_*`, valida `apksigner`/`aapt2` e publica `.apk` + `.sha256` atomicamente em **GitHub Releases**. |
| **[android-debug-dist.yml](.github/workflows/android-debug-dist.yml)** | Manual (`workflow_dispatch`) | Usa apenas `DEBUG_KEYSTORE_*`, calcula `versionCode` independente (`epoch_seconds / 60`), valida `apksigner`/`aapt2` e publica o artifact **`android-debug-dist-apk`** (30 dias). |

O backlog é executado com issues atômicas no GitHub (`1` issue por branch `issue/<numero>-<slug>` e PR para `main`).

---

## Licença e Créditos

Distribuído sob a licença **MIT** — consulte [LICENSE](LICENSE).

<sub>Tipografia <strong>Geist Sans / Geist Mono</strong> sob licença SIL OFL 1.1 (<a href="docs/licenses/GEIST_OFL.txt">GEIST_OFL.txt</a>) · Motor de repetição espaçada baseado em <strong>FSRS</strong> (<a href="docs/licenses/FSRS_KOTLIN_MIT.txt">FSRS_KOTLIN_MIT.txt</a>).</sub>
