# ProtonPhotosClone

Aplicativo de galeria de fotos em Kotlin + Jetpack Compose, inspirado no
Proton Drive Photos. Projeto de estudo pessoal, **sem afiliação com a Proton AG**.

- minSdk 26 · targetSdk 35 · compileSdk 35
- MVVM + Clean Architecture, módulo único `app/`
- Material 3 com identidade Proton centralizada em `ui/theme/`
  (`Color.kt`, `Type.kt`, `Shape.kt`, `Theme.kt`): trocar o design inteiro
  é mexer só nesses arquivos.

## Fase 1: galeria local

1. **Galeria local**: lê fotos e vídeos via `MediaStore`, ordem cronológica
   decrescente, agrupados por dia (Hoje / Ontem / data), grade
   `LazyVerticalGrid` e miniaturas via Coil (cache + quadro de vídeo).
2. **Visualizador**: tela cheia com swipe (`HorizontalPager`),
   pinch-to-zoom e toque duplo nas fotos, vídeo com Media3 (ExoPlayer).
3. **Banco local**: Room, tabela `media_metadata` com `sync_status`
   (`LOCAL_ONLY`, `SYNCED`, `PENDING_UPLOAD`, `CLOUD_ONLY`), SHA-256,
   LinkID da nuvem e pasta (bucket) de cada item.
4. **Permissões**: `READ_MEDIA_IMAGES`/`READ_MEDIA_VIDEO` (Android 13+),
   acesso parcial (Android 14+) e `READ_EXTERNAL_STORAGE` até o Android 12.

## Fase 2: autenticação e criptografia

- Bibliotecas oficiais `me.proton.core` 34.0.0 (auth, crypto, network,
  account, user, key e módulos dagger) via Maven Central, com Hilt.
- Login pelas telas oficiais do Proton Core (`AuthOrchestrator`):
  e-mail, senha, 2FA/TOTP e senha da caixa de entrada quando a conta usa
  dois fatores de senha. Verificação humana (captcha) incluída.
- `User-Agent` próprio e transparente
  (`ProtonPhotosClone/...; cliente nao oficial`), sem fingir ser o
  app oficial do Proton Drive.
- Botão de perfil no topo da galeria: entrar, ver a sessão ativa e sair.
- "Continuar sem conta" mantém o app 100% offline.
- Sessão e chaves persistidas pelo Proton Core (banco cifrado);
  referências nossas (volume/share) cifradas com Android Keystore
  AES-256-GCM em `SecureStore`.

## Fase 3: volume de Fotos do Proton Drive

- Retrofit via `ApiProvider` do Proton Core, que injeta os headers de
  autenticação da sessão ativa. Endpoints `drive/photos/*`, `drive/v2/*`
  e `drive/volumes/{id}/photos`.
- `DriveCryptoHelper` com o OpenPGP do Proton Core: descriptografa a
  chave da share, a chave do link raiz (`rootLinkKeyBytes`), nomes,
  metadados XAttr (EXIF/data/dimensões) e miniaturas.
- Galeria unificada: fotos locais e só da nuvem na mesma grade
  cronológica, com selo discreto (local sem selo, sincronizada,
  enviando, só nuvem).
- Foto só da nuvem abre sob demanda: baixa os blocos, descriptografa
  e guarda em cache privado em disco.

## Fase 4: backup automático

- `PhotoBackupWorker` (WorkManager) compara o `MediaStore` com o diário
  local no Room e evita duplicados pelo hash SHA-256 do conteúdo.
- Upload em blocos cifrados de 4 MiB com chave de sessão OpenPGP,
  miniatura cifrada junto, confirmação da revisão assinada.
- Tela de Configurações: ativar/desativar backup, só Wi-Fi, só
  carregando e seleção de pastas (Câmera, Screenshots, WhatsApp...).
- Barra de progresso discreta no topo da galeria durante uploads,
  mais notificação de progresso do worker.

## Arquitetura

```
app/src/main/java/dev/rafaelpalvador/protonphotosclone/
├── MainActivity.kt                  # entrada, AuthOrchestrator, navegação
├── ProtonPhotosApplication.kt       # Hilt, WorkManager, Coil
├── di/                              # AppContainer + CoreModule (Proton Core)
├── domain/                          # MediaItem, MediaGroup, SyncStatus, use cases
├── data/
│   ├── mediastore/                  # leitura do MediaStore
│   ├── local/                       # Room
│   ├── auth/                        # ApiClient com User-Agent transparente
│   ├── crypto/                      # DriveCryptoHelper (OpenPGP)
│   ├── drive/                       # DriveApi (Retrofit), repositório, upload
│   ├── settings/                    # preferências de backup + cofre Keystore
│   └── repository/                  # MediaRepositoryImpl
├── worker/                          # PhotoBackupWorker
└── ui/
    ├── theme/                       # identidade visual centralizada
    ├── gallery/                     # grade unificada local + nuvem
    ├── viewer/                      # zoom + ExoPlayer + download sob demanda
    ├── auth/                        # perfil/sessão
    ├── settings/                    # configurações de backup
    └── permissions/                 # regras por versão + tela de permissão
```

## Como compilar

Requer JDK 17+ e Android SDK com a plataforma 35.

```bash
./gradlew :app:assembleDebug
# APK em app/build/outputs/apk/debug/app-debug.apk
```

## Avisos honestos

- A API do Drive/Fotos não é uma API pública estável para terceiros:
  endpoints e formatos podem mudar sem aviso.
- Login, listagem da nuvem e upload só podem ser validados de verdade
  com uma conta Proton real, no aparelho. Sem conta, tudo que é local
  funciona offline.
- As bibliotecas do Proton Core são GPL-3.0; distribuir este app
  implica respeitar essa licença.
