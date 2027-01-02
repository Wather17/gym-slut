# Guia de Uso — Gym Slut

Guia rápido para instalar, configurar seus treinos e acompanhar suas cargas no **Gym Slut**.

---

## 1. Instalação e Atualização

1. Acesse a [última release no GitHub](https://github.com/Wather17/gym-slut/releases/latest) e baixe o arquivo `gym-slut-vX.Y.Z.apk`.
2. Abra o arquivo no celular Android (8.0+) e permita a instalação de apps desconhecidos para o navegador/gerenciador de arquivos, se solicitado.
3. **Ao atualizar para uma nova versão:** instale o novo APK **direto por cima** do app já instalado (sem desinstalar). Seus planos, sessões, histórico e aparelhos cadastrados serão mantidos automaticamente.

---

## 1.1 Navegação Principal (4 Abas)

O menu inferior do Gym Slut é organizado em **4 abas lógicas** conforme o que você quer fazer:

| Aba | Pergunta | O que você encontra |
|---|---|---|
| **Hoje** | *"O que eu faço agora?"* | Treino do dia (ou sessão ativa), resumo rápido da dieta, saúde, revisões vencidas da Academy e atalho da sequência. |
| **Treino** | *"Meus treinos e biblioteca"* | **Planos** (ativo, divisões, editor, import JSON), **Biblioteca** (Exercícios & Aparelhos) e **Academy**. |
| **Dieta** | *"Minha alimentação"* | **Resumo**, **Planos**, **Compras**, **Orçamento** e **Alimentos**. |
| **Progresso** | *"Estou evoluindo?"* | **Histórico** (sessões, PRs e cargas), **Medidas** (peso e cintura) e **Saúde** (sono, passos e hidratação). |

No topo das 4 abas principais ficam o pill de **XP & Gamificação** (ex.: `Nv 12`, oculto quando desativado) e as **Configurações** (`⚙` — tema, lembretes, backup local `.zip`, Cloudflare R2 e privacidade).

---

## 2. Catálogo de Aparelhos e Exercícios

Em **Treino → Biblioteca**, o app já vem pronto com **55 aparelhos** e **118 exercícios** em PT-BR (incluindo máquinas guiadas, polias, halteres, barras, peso corporal e cardio).

- Use a barra de busca e os filtros por **grupo muscular** ou **aparelho** para encontrar exercícios rapidamente.
- Precisa de uma máquina específica da sua academia? Cadastre aparelhos e exercícios customizados direto pela aba **Catálogo** (com campo de observações para anotar regulagem do banco ou dicas de postura, foto via **Galeria** ou **Câmera** salva 100% offline e campo opcional de **Link do YouTube** para o vídeo de execução).
- **Guia de execução e detalhes do aparelho:** toque em qualquer exercício no **Catálogo** (ou no ícone `▶` no **Treino Ativo** e no **Editor/Seletor de Ficha**) para abrir o painel com foto (com herança automática da foto do aparelho quando o exercício não tiver foto própria), músculos trabalhados, aparelho, observações técnicas e atalho para o YouTube; na aba **Aparelhos**, toque em um card para abrir seus detalhes e exercícios vinculados.

---

## 3. Montando seu Plano e Cronograma Semanal

Na aba **Planos**:

1. **Crie um plano** (ex.: `Adaptação`, `ABC`, `Push / Pull / Legs`). Você pode ter vários planos salvos e escolher qual fica **Ativo**.
2. **Adicione fichas de treino** dentro do plano (ex.: `Empurrar`, `Puxar`, `Pernas`).
3. **Monte cada ficha** selecionando exercícios do catálogo e definindo **séries**, **repetições alvo** (ou uma faixa opcional, como `8–12`; também há prescrições de **tempo/distância**) e **tempo de descanso (em segundos)**.
4. **Configure o cronograma semanal (Seg–Dom):** associe cada dia da semana a uma ficha ou deixe como **Descanso**.
5. **Importar, exportar e gerar planos com IA (JSON):** toque em **Prompt para IA** para copiar seu catálogo (com indicação de peso corporal, tempo e cardio) e o contrato JSON v2, gere o treino com sua IA (ou use a skill `workout-plan-builder` no repositório) e importe em **Importar JSON** (aceita JSON v1 e v2 de forma aditiva, sem apagar histórico nem planos existentes). No detalhe de qualquer plano, use **Exportar JSON** para copiar ou salvar um arquivo `.json`.

---

## 4. Executando um Treino na Academia

Na aba **Hoje**:

- A faixa **Seg–Dom** abre a prévia do treino ou descanso de cada dia. Em outro dia, a prévia é somente leitura e não inicia o treino; use **Voltar para hoje** ou toque no dia atual para voltar.
- O dia atual acompanha a data do dispositivo automaticamente, e a prévia atualiza quando o plano ativo ou o cronograma mudar.
- Se quiser treinar outra ficha fora da ordem do cronograma, basta escolhê-la na lista e iniciar normalmente.

Durante o **Treino Ativo**:

1. **Sugestão de carga e dupla progressão:** cada série já vem preenchida com os valores da última sessão concluída daquele exercício (ou da prescrição da ficha). Quando todas as séries prescritas chegam ao teto de reps, a próxima sessão sugere o incremento de carga e reinicia reps no piso da faixa (ex.: `8` em `8–12`); se ainda não chegaram ao teto, recomenda manter a carga e continuar buscando reps. Exercícios de peso corporal sugerem `+1 rep` e isometrias `+5s` quando a meta é atingida. O banner **Manter anterior** restaura os valores anteriores nas séries ainda pendentes, sem alterar séries concluídas. Escolher essa opção após uma sugestão de avanço pede uma sessão de consolidação: na próxima vez, o app mantém carga e reps anteriores enquanto você confirma o desempenho. Uma série de trabalho com RIR zero, desconforto ou descanso longo também segura o avanço; séries de aquecimento não contam para a decisão.
   - A referência `Ant:` abaixo dos campos preserva o resultado da série correspondente, mesmo enquanto você altera a carga ou as repetições. Séries sem correspondência anterior mostram `Ant: —`.
   - Ao concluir uma série, o app destaca deltas positivos e recordes pessoais (PR) de carga, 1RM estimado, volume, repetições, duração ou distância, conforme o tipo de exercício. Empates não são destacados como novo recorde.
   - Use o ícone **Histórico** no card para consultar a evolução do exercício; ao voltar, a sessão e o timer continuam no treino ativo.
2. **Registro rápido adaptado ao exercício:**
   - **Carga × Repetições:** peso (`kg`) e repetições (`REPS`).
   - **Peso Corporal:** apenas repetições (`REPS`), mantendo o volume em `kg` do histórico limpo.
   - **Tempo (Isometria):** tempo em segundos (`TEMPO (s)`).
   - **Cardio (Tempo + km):** duração em minutos (`MIN`) e distância opcional (`KM`), sem disparar timer de descanso quando o descanso for `0s`.
3. **Timer e controles na notificação:** o timer de descanso inicia automaticamente ao concluir uma série, com `-15s`, `+15s`, **Pausar/Retomar** e **Pular** na tela. A notificação contínua reúne o descanso e os controles da série atual.
   - Use **Configurações → Treino e descanso → Controle na barra de notificações** para habilitar ou desabilitar os controles fora do app (ligado por padrão). Ao abrir o treino ativo com a opção ligada, o Android pode pedir permissão para notificações.
   - Toque em **Concluir** para registrar a série atual. Em **Editar**, envie carga e repetições (`80x10`, `80,5 x 10` ou apenas `12`), repetições (`12`), duração (`45s`, `1m30s` ou `1:30`) ou cardio (`20`, `20 3,5` ou `3,5km`). Uma resposta válida atualiza os valores, conclui a série e inicia o descanso conforme suas preferências.
   - **Próx. exerc.** aparece quando mais de um exercício ainda tem séries pendentes. Durante o descanso, a mesma notificação mostra o cronômetro e as ações `+15s` e `Pular`; ao concluir todas as séries, ela oferece um atalho para revisar o treino no app.
   - A tela de bloqueio segue as configurações de privacidade do Android e do fabricante do aparelho; o sistema ainda pode exigir desbloqueio para executar uma ação.
4. **Séries extras:** adicione ou remova séries sob demanda durante a execução.
5. **Substituir, excluir ou adicionar exercício na hora:**
   - **Substituir exercício:** no menu (`⋮`) do card, abre o seletor do catálogo com busca por texto e filtro muscular mantendo as séries alvo e o tempo de descanso originais, pré-sugerindo a última carga do exercício substituto.
   - **Excluir exercício:** no menu (`⋮`) do card, remove o exercício desta sessão (bloqueado com aviso quando restar apenas 1 exercício, orientando a usar **Descartar**).
   - **+ Adicionar exercício:** ao final da lista de exercícios, abre o seletor do catálogo e permite configurar séries (`1..20`) e descanso (`0..600s`) pré-preenchidos pelo tipo do exercício, anexando o exercício ao final da sessão (e opcionalmente à ficha original quando vinculada).
   - Caso haja séries já concluídas no card substituído/excluído, o app exibe alerta antes de confirmar; quando aplicável à ficha original, você pode marcar opcionalmente **Também atualizar a ficha original** (desmarcado por padrão).
6. Ao terminar, toque em **Finalizar treino** para salvar no histórico (ou **Descartar** se abriu por engano).

---

## 5. Histórico e Evolução de Cargas

Na aba **Histórico**:

- Veja todas as sessões concluídas em ordem cronológica e toque em qualquer uma para abrir os detalhes de cada série.
- Consulte também o **histórico por exercício** para visualizar rapidamente suas últimas cargas e repetições realizadas.
- Acesse **Medidas corporais** (também disponível pelo atalho na aba **Hoje**) para alternar entre **Peso (kg)** e **Cintura (cm)**:
  - **Padronização (Peso):** pese-se preferencialmente pela manhã, após ir ao banheiro e antes de comer, beber ou treinar.
  - **Padronização (Cintura):** meça pela manhã em jejum, com o abdômen relaxado após expirar normalmente e com a fita nivelada na altura do umbigo sem comprimir a pele.
  - **Múltiplas medições no mesmo dia:** todas ficam listadas no histórico para consulta, edição ou exclusão, mas apenas a **1ª medição cronológica do dia** representa o dia no gráfico e na curva de tendência.
  - **Histórico recolhível por mês:** nas duas abas (**Peso** e **Cintura**), os registros são agrupados por mês (com contagem no cabeçalho). Apenas o mês mais recente presente nos registros inicia expandido; meses anteriores começam recolhidos e podem ser expandidos com um toque. O estado de expansão é preservado enquanto o app está aberto e é independente entre as abas.
  - **Tendência de 7 dias:** a linha de média móvel aparece a partir de 2 dias válidos na janela dos últimos 7 dias (`[D-6 .. D]`), sem inventar valores para dias sem registro, destacando também a variação recente em `kg` ou `cm`.

---

## 6. Tema e Backup Portátil (.zip e .json)

Na aba **Configurações**:

- **Tema:** escolha entre **Escuro** (padrão), **Claro** ou **Seguir o sistema**.
- **Controle na barra de notificações:** habilite os controles de série durante o treino ou desligue-os. O timer de descanso continua funcionando mesmo com essa opção desligada.
- **Exportar backup (.zip):** gera um pacote `.zip` completo com catálogo, planos, cronograma, histórico, pesagens, medidas de cintura, fotos customizadas, tema, preferências de treino e políticas de backup na nuvem — ideal antes de trocar de celular. A restauração aplica essas preferências somente quando elas existem no backup; arquivos antigos preservam as preferências atuais do aparelho. Credenciais do R2 e status local de sincronização nunca fazem parte do arquivo.
- **Lembretes de medidas corporais:** em **Medidas corporais**, abra a aba **Peso** ou **Cintura** e toque em **Configurar** no cartão **Lembrete**. Os dois lembretes começam desativados e são independentes. Escolha horário, recorrência e, se necessário, dias da semana ou intervalo de 1 a 365 dias. Com “Não lembrar se já registrei hoje” ativado, registrar ou editar uma medição para hoje cancela o lembrete pendente daquela medida. No Android 13 ou superior, permita notificações para receber os avisos; negar a permissão não impede o registro manual. O atalho em **Configurações** abre o mesmo hub.
- **Restaurar backup (.zip ou .json):** importa um arquivo `.zip` ou `.json` legado (`v1`..`v6`) exportado anteriormente, exibindo um resumo antes de aplicar a restauração de forma atômica.

---

## 7. Backup Automático na Nuvem (Cloudflare R2)

Você pode conectar seu próprio bucket no **Cloudflare R2** (10 GB gratuitos no plano Free) para enviar backups `.zip` completos (dados + fotos) automaticamente após cada treino e uma vez por dia, mantendo rotação automática das últimas versões (`3`, `5`, `10` ou `20` backups).

### Como criar o bucket e o token no Cloudflare R2

1. Acesse o painel da [Cloudflare](https://dash.cloudflare.com/) e abra **R2 Object Storage**.
2. Copie seu **Account ID** (visível na barra lateral direita da página do R2).
3. Clique em **Create bucket**, escolha um nome em letras minúsculas (ex.: `gymslut-backups`) e confirme.
4. Na página do R2, clique em **Manage R2 API Tokens** → **Create API token**:
   - **Token name:** `gym-slut-backup`
   - **Permissions:** selecione **Object Read & Write**
   - **Specify bucket(s):** selecione **Apply to specific buckets only** e marque apenas o bucket criado (`gymslut-backups`).
5. Crie o token e copie os dois valores exibidos uma única vez:
   - **Access Key ID**
   - **Secret Access Key**

### Configurando no Gym Slut

1. Abra **Configurações** → **Backup na Nuvem (Cloudflare R2)** → **Configurar Cloudflare R2**.
2. Preencha **Account ID**, **Bucket**, **Access Key ID**, **Secret Access Key** e mantenha o **Prefixo** padrão (`gymslut/` em produção ou `gymslut-debug/` no build Debug).
3. Toque em **Testar e salvar**. As chaves são criptografadas com o **Android Keystore** e nunca saem do aparelho nem entram nos arquivos `.zip`.
4. Ajuste **Backup automático**, **Somente no Wi-Fi** (ligado por padrão) e **Manter últimos backups**. Use **Fazer backup agora** para envio imediato ou **Restaurar da nuvem** para baixar e validar qualquer snapshot salvo.

---

## 8. Dieta, Compras, Orçamento e Importação JSON

Na aba **Dieta**:
- **Resumo:** é a aba inicial. Registre refeições do dia, veja kcal e macros realizados, aderência, tendências e notas de reavaliação/saúde. Em **Hoje**, o card mostra só o plano, progresso, uma métrica curta e o atalho **Abrir Dieta**.

- **Alimentos:** catálogo pessoal pré-populado com 150 alimentos base em 8 categorias, referências nutricionais aproximadas e editáveis, fatores de conversão/rendimento e editor opcional de preços (`R$`). No editor, **Forma de compra** pode ser definida sem preço; se não configurada, usa primeiro a embalagem do preço cadastrado e, na ausência dela, a unidade/estado de referência do catálogo.
- **Planos:** monte planos alimentares com refeições, combinações, porções, frequências semanais (`0..21`), troca rápida de frequência e substituição nutricional equivalente entre alimentos. No detalhe de um plano, alterne entre **Cardápio** e **Refeições** para atribuir uma combinação por refeição e dia da semana; planos antigos continuam usando a frequência manual até preencher o cardápio. Use **Distribuir na semana** para distribuir deterministicamente frequências de até sete dias.
- **Check-in e reavaliação:** no card **Dieta de hoje**, registre cada refeição escalada como **Segui**, **Troquei** (escolhendo outra combinação da mesma refeição) ou **Fora**; toque novamente no estado ativo para remover o registro. O total realizado soma somente combinações seguidas ou trocadas, sem estimar refeições fora do plano. Aderência usa apenas refeições registradas e é exibida em janelas de 7, 14 e 28 dias. A leitura educativa cruza os últimos 14 dias com médias móveis de peso/cintura e o objetivo do perfil; ela sugere quando coletar mais dados ou considerar uma revisão, mas não muda metas, porções, cronograma ou lista de compras. Os check-ins acompanham o backup e uma opção excluída permanece registrada sem referência à opção.
- **Prompt para IA e exportação:** em **Dieta → Planos**, use **Prompt para IA** para copiar uma instrução com o catálogo local compacto, preços cadastrados, perfil metabólico e metas do plano ativo. O prompt pede um JSON v1 compatível com a importação e não chama serviços externos. No detalhe do plano, escolha **Exportar JSON** para copiar o conteúdo ou salvá-lo como `.json`; a exportação inclui cardápio semanal, metas e definições dos alimentos usados para permitir a importação em outro aparelho. Planos sem refeições, combinações ou itens exportáveis mostram um erro em vez de gerar um arquivo vazio.
- **Metas nutricionais:** no detalhe do plano, toque em **Configurar metas** para preencher kcal, proteína, carboidratos e gordura manualmente, ou removê-las. O perfil metabólico (sexo biológico, idade, altura, atividade e objetivo) pode ser salvo separadamente e usado pela estimativa Mifflin–St Jeor. O peso sugerido vem da pesagem mais recente e pode ser editado; calcular não cria registros no histórico. A estimativa de calorias/macros é totalmente editável antes de salvar no plano e não substitui orientação profissional. A comparação **Planejado vs. Meta** acompanha o dia selecionado quando há cardápio; sem cardápio definido para aquele dia, usa a média diária semanal. A lista de planos mostra kcal e proteína quando configuradas.
- **Importar JSON:** na seção **Planos**, toque em **Importar JSON** para colar texto (ou abrir arquivo `.json` de até 1 MB) seguindo o contrato versionado v1 documentado em [MEAL_PLAN_JSON_CONTRACT.md](MEAL_PLAN_JSON_CONTRACT.md). A prévia mostra alimentos vinculados automaticamente, novos alimentos em `foods[]` e pendências/ambiguidades para resolução antes da gravação atômica.
- **Compras e Orçamento:** gere listas de compras consolidadas a partir das frequências reais do plano ativo e acompanhe o custo por combinação, diário, semanal e mensal. As parcelas são convertidas para a forma de compra; quando faltar rendimento ou fator de unidade, a quantidade original fica visível separadamente com **Conversão pendente**. Exemplo: 250 g de arroz preparado, 4 vezes na semana, com rendimento 2,5 resulta em 400 g crus para uma semana, mesmo sem preço cadastrado.
- **Dieta de hoje:** o **Resumo** e o card compacto em **Hoje** mostram o plano ativo e refeições atribuídas ao dia local. Toque em **Abrir Dieta** para abrir o Resumo.

---

## 9. Gym Academy (Repetição Espaçada)

Acesse a **Gym Academy** pelo atalho no topo da aba **Catálogo** (ou pelo cartão compacto na aba **Hoje**, exibido apenas quando houver revisões vencidas):

- **Cartões automáticos e conteúdo curado (6 categorias):** sincroniza cartões de **Aparelhos**, **Exercícios** e **Grupos Musculares** a partir do catálogo (itens padrão e customizados) e inclui conteúdos offline em pt-BR de **Acessórios** (reaproveitando os itens de peso livre, peso corporal e outros já cadastrados no catálogo, com finalidade e uso seguro), **Anatomia** (os 11 grupos musculares em modo textual com exemplos reais do catálogo) e **Terminologia** (20 termos essenciais de musculação). Renomear um item preserva o progresso; excluir arquiva o cartão preservando o histórico de revisões.
- **Mídia e modo textual:** fotos próprias do aparelho ou do exercício aparecem como pergunta visual; quando não há foto própria, o cartão entra automaticamente em **Modo textual** com pistas sanitizadas sem revelar o nome da resposta.
- **Fila diária inteligente:** revisões devidas aparecem primeiro (incluindo revisões intradiárias), seguidas de cartões novos até o limite diário (padrão `5`, configurável entre `1` e `100`), priorizando itens da próxima ficha do plano ativo e do histórico de treino.
- **Sessão de estudo e retomada:** toque no cartão ou em **Mostrar resposta** e avalie com **Errei**, **Difícil**, **Bom** ou **Fácil** vendo o próximo intervalo previsto pelo algoritmo FSRS-6. Cada resposta é salva imediatamente para retomada segura.
- **Painel e configurações:** o painel diferencia **Retenção desejada (meta FSRS)** (ajustável entre `70%` e `97%`) de **Taxa de acerto observada** nas revisões registradas.

## 10. Gamificação (Progresso & Conquistas)

Acompanhe XP, nível, patente, sequência de consistência, semanas firmes/ativas e **35 conquistas** de forma opcional diretamente a partir do seu histórico real (sem adicionar uma nova aba à navegação inferior de 4 abas):

- **4 domínios e tetos diários (máximo 135 XP/dia):**
  - **Treinos:** `50 XP` por treino concluído (`1x/dia`, teto `50 XP`).
  - **Dieta:** `10 XP` por refeição registrada (teto `30 XP/dia`).
  - **Medidas:** `15 XP` por peso + `15 XP` por cintura (teto `30 XP/dia`).
  - **Gym Academy:** `5 XP` por revisão concluída (teto `25 XP/dia`).
- **Patentes discretas de nível:** `Iniciante` (1–4), `Consistente` (5–9), `Disciplinado` (10–19), `Veterano` (20–34), `Referência` (35–49) e `Lenda` (50+).
- **Constância saudável (sem cobrar pesagem diária):** sua sequência global, semanas ativas (`>= 5` dias ativos na semana Seg–Dom) e **Dias completos** consideram **Treinos, Dieta e Gym Academy**. Registrar peso ou cintura continua somando XP e progredindo conquistas de **Medidas**, mas não quebra nem mantém o streak para não incentivar pesagens diárias artificiais.
- **Semanas consistentes e dieta:** acompanhe **Semanas firmes** (`>= 3` treinos por semana Seg–Dom) e a diferença entre **Dias registrados** (inclui `Fora do plano`) e **Dias aderentes** (sem refeições fora do plano). Dias de descanso do plano ativo preservam a sequência.
- **Próximos marcos, categorias e filtros:** a tela **Progresso & Conquistas** destaca até **3 próximos marcos** mais perto do desbloqueio e permite filtrar as 35 conquistas por status (`Todas`, `Em progresso`, `Desbloqueadas`) e por categoria (`Constância`, `Treinos`, `Dieta`, `Medidas`, `Gym Academy`, `Dia Completo`). Conquistas não concedem XP bônus.
- **Acesso e opt-out:** o pill de nível aparece na barra superior das abas principais quando a gamificação está ativa. Para ligar ou desligar, use **Configurações → Gamificação (XP, níveis e streaks)** (ligada por padrão e incluída no backup `.zip`).
- **Detalhes técnicos:** consulte [GAMIFICATION.md](GAMIFICATION.md).

---

## 11. Saúde via Android Health Connect (Sono, Passos e Hidratação)

A integração com o **Android Health Connect** é opcional, somente leitura e 100% local no aparelho: o Gym Slut nunca envia seus dados de saúde para servidores externos.

### Como conectar (inclusive Galaxy Fit 3 / Galaxy Watch)

1. No **Samsung Health**, abra **Menu (≡) → Configurações (⚙) → Health Connect** e permita que o Samsung Health compartilhe **Sono**, **Passos** e **Água/Hidratação**.
2. No **Gym Slut**, acesse **Configurações → Saúde (Android Health Connect)** (ou o cartão de **Saúde** na aba **Hoje**) e toque em **Conectar Health Connect**.
3. Autorize as métricas desejadas (você pode conceder permissões parciais) e, se disponível no seu Android, marque **Ler dados históricos (> 30 dias)** para importar até 180 dias na primeira sincronização.

### Lendo os gráficos da tríade

Na tela **Saúde**, alterne entre as janelas **7d**, **14d** e **28d**:

- **Sono (destaque):** duração total atribuída ao dia em que você acordou (noites que cruzam a meia-noite contam no dia seguinte), média de dormir/acordar, contagem de noites adequadas (`>= 7h`) e curtas (`< 6h`), além da distribuição de estágios (**Profundo**, **REM**, **Leve** e **Acordado**) quando enviados pelo relógio/pulseira. Quando não há sono registrado para hoje, o cartão mostra o último registro de sono até hoje indicando a data (ex.: `Última noite · 24/12`); sem nenhum registro válido até hoje, exibe `—`.
- **Passos (NEAT):** total diário de passos e comparação dos últimos 7 dias com os 7 dias anteriores para acompanhar variações no gasto fora do treino.
- **Hidratação:** total diário em mL comparado à referência educativa de `35 mL/kg` (usando seu peso mais recente, entre `1,5 L` e `5,0 L`; fallback de `2,0 L` sem pesagens).
- **Registro manual de água:** na tela **Saúde**, use um atalho de adição rápida, registre um volume e horário personalizados ou ajuste o total do dia. Cada volume manual deve ficar entre `1` e `30.000 mL`, inclusive; fora dessa faixa, o app mostra um aviso e não salva a alteração.

### Interpretando os cruzamentos educativos

Quando há dados suficientes nas duas faixas comparadas, a seção **Cruzamentos com sua Rotina** exibe os 6 cruzamentos abaixo:

- **Sono × Dieta:** aderência média dos check-ins alimentares em dias com sono `>= 7h` vs `< 6h`.
- **Sono × Treinos:** taxa de dias com treino concluído após noites `>= 7h` vs `< 6h`.
- **Sono × Oscilação de Peso:** variação média diária na balança após noites `>= 7h` vs `< 6h` (útil para reconhecer retenção hídrica).
- **Passos (NEAT) × Peso:** mudança semanal dos passos lado a lado com a variação da média móvel de peso.
- **Hidratação × Rotina:** comparação de treinos e aderência da dieta entre dias na meta e dias abaixo de `75%` da referência.
- **Gasto estimado × Tendência de peso:** em janela de 14 dias (com pelo menos `4` dias de gasto total estimado em cada semana), compara a média diária de gasto estimado dos últimos 7 dias com os 7 dias anteriores junto da variação semanal da média móvel de peso quando disponível.

Os cruzamentos e as notas exibidas na revisão da dieta são apenas informativos — nunca alteram suas metas, porções, treinos ou dados automaticamente, e na v1 não afetam XP nem streak da Gamificação.

- **Detalhes técnicos e troubleshooting:** consulte [HEALTH_CONNECT.md](HEALTH_CONNECT.md).
