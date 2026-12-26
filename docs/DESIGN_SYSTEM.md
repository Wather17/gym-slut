# Design System — Cold Monochrome + Razor Pink

Este documento define a identidade visual oficial **Cold Monochrome + Razor Pink** (Dark, padrão) e **Cold Porcelain + Razor Pink** (Light) do Gym Slut, alinhada ao arquivo Penpot `gym-slut-development` e implementada em `com.gymslut.app.core.designsystem`.

---

## 1. Princípios

- **Estética:** Vercel / Linear frio com sátira cirúrgica — superfícies neutras frias, bordas hairline `1.dp`, zero elevação tonal e um único acento cortante (**Razor Pink**).
- **Exclusivamente Android, desacoplado do M3:** o app expõe `GymSlutTheme.colors` via `CompositionLocalProvider` e mantém `MaterialTheme` apenas como ponte de infraestrutura para controles nativos e telas em migração.
- **Acessibilidade obrigatória:** contraste WCAG AA (`≥ 4,5:1` texto normal, `≥ 3,0:1` componentes de UI), alvos de toque `≥ 48.dp`, unidades `sp` e suporte completo a TalkBack.
- **Proibições:** zero gradientes/glows/sombras neon decorativas, zero `#C8FF3D` (verde-lima legado), zero `#8A3FFC` (Tech Violet legado) e zero `#FF0A78` (Hot Pink anterior).

---

## 2. Cores e Tokens (`GymSlutTheme.colors`)

### Cores-base de marca (Dark)

| Nome | Hex | Uso principal |
|---|---|---|
| `Obsidian` | `#050608` | Fundo principal (`background`), splash e `ic_launcher_background` |
| `SlateSurface` | `#0E1116` | Superfície padrão de cards (`surface`) |
| `IceWhite` | `#F1F5F9` | Texto e ícones de alto contraste (Dark) |
| `RazorPink` | `#FF1F7D` | Ação primária, seleção ativa e destaque principal |
| `SlateSteel` | `#64748B` | Acento secundário neutro e bordas de UI (`outline`) |

### Mapeamento Dark e Light

| Papel | Dark (`Cold Monochrome`) | Light (`Cold Porcelain`) |
|---|---|---|
| `background` / `onBackground` | `#050608` / `#F1F5F9` | `#F6F8FA` / `#0B0E14` |
| `surface` / `onSurface` | `#0E1116` / `#F1F5F9` | `#FFFFFF` / `#0B0E14` |
| `surfaceContainerLow` | `#090B0F` | `#F1F4F8` |
| `surfaceContainerHigh` | `#161B22` | `#E5EAF0` |
| `surfaceContainerHighest` | `#1F2630` | `#DCE2EA` |
| `onSurfaceVariant` | `#8B95A5` | `#4E5868` |
| `outline` | `#64748B` | `#64748B` |
| `outlineVariant` (hairline 1 dp) | `#1F2630` | `#DCE2EA` |
| `primary` / `onPrimary` | `#FF1F7D` / `#050608` | `#C8005B` / `#FFFFFF` |
| `primaryContainer` / `onPrimaryContainer` | `#2E0818` / `#FFD1E3` | `#FFE4F0` / `#69002D` |
| `secondary` / `onSecondary` | `#64748B` / `#FFFFFF` | `#475569` / `#FFFFFF` |
| `secondaryContainer` / `onSecondaryContainer` | `#161B22` / `#CBD5E1` | `#EEF2F6` / `#1E293B` |
| `error` / `onError` | `#FF5C6C` / `#050608` | `#C62839` / `#FFFFFF` |
| `errorContainer` / `onErrorContainer` | `#3B0A12` / `#FFD9DD` | `#FDE7EA` / `#5C0A14` |
| `skeleton` | `#161B22` | `#E5EAF0` |

> **Nota de contraste:** `dark.onSecondary` é `#FFFFFF` (`4,76:1` sobre `#64748B`), aprovado em WCAG AA para texto normal. Todos os 30 pares são validados em `ColorContrastTest`.

---

## 3. Tipografia

Fontes empacotadas localmente em `app/src/main/res/font/` a partir de [vercel/geist-font](https://github.com/vercel/geist-font) (`v1.9.2`), sob licença SIL OFL 1.1 preservada em [GEIST_OFL.txt](licenses/GEIST_OFL.txt).

- **Geist Sans** (`400`, `500`, `600`, `700`, `800`): todos os 15 estilos de `MaterialTheme.typography`.
- **Geist Mono** (`500`, `600`) com `fontFeatureSettings = "tnum"`: `GymSlutTheme.numericTypography` (`timerDisplay`, `metricLarge`, `metricMedium`, `metricSmall`).

---

## 4. Formas e Espaçamento

- **Formas (`GymSlutShapes`)**:
  - Inputs, botões e chips: `8.dp` (`extraSmall` / `small`)
  - Cards e containers: `12.dp` (`medium` / `large`)
  - Diálogos e topo de BottomSheet: `16.dp` (`extraLarge`)
- **Espaçamento (`GymSlutTheme.spacing`) — múltiplos de 4 dp**:
  - `xs = 4.dp`, `sm = 8.dp`, `md = 12.dp`, `lg = 16.dp`, `xl = 24.dp`, `xxl = 32.dp`
  - Exceções estruturais: `xxs = 2.dp` (pares título/subtítulo internos), `hairline = 1.dp` (bordas/divisores), `minTouchTarget = 48.dp`
- **Acesso aos demais tokens via `GymSlutTheme`**: `colors`, `numericTypography`, `spacing`, `shapes`, `typography`.

---

## 5. Componentes Compartilhados

Pacote: `com.gymslut.app.core.designsystem.components`.

| Componente | Uso | Regras chave |
|---|---|---|
| `GymSlutPrimaryButton` | CTA principal | `8.dp`, `primary`/`onPrimary`, sem elevação, `≥ 48.dp` |
| `GymSlutSecondaryButton` | Ação secundária neutra | `8.dp`, borda `1.dp` `outline`, fundo transparente, `≥ 48.dp` |
| `GymSlutDestructiveButton` | Descartar / excluir | `8.dp`, `error` (outlined ou `filled = true`) |
| `GymSlutTextButton` | Ação leve / diálogo | `8.dp`, `primary` ou `error`, `≥ 48.dp` |
| `GymSlutFab` | Ação de criação | `12.dp`, `primary`/`onPrimary`, elevação `0.dp` |
| `GymSlutCard` / `GymSlutAccentCard` | Superfície padrão / destaque | `12.dp`, borda `1.dp`, elevação `0.dp` |
| `GymSlutInsetSurface` | Superfície plana de baixo destaque (sub-seções, mídia, células) | `surfaceContainerLow`, borda `outlineVariant` (`hairline`) |
| `GymSlutStatusBadge` | Status não interativo | `8.dp`, sem semântica de botão |
| `GymSlutTextField` | Entrada e busca | `8.dp`, `surfaceContainerLow`, foco `primary`, `errorText`, `visualTransformation` |
| `GymSlutFilterChip` | Filtros de lista | `8.dp`, borda `1.5.dp` `primary` + `SemiBold` ativo |
| `GymSlutSubTabBar` | Sub-abas de hubs (`Treino`, `Progresso`, `Dieta`) e telas segmentadas | Modo `SEGMENTED` (2–3 abas curtas) ou `SCROLLABLE_CHIPS` (4+ abas / `fontScale = 1.5f`) |
| `GymSlutProgressBar` | Barra de progresso linear flat | Altura padrão `spacing.xs` (`4.dp`), sem gap nem stop indicator do M3 |
| `GymSlutInlineSpinner` | Indicador compacto inline em botões | `size = spacing.lg`, `strokeWidth = spacing.xxs` |
| `gymSlutSegmentedButtonColors()` | Cores para controles segmentados | `primaryContainer`/`primary` ativo + `outlineVariant` inativo |
| `GymSlutDialog` / `GymSlutConfirmDialog` | Modais | `16.dp`, `surfaceContainerHigh`, `tonalElevation = 0.dp` |
| `GymSlutBottomSheet` | Sheets modais | `surfaceContainerHigh`, raio topo `16.dp`, handle `36×4.dp`, `tonalElevation = 0.dp` |
| `GymSlutEmptyState` / `GymSlutErrorState` / `GymSlutLoadingState` | Estados padrão (`GymSlutStates.kt`) | Compose Foundation, skeleton flat (`colors.skeleton`) sem shimmer neon; títulos com `heading()` |
| `GymSlutTopBar` / `GymSlutBottomBar` | Shell principal | Fundo `background`, divisor hairline `1.dp`, ativo `primary` + `SemiBold` |

### Guarda anti-widget Material 3 cru & verificação estática

- `DesignSystemGuardTest` impede novos usos de `Button(`, `OutlinedButton(`, `TextButton(`, `AlertDialog(`, `FilterChip(`, `ModalBottomSheet(` e demais padrões bloqueados dentro de `app/src/main/java/com/gymslut/app/feature/**` e `core/navigation/**` (allowlist zerada).
- `scripts/verify_design_system.py` (+ `scripts/design_system_baseline.json`) aplica regras `hard = 0` e **14/14 regras ratchet em `0`** na CI (`lint-and-debug-apk`), publicando resumo de impacto visual no `GITHUB_STEP_SUMMARY` em PRs. Exceções pontuais genuínas (ex.: geometria de gráfico, viewer fullscreen, overlays translúcidos sobre foto) exigem `// ds-ignore: <motivo>` (Kotlin) ou `<!-- ds-ignore: <motivo> -->` (Markdown).
- **Decisões de evolução registradas:**
  - **Alertas não-destrutivos / estados incompletos** (ex.: itens sem preço): manter rigor **Cold Monochrome** usando `secondaryContainer` + borda `outline` (não usar `colors.error` nem criar token `warning` novo).
  - **Sub-abas de hubs (`Treino`, `Progresso`, `Dieta`):** usar `GymSlutSubTabBar` unificado (modo `SEGMENTED` para 2–3 abas curtas; modo `SCROLLABLE_CHIPS` para 4+ abas / `fontScale = 1.5f`).

---

## 6. Marca, Ícone Adaptativo e Splash Screen

- **Wordmark (`gymslut.`)**: `GymSlutWordmark`, Geist Sans ExtraBold (800), tracking `-0.04em`.
  - Dark: `gym` `#F1F5F9` + `slut.` `#FF1F7D` sobre `#050608` / `#0E1116`.
  - Light: `gym` `#0B0E14` + `slut.` `#C8005B` sobre `#F6F8FA` / `#FFFFFF`.
- **Ícone (`gs.`) e Splash**:
  - `res/values/colors.xml`: `ic_launcher_background = #050608`.
  - `res/drawable/ic_launcher_foreground.xml`: `#FF1F7D` dentro da safe zone de `66 dp`.
  - Fallbacks rasterizados em `res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher*.png`.
  - SVGs master em `docs/brand/` (`gymslut-mark.svg`, `gymslut-wordmark-dark.svg`, `gymslut-wordmark-light.svg`).

---

## 7. Acessibilidade e Verificação

- Contraste WCAG AA e ausência de cores legadas verificados em `ColorContrastTest`.
- Semântica `heading()` em cabeçalhos de seção e estados (`GymSlutSectionHeader`, `GymSlutEmptyState`, `GymSlutErrorState`) validada em `GymSlutSemanticsHeadingTest`.
- Guarda de wrappers em `DesignSystemGuardTest` e verificador completo com ratchet zerado (`14/14`) em `python3 -B scripts/verify_design_system.py`.
- Checklist obrigatório de pré-implementação e pós-código para mudanças de UI em `.agents/skills/design-quality-gates/SKILL.md`.
- Baselines visuais automatizadas via Roborazzi em `app/src/test/snapshots/` (**87 PNGs** cobrindo Dark/Light, estados `empty`/`loading`/`error`/`noPermission`, hubs completos, `en-rUS` e `fontScale = 1.5f`) — `./gradlew verifyRoborazziDebug --tests '*ScreenshotTest'`.
- Showcase visual disponível em `DebugUiShowcaseScreen` (variante `debug`).
