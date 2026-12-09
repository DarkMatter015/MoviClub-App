# MoviClub

**MoviClub** é um aplicativo Android nativo de atividade física gamificada, escrito em **Kotlin** com **Jetpack Compose**. Ele transforma caminhadas, corridas e treinos de academia em **pontos, níveis, sequências (streaks), ligas e rankings mensais**, com uma camada social de feed, reações e chat em tempo real com amigos.

O app segue o modelo **offline-first**: todo treino é gravado localmente e sincronizado com o Firebase quando há conexão.

> [!NOTE]
> Projeto acadêmico desenvolvido em equipe. Versão atual: **v1.0.2** (`versionCode 3`).

---

## Sumário

- [Funcionalidades](#funcionalidades)
- [Gamificação e regras de pontuação](#gamificação-e-regras-de-pontuação)
- [Arquitetura](#arquitetura)
- [Estrutura de pastas](#estrutura-de-pastas)
- [Stack técnica](#stack-técnica)
- [Fluxo offline-first e sincronização](#fluxo-offline-first-e-sincronização)
- [Notificações](#notificações)
- [Instalação do APK](#instalação-do-apk)
- [Como compilar](#como-compilar)
- [Testes](#testes)
- [Documentação complementar](#documentação-complementar)
- [Equipe](#equipe)

---

## Funcionalidades

### Autenticação e onboarding
- Login com **Google** via Android Credential Manager + Firebase Authentication.
- Onboarding com nome de exibição, `@username` único e metas semanais (treinos ou pontos).

### Home
- Card de início de treino com mensagem dinâmica baseada no progresso da semana, streak e liga.
- Progresso da meta semanal, status no ranking, último treino e amigos ativos.
- Banner de treino em andamento para voltar rapidamente à gravação.

### Gravação de treinos
Três modalidades, cada uma com métricas próprias na tela de gravação, no resumo e no detalhe:

| Modalidade | Métricas principais | Sensores |
| --- | --- | --- |
| **Caminhada** | Tempo, distância, passos, ritmo, calorias | GPS + contador de passos |
| **Corrida** | Tempo, distância, pace médio, calorias | GPS + contador de passos |
| **Academia** | Tempo, séries concluídas, volume total (kg), calorias | — |

- **Mapa interativo** (OpenStreetMap/OSMDroid) com a rota percorrida, gestos de pinça, arraste e zoom.
- Pausar/retomar com cronômetro de tempo ativo preciso.
- Gravação em **segundo plano** por meio de um Foreground Service, com checkpoints periódicos no Room para não perder dados.
- **Notificação ao vivo** com cronômetro em tempo real e botões *Pausar/Retomar* e *Abrir*, compatível com **Live Updates do Android 16** (chip na barra de status e Now Bar da Samsung).
- Filtro de GPS por precisão, deslocamento mínimo e velocidade máxima para descartar leituras ruins.
- Contador de passos por sensor de hardware, com fallback por detecção de picos.

### Fichas de academia (estilo Hevy)
- Catálogo embarcado com **873 exercícios em português** (baseado no [free-exercise-db](https://github.com/yuhonas/free-exercise-db)), com busca e filtros por músculo e equipamento.
- Criar, editar e excluir fichas, definindo séries, repetições e carga de cada exercício.
- Durante o treino, os exercícios aparecem em cards expansíveis para registrar peso e repetições de cada série, com botão para adicionar séries.
- Ao finalizar, **as cargas e repetições usadas ficam salvas na ficha**, e o próximo treino já mostra o que foi feito da última vez.

### Social
- **Feed** com cards de treino que mostram métricas da modalidade (distância, pace, volume levantado, calorias etc.), badges de conquista e foto opcional (comprimida antes do envio).
- **Reações estilo WhatsApp**: toque longo abre um popup com 8 emojis, e as reações ficam agrupadas num selo compacto no canto do card.
- **Chat em tempo real** entre amigos, só com texto, para economizar a cota gratuita do Firebase, e com reações por mensagem.
- **Amigos**: busca por `@username`, pedidos de amizade e lista de amigos.
- **Grupos** públicos ou privados (entrada por código) com ranking interno.
- **Rankings mensais** com pódio, progresso de liga e histórico dos meses anteriores.

### Perfil e configurações
- Perfil com nível, XP, liga e **Profile Score** (0–100, calculado sobre os últimos 30 dias).
- Edição de perfil, preferências de treino e metas semanais.
- **Tema claro, escuro ou do sistema**, com paleta própria para o modo noturno, incluindo ícone e logo adaptados.
- Lembretes de streak com horário configurável.
- Diagnóstico de sensores, fila de sincronização e atalho para ativar notificações ao vivo.

### Experiência
- **Material 3** com transições de navegação (Fade Through, Shared Axis X/Y) e **predictive back**.
- Edge-to-edge, layout ajustado ao teclado no chat e design system próprio, com superfícies planas, bordas finas e números tabulares para telemetria.

---

## Gamificação e regras de pontuação

Todas as constantes ficam centralizadas em [`GameRules.kt`](app/src/main/java/com/moviclub/app/core/domain/GameRules.kt).

**Pontos por treino** ([`PointsCalculator.kt`](app/src/main/java/com/moviclub/app/core/domain/calculator/PointsCalculator.kt)):

```text
pontos = (minutosAtivos × 10 + km × 25 + intensidade × 5 + bônusAcademia) × multiplicador
```

| Modalidade | Multiplicador | Observação |
| --- | --- | --- |
| Caminhada | 1,0× | distância pontuada via GPS |
| Academia | 1,3× | bônus por séries concluídas (até 35) e volume levantado |
| Corrida | 1,6× | distância pontuada via GPS |

- Treinos com menos de **5 minutos** ativos não pontuam.
- **Meta semanal** cumprida rende **+100 pontos** de bônus.
- **Nível**: a cada 500 XP.
- **Calorias**: estimativa por equivalente metabólico (MET) conforme a modalidade e a intensidade.
- **Streak**: dias consecutivos com treino, com lembrete diário opcional.

**Ligas mensais** (pela pontuação acumulada no mês):

| Liga | Pontos |
| --- | --- |
| 🥉 Bronze | 0 – 499 |
| 🥈 Prata | 500 – 1.499 |
| 🥇 Ouro | 1.500 – 2.999 |
| 💎 Diamante | 3.000+ |

Os rankings usam a chave de mês `YYYY-MM`. Cada novo mês começa em uma coleção nova, sem precisar de job de reset no servidor.

---

## Arquitetura

O app segue a arquitetura em camadas recomendada pelo Google (**UI → Domínio → Dados**), com **MVVM** e **fluxo de dados unidirecional (UDF)**.

```mermaid
flowchart TD
    subgraph UI["Camada de UI (Jetpack Compose)"]
        V["*View (stateless)"] -->|Ações| VM["*ViewModel"]
        VM -->|"StateFlow&lt;UiState&gt;"| V
    end

    subgraph Domain["Camada de Domínio"]
        C["Calculadoras<br/>Pontos, Calorias, Nível, Streak, Liga"]
        M["Modelos de domínio"]
    end

    subgraph Data["Camada de Dados"]
        R["Repositórios"]
        Room[("Room (fonte da verdade local)")]
        DS[("DataStore (preferências)")]
        FS[("Cloud Firestore")]
        Auth["Firebase Auth"]
    end

    subgraph HW["Hardware e Background"]
        SVC["WorkoutTrackingService<br/>(Foreground Service)"]
        SNS["GPS · Contador de passos"]
        WM["WorkManager<br/>sync · lembretes · notificações"]
    end

    VM --> R
    VM --> C
    R --> Room
    R --> DS
    R --> FS
    R --> Auth
    SVC --> SNS
    SVC --> Room
    WM --> R
```

**Princípios adotados**:
- **Views stateless**: os composables `*View` só recebem estado e emitem ações, e todos têm `@Preview` sem depender de ViewModel.
- **Contratos por tela**: cada feature tem um `*Contract.kt` com `UiState` e ações.
- **Injeção de dependência com Hilt**: módulos de banco, Firebase, hardware e repositórios em `core/di`.
- **Room como fonte da verdade**: a UI observa `Flow`s do banco local, e o Firestore é sincronizado em segundo plano.
- **Design system centralizado**: cores e tipografia só em `core/theme`, e componentes reutilizáveis em `core/designsystem/components`.

As regras completas estão em [CODE_RULES_GUIDELINE.md](docs/CODE_RULES_GUIDELINE.md).

---

## Estrutura de pastas

```text
app/src/main/java/com/moviclub/app/
├── core/
│   ├── data/
│   │   ├── local/          # Room (entities, DAOs, banco v5) e DataStore
│   │   ├── mapper/         # Conversões Entity ⇄ Domínio ⇄ DTO
│   │   ├── remote/         # GoogleAuthClient e DTOs do Firestore
│   │   └── repository/     # Auth, User, Workout, Feed, Chat, Social, Catálogo de exercícios
│   ├── designsystem/       # Componentes compartilhados (logo, avatar, mapa OSM, reações…)
│   ├── di/                 # Módulos Hilt
│   ├── domain/
│   │   ├── calculator/     # Pontos, calorias, nível, streak, profile score, gamificação
│   │   └── model/          # Modelos de domínio (Workout, Modality, League, Gym…)
│   ├── hardware/
│   │   ├── sensor/         # LocationTracker, StepCounterTracker
│   │   └── service/        # WorkoutTrackingService (Foreground Service + notificação ao vivo)
│   ├── sync/               # Workers, monitor de rede e notificações locais
│   ├── theme/              # Paletas clara/escura e tipografia
│   └── util/               # Datas, polyline, compressão de foto, dispatchers
├── features/
│   ├── auth/               # Splash, login e onboarding
│   ├── home/               # Dashboard
│   ├── training/           # Escolha de modalidade e fichas
│   ├── workout/            # Gravação ativa, resumo, detalhe e editor de fichas
│   ├── social/             # Feed, rankings, grupos, amigos, chat e criação de post
│   └── profile/            # Perfil, edição, preferências, sensores, sync e sobre
├── navigation/             # NavHost com transições Material 3
├── MainActivity.kt
└── MoviClubApplication.kt
```

---

## Stack técnica

| Área | Tecnologias |
| --- | --- |
| Linguagem | Kotlin 2.2 |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Arquitetura | MVVM, UDF, Coroutines + Flow |
| DI | Hilt (incluindo Hilt Work) |
| Persistência local | Room, DataStore Preferences |
| Background | Foreground Service, WorkManager |
| Backend | Firebase Authentication, Cloud Firestore (plano Spark) |
| Login | Credential Manager + Google Identity |
| Localização e mapas | Fused Location Provider, OSMDroid (OpenStreetMap) |
| Imagens | Coil 3 |
| Build | Gradle Kotlin DSL, Version Catalog, KSP, R8 (minify + shrink resources) |
| Testes | JUnit 4, kotlinx-coroutines-test |

| Configuração | Valor |
| --- | --- |
| Application ID | `com.moviclub.app` |
| minSdk | 29 (Android 10) |
| targetSdk | 36 |
| compileSdk | 37 |
| JDK | 11+ |

---

## Fluxo offline-first e sincronização

1. Durante o treino, o `WorkoutTrackingService` mantém a sessão viva em segundo plano e grava checkpoints no **Room**.
2. Ao finalizar, o treino é salvo localmente com status de sincronização pendente.
3. O `SyncWorkoutWorker` (WorkManager, com restrição de rede) envia o treino ao **Firestore** de forma idempotente e atualiza estatísticas, ranking mensal e feed.
4. Feed, rankings, grupos, amigos e chat ficam em **cache no Room**, então o app abre e exibe dados mesmo sem internet.
5. A tela **Fila de sincronização** no perfil mostra o que ainda está pendente.

As regras de segurança e os índices do Firestore estão em [`firestore.rules`](firestore.rules) e [`firestore.indexes.json`](firestore.indexes.json).

---

## Notificações

Todas funcionam no **plano gratuito** do Firebase, sem Cloud Functions nem FCM no servidor:

- **Treino ao vivo**: notificação persistente promovida (Live Update no Android 16+).
- **Social**: novas mensagens de chat, reações nos seus posts e pedidos de amizade, por listener em tempo real com o app aberto e por um worker periódico (≈15 min) em segundo plano. Tocar na notificação abre a tela correspondente.
- **Lembretes**: aviso de streak no horário escolhido e alerta de fechamento do mês.

---

## Instalação do APK

1. Baixe o `app-release.apk` na página de [Releases](https://github.com/DarkMatter015/MoviClub-App/releases).
2. No celular, permita a instalação de fontes desconhecidas para o navegador ou gerenciador de arquivos.
3. Instale e entre com sua conta Google.
4. Aceite as permissões de **localização**, **atividade física** e **notificações** para ter gravação completa e notificações ao vivo.

> [!TIP]
> O APK de release é assinado com a chave oficial do projeto, que já está cadastrada no Firebase. Por isso o login com Google funciona em qualquer aparelho, sem cadastrar SHA-1 por usuário.

---

## Como compilar

### Pré-requisitos
- Android Studio (versão recente) com Android SDK 37.
- JDK 11 ou superior (o JBR do Android Studio funciona).
- O `app/google-services.json` do projeto Firebase `moviclubapp-d73f0` já vem no repositório.

### Build de debug

```bash
./gradlew assembleDebug        # macOS / Linux
.\gradlew.bat assembleDebug    # Windows
```

> [!IMPORTANT]
> No build de **debug**, cada máquina usa uma `debug.keystore` diferente. Para o login com Google funcionar, cadastre o SHA-1 da sua máquina no Firebase Console, conforme o [FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md).

### Build de release (assinado)

Crie um arquivo `keystore.properties` na raiz do projeto (ele está no `.gitignore` e **nunca deve ser commitado**):

```properties
storeFile=/caminho/para/moviclub-release.jks
storePassword=********
keyAlias=********
keyPassword=********
```

Depois execute:

```bash
./gradlew assembleRelease
```

O APK será gerado em `app/build/outputs/apk/release/app-release.apk`. Sem o `keystore.properties`, o build de release é gerado sem assinatura.

---

## Testes

```bash
./gradlew testDebugUnitTest    # testes unitários
./gradlew check                # testes + verificações
```

Os testes unitários cobrem as regras de domínio (pontuação, calorias, nível, streak, profile score, gamificação social, atualização de fichas de academia e codec de polyline) e os ViewModels de autenticação, social, perfil, sensores e fila de sincronização.

---

## Documentação complementar

- [Regras de arquitetura e código](docs/CODE_RULES_GUIDELINE.md)
- [Design system](docs/DESIGN.md)
- [Requisitos funcionais e técnicos](docs/REQUIREMENTS.md)
- [Especificação de telas](docs/SCREENS.md)
- [Banco de dados e modelo de domínio](docs/DATABASE.md)
- [Configuração do Firebase e SHA-1](docs/FIREBASE_SETUP.md)

### Como contribuir
1. Crie uma branch a partir da `main` (`nome/feat/descricao`).
2. Siga os padrões do [CODE_RULES_GUIDELINE.md](docs/CODE_RULES_GUIDELINE.md) e do [DESIGN.md](docs/DESIGN.md).
3. Mantenha as Views stateless, com `@Preview`.
4. Adicione ou atualize testes para regras de negócio.
5. Rode `./gradlew check` antes de abrir o pull request.

---

## Equipe

- Valber Sales Junior
- Lucas Camargo
- Allan Vitor Piran Lemes
- Arthur C.
