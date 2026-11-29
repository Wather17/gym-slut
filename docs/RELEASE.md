# Guia de Release e Assinatura — Gym Slut

Este guia descreve como configurar as assinaturas Android (produção e debug de distribuição) e publicar novas versões do **Gym Slut** via **Git Tags** e **GitHub Releases**.

Cada tag SemVer gera **dois APKs** do mesmo commit com o mesmo `versionName` e `versionCode`:

| Variante | Arquivo | `applicationId` | Nome no Launcher | Finalidade |
| :--- | :--- | :--- | :--- | :--- |
| **Produção (Release)** | `gym-slut-<tag>.apk` | `com.gymslut.app` | **Gym Slut** | Uso diário em produção (R8 + shrink, não debuggable) |
| **Desenvolvimento (Debug)** | `gym-slut-<tag>-debug.apk` | `com.gymslut.app.debug` | **Gym Slut (Debug)** | Testes lado a lado com dados isolados (debuggable, sem R8) |

> **Regra de segurança:** **nunca** use a keystore de produção para assinar um APK `debuggable`. O workflow valida os certificados com `apksigner` e falha explicitamente caso as duas variantes usem o mesmo certificado.

---

## 1. Gerar as Keystores (configuração única)

> **Importante:** guarde ambos os arquivos `.jks` e suas senhas em cofre seguro / backup offline. Perder a chave de produção ou a chave debug impede upgrades in-place da respectiva variante sem desinstalar. **Nunca faça commit de keystores no Git.**

### 1.1 Keystore de Produção (Release)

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

### 1.2 Keystore Exclusiva de Distribuição Debug

Crie uma segunda keystore **independente** exclusiva para os APKs Debug publicados nas GitHub Releases:

```bash
keytool -genkeypair -v \
  -keystore ~/keystores/gym-slut-debug.jks \
  -alias gym-slut-debug \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

---

## 2. Configurar os 8 GitHub Secrets

O workflow [android-release.yml](../.github/workflows/android-release.yml) exige os **8 secrets** abaixo (4 de produção + 4 de distribuição debug). O CI de PR (`android-ci.yml`) e o `./gradlew assembleDebug` local continuam funcionando sem nenhum secret configurado (usando a chave debug padrão do AGP).

| Secret | Variante | Conteúdo |
| :--- | :--- | :--- |
| `KEYSTORE_BASE64` | Release | `gym-slut-release.jks` em Base64 |
| `KEYSTORE_PASSWORD` | Release | Senha da keystore de produção |
| `KEY_ALIAS` | Release | Alias da chave de produção (ex.: `gym-slut`) |
| `KEY_PASSWORD` | Release | Senha da chave de produção |
| `DEBUG_KEYSTORE_BASE64` | Debug | `gym-slut-debug.jks` em Base64 |
| `DEBUG_KEYSTORE_PASSWORD` | Debug | Senha da keystore debug de distribuição |
| `DEBUG_KEY_ALIAS` | Debug | Alias da chave debug (ex.: `gym-slut-debug`) |
| `DEBUG_KEY_PASSWORD` | Debug | Senha da chave debug |

Para cadastrar os secrets via GitHub CLI (`gh`):

```bash
# Release
base64 -w 0 ~/keystores/gym-slut-release.jks | gh secret set KEYSTORE_BASE64
gh secret set KEYSTORE_PASSWORD
gh secret set KEY_ALIAS --body "gym-slut"
gh secret set KEY_PASSWORD

# Debug de distribuição
base64 -w 0 ~/keystores/gym-slut-debug.jks | gh secret set DEBUG_KEYSTORE_BASE64
gh secret set DEBUG_KEYSTORE_PASSWORD
gh secret set DEBUG_KEY_ALIAS --body "gym-slut-debug"
gh secret set DEBUG_KEY_PASSWORD

gh secret list
```

### Uso local opcional (assinatura Debug de distribuição)

No Gradle (`app/build.gradle.kts`), os 4 parâmetros podem ser passados por variáveis de ambiente (`DEBUG_KEYSTORE_PATH`, `DEBUG_KEYSTORE_PASSWORD`, `DEBUG_KEY_ALIAS`, `DEBUG_KEY_PASSWORD`) ou propriedades Gradle equivalentes (`-PdebugKeystorePath=...`). Configuração parcial é rejeitada com erro explícito sem imprimir valores sensíveis.

---

## 3. Publicar uma Nova Versão via Git Tag

O CD é disparado automaticamente ao enviar uma tag SemVer:

- **Versão estável**: `vMAJOR.MINOR.PATCH` (ex.: `v1.1.0`)
- **Pre-release**: `vMAJOR.MINOR.PATCH-alpha.N`, `-beta.N` ou `-rc.N` (ex.: `v1.1.0-rc.1`) — marcada automaticamente como *Pre-release* no GitHub.

```bash
git switch main
git pull --ff-only
git tag -a v1.1.0 -m "Release v1.1.0"
git push origin v1.1.0
```

O workflow **Android Release** executará:
1. Resolução única de `VERSION_NAME`, `VERSION_CODE` e `IS_PRERELEASE` via [scripts/resolve-release-version.sh](../scripts/resolve-release-version.sh).
2. Validação dos 8 secrets e verificação de que a tag não possui release já publicada.
3. `testDebugUnitTest`, `verifyRoborazziDebug` e `lintDebug`.
4. Compilação assinada de `assembleRelease` (R8 + shrink) e `assembleDebug` (debuggable, assinatura persistente exclusiva) com os mesmos metadados de versão.
5. Verificação via [scripts/verify-and-package-release.sh](../scripts/verify-and-package-release.sh):
   - `apksigner verify --verbose --print-certs` + comparação do SHA-256 contra cada keystore esperada;
   - rejeição se Debug e Release compartilharem o mesmo certificado;
   - `aapt2 dump badging` validando `applicationId`, nome de launcher, `versionName`/`versionCode` e flag `application-debuggable`;
   - geração e validação (`sha256sum -c`) dos 4 assets:
     - `gym-slut-<tag>.apk` e `gym-slut-<tag>.apk.sha256`
     - `gym-slut-<tag>-debug.apk` e `gym-slut-<tag>-debug.apk.sha256`
6. Criação como **draft**, validação de presença dos 4 assets na GitHub Release e somente então publicação (`--draft=false`).
7. Remoção garantida das keystores temporárias em step `if: always()`.

---

## 4. Fórmula de `versionCode` (Monotônica)

Calculada por `scripts/resolve-release-version.sh`:

`MAJOR * 1_000_000 + MINOR * 10_000 + PATCH * 100 + OFFSET`

- Estável (sem sufixo): `OFFSET = 99` (`v1.0.0` → `1000099`)
- `-rc.N`: `OFFSET = 70 + N` (`v1.0.0-rc.1` → `1000071`)
- `-beta.N`: `OFFSET = 40 + N` (`v1.0.0-beta.1` → `1000041`)
- `-alpha.N`: `OFFSET = 10 + N` (`v1.0.0-alpha.1` → `1000011`)

---

## 5. Verificar Integridade, Instalar e Migrar Debug Anterior

### Produção (Release)

```bash
sha256sum -c gym-slut-v1.1.0.apk.sha256
adb install -r gym-slut-v1.1.0.apk
```

### Desenvolvimento (Debug)

```bash
sha256sum -c gym-slut-v1.1.0-debug.apk.sha256
adb install -r gym-slut-v1.1.0-debug.apk
```

> **Migração única de instalação Debug anterior:** se você já tinha um APK Debug instalado localmente com a chave efêmera padrão do Android Studio/Gradle, exporte seus dados de teste via **Configurações → Exportar backup (JSON)**, desinstale **apenas** o **Gym Slut (Debug)** (`com.gymslut.app.debug`) — **nunca desinstale a produção (`com.gymslut.app`)** — e instale o novo `gym-slut-<tag>-debug.apk`. A partir daí, todas as releases futuras atualizarão a variante Debug in-place preservando os dados de teste.
