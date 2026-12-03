# Modelagem de Banco de Dados, Domain Models e DTOs — MoviClub

**Stack de Dados:** Room (SQLite) • Preferences DataStore • Firebase Cloud Firestore (Plano Spark) • WorkManager

**Estratégia:** *Offline-First* com separação estrita em 3 camadas:
1. **Local (`Entity`):** Tabelas do Room (`core/data/local/entity`) — fonte única da verdade (*Single Source of Truth*) para a UI.
2. **Domínio (`Model`):** Classes Kotlin puras (`core/domain/model`) — usadas pelos *Calculators*, *Repositories* e *ViewModels*.
3. **Remoto (`Dto`):** Documentos e coleções do Cloud Firestore (`core/data/remote/dto`) — espelho otimizado para custo mínimo e cálculo exato de rankings.

---

## 1. Enums e Constantes de Domínio (`core/domain/model`)

```kotlin
enum class Modality(
    val displayName: String,
    val multiplier: Double,
    val usesLocation: Boolean
) {
    WALKING("Caminhada", GameRules.WALKING_MULTIPLIER, true),
    RUNNING("Corrida", GameRules.RUNNING_MULTIPLIER, true),
    GYM("Academia", GameRules.GYM_MULTIPLIER, false)
}

enum class League(val minPoints: Int, val maxPoints: Int?) {
    BRONZE(0, 499),
    SILVER(500, 1499),
    GOLD(1500, 2999),
    DIAMOND(3000, null)
}

enum class WorkoutStatus {
    RECORDING,   // Sessão ativa em ForegroundService
    PAUSED,      // Pausada pelo usuário
    COMPLETED,   // Finalizada e válida para pontuação
    DISCARDED    // Cancelada ou abaixo do tempo mínimo
}

enum class SyncStatus {
    PENDING,     // Salvo no Room, aguardando WorkManager (permite editar/excluir localmente)
    SYNCING,     // Em envio no momento
    SYNCED,      // Confirmado no Firestore (imutável)
    FAILED       // Erro permanente (permite editar/excluir ou retentar localmente)
}

enum class GroupVisibility {
    PRIVATE,     // Apenas convidados via código de 6 caracteres
    PUBLIC       // Listado em "Explorar Grupos Públicos"
}

enum class FriendRequestStatus {
    PENDING,
    ACCEPTED,
    DECLINED
}

enum class WeeklyGoalType {
    WORKOUTS_COUNT, // Padrão: 3 treinos na semana (presets: 2..7)
    POINTS          // Padrão: 500 pontos na semana (presets: 300, 500, 800, 1000, 1500)
}

enum class SensorSensitivity(val stepThreshold: Float) {
    STANDARD(stepThreshold = 1.8f),
    HIGH(stepThreshold = 1.2f)
}
```

---

## 2. Domain Models (`core/domain/model`)

Classes Kotlin puras (zero imports de Android, Room ou Firestore):

```kotlin
data class UserProfile(
    val uid: String,
    val displayName: String,
    val username: String,                  // Único, lowercase, ^[a-z0-9_]{3,20}$
    val photoUrl: String?,
    val profileScore: Int,                 // Nota contínua 0..100 (últimos 30 dias)
    val currentStreak: Int,
    val bestStreak: Int,
    val lastWorkoutDate: String?,          // "YYYY-MM-DD" no fuso local
    val weeklyGoalType: WeeklyGoalType,
    val weeklyGoalTarget: Int,
    val lastWeeklyBonusWeekKey: String?,   // "YYYY-Www" — garante bônus +100 pts no máx. 1x/semana
    val currentMonthKey: String,           // "YYYY-MM"
    val currentMonthPoints: Int,
    val currentLeague: League,
    val totalWorkouts: Int,
    val totalPoints: Long,
    val totalActiveMinutes: Long,
    val modalityProgress: Map<Modality, ModalityProgress>,
    val isPublicOnGlobalRanking: Boolean,
    val createdAt: Long
)

data class ModalityProgress(
    val modality: Modality,
    val xp: Long,                          // Soma de workout.points nessa modalidade (sem bônus semanal)
    val level: Int,                        // (xp / 500L).toInt() + 1 (começa no Nível 1)
    val workoutsCount: Int,
    val totalMinutes: Long,
    val totalDistanceMeters: Double
)

data class Workout(
    val id: String,                        // UUID v4 gerado no cliente (idempotência)
    val uid: String,
    val modality: Modality,
    val description: String,
    val startedAt: Long,                   // Epoch millis
    val endedAt: Long?,
    val durationSec: Long,                 // Tempo total decorrido
    val activeDurationSec: Long,           // Tempo efetivo sem pausas
    val distanceMeters: Double,            // 0.0 para GYM
    val steps: Int,                        // Telemetria informativa
    val avgIntensity: Float,               // Média das janelas de 5s durante RECORDING (m/s²)
    val maxIntensity: Float,
    val intensitySamples: List<Float>,     // Janelas agregadas de 5s
    val routePolyline: String?,            // Google Encoded Polyline (nulo para GYM)
    val modalityWeight: Double,            // 1.0, 1.3 ou 1.6
    val points: Int,                       // Pontuação da sessão
    val weeklyBonusAwarded: Int,           // 0 ou 100 (se completou a meta semanal neste treino)
    val monthKey: String,                  // "YYYY-MM" derivado de startedAt
    val weekKey: String,                   // "YYYY-Www" (ISO week) derivado de startedAt
    val status: WorkoutStatus,
    val syncStatus: SyncStatus,
    val syncAttempts: Int,
    val lastSyncError: String?,
    val syncedAt: Long?
) {
    val totalAwardedPoints: Int get() = points + weeklyBonusAwarded
    val canEditOrDelete: Boolean get() = syncStatus != SyncStatus.SYNCED
}

data class RoutePoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val timestamp: Long
)

data class RankingEntry(
    val uid: String,
    val displayName: String,
    val username: String,
    val photoUrl: String?,
    val points: Int,
    val workoutsCount: Int,
    val league: League,
    val position: Int = 0                  // Sempre calculado (índice Top 50 ou Firestore count() + 1)
)

data class MonthlySummary(
    val monthKey: String,                  // "YYYY-MM"
    val points: Int,
    val workoutsCount: Int,
    val finalLeague: League,
    val activeMinutes: Long,
    val finalGlobalRank: Int? = null       // Calculado sob demanda via count() e cacheado no Room
)

data class Group(
    val id: String,
    val name: String,
    val description: String,
    val visibility: GroupVisibility,
    val inviteCode: String,                // 6 caracteres alfanuméricos (ex.: "MOVI42")
    val ownerUid: String,
    val membersCount: Int,
    val isCurrentUserMember: Boolean,
    val currentUserRank: Int?,             // Posição calculada do usuário no grupo
    val createdAt: Long
)

data class Friend(
    val uid: String,
    val displayName: String,
    val username: String,
    val photoUrl: String?,
    val profileScore: Int,
    val currentStreak: Int,
    val lastWorkoutDate: String?,
    val trainedToday: Boolean
)

data class FriendRequest(
    val id: String,
    val fromUid: String,
    val fromDisplayName: String,
    val fromUsername: String,
    val fromPhotoUrl: String?,
    val toUid: String,
    val status: FriendRequestStatus,
    val createdAt: Long
)
```

---

## 3. Modelagem Local — Room Database (`core/data/local`)

O banco local `moviclub.db` armazena **duas categorias de dados**:
* **Dados Autoritativos Offline-First:** Perfil do usuário logado, progresso por modalidade, treinos, buffers temporários de gravação e histórico mensal.
* **Tabelas de Cache Social:** Amigos, grupos e último snapshot de ranking para abertura instantânea mesmo offline.

> **Limpeza obrigatória no Logout:** As tabelas de cache social (`cached_friends`, `cached_groups`, `cached_rankings`) não possuem coluna `owner_uid`. Ao confirmar **Sair da Conta**, o app **deve** executar `moviClubDatabase.clearAllTables()` e limpar chaves de sessão no DataStore para impedir vazamento de dados entre contas Google no mesmo aparelho.

### Diagrama Relacional (Room)

```text
[user_profile] (1) ──────< (N) [workouts] (1) ──────< (N) [recording_route_points]
      │                             │
      ├──< (N) [modality_progress]  └──< (N) [recording_intensity_samples]
      ├──< (N) [monthly_history]
      ├──< (N) [cached_friends]
      ├──< (N) [cached_groups]
      └──< (N) [cached_rankings]
```

### 3.1 Entidades Room (`core/data/local/entity`)

#### `UserProfileEntity` (`user_profile`)
| Coluna | Tipo SQLite / Kotlin | Restrições / Descrição |
| :--- | :--- | :--- |
| `uid` | `TEXT` (`String`) | **PK** — UID do Firebase Auth |
| `display_name` | `TEXT` (`String`) | Nome de exibição |
| `username` | `TEXT` (`String`) | `@username` único |
| `photo_url` | `TEXT` (`String?`) | URL do avatar Google |
| `profile_score` | `INTEGER` (`Int`) | Nota 0..100 (últimos 30 dias) |
| `current_streak` | `INTEGER` (`Int`) | Dias consecutivos |
| `best_streak` | `INTEGER` (`Int`) | Recorde histórico |
| `last_workout_date` | `TEXT` (`String?`) | `"YYYY-MM-DD"` |
| `weekly_goal_type` | `TEXT` (`String`) | `WORKOUTS_COUNT` ou `POINTS` |
| `weekly_goal_target` | `INTEGER` (`Int`) | Valor alvo semanal |
| `last_weekly_bonus_week_key` | `TEXT` (`String?`) | `"YYYY-Www"` do último bônus `+100 pts` concedido |
| `current_month_key` | `TEXT` (`String`) | `"YYYY-MM"` |
| `current_month_points` | `INTEGER` (`Int`) | Pontuação do mês corrente |
| `current_league` | `TEXT` (`String`) | `BRONZE` / `SILVER` / `GOLD` / `DIAMOND` |
| `total_workouts` | `INTEGER` (`Int`) | Contador total |
| `total_points` | `INTEGER` (`Long`) | Soma histórica (inclui bônus semanais) |
| `total_active_minutes` | `INTEGER` (`Long`) | Soma histórica de minutos ativos |
| `is_public_ranking` | `INTEGER` (`Boolean`) | Visibilidade no Ranking Global |
| `created_at` | `INTEGER` (`Long`) | Timestamp criação |
| `updated_at` | `INTEGER` (`Long`) | Última atualização local |

#### `ModalityProgressEntity` (`modality_progress`)
| Coluna | Tipo | Restrições / Descrição |
| :--- | :--- | :--- |
| `uid` | `TEXT` | **PK composta** (FK → `user_profile.uid`, `ON DELETE CASCADE`) |
| `modality` | `TEXT` | **PK composta** (`WALKING`, `RUNNING`, `GYM`) |
| `xp` | `INTEGER` (`Long`) | XP acumulado (`workout.points`) |
| `level` | `INTEGER` (`Int`) | `(xp / 500L).toInt() + 1` |
| `workouts_count` | `INTEGER` (`Int`) | Total de treinos na categoria |
| `total_minutes` | `INTEGER` (`Long`) | Minutos ativos totais |
| `total_distance_meters` | `REAL` (`Double`) | Distância acumulada |

#### `WorkoutEntity` (`workouts`)
*Índices:* `(uid, started_at DESC)`, `(sync_status)`, `(month_key)`, `(week_key)`

| Coluna | Tipo | Restrições / Descrição |
| :--- | :--- | :--- |
| `id` | `TEXT` (`String`) | **PK** — UUID v4 gerado no cliente |
| `uid` | `TEXT` (`String`) | Dono do treino |
| `modality` | `TEXT` (`String`) | `WALKING`, `RUNNING`, `GYM` |
| `description` | `TEXT` (`String`) | Texto opcional pós-treino |
| `started_at` | `INTEGER` (`Long`) | Epoch millis início |
| `ended_at` | `INTEGER` (`Long?`) | Epoch millis fim |
| `duration_sec` | `INTEGER` (`Long`) | Duração total |
| `active_duration_sec` | `INTEGER` (`Long`) | Tempo efetivo sem pausas |
| `distance_meters` | `REAL` (`Double`) | Distância calculada via GPS |
| `steps` | `INTEGER` (`Int`) | Contagem de passos |
| `avg_intensity` | `REAL` (`Float`) | Intensidade média ($\text{m/s}^2$) |
| `max_intensity` | `REAL` (`Float`) | Pico de intensidade |
| `intensity_samples_json` | `TEXT` (`String`) | Array JSON compacto de janelas de `5s` |
| `route_polyline` | `TEXT` (`String?`) | Polilinha codificada (nulo para `GYM`) |
| `modality_weight` | `REAL` (`Double`) | Peso aplicado (`1.0`, `1.3`, `1.6`) |
| `points` | `INTEGER` (`Int`) | Pontos da sessão |
| `weekly_bonus_awarded` | `INTEGER` (`Int`) | `0` ou `100` (bônus semanal ganho neste treino) |
| `month_key` | `TEXT` (`String`) | `"YYYY-MM"` da data do treino |
| `week_key` | `TEXT` (`String`) | `"YYYY-Www"` da semana do treino |
| `status` | `TEXT` (`String`) | `RECORDING`, `PAUSED`, `COMPLETED`, `DISCARDED` |
| `sync_status` | `TEXT` (`String`) | `PENDING`, `SYNCING`, `SYNCED`, `FAILED` |
| `sync_attempts` | `INTEGER` (`Int`) | Tentativas do WorkManager |
| `last_sync_error` | `TEXT` (`String?`) | Mensagem de erro |
| `synced_at` | `INTEGER` (`Long?`) | Timestamp da confirmação no Firestore |

#### `RecordingRoutePointEntity` (`recording_route_points`) — *Buffer de Checkpoint*
*Índice obrigatório:* `Index(value = ["workout_id"])`

| Coluna | Tipo | Restrições / Descrição |
| :--- | :--- | :--- |
| `id` | `INTEGER` (`Long`) | **PK** (`autoGenerate = true`) |
| `workout_id` | `TEXT` (`String`) | **FK** → `workouts.id` (`ON DELETE CASCADE`) |
| `latitude` | `REAL` (`Double`) | Latitude validada |
| `longitude` | `REAL` (`Double`) | Longitude validada |
| `accuracy_meters` | `REAL` (`Float`) | Precisão ($\le 25\text{m}$) |
| `timestamp` | `INTEGER` (`Long`) | Momento da coleta |

#### `RecordingIntensitySampleEntity` (`recording_intensity_samples`) — *Buffer de Checkpoint*
*Índice obrigatório:* `Index(value = ["workout_id"])`

| Coluna | Tipo | Restrições / Descrição |
| :--- | :--- | :--- |
| `id` | `INTEGER` (`Long`) | **PK** (`autoGenerate = true`) |
| `workout_id` | `TEXT` (`String`) | **FK** → `workouts.id` (`ON DELETE CASCADE`) |
| `window_index` | `INTEGER` (`Int`) | Índice sequencial da janela de `5s` |
| `avg_magnitude` | `REAL` (`Float`) | Média da magnitude $a = \sqrt{x^2 + y^2 + z^2}$ |
| `timestamp` | `INTEGER` (`Long`) | Timestamp do fechamento da janela |

#### `MonthlyHistoryEntity` (`monthly_history`)
| Coluna | Tipo | Restrições / Descrição |
| :--- | :--- | :--- |
| `uid` | `TEXT` | **PK composta** |
| `month_key` | `TEXT` | **PK composta** (`"YYYY-MM"`) |
| `points` | `INTEGER` (`Int`) | Pontuação consolidada do mês (inclui bônus) |
| `workouts_count` | `INTEGER` (`Int`) | Treinos concluídos no mês |
| `final_league` | `TEXT` (`String`) | Liga alcançada |
| `active_minutes` | `INTEGER` (`Long`) | Minutos ativos no mês |
| `final_global_rank` | `INTEGER` (`Int?`) | Posição global calculada via `count()` e cacheada p/ meses fechados |

#### Tabelas de Cache Social
* **`CachedFriendEntity` (`cached_friends`):** `friend_uid` (PK), `display_name`, `username`, `photo_url`, `profile_score`, `current_streak`, `last_workout_date`, `cached_at`.
* **`CachedGroupEntity` (`cached_groups`):** `group_id` (PK), `name`, `description`, `visibility`, `invite_code`, `owner_uid`, `members_count`, `is_member`, `current_user_rank`, `cached_at`.
* **`CachedRankingEntryEntity` (`cached_rankings`):** `scope_key` (PK composta — ex.: `"GLOBAL:2026-12"`, `"LEAGUE_SILVER:2026-12"`, `"FRIENDS:2026-12"`, `"GROUP_<id>:2026-12"`), `uid` (PK composta), `display_name`, `username`, `photo_url`, `points`, `workouts_count`, `league`, `position`, `cached_at`.

### 3.2 DAOs Oficiais (`core/data/local/dao`)

São exatamente **3 DAOs** (mantendo a camada enxuta):
* **`WorkoutDao`:**
  * `observeCompletedWorkouts(uid, modalityFilter?): Flow<List<WorkoutEntity>>`
  * `observeWorkoutsByWeek(uid, weekKey): Flow<List<WorkoutEntity>>`
  * `observeWorkoutsSince(uid, fromEpochMillis): Flow<List<WorkoutEntity>>` (usado para recalcular Nota do Perfil 30d)
  * `observeWorkoutById(id): Flow<WorkoutEntity?>`
  * `observePendingSyncCount(): Flow<Int>`
  * `observePendingAndFailedWorkouts(): Flow<List<WorkoutEntity>>` (alimenta `SyncQueueRoute`)
  * `getPendingSyncWorkouts(): List<WorkoutEntity>` (ordenado por `started_at ASC`)
  * `getActiveOrInterruptedWorkout(uid): WorkoutEntity?` (`status IN ('RECORDING', 'PAUSED')`)
  * `updateDescriptionIfUnsynced(id, description)` (`WHERE id = :id AND sync_status != 'SYNCED'`)
  * `deleteIfUnsynced(id)` (`WHERE id = :id AND sync_status != 'SYNCED'`)
  * `updateSyncStatus(id, status, attempts, error, syncedAt)`
  * Operações de checkpoint (`insertRoutePoint`, `getRoutePoints`, `clearRoutePoints`, `insertIntensitySample`, `getIntensitySamples`, `clearIntensitySamples`).
* **`UserDao`:**
  * `observeProfile(uid): Flow<UserProfileEntity?>`
  * `getProfile(uid): UserProfileEntity?`
  * `upsertProfile(entity)`
  * `observeModalityProgress(uid): Flow<List<ModalityProgressEntity>>`
  * `upsertModalityProgress(list)`
  * `observeMonthlyHistory(uid): Flow<List<MonthlyHistoryEntity>>`
  * `upsertMonthlyHistory(entity)` / `updateMonthlyFinalRank(uid, monthKey, rank)`
* **`SocialCacheDao`:**
  * `observeFriends(): Flow<List<CachedFriendEntity>>` / `replaceFriends(list)`
  * `observeMyGroups(): Flow<List<CachedGroupEntity>>` / `getMyGroupIds(): List<String>` / `deleteGroupById(groupId)`
  * `observeRanking(scopeKey): Flow<List<CachedRankingEntryEntity>>` / `replaceRanking(scopeKey, list)`

### 3.3 Preferences DataStore (`core/data/local/prefs`)

| Chave | Tipo | Valor Padrão | Uso |
| :--- | :--- | :--- | :--- |
| `sensor_sensitivity` | `String` | `"STANDARD"` | Limiar do detector de passos fallback (`1.8f` / `1.2f`) |
| `keep_screen_on` | `Boolean` | `true` | Manter tela ativa durante gravação |
| `workout_feedback_haptics` | `Boolean` | `true` | Vibração ao iniciar/pausar/finalizar |
| `notify_streak_reminder` | `Boolean` | `true` | Lembrete diário local (~19h via WorkManager) |
| `notify_ranking_alerts` | `Boolean` | `true` | Avisos locais de liga, meta e fechamento de mês |
| `last_social_sync_millis` | `Long` | `0L` | Exibe *"Atualizado às HH:MM"* offline |
| `last_workout_sync_millis` | `Long` | `0L` | Exibe última sincronização na tela `SyncQueueRoute` |

---

## 4. Modelagem Remota — Cloud Firestore (`core/data/remote`)

Projetada para o **plano gratuito Spark** (sem Cloud Functions), com reset mensal automático por `YYYY-MM`, cálculo exato de posições via agregação `count()` e custo mínimo de leitura.

### Mapa de Coleções

```text
firestore-root/
├── usernames/{username}                              # Garantia O(1) de unicidade de @username
├── users/{uid}                                       # Perfil + gamificação + modalityStats
│   ├── friends/{friendUid}                           # Lista de amigos aceitos
│   └── monthly_history/{YYYY-MM}                     # Histórico mensal consolidado do usuário
│
├── friend_requests/{fromUid_toUid}                   # Solicitações de amizade (PENDING/ACCEPTED/DECLINED)
│
├── workouts/{workoutId}                              # Treinos imutáveis após criação (ID = UUID do Room)
│
├── monthly_rankings/{YYYY-MM}                        # Ciclo mensal
│   └── entries/{uid}                                 # Ranking Global, por Liga e de Amigos
│
├── group_invite_codes/{inviteCode}                   # Mapeamento código -> groupId (+ ownerUid)
└── groups/{groupId}                                  # Grupos privados e públicos
    └── rankings/{YYYY-MM}
        └── entries/{uid}                             # Ranking mensal exclusivo do grupo (começa em 0 pts)
```

### 4.1 Detalhamento dos DTOs (`core/data/remote/dto`)

> **Regra de serialização:** Todos os DTOs devem possuir valores padrão em todos os parâmetros (construtor vazio exigido pelo Firestore).

#### 1. `UsernameLookupDto` — `usernames/{username}`
```kotlin
data class UsernameLookupDto(
    val uid: String = "",
    val createdAt: Timestamp = Timestamp.now()
)
```

#### 2. `UserProfileDto` — `users/{uid}`
```kotlin
data class UserProfileDto(
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    val profileScore: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val lastWorkoutDate: String? = null,
    val weeklyGoalType: String = "WORKOUTS_COUNT",
    val weeklyGoalTarget: Int = 3,
    val lastWeeklyBonusWeekKey: String? = null,
    val currentMonthKey: String = "",
    val currentMonthPoints: Int = 0,
    val currentLeague: String = "BRONZE",
    val totalWorkouts: Int = 0,
    val totalPoints: Long = 0L,
    val totalActiveMinutes: Long = 0L,
    val modalityStats: Map<String, ModalityStatsDto> = emptyMap(), // "WALKING", "RUNNING", "GYM"
    val isPublicOnGlobalRanking: Boolean = true,
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
)

data class ModalityStatsDto(
    val xp: Long = 0L,
    val level: Int = 1,
    val workoutsCount: Int = 0,
    val totalMinutes: Long = 0L,
    val totalDistanceMeters: Double = 0.0
)
```

#### 3. `UserMonthlyHistoryDto` — `users/{uid}/monthly_history/{YYYY-MM}`
```kotlin
data class UserMonthlyHistoryDto(
    val monthKey: String = "",
    val points: Int = 0,
    val workoutsCount: Int = 0,
    val finalLeague: String = "BRONZE",
    val activeMinutes: Long = 0L,
    val updatedAt: Timestamp = Timestamp.now()
)
```

#### 4. `WorkoutDto` — `workouts/{workoutId}`
```kotlin
data class WorkoutDto(
    val id: String = "",
    val uid: String = "",
    val userDisplayName: String = "",
    val modality: String = "WALKING",
    val description: String = "",
    val startedAt: Timestamp = Timestamp.now(),
    val endedAt: Timestamp = Timestamp.now(),
    val durationSec: Long = 0L,
    val activeDurationSec: Long = 0L,
    val distanceMeters: Double = 0.0,
    val steps: Int = 0,
    val avgIntensity: Double = 0.0,
    val maxIntensity: Double = 0.0,
    val intensitySamples: List<Double> = emptyList(),
    val routePolyline: String? = null,
    val modalityWeight: Double = 1.0,
    val points: Int = 0,
    val weeklyBonusAwarded: Int = 0,
    val monthKey: String = "",
    val weekKey: String = "",
    val createdAt: Timestamp = Timestamp.now()
)
```

#### 5. `RankingEntryDto` — `monthly_rankings/{YYYY-MM}/entries/{uid}` e `groups/{groupId}/rankings/{YYYY-MM}/entries/{uid}`
```kotlin
data class RankingEntryDto(
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    val points: Int = 0,
    val workoutsCount: Int = 0,
    val league: String = "BRONZE",
    val isPublic: Boolean = true,
    val updatedAt: Timestamp = Timestamp.now()
)
```

#### 6. `GroupDto` — `groups/{groupId}` e `GroupInviteCodeDto` — `group_invite_codes/{inviteCode}`
```kotlin
data class GroupDto(
    val id: String = "",
    val name: String = "",
    val nameLowercase: String = "",
    val description: String = "",
    val isPublic: Boolean = false,
    val inviteCode: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val membersCount: Int = 1,
    val createdAt: Timestamp = Timestamp.now()
)

data class GroupInviteCodeDto(
    val inviteCode: String = "",
    val groupId: String = "",
    val ownerUid: String = "",
    val createdAt: Timestamp = Timestamp.now()
)
```

#### 7. `FriendLinkDto` — `users/{uid}/friends/{friendUid}` e `FriendRequestDto` — `friend_requests/{requestId}`
```kotlin
data class FriendLinkDto(
    val friendUid: String = "",
    val since: Timestamp = Timestamp.now()
)

data class FriendRequestDto(
    val id: String = "",                    // "${fromUid}_${toUid}"
    val fromUid: String = "",
    val fromDisplayName: String = "",
    val fromUsername: String = "",
    val fromPhotoUrl: String? = null,
    val toUid: String = "",
    val status: String = "PENDING",
    val createdAt: Timestamp = Timestamp.now()
)
```

---

## 5. Estratégias de Consulta e Cálculo de Todos os Rankings

1. **Ranking Global (`monthly_rankings/{YYYY-MM}/entries`):**
   * Top 50: `whereEqualTo("isPublic", true).orderBy("points", DESC).limit(50)`.
   * Posição exata do usuário se fora do Top 50: `whereEqualTo("isPublic", true).whereGreaterThan("points", myPoints).count().get(AggregateSource.SERVER)` → `rank = count + 1`.
2. **Ranking Minha Liga (`monthly_rankings/{YYYY-MM}/entries`):**
   * Top 50: `whereEqualTo("league", myLeague).orderBy("points", DESC).limit(50)`.
   * Posição exata se fora do Top 50: `whereEqualTo("league", myLeague).whereGreaterThan("points", myPoints).count()` → `rank = count + 1`.
   * *Card da Home:* Usa o snapshot de `Minha Liga` em `cached_rankings` para exibir `#N` e diferença de pontos para `#(N - 1)`.
3. **Ranking Amigos e Hidratação da Lista de Amigos (Limite de 30 no `whereIn`):**
   * Obter `friendUids` em `users/{uid}/friends`.
   * Dividir `(friendUids + myUid)` em **blocos de no máximo 30 UIDs** (`chunked(30)`), consultar `whereIn(FieldPath.documentId(), chunk)` em `users` (para perfis dos amigos) ou em `monthly_rankings/{YYYY-MM}/entries` (para o ranking de amigos), unir, ordenar por `points DESC` localmente e atribuir posições `1..N`.
4. **Ranking de Grupo (`groups/{groupId}/rankings/{YYYY-MM}/entries`):**
   * Ao criar ou entrar em um grupo, cria-se a entrada inicial com **`points = 0`, `workoutsCount = 0`** (novos membros começam zerados no grupo).
   * Top 50 ordenado por `points DESC` + `count()` com `whereGreaterThan("points", myGroupPoints)` se o usuário estiver fora do Top 50.
5. **Posições de Meses Anteriores (`Histórico` Bottom Sheet):**
   * Lê `monthly_history` do Room/Firestore; para cada mês fechado cujo `finalGlobalRank == null`, executa `monthly_rankings/{pastMonthKey}/entries` com `whereEqualTo("isPublic", true).whereGreaterThan("points", monthPoints).count()` e salva `finalGlobalRank = count + 1` no Room (consultado apenas 1 vez por mês encerrado).

---

## 6. Transação de Sincronização Resiliente (`SyncWorkoutWorker`)

Quando o `SyncWorkoutWorker` processa um `WorkoutEntity` (`syncStatus == PENDING`):

### Etapa 1 — Transação Atômica Principal (Idempotente)
1. **Leitura de Idempotência:** Lê `workouts/{workout.id}`.
   * **Se já existir:** o envio anterior já foi persistido e apenas o ACK falhou → aborta escritas, marca local como `SYNCED` e segue para a Etapa 2 se necessário.
2. **Leitura dos Documentos Atuais:**
   * `users/{uid}`
   * `monthly_rankings/{workout.monthKey}/entries/{uid}`
   * `users/{uid}/monthly_history/{workout.monthKey}`
3. **Escrita Atômica (somando `deltaPoints = workout.points + workout.weeklyBonusAwarded`):**
   * `set` em `workouts/{workout.id}` com `WorkoutDto`.
   * `set(..., merge)` em `monthly_rankings/{workout.monthKey}/entries/{uid}` somando `+deltaPoints`, `+1` treino e recalculando `league`.
   * `set(..., merge)` em `users/{uid}/monthly_history/{workout.monthKey}`.
   * `set(..., merge)` em `users/{uid}` atualizando `currentStreak`, `bestStreak`, `lastWorkoutDate`, `lastWeeklyBonusWeekKey`, `profileScore`, `modalityStats`, `totalWorkouts`, `totalPoints`, `totalActiveMinutes` e `currentMonthPoints`/`currentLeague` (se `workout.monthKey == currentMonthKey`).

### Etapa 2 — Atualização Resiliente dos Grupos (Best-Effort)
* Para cada `groupId` em `socialCacheDao.getMyGroupIds()`:
  * Executa uma mini-transação em `groups/{groupId}/rankings/{workout.monthKey}/entries/{uid}` somando `+deltaPoints` e `+1` treino.
  * **Se falhar com `PERMISSION_DENIED` ou `NOT_FOUND`** (ex.: o grupo foi encerrado ou o usuário saiu enquanto estava offline): remove `groupId` do `cached_groups` e continua normalmente, **sem** bloquear o treino.

### Etapa 3 — Confirmação Local
* Atualiza `workouts.sync_status = SYNCED`, `synced_at = now` no Room e salva `last_workout_sync_millis` no DataStore.

---

## 7. Índices Compostos do Firestore (`firestore.indexes.json`)

| Coleção / Subcoleção | Campos e Ordenação | Consulta Atendida |
| :--- | :--- | :--- |
| `entries` (`monthly_rankings/{m}/entries`) | `isPublic ASC`, `points DESC` | Ranking Global do mês + `count()` |
| `entries` (`monthly_rankings/{m}/entries`) | `league ASC`, `points DESC` | Ranking "Minha Liga" + `count()` |
| `groups` | `isPublic ASC`, `membersCount DESC` | Explorar Grupos Públicos |
| `groups` | `isPublic ASC`, `nameLowercase ASC` | Busca por nome em Grupos Públicos |
| `friend_requests` | `toUid ASC`, `status ASC`, `createdAt DESC` | Solicitações de amizade recebidas |
| `friend_requests` | `fromUid ASC`, `status ASC` | Identificar pedidos já enviados na busca |
| `workouts` | `uid ASC`, `startedAt DESC` | Restauração dos últimos 50 treinos ao logar em outro celular |

---

## 8. Regras de Segurança do Firestore (`firestore.rules`)

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {

    function isSignedIn() {
      return request.auth != null;
    }

    function isOwner(uid) {
      return isSignedIn() && request.auth.uid == uid;
    }

    // Unicidade de @username
    match /usernames/{username} {
      allow read: if isSignedIn();
      allow create: if isSignedIn()
                    && request.resource.data.uid == request.auth.uid;
      allow update: if false;
      allow delete: if isSignedIn() && resource.data.uid == request.auth.uid;
    }

    // Perfis de usuário
    match /users/{uid} {
      allow read: if isSignedIn();
      allow write: if isOwner(uid);

      match /monthly_history/{monthKey} {
        allow read: if isSignedIn();
        allow write: if isOwner(uid);
      }

      match /friends/{friendUid} {
        allow read: if isSignedIn();
        // Aceite/remoção de amizade atualiza os dois lados
        allow write: if isOwner(uid) || isOwner(friendUid);
      }
    }

    // Solicitações de amizade
    match /friend_requests/{requestId} {
      allow get: if isSignedIn()
                 && (resource == null
                     || resource.data.fromUid == request.auth.uid
                     || resource.data.toUid == request.auth.uid);
      allow list: if isSignedIn()
                  && (resource.data.fromUid == request.auth.uid
                      || resource.data.toUid == request.auth.uid);
      allow create: if isSignedIn()
                    && request.resource.data.fromUid == request.auth.uid
                    && request.resource.data.toUid != request.auth.uid
                    && request.resource.data.status == 'PENDING';
      allow update: if isSignedIn()
                    && resource.data.toUid == request.auth.uid
                    && request.resource.data.diff(resource.data).affectedKeys().hasOnly(['status'])
                    && request.resource.data.status in ['ACCEPTED', 'DECLINED'];
      allow delete: if isSignedIn()
                    && (resource.data.fromUid == request.auth.uid
                        || resource.data.toUid == request.auth.uid);
    }

    // Treinos individuais: IMUTÁVEIS após sincronização (edição/exclusão só local enquanto PENDING/FAILED)
    match /workouts/{workoutId} {
      allow get: if isSignedIn()
                 && (resource == null || resource.data.uid == request.auth.uid);
      allow list: if isSignedIn() && resource.data.uid == request.auth.uid;
      allow create: if isSignedIn()
                    && request.resource.data.uid == request.auth.uid
                    && request.resource.data.points >= 0;
      allow update: if false;
      allow delete: if false;
    }

    // Rankings mensais (Global / Liga / Amigos)
    match /monthly_rankings/{monthKey}/entries/{uid} {
      allow read: if isSignedIn();
      allow write: if isOwner(uid) && request.resource.data.uid == uid;
    }

    // Mapeamento de códigos de convite (permite entrar em grupo privado sem expor listagem)
    match /group_invite_codes/{code} {
      allow get: if isSignedIn();
      allow list: if false;
      allow create: if isSignedIn()
                    && request.resource.data.ownerUid == request.auth.uid;
      allow update: if false;
      allow delete: if isSignedIn()
                    && resource.data.ownerUid == request.auth.uid;
    }

    // Grupos privados e públicos
    match /groups/{groupId} {
      // get autenticado permite validar/entrar em grupo privado após resolver o inviteCode;
      // list bloqueia enumeração de grupos privados para não-membros.
      allow get: if isSignedIn();
      allow list: if isSignedIn()
                  && (resource.data.isPublic == true
                      || request.auth.uid in resource.data.memberUids);
      allow create: if isSignedIn()
                    && request.resource.data.ownerUid == request.auth.uid
                    && request.auth.uid in request.resource.data.memberUids
                    && request.resource.data.membersCount == 1;
      allow update: if isSignedIn()
                    && (resource.data.ownerUid == request.auth.uid
                        || (request.resource.data.diff(resource.data).affectedKeys()
                              .hasOnly(['memberUids', 'membersCount'])
                            && (
                              // Entrar no grupo: adiciona apenas o próprio uid (+1)
                              (!(request.auth.uid in resource.data.memberUids)
                               && request.auth.uid in request.resource.data.memberUids
                               && request.resource.data.memberUids.size() == resource.data.memberUids.size() + 1
                               && request.resource.data.memberUids.hasAll(resource.data.memberUids)
                               && request.resource.data.membersCount == resource.data.membersCount + 1)
                              ||
                              // Sair do grupo: remove apenas o próprio uid (-1)
                              (request.auth.uid in resource.data.memberUids
                               && !(request.auth.uid in request.resource.data.memberUids)
                               && request.resource.data.memberUids.size() == resource.data.memberUids.size() - 1
                               && resource.data.memberUids.hasAll(request.resource.data.memberUids)
                               && request.resource.data.membersCount == resource.data.membersCount - 1)
                            )));
      allow delete: if isSignedIn() && resource.data.ownerUid == request.auth.uid;

      match /rankings/{monthKey}/entries/{uid} {
        allow read: if isSignedIn()
                    && (get(/databases/$(database)/documents/groups/$(groupId)).data.isPublic == true
                        || request.auth.uid in get(/databases/$(database)/documents/groups/$(groupId)).data.memberUids);
        allow write: if isOwner(uid)
                     && request.auth.uid in get(/databases/$(database)/documents/groups/$(groupId)).data.memberUids;
      }
    }
  }
}
```

---

## 9. Regras de Mapeamento e Utilitários (`core/data/mapper` e `core/util`)

* `WorkoutEntity.toDomain()` / `Workout.toEntity()` / `Workout.toDto(userDisplayName)` (converte `Long` ↔ `Timestamp` e `Float` ↔ `Double` em `avgIntensity` / `intensitySamples`).
* `UserProfileEntity.toDomain(modalityProgressList)` / `UserProfileDto.toEntity()` / `UserProfileDto.modalityStatsToEntities()`.
* `RankingEntryDto.toCacheEntity(scopeKey, position)` / `CachedRankingEntryEntity.toDomain()`.
* **`PolylineCodec` (`core/util/`):** Codificador/decodificador Google Encoded Polyline (~40 linhas Kotlin) para converter `List<RoutePoint>` ↔ `String` (usado pelo `osmdroid` e pelo fallback Canvas).
* **`DateTimeKeys` (`core/util/`):** Centraliza geração de `monthKey` (`"YYYY-MM"`), `weekKey` (ISO `"YYYY-Www"`), `localDateKey` (`"YYYY-MM-DD"`) e verificação de *streak* efetivo.
