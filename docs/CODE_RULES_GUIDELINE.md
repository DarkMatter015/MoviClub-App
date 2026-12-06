# Code Rules & Guidelines de Arquitetura — MoviClub

**Stack:** Kotlin • Jetpack Compose (Material 3) • Navigation Compose (Type-Safe `@Serializable`) • Hilt (DI) • Room • Preferences DataStore • WorkManager • Firebase Auth & Cloud Firestore (Plano Spark) • OpenStreetMap (`osmdroid-android`) • Coil Compose

**Padrão Arquitetural:** MVVM + UDF (*Unidirectional Data Flow*) + *Offline-First* + Organização *Feature-First*

---

## 1. Princípios Arquiteturais

1. **Feature-First com `core/` modularizado:** Código específico de uma jornada fica isolado dentro da sua feature; infraestrutura, regras de negócio compartilhadas, sensores e Design System ficam em `core/`.
2. **Single Source of Truth (Offline-First):** As telas nunca leem treinos ou perfil do usuário diretamente do Firestore. A UI observa `Flow`s do **Room**, enquanto repositórios e o **WorkManager** sincronizam com a nuvem em segundo plano.
3. **Unidirectional Data Flow (UDF):** O estado desce (`ViewModel` → `View`) via `StateFlow<UiState>` imutável, e as interações sobem (`View` → `ViewModel`) via eventos/ações (`onAction`).
4. **Separação Stateful vs. Stateless:** Telas e componentes de apresentação (`View`) são **100% stateless** (fáceis de testar e renderizar em `@Preview`). A ligação com `ViewModel`, estado e navegação acontece exclusivamente no arquivo `Routes`.
5. **Zero lógica de hardware na UI:** Acelerômetro, detector de passos e GPS nunca são instanciados em Composables ou ViewModels; eles residem em `core/hardware` e expõem fluxos prontos (`StateFlow`).
6. **Simplicidade e Custo Zero:** Sem bibliotecas de gráficos pesadas (usar Compose `Canvas`), sem mapas pagos (usar OpenStreetMap via `osmdroid-android`) e sem push server/FCM (usar notificações locais via WorkManager).

---

## 2. Estrutura de Pastas Oficial

```text
com.moviclub.app/
├── MoviClubApplication.kt             # @HiltAndroidApp + WorkManager Configuration + OSMDroid UserAgent
├── MainActivity.kt                    # Host único do Jetpack Compose
├── navigation/                        # Orquestração global de navegação
│   ├── MoviClubNavHost.kt             # Registra os grafos @Serializable de todas as features
│   ├── BottomNavItem.kt               # Definição das 4 abas (Início, Treinos, Social, Perfil)
│   └── MoviClubAppScaffold.kt         # Scaffold global + BottomBar + ActiveWorkoutBanner
│
├── core/                              # Camada base compartilhada
│   ├── data/                          # Persistência local, remoto e repositórios
│   │   ├── local/
│   │   │   ├── MoviClubDatabase.kt    # Room Database (9 entidades)
│   │   │   ├── dao/                   # WorkoutDao, UserDao, SocialCacheDao
│   │   │   ├── entity/                # Entidades Room (@Entity)
│   │   │   └── prefs/                 # UserPreferencesDataStore
│   │   ├── remote/
│   │   │   ├── dto/                   # DTOs Firestore (construtor vazio obrigatório)
│   │   │   ├── FirestoreDataSource.kt # Leituras/escritas, count() e transações
│   │   │   └── GoogleAuthClient.kt    # Credential Manager + Firebase Auth
│   │   ├── mapper/                    # Conversores Entity <-> Domain <-> Firestore DTO
│   │   └── repository/                # AuthRepository, WorkoutRepository, UserRepository, SocialRepository
│   │
│   ├── domain/                        # Regras de negócio puras (Kotlin puro, zero Android SDK)
│   │   ├── GameRules.kt               # Constantes de pontuação, ligas, XP, nota do perfil e sensores
│   │   ├── model/                     # 8 Enums + 9 Domain Models
│   │   └── calculator/                # PointsCalculator, StreakCalculator, LeagueCalculator,
│   │                                  # LevelCalculator, ProfileScoreCalculator
│   │
│   ├── hardware/                      # Sensores, GPS e execução em segundo plano
│   │   ├── service/
│   │   │   └── WorkoutTrackingService.kt  # ForegroundService + Notificação (Pausar/Retomar)
│   │   ├── sensor/
│   │   │   ├── AccelerometerTracker.kt    # TYPE_LINEAR_ACCELERATION + fallback passa-alta (janelas 5s)
│   │   │   ├── StepCounterTracker.kt      # TYPE_STEP_DETECTOR + fallback por picos (300ms)
│   │   │   └── LocationTracker.kt         # FusedLocationProviderClient + filtro accuracy <= 25m / <= 12 m/s
│   │   └── WorkoutSessionManager.kt       # Singleton que expõe StateFlow<ActiveWorkoutState>
│   │
│   ├── sync/                          # Engine Offline-First + Notificações Locais
│   │   ├── SyncWorkoutWorker.kt       # CoroutineWorker (transação idempotente + grupos resilientes)
│   │   ├── StreakReminderWorker.kt    # Notificação diária local (~19h) e alertas locais de ranking
│   │   ├── SyncScheduler.kt           # Agenda WorkManager (NetworkType.CONNECTED + Backoff)
│   │   └── NetworkMonitor.kt          # Observa conectividade em tempo real (Flow<Boolean>)
│   │
│   ├── designsystem/                  # Identidade Visual (Light Mode Clean estilo NRC)
│   │   ├── theme/                     # Color.kt, Type.kt, Shape.kt, Theme.kt (MoviClubTheme.colors)
│   │   └── components/                # PillButton, FlatCard, StreakChip, SyncStatusBadge,
│   │                                  # ActiveWorkoutBanner, UserAvatar, OsmRouteMapView
│   │
│   ├── di/                            # Módulos de Injeção de Dependência (Hilt)
│   │   ├── DatabaseModule.kt
│   │   ├── FirebaseModule.kt
│   │   ├── HardwareModule.kt
│   │   └── RepositoryModule.kt
│   │
│   └── util/                          # PolylineCodec, DateTimeKeys, DispatcherProvider
│
└── features/                          # Divisão estrita por Feature
    ├── auth/                          # Splash, Login Google e Onboarding
    ├── home/                          # Aba 1: Início
    ├── training/                      # Aba 2: Hub de Treinos e Histórico
    ├── workout/                       # Fluxo Imersivo: active/, summary/, detail/
    ├── social/                        # Aba 3: Rankings, Grupos, Amigos, CreateGroup, GroupDetail
    └── profile/                       # Aba 4: Perfil, EditProfile, Preferences, SensorDiagnostics, SyncQueue, About
```

---

## 3. Padrão Interno de Cada Feature

Cada pasta dentro de `features/<nome>/` segue a convenção padrão:

```text
features/home/
├── HomeRoutes.kt          # Definição @Serializable + NavGraph + Composable Stateful (HomeRoute)
├── HomeViewModel.kt       # StateFlow<HomeUiState>, ações e chamadas a repositórios
├── HomeView.kt            # UI 100% Stateless + @Preview(s)
├── HomeContract.kt        # (Opcional p/ telas maiores) HomeUiState, HomeAction, HomeEffect
└── components/            # Componentes exclusivos da feature Home
```

> **Features com múltiplas telas** (`auth`, `workout`, `social`, `profile`): mantenha um único `<Feature>Routes.kt` registrando todas as rotas da feature e subpastas internas por tela (`active/`, `summary/`, `detail/`) mantendo `ViewModel` + `View` + `components/` em cada uma.

### Responsabilidade de cada arquivo

| Arquivo | Responsabilidade Permitida | Estritamente Proibido |
| :--- | :--- | :--- |
| **`XxxRoutes.kt`** | Declarar `@Serializable` da rota, extensão `NavGraphBuilder.xxxGraph(...)`, instanciar `hiltViewModel()`, coletar estado via `collectAsStateWithLifecycle()`, observar efeitos únicos (`Snackbar`, navegação) e chamar `XxxView`. | Conter layout complexo de UI, regras de negócio ou cálculos de domínio. |
| **`XxxViewModel.kt`** | Combinar `Flow`s dos repositórios em `StateFlow<XxxUiState>`, processar `onAction(action)`, acionar `Calculators` e emitir efeitos únicos via `Channel`. | Referenciar `Context`, `Activity`, `NavController`, `SensorManager` direto ou tipos de UI do Compose (`Color`, `Modifier`). |
| **`XxxView.kt`** | Renderizar UI pura recebendo `uiState` e callbacks (`onAction`), organizar layout e declarar `@Preview`. | Instanciar `ViewModel`, chamar `Repository`, acessar `Firebase`/`Room` ou controlar `NavController`. |
| **`components/`** | Encapsular blocos visuais exclusivos daquela feature para manter a `View` enxuta (~250 linhas). | Ser importado por outra feature (promova para `core/designsystem/components/` quando houver reuso). |

---

## 4. Regras para Componentes (Stateless vs. State Holder vs. ViewModel)

* **Nível 1 — Componente Stateless (~90% dos casos):** Recebe um modelo de UI enxuto e callbacks simples.
* **Nível 2 — State Holder Local (`rememberXxxState()`):** Para lógica puramente visual/interativa (ex.: botão *"Segurar por 1.5s para finalizar"*, controle do `OsmRouteMapView`, debounce visual).
* **Nível 3 — Feature Widget (`WidgetView` + `WidgetContainer`):** Permitido **apenas** para widgets autocontidos de instância única por tela (`ActiveWorkoutBanner`, `SyncStatusBadge`, `SensorLiveMonitorWidget`).
* **Estritamente proibido usar `hiltViewModel()`:**
  * Dentro de itens de `LazyColumn` / `LazyRow`.
  * Em componentes repetidos na mesma tela.
  * Em qualquer componente de `core/designsystem/`.

---

## 5. Regras da Camada `core/` (Sensores, Offline-First e Domínio)

### 5.1 Sensores, GPS, OSMDroid e Execução em Segundo Plano (`core/hardware`)

* Todo monitoramento de treino roda dentro do `WorkoutTrackingService` (`ForegroundService` com `foregroundServiceType="location|health"`).
* O serviço atualiza `MutableStateFlow<ActiveWorkoutState>` no singleton `WorkoutSessionManager` e grava checkpoints no Room a cada `20` segundos.
* **Agregação obrigatória:** Leituras brutas do acelerômetro são agregadas em janelas de `5s` (somente durante `RECORDING`; janelas de pausa são ignoradas).
* **Filtro de GPS:** Descartar coordenadas com `accuracy > 25f` ou velocidade instantânea `> 12.0 m/s`; nunca ativar `LocationTracker` na modalidade `GYM`.
* **OSMDroid:** Configurar `Configuration.getInstance().userAgentValue = BuildConfig.APPLICATION_ID` em `MoviClubApplication.onCreate()` e encapsular o `MapView` (`AndroidView`) em `core/designsystem/components/OsmRouteMapView.kt` respeitando corretamente `onResume()` / `onPause()` do ciclo de vida.

### 5.2 Offline-First, Imutabilidade e Sincronização (`core/data` + `core/sync`)

* **Escrita local primeiro & Sem race condition de descrição:** Ao finalizar na tela `WorkoutActive`, salva no Room (`status = COMPLETED`, `syncStatus = PENDING`, `id = UUID.randomUUID()`) e navega para `WorkoutSummary`. O `SyncScheduler.enqueueWorkoutSync()` é acionado ao confirmar **"Concluir"** (ou via `BackHandler`) na `WorkoutSummary`.
* **Edição e Exclusão Apenas Offline/Não Sincronizado:** Só é permitido editar descrição ou excluir um treino quando `syncStatus != SyncStatus.SYNCED`. Após `SYNCED`, o treino é **imutável** localmente e no Firestore (`allow update: if false; allow delete: if false`). Ao excluir um treino não sincronizado, recalcule os agregados locais do usuário a partir dos treinos `COMPLETED` restantes no Room.
* **Sincronização Resiliente (`SyncWorkoutWorker`):**
  * Etapa 1: Transação atômica idempotente (`workouts/{id}` + `monthly_rankings` + `monthly_history` + `users/{uid}`).
  * Etapa 2: Atualização *best-effort* dos rankings de grupos (`groups/{groupId}/rankings/{monthKey}/entries/{uid}`), removendo do `cached_groups` qualquer grupo encerrado/sem permissão sem falhar o treino.
  * Erro temporário/rede → `Result.retry()` (`BackoffPolicy.EXPONENTIAL`); erro irreversível → `SyncStatus.FAILED` com `lastSyncError`.
* **Reset Mensal Automático:** Sempre derivar `monthKey` via `DateTimeKeys.currentMonthKey()` (`YYYY-MM`).
* **Logout Limpo:** Sempre limpar Room (`clearAllTables()`) e chaves de sessão no DataStore ao deslogar para evitar vazamento entre contas Google.

### 5.3 Domínio Puro (`core/domain`)

* `PointsCalculator`, `StreakCalculator`, `LeagueCalculator`, `LevelCalculator` e `ProfileScoreCalculator` são classes **Kotlin puras** (zero import de `android.*` ou `com.google.firebase.*`), acompanhadas de testes unitários em `app/src/test/.../core/domain/`.
* Todas as constantes mágicas vivem em `core/domain/GameRules.kt`:
  * Pesos (`1.0`, `1.3`, `1.6`), tempo mínimo (`300s` release / `60s` debug via `BuildConfig.DEBUG`), `WEEKLY_GOAL_BONUS_POINTS = 100`, `XP_PER_LEVEL = 500L`, faixas de liga (`0`, `500`, `1500`, `3000`), Nota do Perfil (`16.0` dias ativos, `300.0` pts médios, pesos `60`/`40`), intervalos de sensor (`5s` janela, `20s` checkpoint, `0.8f` passa-alta, `300ms` passos, `25f` precisão GPS, `12.0` m/s velocidade máxima).

---

## 6. Code Rules de Jetpack Compose e Design System

### 6.1 Uso Estrito do Tema (Light Mode Clean Estilo NRC)

* **Proibido hardcoded:** Nunca escreva `Color(0x...)`, `DeepGraphite` direto ou `TextStyle(fontFamily = ...)` em uma `View`. Use exclusivamente `MaterialTheme.colorScheme.*`, `MaterialTheme.typography.*`, `MaterialTheme.shapes.*` e `MoviClubTheme.colors.*`.
* **Tipografia de Telemetria:** Todo número dinâmico usa estilo baseado em `JetBrains Mono` com `fontFeatureSettings = "tnum"`.
* **Flat & Suave:** Cards com `BorderStroke(1.dp, MaterialTheme.colorScheme.outline)` e `elevation = 0.dp`; botões primários em `CircleShape` com altura mínima `52.dp`–`56.dp`.

### 6.2 Performance, Lifecycle e Kotlin

* **`Modifier` primeiro:** Todo componente reutilizável aceita `modifier: Modifier = Modifier` como primeiro parâmetro opcional.
* **Coleta segura:** Sempre usar `collectAsStateWithLifecycle()`.
* **Estados imutáveis:** `UiState` com `val` e `List` (nunca `MutableList` ou `var`); usar `@Immutable` em estados de telemetria de alta frequência.
* **Chaves estáveis:** Todo `items(...)` em `LazyColumn`/`LazyRow` informa `key = { it.id }`.
* **Eventos únicos:** Navegação e `Snackbar` via `Channel<XxxEffect>(Channel.BUFFERED).receiveAsFlow()`.
* **Coroutines & Erros:** Nunca `GlobalScope`, `runBlocking` ou `!!`. Injetar `DispatcherProvider`. Nunca engolir `CancellationException`.

---

## 7. Setup Oficial do Projeto (Gradle & Manifest)

### 7.1 Dependências Necessárias (`gradle/libs.versions.toml` e `app/build.gradle.kts`)

* **Já configurados:** Compose BOM, Material 3, Material Icons Extended, Navigation Compose `2.9.0`, Lifecycle Runtime Compose, plugin `com.google.gms.google-services` (`4.6.0`) + `app/google-services.json`.
* **Firebase & SHA-1 por máquina:** todo desenvolvedor que for compilar/testar o app em outra máquina deve cadastrar o `SHA-1` (e `SHA-256`) da própria `debug.keystore` no Firebase Console (veja [FIREBASE_SETUP.md](FIREBASE_SETUP.md)).
* **A adicionar na implementação:**
  * `buildFeatures { compose = true; buildConfig = true }` em `app/build.gradle.kts`.
  * **Kotlinx Serialization** (`org.jetbrains.kotlin.plugin.serialization` + `kotlinx-serialization-json`) para rotas Type-Safe e JSON das amostras de intensidade.
  * **KSP + Hilt** (`hilt-android`, `hilt-compiler`, `hilt-navigation-compose`) + **WorkManager** (`work-runtime-ktx`, `hilt-work`, `hilt-compiler`).
  * **Room** (`room-runtime`, `room-ktx`, `room-compiler`) + **DataStore** (`datastore-preferences`).
  * **Firebase BoM** (`firebase-auth`, `firebase-firestore`) + **Credential Manager** (`androidx.credentials`, `credentials-play-services-auth`, `googleid`).
  * **Localização & Mapa Open-Source:** `play-services-location` (`FusedLocationProviderClient`) + **`org.osmdroid:osmdroid-android`**.
  * **Imagens:** `io.coil-kt.coil3:coil-compose` (ou `io.coil-kt:coil-compose`).
  * **Testes:** `kotlinx-coroutines-test`, `junit` (e opcionalmente `turbine` / `mockk`).

### 7.2 Permissões e Serviço no `AndroidManifest.xml`

* Permissões: `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACTIVITY_RECOGNITION`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `FOREGROUND_SERVICE_HEALTH`, `VIBRATE`.
* `<application android:name=".MoviClubApplication" ...>`
* `<service android:name=".core.hardware.service.WorkoutTrackingService" android:exported="false" android:foregroundServiceType="location|health" />`

---

## 8. Nomenclatura Padrão & Checklist de Revisão

| Elemento | Padrão | Exemplo |
| :--- | :--- | :--- |
| Rotas (`@Serializable`) | `object` / `data class` com sufixo `Route` | `data class WorkoutDetailRoute(val workoutId: String)` |
| Composable Stateful / Stateless | `<Nome>Route` / `<Nome>View` | `HomeRoute` / `HomeView` |
| ViewModel / Contrato | `<Nome>ViewModel` / `UiState` / `Action` / `Effect` | `SocialUiState`, `SocialAction.JoinGroup` |
| Room / Domínio / Firestore | `Entity` / nome limpo / `Dto` | `WorkoutEntity` ↔ `Workout` ↔ `WorkoutDto` |

**Checklist antes de commitar / abrir PR:**
- [ ] Separação `Routes` (stateful) + `ViewModel` + `View` (stateless com `@Preview`)?
- [ ] Nenhum `ViewModel` em `LazyColumn` ou `core/designsystem/`?
- [ ] Tema Claro suave NRC seguido, sem cores/fontes hardcoded e com `JetBrains Mono` `tnum` em métricas?
- [ ] Funciona offline (Room) e bloqueia edição/exclusão de treinos já `SYNCED`?
- [ ] Nenhuma feature importa arquivos internos de outra feature?
- [ ] Testes unitários passando em `core/domain` (`.\gradlew.bat test`)?
