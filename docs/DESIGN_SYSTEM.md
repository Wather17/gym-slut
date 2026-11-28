# Gym Slut — Design System (Industrial Neon)

## 1. Filosofia e Referências

O **Gym Slut** combina precisão técnica de produto digital com uma identidade provocativa e minimalista:

- **Forma e estética:** inspirada em [Geist / Vercel](https://vercel.com/geist) — superfícies planas, contraste limpo, bordas hairline de 1 dp, tipografia geométrica e ausência total de ruído decorativo.
- **Ergonomia e fluxo:** inspirada em [Hevy](https://www.hevyapp.com/) — hierarquia direta de dados durante o treino, edição rápida de carga/repetições e leitura instantânea de métricas.
- **Estratégia dark-first:** o modo **Escuro AMOLED** (`#000000`) é o padrão em instalações limpas; os modos **Claro** e **Sistema** continuam integralmente suportados sem alterar preferências persistidas no DataStore.
- **Sem dynamic color:** o tema desativa cores dinâmicas do Android para preservar a identidade da marca e os contrastes validados.

---

## 2. Paleta de Cores

### Cores-base da Marca (5 cores)

| Token | Hex | Papel principal |
|---|---|---|
| `AmoledBlack` | `#000000` | Fundo principal (Dark) e texto sobre Hot Pink |
| `Charcoal` | `#121212` | Superfície de cards e containers (Dark) |
| `OffWhite` | `#F5F2F4` | Texto principal e ícones de alto contraste (Dark) |
| `HotPink` | `#FF0A78` | Ação primária, seleção ativa e destaque principal |
| `TechViolet` | `#8A3FFC` | Acento secundário, containers de estado ativo e dados |

### Mapeamento Material 3 e Contraste WCAG AA

Todos os papéis relevantes do `ColorScheme` são declarados explicitamente em `Theme.kt` (incluindo `surfaceContainerLowest..Highest`, `outline`, `outlineVariant` e `surfaceTint = Color.Transparent`).

| Papel | Dark | Light | Contraste (Dark / Light) |
|---|---|---|---|
| `background` / `onBackground` | `#000000` / `#F5F2F4` | `#FAFAFA` / `#121012` | 18,89:1 / 18,15:1 |
| `surface` / `onSurface` | `#121212` / `#F5F2F4` | `#FFFFFF` / `#121012` | 16,85:1 / 18,94:1 |
| `onSurfaceVariant` sobre `surface` | `#A39DA1` sobre `#121212` | `#575256` sobre `#FFFFFF` | 7,04:1 / 7,65:1 |
| `primary` / `onPrimary` | `#FF0A78` / `#000000` | `#C8005B` / `#FFFFFF` | 5,57:1 / 5,82:1 |
| `primary` sobre `surface` | `#FF0A78` sobre `#121212` | `#C8005B` sobre `#FFFFFF` | 4,97:1 / 5,82:1 |
| `primaryContainer` / `onPrimaryContainer` | `#3D041E` / `#FFD6E7` | `#FFE4F0` / `#69002D` | 12,98:1 / 10,75:1 |
| `secondary` / `onSecondary` | `#8A3FFC` / `#FFFFFF` | `#6929C4` / `#FFFFFF` | 5,00:1 / 7,74:1 |
| `secondaryContainer` / `onSecondaryContainer` | `#241440` / `#E5D4FF` | `#EFE6FF` / `#2E0F66` | 12,16:1 / 12,67:1 |
| `error` / `onError` | `#FF5C6C` / `#000000` | `#C62839` / `#FFFFFF` | 7,00:1 / 5,58:1 |
| `errorContainer` / `onErrorContainer` | `#400B12` / `#FFD9DD` | `#FDE7EA` / `#5C0A14` | 12,73:1 / 11,80:1 |
| `outline` sobre `surface` | `#7A7478` | `#756E73` | 4,10:1 / 4,96:1 |
| `outlineVariant` (hairline 1 dp) | `#262426` | `#E4E0E3` | Estrutural |

### Regras de Uso e Proibições

- **Nunca usar texto branco (`#FFFFFF`) sobre Hot Pink (`#FF0A78`)**: o contraste é 3,77:1 (reprova WCAG AA para texto normal). Usar sempre `onPrimary = #000000` no tema escuro e `primary = #C8005B` com `onPrimary = #FFFFFF` no tema claro.
- **Nunca usar Tech Violet (`#8A3FFC`) como texto pequeno sobre fundo escuro**: o contraste é 4,20:1 sobre `#000000` e 3,74:1 sobre `#121212`. Reservar `#8A3FFC` para bordas, ícones, elementos grandes (≥ 3:1) ou containers com `onSecondary = #FFFFFF` / `onSecondaryContainer = #E5D4FF`.
- **Nunca usar gradientes, glows ou sombras neon decorativas.**
- **Zero resquício do verde-lima legado (`#C8FF3D`).**

---

## 3. Tipografia

Fontes empacotadas localmente em `app/src/main/res/font/` a partir do projeto oficial [vercel/geist-font](https://github.com/vercel/geist-font) (`v1.9.2`), sob licença SIL Open Font License 1.1 preservada em [GEIST_OFL.txt](licenses/GEIST_OFL.txt). Nenhum download em runtime.

- **Geist Sans** (`400`, `500`, `600`, `700`, `800`): aplicada a todos os 15 estilos do `MaterialTheme.typography`, sempre em `sp` respeitando a escala de fonte do sistema.
- **Geist Mono** (`500`, `600`) com `fontFeatureSettings = "tnum"`: exposta via `GymSlutTheme.numericTypography` exclusivamente para números de treino, cargas, repetições, volume, contadores e cronômetro de descanso:
  - `timerDisplay` (`28.sp`, SemiBold)
  - `metricLarge` (`20.sp`, SemiBold)
  - `metricMedium` (`15.sp`, Medium)
  - `metricSmall` (`12.sp`, Medium)

---

## 4. Formas e Espaçamento

- **Formas (`GymSlutShapes`)**:
  - Inputs, botões e chips: `8.dp` (`extraSmall` / `small`)
  - Cards e containers principais: `12.dp` (`medium` / `large`)
  - Diálogos: `16.dp` (`extraLarge`)
- **Escala de espaçamento (`GymSlutTheme.spacing`) — múltiplos de 4 dp**:
  - `xs = 4.dp`, `sm = 8.dp`, `md = 12.dp`, `lg = 16.dp`, `xl = 24.dp`, `xxl = 32.dp`
  - `hairline = 1.dp`
  - `minTouchTarget = 48.dp`

---

## 5. Componentes Compartilhados e Navegação

Pacote: `com.gymslut.app.core.designsystem.components`.

Wrappers finos são criados apenas quando os defaults do Material 3 divergem da estética Industrial Neon (como botões em pílula, cards sem hairline ou diálogos 28 dp). Controles já resolvidos pelo tema (`Switch`, `Checkbox`, `RadioButton`, `Snackbar`) permanecem nativos M3.

| Componente | Uso | Regras chave |
|---|---|---|
| `GymSlutPrimaryButton` | CTA principal da tela | `8.dp`, `primary`/`onPrimary`, sem elevação, alvo `≥ 48.dp` |
| `GymSlutSecondaryButton` | Ação secundária neutra | `8.dp`, borda `1.dp` `outline`, fundo transparente, alvo `≥ 48.dp` |
| `GymSlutDestructiveButton` | Descartar / excluir | `8.dp`, `error` (outlined por padrão ou `filled = true`) |
| `GymSlutTextButton` | Ação leve / diálogo | `8.dp`, `primary` ou `destructive = true` (`error`), alvo `≥ 48.dp` |
| `GymSlutFab` | Ação de criação em listas | `12.dp`, `primary`/`onPrimary`, elevação `0.dp`, ícone `Icons.Outlined.*` |
| `GymSlutCard` | Superfície padrão (estático ou clicável) | `12.dp`, `surface`, borda hairline `1.dp` (`outlineVariant`), elevação `0.dp` |
| `GymSlutAccentCard` | Destaque de estado (ex.: treino ativo) | `12.dp`, `secondaryContainer`/`onSecondaryContainer` + borda `secondary` |
| `GymSlutStatusBadge` | Rótulo de status não clicável | `8.dp`, substitui `AssistChip` sem ação para evitar ruído em leitores de tela |
| `GymSlutTextField` | Entrada de texto e busca | `8.dp`, `surfaceContainerLow`, foco `primary`, `errorText` integrado |
| `GymSlutFilterChip` | Filtros de lista | `8.dp`, borda `1.5.dp` `primary` + `SemiBold` quando selecionado |
| `gymSlutSegmentedButtonColors()` | Alternância segmentada (Catálogo) | `primaryContainer`/`primary` ativo + `outlineVariant` inativo |
| `GymSlutDialog` / `GymSlutConfirmDialog` | Modais e confirmações | `16.dp`, `surfaceContainerHigh`, `tonalElevation = 0.dp`, `isDestructive` |
| `GymSlutTopBar` / `GymSlutBottomBar` | Shell principal (`GymSlutAppShell`) | Fundo `background`, divisor hairline `1.dp`, aba ativa `primary` + `SemiBold` sem pílula pesada |

---

## 6. Marca, Ícone Adaptativo e Splash Screen

### Wordmark (`gymslut.`)
- Composto exclusivamente em **Geist Sans ExtraBold (800)**, minúsculas, tracking `-0.04em` e ponto final:
  - **Dark**: `gym` em `#F5F2F4` + `slut.` em `#FF0A78` sobre `#000000` / `#121212`.
  - **Light**: `gym` em `#121012` + `slut.` em `#C8005B` sobre `#FAFAFA` / `#FFFFFF`.
- Implementado no Composable `GymSlutWordmark` (`core/designsystem/components/GymSlutWordmark.kt`) com `contentDescription = "Gym Slut"`, exibido na `TopAppBar` da aba **Hoje** e na seção **Sobre** de Configurações.
- **Área de proteção mínima:** altura da letra `x` (equivalente a `≥ 8 dp` ao redor do wordmark na UI).
- **Nome oficial preservado:** `Gym Slut` (Release) e `Gym Slut (Debug)` (Debug), sem alterar `applicationId` ou assinatura.

### Símbolo / Ícone do Launcher (`gs.`) e Splash
- Monograma geométrico vetorial **`gs.`** em `#FF0A78` sobre fundo `#000000` (`@color/ic_launcher_background`), desenhado em canvas `108×108 dp` com raio máximo `28.5 dp` (integralmente dentro da safe zone circular de `66 dp`).
- Recursos Android:
  - `res/drawable/ic_launcher_foreground.xml` (vetorial `#FF0A78`, usado no launcher e em `windowSplashScreenAnimatedIcon`)
  - `res/drawable/ic_launcher_monochrome.xml` (silhueta vetorial sólida para Themed Icons Android 13+)
  - `res/mipmap-anydpi-v26/ic_launcher.xml` e `ic_launcher_round.xml`
  - Fallbacks rasterizados regenerados em `res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher*.png`
- **Splash Screen nativa (`Theme.GymSlut.Splash`)**: fundo `#000000`, ícone `@drawable/ic_launcher_foreground`, sem tela intermediária, sem atraso artificial e sem flash de cor legada.
- **Assets master SVG**: versionados em `docs/brand/` (`gymslut-mark.svg`, `gymslut-wordmark-dark.svg`, `gymslut-wordmark-light.svg`).

---

## 7. Acessibilidade e Verificação

- Contraste WCAG AA validado automaticamente em `ColorContrastTest`.
- Suporte completo a `fontScale` ampliado (unidades `sp` em todos os estilos).
- Alvos de toque mínimos de `48.dp` em controles interativos (verificados em `ComponentsScreenshotTest`).
- Baselines visuais automatizadas via Roborazzi em `app/src/test/snapshots/` (`./gradlew verifyRoborazziDebug`).
