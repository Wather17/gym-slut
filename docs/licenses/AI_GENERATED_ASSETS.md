# Proveniência e Termos — Assets Gerados por IA (`gym-slut`)

Este documento registra a proveniência técnica e os cuidados aplicáveis às ilustrações embutidas do catálogo em `app/src/main/res/drawable-nodpi/`.

> **Aviso importante (sem garantia jurídica):** Este registro documenta apenas fatos técnicos de geração e boas práticas operacionais. Ele **não** constitui parecer jurídico, garantia de titularidade exclusiva, ausência de semelhança incidental ou adequação legal para qualquer jurisdição específica. Caso o aplicativo passe a ter uso comercial amplo ou distribuição em larga escala, recomenda-se revisão jurídica dedicada dos termos vigentes do provedor de geração.

## Lote Piloto (Issue #241)

- **Data de geração:** 2026-12-19
- **Ferramenta / modelo:** subagente `image-generator` (Nano Banana / Google Gemini Image Generation), acionado localmente durante o desenvolvimento da issue #241.
- **Pós-processamento:** remoção de fundo conectado às bordas para canal alfa real (transparência), redimensionamento para `512 × 512 px` e exportação para **WebP transparente** via Python/Pillow.
- **Referências de terceiros:** nenhuma imagem de terceiros foi incorporada ou commitada no repositório.
- **Termos aplicáveis:** sujeito aos termos de serviço vigentes do provedor da ferramenta utilizada na data de geração.
- **Escopo deste piloto:**
  - `eq_leg_press_45.webp` (aparelho: `Leg Press 45°`)
  - `eq_polia_regulavel.webp` (aparelho: `Polia Regulável`)
  - `eq_mesa_flexora.webp` (aparelho: `Mesa Flexora`)
  - `eq_cadeira_flexora.webp` (aparelho: `Cadeira Flexora`)
  - `ex_leg_press_45.webp` (exercício: `Leg Press 45°`)
  - `ex_mesa_flexora.webp` (exercício: `Mesa Flexora`)
  - `ex_cadeira_flexora.webp` (exercício: `Cadeira Flexora`)
  - `ex_face_pull_polia.webp` (exercício: `Face Pull na Polia`)

*(Se um lote parcial for entregue por limite de quota, apenas os arquivos efetivamente presentes no repositório e registrados em `CatalogAssetRegistry.kt` compõem o commit atual.*)

## Onda 6 (Issue #253)

- **Data de geração:** 2026-12-20
- **Ferramenta / modelo:** ferramenta de geração de imagens OpenAI usada pelo Codex; o identificador do modelo não foi exposto pela interface.
- **Pós-processamento:** recorte das pranchas temporárias em 20 ilustrações, remoção do fundo branco conectado às bordas com alfa, redimensionamento para `512 × 512 px` e exportação para WebP transparente via Python/Pillow.
- **Referências de terceiros:** nenhuma imagem externa foi usada ou incorporada. As pranchas brutas e prévias ficaram fora do repositório e foram removidas antes do commit.
- **Escopo:** 10 exercícios de bíceps e 10 de tríceps, conforme a lista da issue #253.
