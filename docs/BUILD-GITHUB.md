# Build no GitHub (fork do Rafa)

Fork pessoal de Photos for Proton, de Akoos, GPL-3.0, cliente não oficial,
sem afiliação com a Proton AG. Crédito e licença mantidos neste repositório.

- applicationId: `dev.rafaelpalvador.photos`
- versão: `2.6.0-rafa.1` (versionCode 289)
- branch de trabalho: `base-akoos`

## Como o APK é gerado

O workflow `.github/workflows/build-release.yml` compila o release arm64
no GitHub Actions e publica o APK como GitHub Release
(`PhotosForProton-Rafa-arm64-release.apk`), instalável direto do
repositório e compatível com Obtainium.

Os binários que o conector não conseguiu subir (ícones, fonte Inter,
`world_detail.bin`, `gradle-wrapper.jar`, logo) são restaurados pelo
próprio workflow a partir do commit upstream fixado `52945cd` de
gitakoos/proton-photos, mesma base GPL-3.0.

Assinatura: se o secret `RELEASE_KEYSTORE_BASE64` existir (com
`RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`),
o APK usa a chave estável do Rafa e atualiza por cima. Sem o secret, o
workflow gera uma chave descartável só para aquela execução: instala,
mas a próxima release exige desinstalar antes de atualizar.

## Único passo manual pendente

O app da Muse no GitHub não tem permissão para criar arquivos em
`.github/workflows/` (403 confirmado). O arquivo `build-release.yml`
precisa ser criado uma vez pela interface web do GitHub, na branch
`base-akoos`. Depois disso, tudo roda sozinho: Actions, aba
"Build release APK", Run workflow, e o APK aparece em Releases.
