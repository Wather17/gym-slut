# Guia de Estilo — Ilustrações Embutidas do Catálogo (`gym-slut`)

Este guia define o padrão visual, técnico e de orçamento para as ilustrações embutidas dos aparelhos e exercícios do catálogo padrão (`CatalogSeedData.kt`).

## 1. Direção de Arte

- **Estilo:** ilustração técnica minimalista em desenho linear limpo (*clean flat technical line art*), sem fotorrealismo, sem texturas ruidosas e sem marca d'água.
- **Paleta dual (Dark & Light):**
  - Traço principal em grafite/ardósia médio (`#6E7781` / `#7B8490`) ou dois tons neutros com bom contraste tanto sobre **fundo AMOLED preto (`#0A0A0A` / `#121212`)** quanto sobre **fundo claro (`#FFFFFF` / `#F5F6F8`)**.
  - Superfícies internas preenchidas com cinza neutro translúcido/médio (ex.: `#4A525D` para estruturas metálicas, `#8E97A4` para acolchoados ou placas) e **um único acento sutil em magenta/neon do app (`#FF2E7E`)** apenas para indicar direção de movimento, ponto de ajuste ou músculo-alvo principal (em exercícios).
  - Nunca usar branco puro (`#FFFFFF`) como único traço (sumiria no Light) nem preto puro (`#000000`) como único traço (sumiria no Dark).
- **Fundo:** **100% transparente (canal alfa real)** — proibido fundo branco, preto, cinza sólido ou xadrez embutido.
- **Traço:** espessura uniforme, bordas arredondadas, silhueta legível mesmo em miniaturas de `48–64 dp`.
- **Enquadramento:** vista lateral ou 3/4 isométrica limpa, objeto centralizado ocupando ~75–85% da área útil com margem de respiro de ~8–12% em todos os lados. Sem texto, sem números, sem logos.

## 2. Convenção de Chaves e Arquivos

- **Diretório:** `app/src/main/res/drawable-nodpi/` (evita escalonamento indesejado por densidade).
- **Chave (`defaultImageKey`) e nome do arquivo (`.webp`):**
  - Aparelhos: `eq_<slug_ascii_snake_case>` → `drawable-nodpi/eq_<slug>.webp`
    - Exemplo: `Leg Press 45°` → `eq_leg_press_45` (`eq_leg_press_45.webp`)
  - Exercícios: `ex_<slug_ascii_snake_case>` → `drawable-nodpi/ex_<slug>.webp`
    - Exemplo: `Face Pull na Polia` → `ex_face_pull_polia` (`ex_face_pull_polia.webp`)
- **Mapeamento:** todas as chaves devem ser registradas estaticamente em `CatalogAssetRegistry.kt` (`R.drawable.*`) para sobreviver a `isShrinkResources = true` no build `release`.
- **Prioridade de exibição:** `customImagePath` (foto própria do usuário) tem sempre prioridade máxima sobre `defaultImageKey` (`CatalogImageResolver`).

## 3. Formato e Orçamento de APK

- **Formato:** **WebP com canal alfa** (lossy qualidade ~80–85 ou lossless quando menor).
- **Resolução alvo:** **512 × 512 px** (quadrado `1:1`).
- **Orçamento médio por asset:** ~25–45 KB (máximo recomendado por item: ~55 KB).
- **Teto global no APK release:** **≤ 8 MB** para os 173 itens previstos (55 aparelhos + 118 exercícios; média alvo ≤ 46 KB/item).
- **Conversão:** remover qualquer fundo sólido sólido/opaco (se gerado por modelo que devolva fundo sólido uniforme) convertendo para alfa verdadeiro antes de salvar em WebP, e inspecionar sobre fundo Dark (`#0D0D0F`) e Light (`#F7F7FA`) no `DebugUiShowcaseScreen`.

## 4. Template de Prompt

### Aparelho (`eq_<slug>`)
```text
Minimalist flat technical vector-style illustration of a gym [NOME DO APARELHO EM INGLÊS/DESCRIÇÃO MECÂNICA EXATA], clean side-three-quarter view, isolated on a solid pure chroma white (#FFFFFF) background with generous padding (12% margin around the machine). No shadows cast on the floor, no text, no labels, no logos, no people. Structural steel frame in medium cool slate gray (#5A6472) with crisp dark-mid charcoal outlines (#3B424C) and subtle light gray bevel highlights (#9AA3AE) so it reads clearly on both dark and light UI surfaces. Seat/pads in muted dark slate (#474F59). One subtle accent line in vibrant rose-magenta (#FF2E7E) marking the adjustment pin or sliding track. Square 1:1 composition, sharp uniform stroke weight, clean geometric proportions, anatomically and mechanically accurate.
```

### Exercício (`ex_<slug>`)
```text
Minimalist flat technical instructional illustration demonstrating the gym exercise [NOME DO EXERCÍCIO + POSTURA EXATA E DIREÇÃO DE MOVIMENTO], clean side-three-quarter view, isolated on a solid pure white (#FFFFFF) background with generous padding (12% margin). No floor shadow, no text, no labels, no logos, no photorealism. Stylized gender-neutral mannequin figure in medium cool slate gray (#7A8494) with crisp charcoal outlines (#3B424C); gym machine/cable in muted slate (#5A6472) with pads (#474F59). Subtle rose-magenta (#FF2E7E) highlight on the primary target muscle group and a small clean curved motion arrow indicating movement direction. Square 1:1 composition, mechanically and anatomically accurate posture, balanced contrast on both dark and light backgrounds.
```

> Nota: após a geração em fundo sólido uniforme (`#FFFFFF`), o script de pós-processamento remove o fundo conectado às bordas com suavização de anti-aliasing (alfa real), redimensiona para `512 × 512 px` e salva em WebP com transparência. Os arquivos brutos/temporários são sempre mantidos fora do repositório e apagados antes do commit.

## 5. Higiene de Referências e Revisão Contínua

- Imagens de referência baixadas para conferir geometria/postura devem ficar **apenas em pasta temporária não rastreada** (`/tmp/...` ou scratch) e ser **apagadas antes do commit**. Nunca commitar imagens de terceiros.
- Eventuais imprecisões mecânicas ou posturais identificadas após o merge são reportadas pelo fluxo de issue pré-preenchida da Gym Academy (#224).
