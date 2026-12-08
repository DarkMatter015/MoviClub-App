# Configuração do Firebase e Setup para Desenvolvedores — MoviClub

Este guia descreve tudo o que é necessário configurar no **Firebase Console** (projeto `moviclubapp-d73f0`, plano gratuito **Spark**) para que a autenticação com Google e a sincronização com o Cloud Firestore funcionem em qualquer máquina de desenvolvimento.

---

## 1. Cadastro obrigatório do SHA-1 (e SHA-256) por máquina de build

O login do MoviClub usa **Android Credential Manager + Firebase Auth** com o provedor Google. Por padrão, o Android Studio / Gradle gera uma chave de debug local (`debug.keystore`) diferente em cada computador.

> [!IMPORTANT]
> **Se você for compilar e testar o app em uma nova máquina**, o login com Google **não funcionará** até que o **SHA-1** da sua máquina de build esteja cadastrado no Firebase Console.

### Passo a passo para outro desenvolvedor liberar sua máquina:

1. **Obtenha o SHA-1 (e SHA-256) da sua máquina** executando na raiz do projeto:
   ```powershell
   .\gradlew.bat signingReport
   ```
   *(Ou pelo painel lateral **Gradle → app → Tasks → android → signingReport** no Android Studio).*
   Copie os valores `SHA1` e `SHA-256` da variante `debug` (e `release`, se aplicável).

2. **Cadastre no Firebase Console:**
   * Acesse **Configurações do Projeto (⚙️) → Seus apps → Android (`com.moviclub.app`)**.
   * Clique em **Adicionar impressão digital**.
   * Cole o **SHA-1** (e também o **SHA-256**) e salve.

3. **Atualize o `google-services.json` (quando necessário):**
   * Após adicionar novas impressões digitais no Console, baixe o `google-services.json` atualizado e substitua o arquivo `app/google-services.json`.
   * Confirme que o arquivo possui o `oauth_client` com `"client_type": 3` (Web Client ID), pois o `GoogleAuthClient` utiliza o `default_web_client_id` gerado a partir dele.

---

## 2. Authentication (Login com Google)

1. No Firebase Console, acesse **Build → Authentication → Sign-in method**.
2. Confirme que o provedor **Google** está **Ativado** com um e-mail de suporte selecionado.

---

## 3. Cloud Firestore (Banco, Regras e Índices)

1. Acesse **Build → Firestore Database** e crie o banco `(default)` (região recomendada: `southamerica-east1`) em **Modo de produção**.
2. Não é necessário criar coleções manualmente (`users`, `usernames`, `workouts`, `groups`, etc.).
3. Publique os arquivos versionados na raiz do repositório:
   * **Regras de Segurança:** `firestore.rules`
   * **7 Índices Compostos (tipo *Índice estruturado*, escopo *Coleção*):** `firestore.indexes.json`

   Pelo Firebase CLI:
   ```powershell
   firebase login
   firebase use moviclubapp-d73f0
   firebase deploy --only firestore:rules,firestore:indexes
   ```
   *(Ou manualmente no Console em **Firestore Database → Regras** e **Índices → Composto → Criar índice estruturado**).*
