# Requisitos e Especificação Técnica — MoviClub

> **Escopo & Viabilidade (1–2 semanas):** Toda a arquitetura foi desenhada com **custo zero** (plano gratuito **Firebase Spark**, sem Cloud Functions nem servidor próprio, mapas open-source via **OpenStreetMap / OSMDroid** e notificações **100% locais via WorkManager**).

---

## 1. Requisitos Funcionais e Não Funcionais (Especificação Final)

### Requisitos Funcionais (RF)

* **RF01 – Autenticação via Google:** Permitir acesso exclusivo por meio de conta Google (via Credential Manager + Firebase Auth), vinculando o usuário a um `uid` único no sistema e restaurando perfil, histórico recente, amigos e grupos ao logar em outro dispositivo.
* **RF02 – Tela Inicial (Dashboard):** Exibir atalho principal para iniciar gravação de treino, resumo diário, timeline de treinos da semana (`S T Q Q S S D`), progresso da meta semanal, contador de sequência de dias (*streak*), card de liga/posição calculada no ranking, faixa de amigos que treinaram hoje, último treino e status de sincronização offline.
* **RF03 – Gravação e Monitoramento de Treino:** Permitir selecionar a modalidade (`Caminhada`, `Corrida` ou `Academia`), adicionar descrição do treino no pós-treino, configurar/visualizar leituras de sensores em tempo real, controlar a sessão (iniciar, pausar, retomar, minimizar, finalizar com proteção contra toque acidental) e visualizar o trajeto com polilinha sobre mapa **OpenStreetMap (OSMDroid)** nas modalidades externas.
* **RF04 – Armazenamento Offline-First e Fila de Sincronização:** Salvar localmente no dispositivo (Room) os dados consolidados da sessão (métricas de sensores, polilinha GPS, usuário e data/hora) e gerenciar uma fila automática de envio para o Cloud Firestore (WorkManager), indicando visualmente sessões pendentes. **Edição e exclusão de treinos são permitidas apenas enquanto o treino ainda não foi sincronizado (`syncStatus != SYNCED`)**; após sincronizado, o registro torna-se imutável no dispositivo e na nuvem.
* **RF05 – Pontuação, Nota do Perfil e Gamificação:** Calcular a pontuação de cada sessão aplicando pesos diferenciados por modalidade, evoluir XP/Nível por modalidade, atualizar a sequência de dias (*streak*) e o progresso das metas semanais (com bônus idempotente de `+100 pts`), manter histórico de atividades e recalcular a Nota do Perfil (0 a 100) com base nos últimos 30 dias.
* **RF06 – Rankings Mensais, Ligas e Cálculo Exato de Posição:** Apresentar listagem de classificação individual com alternância entre `Minha Liga`, `Amigos` e `Global`, calculando a posição real do usuário em todos os escopos (inclusive fora do Top 50 e nos meses anteriores via `count()` do Firestore). Consolidar a somatória mensal com histórico preservado e zeragem automática a cada virada de mês (`YYYY-MM`), mantendo intacta a Nota do Perfil.
* **RF07 – Amigos e Grupos de Classificação:** Listar amigos cadastrados no app, permitir adicionar/remover amigos (busca por `@username` e compartilhamento de convite em texto via *Android Share Sheet*) e criar ou participar de grupos personalizados de ranking — privados (via código de 6 caracteres) ou públicos. **Ao entrar em um grupo, o membro sempre inicia com `0 pts` naquele grupo** (apenas treinos concluídos e sincronizados após a entrada pontuam no grupo).
* **RF08 – Menu, Configurações e Notificações Locais:** Centralizar edição de perfil, preferências de treino e metas semanais, notificações **locais** (lembrete diário de *streak* e avisos locais de liga/meta/fechamento de mês via WorkManager), calibração/diagnóstico dos sensores, central de fila offline, ajuda/sobre e logout seguro.

### Requisitos Não Funcionais (RNF)

* **RNF01 – Plataforma, Stack e Custo Zero:** Aplicativo nativo Android em Kotlin com Jetpack Compose (Material 3), persistência local via Room + Preferences DataStore, WorkManager, Hilt, Firebase Auth + Cloud Firestore (plano gratuito Spark), mapas open-source via **OpenStreetMap (`osmdroid-android`)**, carregamento de imagens via **Coil Compose** e gráficos nativos em **Compose Canvas**.
* **RNF02 – Execução em Segundo Plano:** A captura de acelerômetro, passos e GPS deve rodar em um `ForegroundService` (`foregroundServiceType="location|health"`) com notificação persistente (incluindo ação de Pausar/Retomar e toque para voltar à gravação), impedindo que o Android interrompa o treino com a tela bloqueada.
* **RNF03 – Eficiência de Dados e Bateria:** Leituras brutas de sensores devem ser agregadas em janelas de `5s` e coordenadas GPS compactadas em *Google Encoded Polyline* antes de persistir na nuvem, mantendo cada documento em ~15–25 KB (muito abaixo do limite de 1 MB do Firestore).
* **RNF04 – Idempotência e Imutabilidade na Sincronização:** Cada sessão gerada offline possui `workoutId = UUID.randomUUID()` criado no cliente. Reenvios após quedas de conexão nunca duplicam treinos, pontos ou bônus semanal. Após `SYNCED`, o documento remoto em `workouts/{workoutId}` é imutável (sem edição/exclusão remota).
* **RNF05 – Permissões e Transparência:** Solicitar permissões em tempo de execução (`ACCESS_FINE_LOCATION` + `ACCESS_COARSE_LOCATION`, `ACTIVITY_RECOGNITION` e `POST_NOTIFICATIONS` no Android 13+) com explicação clara antes do pedido, degradando graciosamente caso o usuário negue GPS (gravando apenas com acelerômetro/passos e distância zerada).
* **RNF06 – Experiência Visual Leve e Consistente:** Tema **claro único (Light Mode)** inspirado no *Nike Run Club*: fundo limpo `#FAFAFA`, cards suaves `#FFFFFF`, tipografia editorial de alto contraste e números tabulares em `JetBrains Mono` em todas as telas, incluindo a gravação ativa.

---

## 2. Lógica de Monitoramento, Sensores, GPS e Mapas

### Captura e Tratamento de Sensores (`core/hardware`)

* **Movimento (Acelerômetro):**
  * Priorizar `Sensor.TYPE_LINEAR_ACCELERATION` (já remove gravidade $9{,}8\text{ m/s}^2$).
  * **Fallback:** Se indisponível no aparelho, usar `Sensor.TYPE_ACCELEROMETER` com filtro passa-alta (`alpha = 0.8f`) para isolar a gravidade.
  * Em cada amostra, calcular a magnitude do vetor:
    $$a = \sqrt{x^2 + y^2 + z^2}$$
  * Agregar amostras em **janelas de `5` segundos** (12 amostras/min), gravando a média da magnitude da janela. **Janelas durante `PAUSED` não são gravadas** e não entram no cálculo de `avgIntensity`.
* **Passos:**
  * Priorizar `Sensor.TYPE_STEP_DETECTOR` (baixo consumo).
  * **Fallback:** Detecção de picos na magnitude $a$ quando $a > \text{stepThreshold}$ (`STANDARD = 1.8f`, `HIGH = 1.2f`) respeitando intervalo mínimo de `300ms` entre passos consecutivos.
* **GPS, Distância e Mapa OpenStreetMap (Custo Zero):**
  * **Coleta de localização:** Usar `FusedLocationProviderClient` (gratuito via Google Play Services no dispositivo, sem chave de API nem cobrança) com `Priority.PRIORITY_HIGH_ACCURACY`, intervalo de `3000ms` e deslocamento mínimo de `5m`. Na modalidade `GYM`, o GPS permanece totalmente desligado.
  * **Filtros de qualidade:** Descartar leituras com `accuracy > 25f` metros e descartar saltos irreais entre pontos consecutivos com velocidade estimada `> 12.0 m/s` (~43 km/h).
  * **Cálculo de distância:** Somar `Location.distanceBetween(...)` (ou fórmula de Haversine) entre pontos válidos consecutivos enquanto o estado for `RECORDING`.
  * **Renderização de Mapa:** Usar **OpenStreetMap via `osmdroid-android`** integrado ao Compose por `AndroidView` (com `userAgentValue = BuildConfig.APPLICATION_ID` configurado na inicialização). O `osmdroid` faz cache automático de *tiles* localmente; caso o usuário esteja 100% offline em área sem *tiles* em cache, a tela exibe o trajeto sobre o canvas limpo da polilinha sem erro nem bloqueio.

---

## 3. Regras de Pontuação e Gamificação (Fórmulas Definitivas)

Todas as constantes abaixo ficam centralizadas em `core/domain/GameRules.kt`.

### 3.1 Multiplicadores e Pontuação da Sessão

| Modalidade | Enum | Sensores Ativos | Peso ($W$) | Distância Pontua? |
| :--- | :--- | :--- | :---: | :---: |
| **Caminhada** | `WALKING` | GPS + Passos + Acelerômetro | `1.0` | Sim |
| **Academia** | `GYM` | Acelerômetro + Timer Ativo | `1.3` | Não (`DistKm = 0`) |
| **Corrida** | `RUNNING` | GPS + Passos + Acelerômetro | `1.6` | Sim |

$$\text{Pontos} = \text{round}\Big(\big(\text{MinAtivos} \times 10 + \text{DistKm} \times 25 + \text{IntensidadeMédia} \times 5\big) \times W\Big)$$

* **Passos (`steps`):** São métrica informativa de telemetria (exibidos na gravação, histórico e detalhe), **não** entram como termo adicional na fórmula para evitar dupla contagem com distância e intensidade.
* **Validação mínima de duração (`activeDurationSec`):**
  * Build **Release:** $\ge 300\text{s}$ (`5 min`).
  * Build **Debug (`BuildConfig.DEBUG`):** $\ge 60\text{s}$ (`1 min`, para testes e apresentação).
  * Treinos encerrados abaixo do mínimo não pontuam, não contam para *streak*/metas e são descartados.

### 3.2 Sequência de Dias (*Streak*)

* Armazena `lastWorkoutDate` no formato `"YYYY-MM-DD"` (fuso local do dispositivo).
* Ao concluir um treino válido:
  * `lastWorkoutDate == today` → mantém `currentStreak`.
  * `lastWorkoutDate == today - 1 dia` → `currentStreak += 1`.
  * `lastWorkoutDate == null` ou diferença `> 1 dia` → `currentStreak = 1`.
  * `bestStreak = max(bestStreak, currentStreak)`.
* **Regra de exibição (Streak Efetivo):** Ao exibir o *streak* na UI (`Home`, `Perfil`, `Amigos`), se `lastWorkoutDate` for anterior a ontem (`< today - 1`), exibir **`0`** (sem precisar gravar no banco antes do próximo treino).

### 3.3 Metas Semanais e Bônus (`+100 pts`)

* Ciclo semanal: **Segunda a Domingo** identificado pela chave ISO `weekKey` (`"YYYY-Www"`, ex.: `"2026-W49"`).
* Opções configuráveis pelo usuário:
  * **Por número de treinos (`WORKOUTS_COUNT`):** presets `2`, `3` *(padrão)*, `4`, `5`, `6`, `7` treinos/semana.
  * **Por pontos (`POINTS`):** presets `300`, `500` *(padrão)*, `800`, `1000`, `1500` pontos/semana.
* **Regra do Bônus Semanal (`WEEKLY_GOAL_BONUS_POINTS = 100`):**
  * Concedido **no máximo 1 vez por `weekKey`**, controlado pelo campo `lastWeeklyBonusWeekKey` no perfil e registrado em `workout.weeklyBonusAwarded` (`0` ou `100`) no treino que completou a meta.
  * Alterar a meta no meio da semana **não** concede um segundo bônus se `lastWeeklyBonusWeekKey == currentWeekKey`.
  * Se uma semana cruzar dois meses (ex.: 30/11 a 06/12), o bônus é creditado no `monthKey` do treino que atingiu 100% da meta.
  * O bônus soma em: **Ranking Mensal**, **Histórico Mensal**, **Rankings de Grupos** e **Pontos Totais do Perfil**. **Não** soma em XP de modalidade (mantendo a evolução por categoria justa).

### 3.4 XP e Níveis por Modalidade

* Cada modalidade (`WALKING`, `GYM`, `RUNNING`) começa no **Nível 1** com `0 XP`.
* Ao concluir um treino válido, soma-se `workout.points` ao `xp` daquela modalidade.
* **Fórmula linear (simples e transparente):**
  * `XP_PER_LEVEL = 500L`
  * `level = (xp / 500L).toInt() + 1`
  * `currentLevelXp = xp % 500L` (progresso da barra: `currentLevelXp / 500f`).

### 3.5 Ligas Mensais

Faixas automáticas baseadas na soma de pontos do mês vigente (`YYYY-MM`):

| Liga | Enum | Faixa de Pontos no Mês |
| :--- | :--- | :--- |
| **Bronze** | `BRONZE` | `0` – `499` |
| **Prata** | `SILVER` | `500` – `1.499` |
| **Ouro** | `GOLD` | `1.500` – `2.999` |
| **Diamante** | `DIAMOND` | `3.000+` |

### 3.6 Nota do Perfil (0 a 100 — Fórmula Definitiva)

Calculada exclusivamente sobre os treinos `COMPLETED` dos **últimos 30 dias corridos** (incluindo hoje):

* Se houver `0` treinos nos últimos 30 dias → `profileScore = 0` (exibido como `"—"` apenas se `totalWorkouts == 0`).
* Caso contrário:
  * `activeDays30d` = quantidade de datas distintas (`YYYY-MM-DD`) com pelo menos 1 treino nos últimos 30 dias.
  * `avgPoints30d` = média de `workout.points` dos treinos nos últimos 30 dias.
  * Constantes de referência em `GameRules.kt`: `PROFILE_SCORE_TARGET_ACTIVE_DAYS = 16.0` (~4 dias/semana) e `PROFILE_SCORE_REFERENCE_AVG_POINTS = 300.0`.
  * $$\text{Constância} = \min\left(1.0,\ \frac{\text{activeDays30d}}{16.0}\right) \times 60$$
  * $$\text{Intensidade} = \min\left(1.0,\ \frac{\text{avgPoints30d}}{300.0}\right) \times 40$$
  * $$\text{profileScore} = \text{round}(\text{Constância} + \text{Intensidade}).\text{coerceIn}(0,\ 100)$$

---

## 4. Arquitetura Offline-First, Sincronização e Notificações Locais

### Fluxo de Dados (Single Source of Truth)

1. **Durante o treino (`WorkoutTrackingService`):** A cada **`20` segundos**, faz *checkpoint* no Room (`status = RECORDING`) usando tabelas temporárias `recording_route_points` e `recording_intensity_samples`.
2. **Ao encerrar na gravação ativa (`workout_active`):** Compacta rota (`PolylineCodec`) e janelas de intensidade, calcula pontos/bônus/streak/XP/nota localmente, salva no Room com `status = COMPLETED`, `syncStatus = PENDING`, `id = UUID.randomUUID()` e navega para `workout_summary/{workoutId}`.
3. **Na tela de Resumo Pós-Treino (`workout_summary`):** O usuário opcionalmente escreve a descrição. **Somente ao confirmar *"Concluir"* (ou voltar via `BackHandler`)**, a descrição é persistida no Room e o `SyncWorkoutWorker` é agendado (`OneTimeWorkRequest` com `NetworkType.CONNECTED` e `BackoffPolicy.EXPONENTIAL`). Isso elimina qualquer condição de corrida entre digitar a descrição e o envio à nuvem.
4. **Edição/Exclusão Local:** Enquanto o treino estiver `PENDING` ou `FAILED` (ainda não sincronizado), o usuário pode editar a descrição ou excluir o treino em `workout_detail`. Ao excluir um treino não sincronizado, os agregados locais do usuário (`UserProfile`, `ModalityProgress`, `MonthlyHistory`) são recalculados deterministicamente a partir dos treinos `COMPLETED` restantes no Room. Após `SYNCED`, o treino é **imutável**.
5. **Envio pela Fila (`SyncWorkoutWorker`):**
   * Processa todos os treinos `PENDING` em ordem crescente de `startedAt`.
   * Executa **Firestore Transaction** atômica com checagem de idempotência (`workouts/{workoutId}`): grava o treino + incrementa `monthly_rankings/{monthKey}/entries/{uid}` + atualiza `users/{uid}/monthly_history/{monthKey}` + atualiza `users/{uid}`.
   * Em seguida, atualiza os rankings dos grupos dos quais o usuário é membro (`groups/{groupId}/rankings/{monthKey}/entries/{uid}`) de forma resiliente (se um grupo foi encerrado ou o usuário saiu enquanto estava offline, ignora o erro daquele grupo e limpa o cache local sem bloquear a sincronização do treino).
   * Só após confirmação remota o Room marca `syncStatus = SYNCED`.
6. **Reset Mensal Automático:** Como os rankings são particionados por `YYYY-MM`, na virada do mês o app passa a consultar e gravar na nova coleção sem necessidade de cron job no servidor.

### Notificações Locais (Sem FCM / Sem Cloud Functions)

* **Lembrete Diário de Streak (`StreakReminderWorker`):** Tarefa periódica local via WorkManager executada 1 vez ao dia (janela alvo ~19h local). Se `notify_streak_reminder == true` e `lastWorkoutDate != today`, exibe notificação local motivacional.
* **Alertas Locais de Ranking e Progresso:** Quando `notify_ranking_alerts == true`, dispara notificações locais em eventos detectados no próprio dispositivo: subida de Liga após treino/sync, conclusão da meta semanal (`+100 pts`) e lembrete nos últimos 2 dias do mês antes do fechamento do ciclo.
