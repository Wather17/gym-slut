# Gym Slut

[![Android CI](https://github.com/Wather17/gym-slut/actions/workflows/android-ci.yml/badge.svg)](https://github.com/Wather17/gym-slut/actions/workflows/android-ci.yml)
[![Latest Release](https://img.shields.io/github/v/release/Wather17/gym-slut?label=release)](https://github.com/Wather17/gym-slut/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

Aplicativo Android **offline-first** em Kotlin e Jetpack Compose para planejamento de divisões de treino, cronograma semanal, catálogo de aparelhos/exercícios, execução na academia com timer de descanso e histórico objetivo de cargas — 100% em PT-BR, sem login e sem anúncios.

---

## Download e Instalação (APK Assinado)

Baixe o APK oficial assinado diretamente na página de releases do GitHub:

- **[Baixar última versão (GitHub Releases)](https://github.com/Wather17/gym-slut/releases/latest)**

> **Atualizações preservam seus dados:**
> - **`gym-slut-<tag>.apk`** (`com.gymslut.app`, **Gym Slut**): release oficial de produção (R8 + shrink), publicada a cada tag SemVer na aba Releases.
> - **`gym-slut-debug-YYYYMMDD-<sha>.apk`** (`com.gymslut.app.debug`, **Gym Slut (Debug)**): APK de verificação manual com assinatura persistente exclusiva e dados isolados, gerado sob demanda via `workflow_dispatch` como artifact (`android-debug-dist-apk`, 30 dias). Consulte [docs/RELEASE.md](docs/RELEASE.md) para entender a separação, os motivos e os comandos `gh run download` / SHA-256.

---

## Funcionalidades

- **Catálogo de Aparelhos e Exercícios (PT-BR)**: banco local pré-populado com **55 aparelhos** e **118 exercícios** (máquinas guiadas, polias, pesos livres, bancos, peso corporal e cardio), busca em tempo real, filtros por grupo muscular/aparelho, fotos locais (Galeria/Câmera), links do YouTube e CRUD completo de itens customizados.
- **Múltiplos Planos e Fichas (JSON v2)**: crie várias divisões (ex.: `ABC`, `Push/Pull/Legs`, `Upper/Lower`), mantenha 1 plano ativo e configure os **4 modos de tracking** (`WEIGHT_REPS`, `BODYWEIGHT_REPS`, `DURATION`, `CARDIO_TIME_DISTANCE`), séries, repetições/duração/distância e tempo de descanso por exercício com reordenação, além de importação/exportação em JSON (`schemaVersion = 2`, compatível com `v1`).
- **Cronograma Semanal + Tela Hoje**: vincule treinos ou dias de descanso de segunda a domingo, mantendo liberdade total para iniciar qualquer outro treino do plano no dia e acesso rápido ao hub de Medidas Corporais.
- **Execução de Treino Ativo**: registro inline adaptado ao modo do exercício com sugestão automática da última sessão concluída compatível, séries extras, substituição/exclusão em sessão e persistência imediata.
- **Timer de Descanso Automático**: inicia ao concluir cada série (`restSeconds > 0`), com `ForegroundService`, vibração, notificação ao finalizar e controles rápidos de `-15s`, `+15s`, pausar/retomar e pular.
- **Histórico Objetivo e Medidas Corporais**: lista de sessões concluídas com detalhes por série, evolução por exercício (preservando snapshots históricos mesmo se um plano for apagado) e hub de **Peso (kg)** e **Cintura (cm)** com média móvel de 7 dias em gráfico `Canvas`.
- **Tema, Backup Portátil (.zip) e Cloudflare R2**: tema escuro padrão (com alternância para claro ou seguir o sistema), exportação/restauração atômica em `.zip` (`schemaVersion = 6`, aceita `.json` legado `v1..v6`) e backup automático opcional em **Cloudflare R2** (via permissões opcionais `INTERNET` / `ACCESS_NETWORK_STATE`).
- **Gamificação Opcional (v2)**: XP determinístico com tetos diários (`135 XP/dia`), patentes de nível, streak com respeito a dias de descanso, semanas ISO (firmes e ativas), constância por domínio e **35 conquistas em 6 categorias** com filtros e próximos marcos — opt-out em Configurações e sem tabelas extras no banco.
- **Saúde via Android Health Connect (opcional)**: leitura 100% local de **Sono** (duração e estágios), **Passos (NEAT)** e **Hidratação**, compatível com **Samsung Health / Galaxy Fit 3**, com gráficos em 7d/14d/28d e 5 cruzamentos educativos com Dieta, Treinos e Peso (sem afetar XP/streak na v1).

---

## Stack Técnica

- **Linguagem**: Kotlin (JVM 21)
- **UI**: Jetpack Compose + Material 3 + Navigation Compose + Adaptive Icon (inclui monocromático Android 13+)
- **Arquitetura**: MVVM + Repositories + Hilt (DI)
- **Persistência**: Room (`version = 7`, 6 migrações, KSP, `exportSchema = true`) + DataStore Preferences + WorkManager (`HiltWorker`)
- **Serialização**: `kotlinx.serialization`
- **Qualidade**: JUnit 4 + Coroutines Test + Robolectric + Roborazzi (snapshots visuais) + JetBrains Kover (gate mínimo de **90%** de cobertura de linhas no CI)
- **Compatibilidade**: Android 8.0+ (`minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`)

---

## Documentação

| Documento | Descrição |
| :--- | :--- |
| [docs/USER_GUIDE.md](docs/USER_GUIDE.md) | Guia prático de uso do aplicativo no dia a dia |
| [docs/DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md) | Identidade visual Industrial Neon, paleta, tipografia Geist, componentes e diretrizes de marca |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Arquitetura implementada, pacotes, Room, seed versionado e estratégia de testes |
| [docs/GAMIFICATION.md](docs/GAMIFICATION.md) | Motor determinístico v2, XP, patentes, semanas ISO, constância por domínio e catálogo das 35 conquistas |
| [docs/HEALTH_CONNECT.md](docs/HEALTH_CONNECT.md) | Integração somente leitura com Android Health Connect (Samsung Health / Galaxy Fit 3), privacidade, cruzamentos e simulador Debug |
| [docs/RELEASE.md](docs/RELEASE.md) | Configuração de keystore, GitHub Secrets, tags SemVer e verificação de APK |
| [docs/SPEC.md](docs/SPEC.md) | Especificação original de produto e requisitos do MVP |

---

## Desenvolvimento Local (CLI sem Android Studio)

### Pré-requisitos
- **JDK 21** (`javac 21`)
- **Android SDK Command Line Tools** com `ANDROID_HOME` configurado (`platform-tools`, `platforms;android-36`, `build-tools;35.0.0`)

### Comandos principais

```bash
# Testes unitários (JUnit + Robolectric)
./gradlew testDebugUnitTest

# Cobertura de código com Kover (gate >= 90%) e relatório HTML
./gradlew koverVerifyDebug koverLogDebug koverHtmlReportDebug

# Snapshots visuais com Roborazzi (obrigatório na CI)
./gradlew verifyRoborazziDebug

# Android Lint
./gradlew lintDebug

# Builds Debug (com.gymslut.app.debug) e Release com R8 (com.gymslut.app)
./gradlew assembleDebug
./gradlew assembleRelease
```

---

## CI/CD e Fluxo de Issues

- **CI** ([android-ci.yml](.github/workflows/android-ci.yml)): executa `testDebugUnitTest`, `koverVerifyDebug`, `verifyRoborazziDebug`, `lintDebug`, `assembleDebug` (artifact efêmero `android-debug-apk`, 7 dias em PRs) e `assembleRelease` (R8) em todo push/PR para `main`.
- **CD de Produção** ([android-release.yml](.github/workflows/android-release.yml)): tags SemVer (`vX.Y.Z` ou `vX.Y.Z-rc.N`) geram apenas o APK Release (`com.gymslut.app`, R8) com a assinatura de produção, validam certificado (`apksigner`) e metadados (`aapt2`), calculam `.sha256` e publicam os 2 assets atomicamente na GitHub Release.
- **Debug de Distribuição sob Demanda** ([android-debug-dist.yml](.github/workflows/android-debug-dist.yml)): disparo manual (`workflow_dispatch`, sem tag) com acesso apenas à keystore `DEBUG_KEYSTORE_*` e versionamento monotônico independente (`epoch_seconds / 60`). Publica o artifact `android-debug-dist-apk` (30 dias) para verificação em fases grandes do projeto via `gh run download`. Veja [docs/RELEASE.md](docs/RELEASE.md).
- **Issues**: o backlog é gerenciado via issues atômicas no GitHub (`1` issue por branch `issue/<numero>-<slug>` e PR para `main`). Para sincronizar o cache local em `./issues/`:

```bash
./scripts/sync-issues.sh
```

---

## Licença

Distribuído sob a licença **MIT**. Consulte [LICENSE](LICENSE) para mais detalhes.
