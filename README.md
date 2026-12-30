# Trilha — Cliente Android Nativo para DIO.me (Kotlin + Jetpack Compose + Material 3)

Aplicativo Android **100% nativo**, moderno e **open-source** criado pela comunidade em **Kotlin + Jetpack Compose + Material 3** (Android 8.0+ / `minSdk 26`, `targetSdk 35`) para estudar na plataforma [DIO.me](https://web.dio.me) com uma experiência mobile fluida, escura e focada em produtividade.

- **Repositório oficial:** [https://github.com/Yun-Ge-creator/trilha-android](https://github.com/Yun-Ge-creator/trilha-android)

> **Aviso Legal:** O **Trilha** é um cliente **open-source e não oficial** desenvolvido de forma independente pela comunidade. Não possui vínculo, patrocínio ou endosso oficial da DIO (Digital Innovation One).

## Privacidade e Segurança

- **Login direto na DIO:** a autenticação acontece exclusivamente na página oficial `https://web.dio.me` dentro de uma WebView isolada com User-Agent limpo (sem `; wv`, permitindo OAuth Google/GitHub). Nenhuma senha é lida ou enviada para servidores de terceiros.
- **Armazenamento criptografado:** cookies de sessão e eventuais tokens JWT/Bearer ficam salvos apenas no dispositivo via `EncryptedSharedPreferences`.
- **Offline-first para anotações:** suas anotações pessoais ficam em banco local **Room / SQLite**, com exportação em **Markdown** em um toque.
- **Zero telemetria, zero anúncios e zero segredos no código.**

## Arquitetura (Clean Architecture + MVVM sem Endpoints Alucinados)

Como a DIO.me não disponibiliza uma documentação pública oficial de API, o app separa completamente a UI da origem de dados através da interface `DioRepository` com **duas implementações alternáveis em Perfil & Ajustes**:

1. **`MockDioRepository` (Modo Demo):** trilhas realistas (*Formação Linux Fundamentals*, *Formação Agentes de IA & LLMs*, *Formação Android com Kotlin & Jetpack Compose*) com vídeos públicos reais do YouTube para validar 100% da UI, navegação, anotações e player imediatamente.
2. **`RemoteDioRepository` + `SessionBridge` (Modo Real):**
   - **Login Oficial (`AuthLoginScreen`):** captura cookies de sessão (`CookieManager`) e tokens JWT presentes em `localStorage`/cabeçalhos `Authorization`, salvando-os com criptografia local.
   - **Diagnóstico / Inspetor de API (`ApiInspectorScreen`):** acessível em *Perfil & Ajustes*, abre a página autenticada com hooks JS em `window.fetch` e `XMLHttpRequest`, listando URLs reais e payloads JSON retornados pela DIO com botões **"Copiar JSON"** e **"Usar Endpoint"** para mapear endpoints reais sem adivinhação.
   - **Fallback Inteligente (`HeadlessDomScraper`):** extrai títulos de módulos, aulas e IDs de `<iframe>` do YouTube diretamente do DOM autenticado caso um endpoint REST mude ou ainda não esteja mapeado.

## Endpoints Reais Mapeados pela Comunidade (`sms.dio.me`)

Graças aos testes da comunidade com o Inspetor de API integrado, os 3 principais endpoints de leitura já estão mapeados no Retrofit (`DioApiService.kt`) sem nenhum dado pessoal fixo no código:

1. **Cursos em andamento do usuário:**
   `GET https://sms.dio.me/api/users/{userId}/unfinished-courses/`
   *(o `{userId}` é capturado automaticamente da sessão autenticada de cada usuário e salvo com criptografia local)*
2. **Módulos de uma formação/trilha:**
   `GET https://sms.dio.me/api/tracks/{slug}/modules/`
3. **Conteúdos e vídeos de uma aula (YouTube + MP4 direto em `hermes.dio.me` + PDF):**
   `GET https://sms.dio.me/api/lessons/{lessonId}/contents/`

## Experiência Mobile Nativa

- **Dark Mode Material 3** (`#0D0F14` fundo, `#161A23` cards, `#E4105D` magenta e `#7B61FF` roxo).
- **Bottom Navigation Bar com 4 abas:**
  1. **Início:** saudação, card destaque *Continuar assistindo* com barra de progresso e atalhos das trilhas recentes.
  2. **Cursos / Trilhas:** busca instantânea + filtros (*Todas*, *Em andamento*, *Concluídos*, *Favoritos*).
  3. **Anotações:** central de todas as notas salvas no Room/SQLite com exportação em **Markdown**.
  4. **Perfil / Ajustes:** status da sessão, alternador *Modo Demo vs. Modo Real*, velocidade e qualidade do player, limpeza de cache, **Inspetor de API** e tela **Sobre**.
- **Tela da Aula:**
  - Player nativo integrado com `com.pierfrancescosoffritti.androidyoutubeplayer:core` (tela cheia com rotação automática, velocidade `1x / 1.25x / 1.5x / 2x` e `FLAG_KEEP_SCREEN_ON` ativo) **+ player MP4 nativo direto** (`DirectMp4PlayerSection`) com alternador de fonte.
  - Atalho **"Abrir no App do YouTube"** (via `Intent ACTION_VIEW` preservando o segundo atual para Picture-in-Picture).
  - Controles grandes: **Aula Anterior**, **Marcar Concluída** e **Próxima Aula**.
  - Abas inferiores: **Aulas**, **Materiais** e **Anotações** (auto-save no Room vinculado ao ID da aula).

## Stack Técnica

- Kotlin 2.0 + Jetpack Compose (BOM) + Material 3 + Navigation Compose
- Room (KSP) + DataStore Preferences + Jetpack Security (`EncryptedSharedPreferences`)
- OkHttp3 + Retrofit + Kotlinx Serialization + Coroutines/Flow
- Coil Compose + Android YouTube Player (`core:13.1.0`)

## Como Compilar e Contribuir

### Pré-requisitos
- Android Studio Ladybug+ (ou JDK 17+ e Android SDK API 35)
- Dispositivo/Emulador Android 8.0 (API 26) ou superior

### Comandos Gradle
```bash
# Clonar o repositório
git clone https://github.com/Yun-Ge-creator/trilha-android.git
cd trilha-android

# Rodar testes unitários e compilar o APK de debug
./gradlew testDebugUnitTest assembleDebug
```
O APK gerado ficará em `app/build/outputs/apk/debug/app-debug.apk`.

### Contribuindo
1. Faça um fork do projeto e crie uma branch (`git checkout -b feat/minha-melhoria`).
2. Garanta que `./gradlew testDebugUnitTest assembleDebug` passa sem erros nem warnings.
3. Abra um Pull Request descrevendo sua melhoria.

## Licença
Distribuído sob a licença **MIT**. Veja [LICENSE](LICENSE) para mais detalhes.
