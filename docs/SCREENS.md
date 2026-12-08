# Especificação de Fluxos de Telas e Navegação — MoviClub

---

## 1. Arquitetura de Navegação Geral

O aplicativo utiliza um único `NavHost` no Jetpack Compose com **rotas Type-Safe (`@Serializable`)** divididas em **3 grupos**:
1. **Fluxo de Autenticação (Sem Bottom Bar):** `SplashRoute`, `LoginRoute`, `OnboardingRoute`.
2. **Fluxo Principal (Com Bottom Bar de 4 abas):** `HomeRoute`, `TrainingRoute`, `SocialRoute(initialTab)`, `ProfileRoute`. A navegação entre abas preserva o estado (`saveState = true`, `restoreState = true`, `launchSingleTop = true`).
3. **Fluxos Imersivos e Secundários (Sem Bottom Bar):** Gravação ativa, pós-treino, detalhe do treino, criar grupo, detalhe do grupo, diagnóstico de sensores, fila offline, editar perfil, preferências de treino e ajuda/sobre.

### Mapa de Navegação

```text
[SplashRoute]
   ├── (Não autenticado) ──> [LoginRoute] ──> (1º acesso) ──> [OnboardingRoute] ──┐
   │                                      └── (Conta existente: restaura Room) ───┤
   └── (Autenticado + perfil completo) ───────────────────────────────────────────┤
                                                                                  ▼
┌────────────────────────────────── BOTTOM BAR ────────────────────────────────────┐
│  [1. Home]              [2. Training]           [3. Social]         [4. Profile] │
│     │                      │                       │                   │         │
│     ├─> [WorkoutActive]    ├─> [WorkoutActive]     ├─> [CreateGroup]   ├─> [EditProfile]
│     ├─> (Aba Social)       ├─> [WorkoutDetail]     ├─> [GroupDetail]   ├─> [SensorDiag]
│     ├─> (Aba Training)     └─> [SensorDiag]        └─> (Modal Código)  ├─> [SyncQueue]
│     ├─> [WorkoutDetail]                                                ├─> [WorkoutPrefs]
│     └─> [SyncQueue]                                                    └─> [About]
│                            ▼
│               [WorkoutActive] ──> [WorkoutSummary] ──> (Volta p/ Home)
└──────────────────────────────────────────────────────────────────────────────────┘
```

### Comportamentos Globais

* **Banner de Treino Ativo (`ActiveWorkoutBanner`):** Se o usuário iniciar um treino e minimizar a tela de gravação (botão `⌄` ou voltar), o `WorkoutTrackingService` continua ativo e um **banner fixo em Laranja (`#F97316`) com texto branco** aparece imediatamente acima da `NavigationBar` em todas as abas principais: `[Ícone Modalidade] Em andamento • MM:SS • Toque para retornar`.
* **Regra de Sessão Única:** Se já houver uma sessão `RECORDING` ou `PAUSED` ativa em `WorkoutSessionManager` e o usuário tentar iniciar outro treino na `Home` ou em `Training`, exibe um `AlertDialog` (*"Você já tem um treino em andamento"*) com opções **"Retomar treino atual"** ou **"Cancelar"**. Nunca inicia duas sessões simultâneas.

---

## 2. Fluxo de Autenticação e Onboarding

### 2.1 Tela de Splash / Roteamento Inicial (`SplashRoute`)
* **Objetivo:** Validar sessão ativa no Firebase Auth, verificar cache local no Room e detectar treino interrompido inesperadamente (`status IN ('RECORDING', 'PAUSED')`).
* **Fluxo:**
  1. Exibe logo minimalista **MoviClub** sobre fundo `#FAFAFA`.
  2. Verifica `FirebaseAuth.currentUser`:
     * **Nulo:** redireciona para `LoginRoute`.
     * **Autenticado + `UserProfileEntity` completo no Room (com `username` preenchido):** funciona **100% offline** e redireciona imediatamente para `HomeRoute`.
     * **Autenticado + Room vazio (ex.: dados limpos ou novo aparelho):**
       * *Online:* busca `users/{uid}` no Firestore. Se existir, restaura perfil/histórico para o Room e vai para `HomeRoute`; se não existir, vai para `OnboardingRoute`.
       * *Offline:* exibe aviso limpo *"Conecte-se à internet para carregar seu perfil"* com botão **"Tentar novamente"**.
  3. **Recuperação de falha:** Caso exista uma sessão salva no Room com `status IN ('RECORDING', 'PAUSED')` sem serviço ativo em execução, exibe um `AlertDialog` na `HomeRoute` oferecendo **"Retomar gravação"** ou **"Finalizar e salvar o que foi registrado"** (se atingir o tempo mínimo) / **"Descartar"**.

### 2.2 Tela de Login (`LoginRoute`)
* **Objetivo:** Autenticação rápida e exclusiva via conta Google (*Credential Manager* + Firebase Auth).
* **Hierarquia Visual (Light Mode suave):**
  1. Logotipo **MoviClub** + subtítulo editorial *"Seu clube em constante movimento"*.
  2. 3 destaques limpos em cards sutis (Sensores, Constância e Rankings).
  3. Botão primário em pílula (`52.dp`): **"Continuar com Google"**.
  4. Nota discreta de privacidade informando uso apenas para perfil e rankings.
* **Fluxo de Ações:**
  1. Usuário toca em **"Continuar com Google"** → exibe indicador de carregamento no botão.
  2. **Sucesso:**
     * **Conta existente no Firestore (`users/{uid}`):** exibe estado *"Restaurando seus dados..."*, sincroniza para o Room: `UserProfileDto` (incluindo `modalityStats` → `ModalityProgressEntity`), `monthly_history`, últimos **50** `workouts` (`uid == auth.uid` ordenados por `startedAt DESC`), `friends` e `groups` do usuário, e navega para `HomeRoute` limpando a pilha.
     * **Primeiro acesso:** navega para `OnboardingRoute`.
  3. **Erro / Cancelamento:** Exibe `Snackbar` informativa (*"Sem conexão para login inicial"* ou *"Login cancelado"*).

### 2.3 Tela de Onboarding Inicial (`OnboardingRoute`)
* **Objetivo:** Configurar identidade social, meta semanal inicial e explicar permissões do Android antes dos pop-ups nativos.
* **Fluxo em 3 Passos (Stepper Horizontal):**
  * **Passo 1 — Identidade no Clube:**
    * Pré-preenche nome de exibição e foto da conta Google.
    * Campo obrigatório `@username` único: validação de formato (`^[a-z0-9_]{3,20}$`, apenas minúsculas, números e `_`, 3 a 20 caracteres) + verificação em tempo real contra `usernames/{username}` no Firestore.
    * **Offline:** exibe aviso impedindo avançar no Passo 1 sem conexão (reserva de `@username` exige Firestore).
  * **Passo 2 — Sua Meta Semanal:**
    * Alternância entre **`Treinos/semana`** (presets `2x`, `3x` *[padrão]*, `4x`, `5x`, `6x`, `7x`) ou **`Pontos/semana`** (presets `300`, `500` *[padrão]*, `800`, `1000`, `1500`).
    * Subtítulo explicando o bônus de `+100 pts` no ranking mensal ao atingir 100% da meta (segunda a domingo).
  * **Passo 3 — Permissões de Monitoramento:**
    * Cards explicativos claros antes de disparar os pedidos nativos:
      * *Reconhecimento de Atividade (`ACTIVITY_RECOGNITION`):* contagem precisa de passos.
      * *Localização (`ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION`):* trajeto no mapa OpenStreetMap e distância em Caminhada/Corrida.
      * *Notificações (`POST_NOTIFICATIONS` no Android 13+):* notificação do treino ativo em segundo plano e lembretes locais de *streak*.
    * Botão **"Permitir e Começar"** + ação discreta **"Configurar depois"**.
* **Conclusão:** Reserva `usernames/{username}`, grava `users/{uid}` no Firestore e `UserProfileEntity` + `ModalityProgressEntity` (Nível 1, 0 XP nas 3 modalidades) no Room, e navega para `HomeRoute` limpando a pilha.

---

## 3. Fluxo Principal (Telas da Bottom Bar)

### 3.1 Tela Início (`HomeRoute`)
* **Objetivo:** Central diária de engajamento, visualização de constância e atalho imediato para treinar.
* **Hierarquia Visual (estilo clean NRC, de cima para baixo):**
  1. **TopAppBar:**
     * Saudação curta (*"Olá, [Primeiro Nome]"*).
     * **Chip de Ofensiva (Streak Efetivo):** `🔥 X dias` — preenchido em `secondaryContainer` (`#FFF7ED`) com texto `#C2410C` se já treinou hoje; estilo *outlined* suave se ainda não treinou hoje (mostra `0 dias` se `lastWorkoutDate` for anterior a ontem).
     * **Ícone de Sincronização (`SyncStatusBadge`):** Nuvem verde (`Sincronizado`) ou badge âmbar (`N pendente(s)`) — tocar abre `SyncQueueRoute`.
  2. **Card Hero — Iniciar Treinamento:**
     * Card suave de alto contraste (`RoundedCornerShape(24.dp)`, superfície `#FFFFFF` com borda `1.dp` `#E2E8F0` ou destaque editorial limpo) com frase motivacional curta.
     * Botão principal em pílula Laranja `#F97316` (texto branco, `52.dp`): **"Iniciar Treino"**.
     * 3 *chips* rápidos em pílula logo abaixo: `Caminhada` | `Corrida` | `Academia`.
  3. **Card — Progresso Semanal e Resumo do Dia:**
     * Pontos de treinos de hoje e tempo ativo do dia (em `JetBrains Mono` `tnum`).
     * Barra de progresso da **Meta Semanal** (ex.: `2 de 3 treinos • +100 pts ao concluir` ou selo verde *"Meta concluída! +100 pts garantidos"*).
     * **Timeline da Semana:** 7 círculos (`S T Q Q S S D`) preenchidos em Laranja `#F97316` nos dias com treino válido e contorno destacado no dia atual.
  4. **Card — Posição no Ranking (`Minha Liga`):**
     * Exibe Liga atual (ex.: *Liga Prata*), posição calculada no mês dentro da liga (`#4`) e texto motivacional (*"Faltam 85 pts para alcançar o #3"* ou *"Você lidera a Liga!"* se `#1`).
  5. **Seção — Amigos Hoje:**
     * Faixa horizontal compacta com avatares (Coil + fallback iniciais) dos amigos em `cached_friends` com `lastWorkoutDate == today` (ex.: *"Ana, Lucas e +2 treinaram hoje"*) ou card discreto convidando a adicionar amigos.
  6. **Card — Último Treino:**
     * Resumo da atividade mais recente (modalidade, data, pontos e badge de sync).
* **Fluxo de Ações:**
  * Tocar em **"Iniciar Treino"** → navega para a aba `TrainingRoute` (decisão fixa, sem Bottom Sheet duplicado).
  * Tocar em um dos 3 *chips* rápidos → executa pré-validação e vai direto para `WorkoutActiveRoute(modality)`.
  * Tocar no card de **Ranking** → troca para `SocialRoute(initialTab = RANKINGS)`.
  * Tocar na seção **Amigos Hoje** → troca para `SocialRoute(initialTab = FRIENDS)`.
  * Tocar no **Último Treino** → abre `WorkoutDetailRoute(workoutId)`.
* **Estado Offline:** Funciona integralmente usando dados do Room; Ranking e Amigos exibem o último snapshot em cache com selo discreto *"Offline • Atualizado às HH:MM"*.

### 3.2 Tela Treinos (`TrainingRoute`)
* **Objetivo:** Selecionar modalidade, acompanhar evolução (XP/Nível), ver estatísticas e consultar histórico completo.
* **Hierarquia Visual:**
  1. **Seção — Modalidades e Níveis:**
     * 3 cards selecionáveis (coluna compacta com borda `2.dp` Laranja quando selecionado):
       * **Caminhada** (`1.0x`) — Nível atual + barra de XP (`currentXp / 500`) + sensores (`GPS • Passos • Acelerômetro`).
       * **Corrida** (`1.6x`) — Nível atual + barra de XP + sensores (`GPS • Passos • Acelerômetro`).
       * **Academia** (`1.3x`) — Nível atual + barra de XP + sensores (`Acelerômetro • Timer`).
     * Linha de ação: botão primário em pílula **"Iniciar [Modalidade Selecionada]"** + botão de ícone discreto ao lado para `SensorDiagnosticsRoute`.
  2. **Resumo de Estatísticas (sempre sobre todas as modalidades no período):**
     * Seletor segmentado: `Semana` (Seg–Dom atual) | `Mês` (`YYYY-MM` atual) | `Total` (histórico completo).
     * 3 cartões numéricos em `JetBrains Mono` `tnum`: `Treinos`, `Pontos`, `Minutos Ativos`.
  3. **Histórico de Treinos:**
     * *Chips* de filtro (filtram **apenas a lista de histórico**): `Todos`, `Caminhada`, `Corrida`, `Academia`.
     * Lista vertical (`LazyColumn` com `key = { it.id }`) ordenada por `startedAt DESC`.
     * Cada item mostra: ícone da modalidade, descrição (ou nome da modalidade), data/hora, duração ativa, distância (quando aplicável), pontos (`+145 pts`) e badge (`Sincronizado` ou `Pendente`).
* **Fluxo de Ações:**
  * Selecionar modalidade atualiza seleção no `UiState`.
  * Tocar em **"Iniciar [Modalidade]"** → executa pré-validação de sessão única + permissões e navega para `WorkoutActiveRoute(modality)`.
  * Tocar em qualquer item do histórico → navega para `WorkoutDetailRoute(workoutId)`.
* **Estado Vazio:** Exibe cartão limpo incentivando o primeiro treino *"para iniciar sua evolução no Nível 1 na modalidade escolhida"*.

### 3.3 Tela Social (`SocialRoute`)
* **Objetivo:** Concentrar competitividade (ligas e rankings com cálculo exato de posição), grupos privados/públicos e amigos.
* **Estrutura Fixa:** `SecondaryTabRow` no topo com 3 sub-abas: **Rankings**, **Grupos** e **Amigos**.

#### Sub-aba A: Rankings
* **Hierarquia Visual:**
  1. *Chips* de escopo: `Minha Liga` | `Amigos` | `Global`.
  2. **Banner do Ciclo Mensal:** Mês vigente (ex.: *Dezembro 2026*), contagem regressiva (*"Zera em 8 dias"*) e botão **"Histórico"** (abre `ModalBottomSheet` listando meses anteriores com liga final, pontos, treinos e **posição global calculada**).
  3. **Indicador de Liga (em `Minha Liga`):** Faixa atual (*Bronze*, *Prata*, *Ouro* ou *Diamante*) e barra de progresso para a próxima liga.
  4. **Pódio (Top 3):** Destaque limpo para 1º, 2º e 3º lugares.
  5. **Lista Classificatória (Top 50):** Posição (`#4`...), avatar, nome, quantidade de treinos no mês e pontuação em `JetBrains Mono`.
  6. **Rodapé Fixo (Sticky Row):** Sempre exibe a linha do usuário logado com sua **posição real calculada** (via índice no Top 50 ou query `count()` no Firestore se estiver além da 50ª posição) quando ela não estiver visível na tela.
* **Ações:** Alternar escopo e *Pull-to-Refresh*.

#### Sub-aba B: Grupos
* **Hierarquia Visual:**
  1. **Barra de Ações Rápidas:** **"+ Criar Grupo"** (preenchido) e **"Entrar com Código"** (contorno).
  2. **Seção — Meus Grupos:** Lista de grupos onde o usuário é membro. Cada card mostra nome, badge `Privado` (cadeado) ou `Público` (globo), número de membros e posição atual do usuário no grupo.
  3. **Seção — Explorar Grupos Públicos:** Campo de busca por nome (prefixo) + listagem de grupos públicos (ordenados por `membersCount DESC`, limite 30) com botão **"Participar"**.
* **Fluxo de Ações:**
  * **"+ Criar Grupo"** → navega para `CreateGroupRoute`.
  * **"Entrar com Código"** → abre `ModalBottomSheet` para código alfanumérico de 6 caracteres (ex.: `MOVI42`), resolve `group_invite_codes/{code}` → `groupId`, adiciona `uid` ao grupo e inicializa o ranking do usuário no grupo com **`0 pts`**.
  * **"Participar"** em grupo público → adiciona `uid` ao grupo, inicializa sua entrada no ranking mensal do grupo com **`0 pts`** e move o grupo para "Meus Grupos".
  * Tocar em card de "Meus Grupos" → navega para `GroupDetailRoute(groupId)`.

#### Sub-aba C: Amigos
* **Hierarquia Visual:**
  1. **Busca e Convite:** Campo para buscar usuários por `@username` (busca por prefixo em `users.username`) + botão **"Convidar"** (abre *Android Share Sheet* com texto contendo o `@username` do usuário).
  2. **Solicitações Pendentes (condicional):** Se houver pedidos recebidos (`status == PENDING`), exibe seção no topo com **"Aceitar"** e **"Recusar"**.
  3. **Lista de Amigos:** Avatar, nome, `@username`, **Nota do Perfil** (`Nota 84`), *streak* efetivo (`🔥 5d`) e ponto verde se `lastWorkoutDate == today`.
* **Ações:**
  * Na busca, usuários já amigos exibem badge *"Amigo"*, pedidos já enviados exibem *"Solicitado"* e demais exibem **"Adicionar"**.
  * Menu `⋮` no amigo → **"Remover amigo"** (com diálogo de confirmação).
* **Estado Offline na Tela Social:** Exibe dados em cache (`cached_rankings`, `cached_groups`, `cached_friends`) com selo *"Offline • Atualizado às HH:MM"*; ações de escrita na nuvem (criar/entrar em grupo, buscar/adicionar amigo) ficam desabilitadas com aviso claro.

### 3.4 Tela Perfil (`ProfileRoute`)
* **Objetivo:** Exibir a reputação contínua do atleta e centralizar configurações, diagnóstico técnico e logout.
* **Hierarquia Visual:**
  1. **Card do Atleta (Light Mode suave, `RoundedCornerShape(24.dp)`):**
     * Avatar (Coil + iniciais), nome, `@username` e ícone de edição (`EditProfileRoute`).
     * **Gauge Circular da Nota do Perfil (0 a 100):** Desenhado em Compose `Canvas`, com legenda *"Constância e intensidade nos últimos 30 dias"*.
     * 3 indicadores em `JetBrains Mono`: `Melhor Streak`, `Total de Treinos`, `Liga Atual`.
  2. **Seção — Treino & Hardware:**
     * **Metas e Preferências de Treino** → `WorkoutPreferencesRoute`.
     * **Sensores e Calibração** → `SensorDiagnosticsRoute`.
     * **Sincronização Offline** (subtítulo dinâmico: *"Tudo sincronizado"* ou *"N treino(s) na fila"*) → `SyncQueueRoute`.
  3. **Seção — Aplicativo:**
     * **Notificações Locais:** dois switches — *"Lembrete diário de ofensiva (19h)"* e *"Avisos locais de liga e ranking"*.
     * **Privacidade:** switch *"Exibir meu perfil no Ranking Global"* (atualiza `users/{uid}` e `monthly_rankings/{currentMonthKey}/entries/{uid}`; se offline, exibe aviso ou solicita conexão para refletir na nuvem).
     * **Ajuda e Sobre o MoviClub** → `AboutRoute`.
  4. **Ação de Saída:** Botão em contorno Vermelho `#DC2626`: **"Sair da Conta"**.
* **Regra de Segurança no Logout:**
  * Verifica se há treinos `PENDING`/`FAILED` no Room. Se houver, exibe alerta: *"Você tem X treino(s) não sincronizado(s). Sair agora descartará esses dados locais. Deseja sincronizar antes?"*.
  * Ao confirmar logout: cancela tarefas do WorkManager, limpa todas as tabelas do Room (`clearAllTables()`), limpa chaves de sessão no DataStore, desconecta do Firebase Auth + Credential Manager e navega para `LoginRoute` limpando toda a pilha.

---

## 4. Fluxo Crítico de Treino (Sem Bottom Bar — Tema Claro Suave)

### 4.1 Pré-Validação ao Iniciar Treino
Antes de abrir `WorkoutActiveRoute(modality)`:
1. Checa se já existe treino ativo em `WorkoutSessionManager` (Regra de Sessão Única).
2. **Modalidades Externas (`WALKING`, `RUNNING`):**
   * Verifica `ACCESS_FINE_LOCATION` e se o GPS do sistema está ligado.
   * Se negado ou desligado: exibe diálogo com **"Ativar GPS / Conceder permissão"** ou **"Continuar apenas com Acelerômetro"** (degradação graciosa com distância `0.0 km`).
3. **Modalidade Interna (`GYM`):** Não exige GPS; verifica apenas disponibilidade do acelerômetro.

### 4.2 Tela de Gravação Ativa (`WorkoutActiveRoute(modality)`)
* **Visual (Tema Claro Suave NRC):** Fundo `#FAFAFA`, cards brancos `#FFFFFF` com borda `1.dp` `#E2E8F0`, cronômetro gigante em `#0F172A`, destaque e polilinha em `#F97316`.
* **Hierarquia Visual:**
  1. **Cabeçalho Minimalista:**
     * Botão minimizar (`⌄`) à esquerda (volta à `HomeRoute` mantendo `WorkoutTrackingService` + `ActiveWorkoutBanner`).
     * Pill da modalidade (ex.: `CORRIDA • 1.6x`).
     * Indicadores à direita: sinal de GPS (Verde $\le 25\text{m}$, Âmbar buscando, Cinza desligado na Academia) + botão **"Sensores"** (alterna visualização do mapa/gráfico ao vivo).
  2. **Bloco Central — Telemetria (`JetBrains Mono` `tnum`):**
     * **Cronômetro Gigante** (`00:18:42`) em `#0F172A`.
     * **Grade 2x2 de Métricas:**
       * *Caminhada / Corrida:* Distância (`km`), Passos, Intensidade (`m/s²`), Pontos Estimados.
       * *Academia:* Tempo Ativo, Nível de Movimento (barra dinâmica), Intensidade Média (`m/s²`), Pontos Estimados.
  3. **Área Visual Alternável (Mapa OSM ou Monitor de Sensores):**
     * Em *Caminhada / Corrida*: Mapa **OpenStreetMap (`osmdroid`)** em container arredondado (`20.dp`) exibindo a polilinha em `#F97316` e ponto atual (com fallback limpo de Canvas se offline sem *tiles*).
     * Em *Academia* (ou ao tocar em "Sensores"): Gráfico em Compose `Canvas` exibindo a magnitude $a$ do acelerômetro nos últimos `60` segundos.
  4. **Controles Inferiores (altura `56.dp`, `CircleShape`):**
     * **Estado `RECORDING`:** Botão central largo **"Pausar"** (fundo Grafite `#0F172A`, texto branco).
     * **Estado `PAUSED`:** Dois botões lado a lado — **"Retomar"** (Laranja `#F97316`, texto branco) e **"Segurar para Finalizar"** (Vermelho `#DC2626`, texto branco, preenchimento progressivo de `1.5s` ao manter pressionado).
* **Regras Técnicas:**
  * `WorkoutTrackingService` mantém notificação persistente com cronômetro, ação de **Pausar/Retomar** (`PendingIntent`) e toque para reabrir `WorkoutActiveRoute`.
  * *Checkpoint* no Room a cada `20` segundos.
  * **Validação de duração mínima (`< 5 min` Release / `< 1 min` Debug):** Exibe diálogo *"Treinos abaixo do tempo mínimo não pontuam nem contam para a ofensiva. Deseja descartar ou continuar?"*. Ao escolher **Descartar**, remove o registro temporário e as tabelas `recording_*` do Room e encerra o serviço.

### 4.3 Tela de Resumo Pós-Treino (`WorkoutSummaryRoute(workoutId)`)
* **Objetivo:** Celebrar a conquista, capturar a descrição do usuário e enfileirar o envio para a nuvem **sem condição de corrida**.
* **Hierarquia Visual:**
  1. **Cabeçalho de Conquista:** Badge da modalidade + pontuação ganha (`+215 PTS` em Laranja `JetBrains Mono`) e selo adicional `+100 PTS Bônus Semanal` quando aplicável.
  2. **Detalhamento dos Pontos:** Mostra composição transparente (Tempo Ativo + Distância + Intensidade $\times$ Peso).
  3. **Feedback de Gamificação:** Barra animada do Nível da Modalidade (com aviso *"Subiu para o Nível X!"* quando mudar de nível), confirmação de *Streak* e avanço na Meta Semanal.
  4. **Campo Opcional:** **"Descrição do treino"** (até 200 caracteres).
  5. **Status:** Banner indicando *"Pronto para enviar à nuvem"* (Online) ou *"Salvo offline — será enviado quando houver internet"* (Offline).
  6. **CTA Final (`52.dp`, pílula):** **"Concluir e Voltar ao Início"**.
* **Fluxo de Ações (incluindo `BackHandler`):**
  * Tanto o botão **"Concluir"** quanto o botão físico **Voltar** executam a mesma finalização segura: salvam a descrição no Room, disparam `SyncScheduler.enqueueWorkoutSync()` (WorkManager) e navegam para `HomeRoute` removendo `WorkoutActiveRoute` e `WorkoutSummaryRoute` da pilha.

### 4.4 Tela de Detalhe do Treino (`WorkoutDetailRoute(workoutId)`)
* **Objetivo:** Inspeção completa de qualquer treino salvo.
* **Hierarquia Visual:**
  1. **TopAppBar:** Modalidade + data/hora + menu (`⋮`) **visível APENAS se `workout.syncStatus != SyncStatus.SYNCED`**:
     * **"Editar descrição"** (abre diálogo simples para alterar `description` no Room).
     * **"Excluir treino"** (diálogo de confirmação → exclui do Room e recalcula agregados locais).
     * *(Quando já `SYNCED`, o treino é imutável e o menu de edição/exclusão não é exibido).*
  2. **Mapa do Trajeto (Caminhada / Corrida):** Mapa **OpenStreetMap (`osmdroid`)** com polilinha completa decodificada via `PolylineCodec`, marcador de início e marcador de fim (com fallback Canvas offline).
  3. **Grade Completa de Métricas:** Duração ativa, Pontos (+ bônus semanal se houve), Distância, Passos, Intensidade Média e Peso aplicado.
  4. **Gráfico de Intensidade:** Curva das janelas de `5s` em Compose `Canvas`.
  5. **Descrição** e **Selo de Sincronização** (`Sincronizado em DD/MM HH:MM` ou `Pendente na fila offline` com botão *"Tentar enviar agora"*).

---

## 5. Fluxos Secundários Sociais

### 5.1 Tela Criar Grupo (`CreateGroupRoute`)
* **Campos:**
  1. **Nome do Grupo** (obrigatório, `3` a `40` caracteres).
  2. **Descrição curta** (opcional, até `140` caracteres).
  3. **Visibilidade (2 cards):** **Privado** (apenas código) ou **Público** (visível em *Explorar Grupos Públicos*).
  4. Botão **"Criar Grupo"**.
* **Fluxo:** Exige internet → gera `groupId` e `inviteCode` único de 6 caracteres (`A-Z0-9`) → grava `groups/{groupId}`, `group_invite_codes/{inviteCode}` e entrada inicial de `0 pts` do criador em `groups/{groupId}/rankings/{currentMonthKey}/entries/{uid}` → navega para `GroupDetailRoute(groupId)` exibindo diálogo para compartilhar o código.

### 5.2 Tela Detalhe do Grupo (`GroupDetailRoute(groupId)`)
* **Hierarquia Visual:**
  1. **Cabeçalho:** Nome, descrição, badge (`Privado`/`Público`), total de membros e botão **"Convidar"** (*Share Sheet* com código de 6 caracteres).
  2. **Seletor de Ciclo:** `Mês Atual` | `Mês Anterior` (histórico congelado).
  3. **Ranking dos Membros:** Lista ordenada por `points DESC` (Top 50 + sticky row com posição calculada do usuário). Novos membros iniciam com `0 pts`.
  4. **Menu (`⋮`):**
     * **Membro comum:** **"Sair do grupo"** (com confirmação; remove `uid` de `memberUids`, decrementa `membersCount` e limpa do `cached_groups`).
     * **Criador (`ownerUid`):** **"Editar grupo"** (diálogo para editar `name` e `description`) e **"Encerrar grupo"** (com confirmação; remove `group_invite_codes/{inviteCode}` e `groups/{groupId}`).

---

## 6. Fluxos Secundários de Perfil, Hardware e Offline

### 6.1 Tela Diagnóstico e Calibração de Sensores (`SensorDiagnosticsRoute`)
* **Card — Acelerômetro:** Sensor ativo (`TYPE_LINEAR_ACCELERATION` ou fallback `TYPE_ACCELEROMETER` com passa-alta), leituras ao vivo `X`, `Y`, `Z` e magnitude `a` em `JetBrains Mono`, mais barra dinâmica.
* **Card — Detector de Passos:** Hardware (`TYPE_STEP_DETECTOR`) ou fallback de picos + contador de teste ao vivo + botão **"Zerar teste"**.
* **Card — GPS / Localização:** Status de permissão/provedor, Latitude, Longitude e Precisão (`± Xm`).
* **Sensibilidade:** Seletor `Padrão (1.8)` / `Alta (1.2)` salvo em `Preferences DataStore` (afeta o limiar de picos do detector de passos fallback).

### 6.2 Tela Central de Sincronização Offline (`SyncQueueRoute`)
* **Banner de Conectividade:** `Online — Conectado ao Firebase` (Verde) ou `Offline — Salvando localmente` (Âmbar).
* **Lista de Itens (`PENDING`, `SYNCING`, `FAILED`):** Modalidade, data, pontos, tentativas e mensagem de erro (se `FAILED`). Permite tocar para abrir `WorkoutDetailRoute` (onde o usuário pode editar/excluir se necessário).
* **Botão Principal:** **"Sincronizar Agora"** (dispara `SyncWorkoutWorker` imediato).
* **Rodapé:** Data/hora da última sincronização bem-sucedida.

### 6.3 Telas Auxiliares de Configuração
* **Editar Perfil (`EditProfileRoute`):** Altera `displayName` (obrigatório, 2–40 chars) e `@username` (exige internet; executa troca atômica em `usernames/{old}` → `usernames/{new}`, atualiza `users/{uid}` e atualiza `displayName`/`username` na entrada do mês vigente em `monthly_rankings`). Foto permanece sincronizada da conta Google.
* **Metas e Preferências (`WorkoutPreferencesRoute`):** Ajusta `weeklyGoalType` (`WORKOUTS_COUNT` / `POINTS`), `weeklyGoalTarget` (presets), `workout_feedback_haptics` (vibração ao iniciar/pausar/finalizar) e `keep_screen_on` (manter tela ligada na gravação).
* **Ajuda e Sobre (`AboutRoute`):** Versão do app e resumo visual da fórmula de pontuação, pesos (`1.0x`, `1.3x`, `1.6x`), faixas de ligas, XP/Níveis (`500 XP/nível`), bônus semanal (`+100 pts`) e fórmula da Nota do Perfil (0–100).

---

## 7. Matriz Resumida de Tratamento de Exceções (Edge Cases)

| Cenário | Comportamento Esperado no App |
| :--- | :--- |
| **Treino gravado 100% em modo avião** | Grava no Room, calcula pontos/bônus/XP/streak localmente, permite editar/excluir enquanto `PENDING`; quando a rede voltar, `SyncWorkoutWorker` envia via transação idempotente com `workoutId` (UUID). |
| **Treino offline em 30/11 sincronizado em 02/12** | Usa `monthKey` original do treino (`2026-11`), creditando corretamente no mês encerrado sem distorcer `2026-12`. |
| **Grupo deletado/saído enquanto usuário estava offline** | A transação principal do treino conclui normalmente; o erro no ranking daquele grupo é isolado na etapa secundária e o grupo obsoleto é removido do `cached_groups`. |
| **Usuário edita ou exclui treino já sincronizado** | Bloqueado pela UI (menu oculto quando `syncStatus == SYNCED`) e pelas regras do Firestore (treinos sincronizados são imutáveis). |
| **Perda de sinal GPS no meio da corrida** | Continua gravando tempo, passos e acelerômetro; ignora leituras com `accuracy > 25m` ou saltos `> 12 m/s` e exibe indicador âmbar sem interromper o treino. |
| **App fechado pelo sistema durante gravação** | `WorkoutTrackingService` reduz chance de morte; em queda extrema (bateria zerada), o último *checkpoint* de 20s no Room dispara diálogo de recuperação na `HomeRoute`. |
| **Virada do mês com o app aberto** | Queries sempre derivam `YearMonth.now()` (`YYYY-MM`); a aba Social consulta a nova coleção zerada e o mês encerrado aparece automaticamente no `Histórico` com posição calculada. |
