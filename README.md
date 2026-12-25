# KitFerramentasMobile

Repositório do app **Ferramentas**, um app Android de código aberto.

App Android nativo que reúne 143 ferramentas em 17 grupos: as que usam os sensores, rádios e APIs do próprio celular (bateria, internet, sinais, NFC, localização, medição, movimento, ambiente, som, câmera e aparelho) e as de uso diário (PDF e arquivos, calculadoras, texto, estatística e utilidades). Tudo funciona só com o aparelho, sem acessórios e sem servidor próprio, e sem análise de uso nem rastreadores. A internet só é usada nas ferramentas que precisam dela, e isso aparece na tela de cada uma.

Feito em Kotlin com Jetpack Compose, com o visual do [Open Design](https://github.com/AndrExAgris/OpenDesign), o design system do André. Aparelhos-alvo: Galaxy S20 FE (Android 13) e Galaxy A24 (Android 15+). Ferramentas que pedem hardware que o aparelho não tem aparecem em cinza, com o motivo.

## Quem faz

- **Idealização e design: André** ([@AndrExAgris](https://github.com/AndrExAgris)). O projeto é do André: ele decide o que entra, dá as ideias, define como cada coisa funciona e testa tudo nos aparelhos.
- **Programação: Claude (Claude Code)**, o assistente de programação da Anthropic. O código é escrito pelo Claude a partir das definições e dos testes do André.

Os mesmos créditos aparecem no app, em Mais > Sobre o app > Licenças.

## Código aberto

O Ferramentas é software livre, sob a licença **GNU GPL 3.0** (arquivo [`LICENSE`](LICENSE)). Você pode usar, estudar, modificar e redistribuir o app; versões modificadas que forem distribuídas também precisam ser GPL-3.0 e ter o código aberto.

## Instalar

Pelo [Obtainium](https://github.com/ImranR98/Obtainium): adicione o endereço deste repositório (`https://github.com/AndrExAgris/KitFerramentasMobile`) e ele instala e atualiza a partir das [Releases](../../releases). Ou baixe o `ferramentas-vX.Y.Z.apk` da release mais recente e instale direto.

As notas de cada versão ficam em [`docs/versoes/`](docs/versoes/), com o que mudou e o que ainda está parcial. O que falta conferir e as ideias ficam em [`PENDENCIAS.md`](PENDENCIAS.md).

## Backup

Mais > Backup salva configurações, calibrações, favoritos e dados salvos num arquivo `.zip`, e restaura dele. Os mapas baixados não entram: dá para baixar de novo.

## Compilar

Requisitos: JDK 17 ou mais novo (o Gradle baixa o 17 se faltar) e o Android SDK com a plataforma 37.2.

```bash
./gradlew assembleDebug          # APK em app/build/outputs/apk/debug/
./gradlew installDebug           # instala no celular conectado por USB (depuração USB ligada)
./gradlew testDebugUnitTest      # testes
git tag vX.Y.Z && git push origin vX.Y.Z   # publica uma release assinada (veja CLAUDE.md)
```

## Design system

O visual vem do **Open Design 2.2**, do repositório [AndrExAgris/OpenDesign](https://github.com/AndrExAgris/OpenDesign). O módulo `opendesign/` é uma cópia do módulo Jetpack Compose de lá; a versão e o commit de origem estão em [`opendesign/OPEN-DESIGN.md`](opendesign/OPEN-DESIGN.md). Não edite a cópia: as mudanças são feitas no OpenDesign e trazidas com o instalador dele (`python3 ferramentas/instalar.py android ../KitFerramentasMobile/opendesign`, na raiz do OpenDesign).

## Licenças de terceiros

Fontes Inter, Source Serif 4 e JetBrains Mono sob SIL OFL 1.1; ícones Tabler sob MIT; ZXing, Tesseract, PdfBox-Android, OkHttp e bibliotecas do Jetpack sob Apache 2.0; BouncyCastle sob MIT; dnsjava e MapLibre sob BSD; dados de mapa do Natural Earth (domínio público) e do OpenStreetMap/OpenFreeMap (ODbL); lista de rastreadores do εxodus Privacy (ETIP, AGPL-3.0). Os textos ficam em `app/src/main/assets/licencas/` e na tela Mais > Sobre o app > Licenças.
