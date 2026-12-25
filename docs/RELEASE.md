# Guia de Release, Debug de Distribuição e Assinatura — Gym Slut

Este guia descreve a separação entre os fluxos de publicação e verificação do **Gym Slut**, como configurar as assinaturas Android, os motivos arquiteturais de cada trilha e os comandos prontos para gerar, baixar e instalar cada variante.

---

## 1. Mapa das 3 Variantes / Saídas de APK

A partir do desacoplamento, o repositório possui **3 saídas distintas**, cada uma com finalidade, chave e canal próprios:

| Variante | Workflow / Gatilho | Canal e Retenção | `applicationId` | Nome no Launcher | Assinatura | Finalidade Principal |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Produção (Release Oficial)** | [android-release.yml](../.github/workflows/android-release.yml)<br>Tag SemVer `vX.Y.Z*` | **GitHub Releases** (`/releases/latest`, permanente)<br>`gym-slut-<tag>.apk` + `.sha256` | `com.gymslut.app` | **Gym Slut** | Keystore persistente de produção (`KEYSTORE_*`) | Uso diário real do usuário (R8 + shrink, não debuggable). |
| **Debug de Distribuição (Sob Demanda)** | [android-debug-dist.yml](../.github/workflows/android-debug-dist.yml)<br>Manual (`workflow_dispatch`, sem tag) | **Actions → Artifact** `android-debug-dist-apk` (30 dias)<br>`gym-slut-debug-YYYYMMDD-<sha>.apk` + `.sha256` | `com.gymslut.app.debug` | **Gym Slut (Debug)** | Keystore persistente exclusiva (`DEBUG_KEYSTORE_*`) | Verificação pontual de fases grandes do projeto por agentes ou pelo usuário, lado a lado com dados isolados, com ferramentas de Debug e update in-place contínuo. |
| **Debug Efêmero de PR (CI)** | [android-ci.yml](../.github/workflows/android-ci.yml)<br>Automático em PRs para `main` | **Actions → Artifact** `android-debug-apk` (7 dias)<br>`app-debug.apk` | `com.gymslut.app.debug` | **Gym Slut (Debug)** | Chave debug efêmera do runner (sem secrets) | Inspeção rápida de um PR sem exigir secrets. **Não** atualiza in-place o Debug de Distribuição (assinatura diferente). |

### Por que separamos a Release oficial do Debug de distribuição?

1. **Performance da CI de release:** antes do corte, `assembleDebug` e `assembleRelease` rodavam juntos no mesmo comando Gradle. Mesmo em paralelo, o Debug fechava em ~1m45s–2m50s disputando CPU/RAM com `kspReleaseKotlin` e `compileReleaseKotlin` antes do R8 (estimativa de **~1,5–2,5 min / ~15%–20%** a mais por release).
2. **Menor privilégio de segurança:** o workflow de produção acessa **apenas** os 4 secrets `KEYSTORE_*`; o workflow manual de Debug acessa **apenas** os 4 secrets `DEBUG_KEYSTORE_*` e usa `permissions: contents: read` (sem permissão para criar tags ou Releases).
3. **Uso real e zero poluição no repositório:** o APK Debug raramente é usado no dia a dia — serve principalmente para agentes/testes validarem fases grandes no dispositivo. Como o disparo é manual (`workflow_dispatch`) e a saída vai para **Artifact** (em vez de GitHub Release), não há poluição de tags `debug-*` nem risco de confundir a aba *Releases*.
4. **Ciclos de vida independentes:** às vezes a validação é feita direto na versão oficial; quando precisar da versão Debug (Debug Tools, presets, dados isolados), basta disparar o workflow no commit/branch desejado sem cortar uma release de produção.

> **Regra de segurança:** **nunca** use a keystore de produção para assinar um APK `debuggable`. Em `verify-and-package-debug.sh`, o fingerprint do APK é validado contra a keystore exclusiva de Debug (e pode opcionalmente rejeitar um fingerprint proibido via `FORBID_CERT_SHA256`).

---

## 2. Gerar as Keystores (configuração única)

> **Importante:** guarde ambos os arquivos `.jks` e suas senhas em cofre seguro / backup offline. Perder a chave de produção ou a chave debug impede upgrades in-place da respectiva variante sem desinstalar. **Nunca faça commit de keystores no Git.**

### 2.1 Keystore de Produção (Release)

```bash
mkdir -p ~/keystores
keytool -genkeypair -v \
  -keystore ~/keystores/gym-slut-release.jks \
  -alias gym-slut \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

Para conferir o fingerprint SHA-256 do certificado de produção já publicado:

```bash
keytool -list -v -keystore ~/keystores/gym-slut-release.jks -alias gym-slut | grep SHA256
```

### 2.2 Keystore Exclusiva de Distribuição Debug

Crie uma segunda keystore **independente** exclusiva para os APKs Debug gerados por `android-debug-dist.yml`:

```bash
keytool -genkeypair -v \
  -keystore ~/keystores/gym-slut-debug.jks \
  -alias gym-slut-debug \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

---

## 3. Configurar os GitHub Secrets (isolados por workflow)

Os 8 secrets continuam existindo no repositório, mas agora são **isolados por workflow**:

| Secret | Workflow | Conteúdo |
| :--- | :--- | :--- |
| `KEYSTORE_BASE64` | `android-release.yml` | `gym-slut-release.jks` em Base64 |
| `KEYSTORE_PASSWORD` | `android-release.yml` | Senha da keystore de produção |
| `KEY_ALIAS` | `android-release.yml` | Alias da chave de produção (ex.: `gym-slut`) |
| `KEY_PASSWORD` | `android-release.yml` | Senha da chave de produção |
| `DEBUG_KEYSTORE_BASE64` | `android-debug-dist.yml` | `gym-slut-debug.jks` em Base64 |
| `DEBUG_KEYSTORE_PASSWORD` | `android-debug-dist.yml` | Senha da keystore debug de distribuição |
| `DEBUG_KEY_ALIAS` | `android-debug-dist.yml` | Alias da chave debug (ex.: `gym-slut-debug`) |
| `DEBUG_KEY_PASSWORD` | `android-debug-dist.yml` | Senha da chave debug |

O CI de PR (`android-ci.yml`) e o `./gradlew assembleDebug` local continuam funcionando sem nenhum secret configurado (usando a chave debug padrão do AGP).

Para cadastrar os secrets via GitHub CLI (`gh`):

```bash
# Release (produção)
base64 -w 0 ~/keystores/gym-slut-release.jks | gh secret set KEYSTORE_BASE64
gh secret set KEYSTORE_PASSWORD
gh secret set KEY_ALIAS --body "gym-slut"
gh secret set KEY_PASSWORD

# Debug de distribuição (verificação manual)
base64 -w 0 ~/keystores/gym-slut-debug.jks | gh secret set DEBUG_KEYSTORE_BASE64
gh secret set DEBUG_KEYSTORE_PASSWORD
gh secret set DEBUG_KEY_ALIAS --body "gym-slut-debug"
gh secret set DEBUG_KEY_PASSWORD

gh secret list
```

### Uso local opcional (assinatura Debug de distribuição)

No Gradle (`app/build.gradle.kts`), os 4 parâmetros podem ser passados por variáveis de ambiente (`DEBUG_KEYSTORE_PATH`, `DEBUG_KEYSTORE_PASSWORD`, `DEBUG_KEY_ALIAS`, `DEBUG_KEY_PASSWORD`) ou propriedades Gradle equivalentes (`-PdebugKeystorePath=...`). Configuração parcial é rejeitada com erro explícito sem imprimir valores sensíveis.

---

## 4. Publicar uma Nova Versão de Produção (Git Tag)

O CD de produção é disparado automaticamente ao enviar uma tag SemVer:

- **Versão estável**: `vMAJOR.MINOR.PATCH` (ex.: `v1.16.0`)
- **Pre-release**: `vMAJOR.MINOR.PATCH-alpha.N`, `-beta.N` ou `-rc.N` (ex.: `v1.16.0-rc.1`) — marcada automaticamente como *Pre-release* no GitHub.

```bash
git switch main
git pull --ff-only
git tag -a v1.16.0 -m "Release v1.16.0"
git push origin v1.16.0
```

O workflow **Android Release** executa:
1. Resolução única de `VERSION_NAME`, `VERSION_CODE` e `IS_PRERELEASE` via [scripts/resolve-release-version.sh](../scripts/resolve-release-version.sh).
2. Validação dos 4 secrets de produção e verificação de que a tag não possui release já publicada.
3. `testDebugUnitTest`, `verifyRoborazziDebug` e `lintDebug`.
4. Compilação assinada de `assembleRelease` (R8 + shrink) com os metadados de versão.
5. Verificação via [scripts/verify-and-package-release.sh](../scripts/verify-and-package-release.sh):
   - `apksigner verify --verbose --print-certs` + comparação do SHA-256 contra a keystore de produção;
   - `aapt2 dump badging` validando `applicationId = com.gymslut.app`, nome `Gym Slut`, `versionName`/`versionCode` e ausência da flag `application-debuggable`;
   - geração e validação (`sha256sum -c`) dos 2 assets:
     - `gym-slut-<tag>.apk` e `gym-slut-<tag>.apk.sha256`
6. Criação como **draft**, validação de presença dos 2 assets na GitHub Release e somente então publicação (`--draft=false`).
7. Remoção garantida da keystore temporária em step `if: always()`.

### Fórmula de `versionCode` de Produção (Monotônica)

Calculada por `scripts/resolve-release-version.sh`:

`MAJOR * 1_000_000 + MINOR * 10_000 + PATCH * 100 + OFFSET`

- Estável (sem sufixo): `OFFSET = 99` (`v1.0.0` → `1000099`)
- `-rc.N`: `OFFSET = 70 + N` (`v1.0.0-rc.1` → `1000071`)
- `-beta.N`: `OFFSET = 40 + N` (`v1.0.0-beta.1` → `1000041`)
- `-alpha.N`: `OFFSET = 10 + N` (`v1.0.0-alpha.1` → `1000011`)

---

## 5. Gerar, Baixar e Instalar o Debug de Distribuição (Manual / Agentes)

### 5.1 Disparar o build (sem criar Git Tag)

Pelo navegador em **Actions → Android Debug Distribution → Run workflow**, ou via `gh`:

```bash
# Disparar na main (ou passe --ref <branch> para testar uma fase em branch)
gh workflow run android-debug-dist.yml --ref main -f reason="Verificação pós-onda"

# Descobrir e acompanhar a execução mais recente
gh run list --workflow=android-debug-dist.yml --limit 1
gh run watch <run-id>
```

O workflow executa:
1. Validação dos 4 secrets `DEBUG_KEYSTORE_*` (sem tocar nos secrets de produção).
2. Resolução independente de `VERSION_NAME` e `VERSION_CODE` via [scripts/resolve-debug-version.sh](../scripts/resolve-debug-version.sh).
3. Compilação assinada de `assembleDebug` com `-PversionName` e `-PversionCode`.
4. Verificação via [scripts/verify-and-package-debug.sh](../scripts/verify-and-package-debug.sh):
   - `apksigner verify --verbose --print-certs` + comparação do SHA-256 contra a keystore exclusiva de Debug;
   - `aapt2 dump badging` validando `applicationId = com.gymslut.app.debug`, nome `Gym Slut (Debug)`, `versionName`/`versionCode` e presença da flag `application-debuggable`;
   - geração e validação (`sha256sum -c`) dos 2 assets:
     - `gym-slut-debug-YYYYMMDD-<short_sha>.apk` e `.sha256`
5. Upload do artifact `android-debug-dist-apk` com retenção de **30 dias** e resumo no *Job Summary* com o comando pronto de download/instalação.
6. Remoção garantida da keystore temporária em step `if: always()`.

### 5.2 Baixar, verificar integridade e instalar

```bash
gh run download <run-id> -n android-debug-dist-apk -D ./debug-apk
cd ./debug-apk
sha256sum -c gym-slut-debug-*.apk.sha256
adb install -r gym-slut-debug-*.apk
```

### 5.3 Fórmula de `versionCode` de Debug (Independente)

Calculada por `scripts/resolve-debug-version.sh`:

- `VERSION_CODE = epoch_seconds / 60` (minutos desde Unix epoch, ex.: `29970530` em 2026-12-25)
- `VERSION_NAME = debug-YYYYMMDD-<short_sha>` (ex.: `debug-20261225-d4a22fd`)

**Decisões e restrições verificadas:**
- **Sem downgrade em relação à era acoplada:** a última release que publicou Debug acoplado foi a `v1.15.0` (`versionCode = 1150099`). O script rejeita qualquer valor `<= 1150099` e `>= 2147483647` (`Int.MAX_VALUE`).
- **Tentativa descartada (`yyMMddHHmm`):** usar `2612251550` ultrapassa `Int.MAX_VALUE` (`2147483647`) no Android (`Int` de 32 bits com sinal). `epoch_seconds / 60` mantém ~70x de folga (sem overflow até o ano **6053**), independe de `github.run_number` (sobrevive a rename/recriação do workflow) e permite `adb install -r` mesmo em dois disparos no mesmo minuto.

---

## 6. Instalar / Atualizar Produção e Migrar Debug Anterior

### Produção (Release)

```bash
sha256sum -c gym-slut-v1.16.0.apk.sha256
adb install -r gym-slut-v1.16.0.apk
```

### Migração única de instalação Debug anterior

Se você já tinha um APK Debug instalado localmente com a chave efêmera padrão do Android Studio/Gradle ou de um artifact efêmero de PR (`android-debug-apk`), exporte seus dados de teste via **Configurações → Exportar backup (.zip)**, desinstale **apenas** o **Gym Slut (Debug)** (`com.gymslut.app.debug`) — **nunca desinstale a produção (`com.gymslut.app`)** — e instale o APK baixado de `android-debug-dist-apk`. A partir daí, todos os builds futuros de `android-debug-dist.yml` atualizarão a variante Debug in-place preservando os dados de teste.

---

## 7. Validar os Scripts Localmente

Para testar ambos os fluxos de resolução de versão, rejeição de configuração parcial no Gradle, assinatura com keystores descartáveis isoladas, verificação `apksigner`/`aapt2` e casos negativos:

```bash
bash scripts/test-release-packaging.sh
```
