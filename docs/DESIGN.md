# Identidade Visual e Design System — MoviClub

O MoviClub adota uma estética **Light Mode única, limpa e suave inspirada no Nike Run Club**: muito espaço em branco para respiração visual, superfícies suaves sem sombras pesadas, tipografia esportiva de alto contraste para leitura em movimento e pontos focais em **Laranja Competição** para guiar ações principais e gamificação.

> **Regra de Ouro Visual:** **85% neutro claro** (`#FAFAFA` / `#FFFFFF`), **10% grafite estrutural** (`#0F172A` / `#475569`) e **5% laranja de energia** (`#F97316`). **Todas as telas do aplicativo — incluindo a Gravação Ativa — seguem o Tema Claro suave.**

---

## 1. Paleta de Cores (Material 3 + Tokens Semânticos)

| Papel no Compose / M3 | Nome | Hex | Uso Recomendado |
| :--- | :--- | :--- | :--- |
| **`background`** | Off-White Clean | `#FAFAFA` | Fundo principal de todas as telas (suave, reduz fadiga visual) |
| **`surface`** | Branco Puro | `#FFFFFF` | Cards de resumo, métricas, timeline, linhas de ranking e barra inferior |
| **`surfaceVariant`** | Cinza Gelo | `#F1F5F9` | Superfícies tonais suaves, trilhas de progresso, campos de busca e chips inativos |
| **`outline`** | Borda Suave | `#E2E8F0` | Bordas sutis de `1.dp` em cards e divisores (substituindo sombras pesadas) |
| **`primary` / `onBackground`** | Grafite Profundo | `#0F172A` | Títulos editoriais, cronômetro gigante, ícones ativos e botões sólidos secundários (ex.: *Pausar*) |
| **`onPrimary`** | Branco Puro | `#FFFFFF` | Texto sobre botões e cards em Grafite |
| **`onSurfaceVariant`** | Ardósia Médio | `#475569` | Legendas, rótulos de sensores, datas, subtítulos e metadados |
| **`secondary`** | Laranja Competição | `#F97316` | CTA principal (*Iniciar Treino*, *Retomar*), streak ativo, polilinha do mapa, barras de progresso e destaque do usuário |
| **`onSecondary`** | Branco Puro | `#FFFFFF` | Texto sobre botões em Laranja Competição (alto contraste em movimento) |
| **`secondaryContainer`** | Pêssego Suave | `#FFF7ED` | Pílula ativa da `NavigationBar`, fundo suave do chip de *streak* e destaque sutil da linha do usuário no ranking |
| **`onSecondaryContainer`** | Laranja Queimado | `#C2410C` | Texto e ícones dentro de `secondaryContainer` |
| **`error`** | Vermelho Ação | `#DC2626` | Botão *"Segurar para Finalizar"*, logout, exclusão de treino não sincronizado e erro de sensor |
| **`MoviClubTheme.colors.success`** | Verde Constância | `#16A34A` | Meta semanal concluída, GPS preciso, status *"Sincronizado"* |
| **`MoviClubTheme.colors.successContainer`** | Menta Suave | `#DCFCE7` | Fundo suave de badges positivos |
| **`MoviClubTheme.colors.warning`** | Âmbar Liga | `#D97706` | Selos de ligas, alertas de modo offline, fila pendente e GPS buscando sinal |
| **`MoviClubTheme.colors.warningContainer`** | Âmbar Suave | `#FEF3C7` | Fundo suave de avisos offline e badges pendentes |

> **Observação de Implementação:** Tokens semânticos (`success`, `successContainer`, `warning`, `warningContainer`) devem ser expostos via `CompositionLocal` em `MoviClubTheme.colors` dentro de `core/designsystem/theme/`.

---

## 2. Tipografia (`core/designsystem/theme/Type.kt`)

* **Inter (UI, Editorial e Navegação):**
  * **Display / Títulos Hero:** Bold / ExtraBold com aperto suave de letras (`letterSpacing = -0.5.sp` a `-1.0.sp`), estilo editorial esportivo limpo.
  * **Títulos de Seção (`titleLarge` / `titleMedium`):** SemiBold (`18.sp`–`20.sp`).
  * **Corpo (`bodyMedium` / `bodyLarge`):** Regular (`14.sp`–`16.sp`), altura de linha generosa (`20.sp`–`24.sp`) para leitura suave.
  * **Rótulos / Eyebrows (`labelMedium` / `labelSmall`):** Medium/SemiBold (`11.sp`–`12.sp`), espaçamento leve (`+0.5.sp`) quando em caixa alta.
* **JetBrains Mono (Telemetria e Gamificação):**
  * Uso exclusivo para cronômetro (`displayLarge` `52.sp`–`56.sp` na gravação ativa), distância, passos, intensidade do acelerômetro, pontuação, XP e posições no ranking (`#1`, `#4`).
  * Sempre aplicar `fontFeatureSettings = "tnum"` (numerais tabulares) para impedir que os dígitos vibrem horizontalmente durante atualizações em tempo real.
* **Entrega das Fontes:** Incluir arquivos `.ttf` em `res/font/` (`inter_regular`, `inter_medium`, `inter_semibold`, `inter_bold`, `jetbrains_mono_medium`, `jetbrains_mono_bold`) para funcionar 100% offline desde a primeira abertura sem depender de download de fontes.

---

## 3. Geometria, Espaçamento e Componentes (`Shape.kt` & `core/designsystem/components/`)

* **Espaçamento Arejado (Estilo NRC):**
  * Margem lateral padrão das telas: `20.dp`.
  * Espaçamento vertical entre seções: `20.dp`–`24.dp`.
  * Padding interno de cards: `18.dp`–`20.dp`.
* **Geometria Flat & Suave (`MoviClubShapes`):**
  * `small = RoundedCornerShape(12.dp)` — campos de texto, badges retangulares, mini-cards de estatísticas.
  * `medium = RoundedCornerShape(16.dp)` — cards padrão (histórico, linhas de ranking, opções de perfil, cards de sensores) com `BorderStroke(1.dp, MaterialTheme.colorScheme.outline)` e `elevation = 0.dp`.
  * `large = RoundedCornerShape(24.dp)` — cards Hero (Home, Perfil), containers de mapa e `ModalBottomSheet`.
  * Botões principais e chips: `CircleShape` (formato pílula), altura mínima **`52.dp`** (`56.dp` nos controles da tela de gravação ativa).
* **Avatares:** Carregados via **Coil Compose** (`AsyncImage`) em recorte `CircleShape` com borda `1.dp` suave; fallback automático para círculo em `secondaryContainer` com iniciais em `onSecondaryContainer` quando `photoUrl == null` ou offline sem cache.
* **Gráficos e Medidores (Zero bibliotecas extras):**
  * **Gauge Circular da Nota do Perfil (0–100):** desenhado em Compose `Canvas` com trilha `#F1F5F9` e arco animado `#F97316` com ponta arredondada (`StrokeCap.Round`).
  * **Monitor ao Vivo do Acelerômetro (60s) e Curva de Intensidade Pós-Treino:** desenhados em Compose `Canvas` com preenchimento suave e grade minimalista.
* **Direção Visual da Tela de Gravação Ativa (Tema Claro Suave):**
  * Fundo limpo `#FAFAFA` (sem tema escuro), garantindo máxima legibilidade sob luz solar ao ar livre.
  * Cronômetro central gigante em `#0F172A` (`JetBrains Mono` `tnum`).
  * Grade 2x2 de métricas em cards brancos `#FFFFFF` com borda `1.dp` `#E2E8F0`.
  * Mapa **OpenStreetMap (OSMDroid)** em container `RoundedCornerShape(20.dp)` com polilinha `#F97316` (`6.dp`) e marcador de posição atual.
  * Botão **"Pausar"** em Grafite `#0F172A` com texto branco; ao pausar, **"Retomar"** em Laranja `#F97316` (texto branco) e **"Segurar para Finalizar"** em Vermelho `#DC2626` com anel/preenchimento progressivo de `1.5s`.
