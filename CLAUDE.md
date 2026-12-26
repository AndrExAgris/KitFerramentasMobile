# KitFerramentasMobile

Repositório `AndrExAgris/KitFerramentasMobile`, pasta local `~/Projetos/KitFerramentasMobile` (antes `ProjetoFerramentas`/`ProjetoFerramenta`). O app se chama **Ferramentas** (`io.github.andrexagris.ferramentas`).

App Android nativo (Kotlin + Jetpack Compose) com 143 ferramentas: as que usam sensores, rádios e APIs do celular, calculadoras, texto e, desde a v0.13.0, PDF e arquivos. O catálogo (`catalogo/Catalogo.kt`) e os testes dele são a referência do que existe.

## Antes de qualquer tarefa: versão do Open Design

O projeto usa o Open Design ([AndrExAgris/OpenDesign](https://github.com/AndrExAgris/OpenDesign), clone em `../OpenDesign`) na versão gravada em `OPEN-DESIGN-VERSAO`, na raiz (hoje `2.2.0`). Regra permanente, no início de **qualquer** tarefa neste projeto, antes do que foi pedido:

1. Atualize o clone (`git -C ../OpenDesign pull --ff-only`, se houver rede) e compare `OPEN-DESIGN-VERSAO` com `../OpenDesign/VERSION` (versionamento semântico).
2. Se a do projeto for mais antiga, leia o `../OpenDesign/CHANGELOG.md` de todas as versões depois dela e atualize:
   - reinstale a cópia, na raiz do OpenDesign: `python3 ferramentas/instalar.py android ../KitFerramentasMobile/opendesign`
   - faça o que a seção "Nos projetos" de cada versão pede, da mais antiga para a mais nova;
   - confira: `./gradlew assembleDebug testDebugUnitTest lintDebug`;
   - grave a versão nova em `OPEN-DESIGN-VERSAO`.
3. Só depois siga com a tarefa pedida, e conte na resposta que o Open Design foi atualizado (de qual para qual versão).

## Regras gerais

- **Aparelhos-alvo:** Galaxy S20 FE (Android 13, `minSdk` 33) e Galaxy A24 (Android 15+). Os dois têm que funcionar. APIs do Android 14+ atrás de checagem de versão.
- **Ferramentas para aparelhos futuros** (barômetro, sensor de profundidade) entram no catálogo e aparecem em cinza com o motivo. Trena AR, scanner 3D, UWB e infravermelho saíram na v0.11.0 (nenhum dos aparelhos tem o hardware e não há como testar).
- **Navegação:** uma Activity, Navigation Compose. Barra inferior com Favoritos, Ferramentas (a grade dos grupos, rota `inicio`) e Mais (Configurações: Aparência primeiro, depois as opções do app, Sobre no fim). Desde a v0.8.0 a aba Buscar saiu da barra e abre pelo campo da tela Ferramentas. Caminho: Início → grupo → lista por seção → ferramenta, com Voltar funcionando em cada passo.
- **Dados:** DataStore para preferências, Room para históricos, exportação em CSV.
- **Segundo plano:** foreground service para medições longas, WorkManager para tarefas periódicas (mínimo 15 min).
- **Concorrência:** coroutines e Flow; cada sensor exposto como `Flow`.
- **Rede:** sem análise de uso nem rastreadores. Internet só nas ferramentas que precisam (`usaInternet = true` no catálogo), e isso aparece na tela da ferramenta.
- **Interface em português do Brasil. Licença GPL-3.0.**
- **Distribuição:** APK assinado nas Releases do GitHub, instalado e atualizado pelo Obtainium (ver Releases).

## Estrutura

```
app/src/main/kotlin/io/github/andrexagris/ferramentas/
  MainActivity.kt              enableEdgeToEdge + OpenDesignTema; teclas físicas para as ferramentas
  FerramentasApp.kt            canais de notificação, lanterna, agenda a tarefa periódica se preciso
  catalogo/                    Modelo (Grupo, Ferramenta, Requisito, Permissao), Catalogo (143), Disponibilidade (inclui checagens dinâmicas: corrente, ciclos, chip, L5, ADB)
  base/                        infraestrutura comum das ferramentas:
    Sensores.kt                  fluxoSensor/rememberSensor (sensores como Flow), Serie (com instante de cada ponto), MinMax, orientação
    Permissoes.kt                PortaPermissoes (explica antes de pedir), rememberComPermissao (opcionais)
    Audio.kt                     fluxoMicrofone (tenta de novo se o microfone estiver ocupado: microfoneOcupado + FtAvisoMicrofone), FFT, ponderação A, YIN (nota), SaidaAudio (geração), Sons.bipe (uma faixa em fluxo)
    Wifi.kt                      rememberEstadoWifi (conexão pelo ConnectivityManager), portaWifi, aviso de localização desligada
    Gps.kt                       rememberGps (satélites, tempo de busca, posição aproximada pela rede), FtEstadoGps, temChip
    Probabilidade.kt             Distribuicao, ExpressaoDados (2d6, 4d6kh3), Binomial, Hipergeometrica (código puro, testado)
    Mapa.kt, MapaOffline.kt      mapa: Paises (país pelo contorno, offline), busca no Nominatim, blocos por região, RegioesMapa (MapLibre offline)
    Camera.kt                    VistaCamera (CameraX: preview, análise, captura, Camera2 manual)
    Nfc.kt                       LeitorNfc (modo leitor enquanto a tela está aberta), hex
    arquivos/                    Arquivos (copiar, salvar, Recebidos pelo Compartilhar), Pdf (PdfBox), PdfCompacto (reduzir), PaginasPdf (miniaturas, PdfRenderer), Imagens, Ocr
    Bateria.kt, Rede.kt, UsoDados.kt, Lanterna.kt, Codigos.kt (ZXing), Teclas.kt, Notificacoes.kt, Util.kt (CSV, compartilhar, formatos)
  logica/                      código puro e testado (LogicaTest): Calculadora, Financas (juros, IR, IOF), Datas (feriados), Contas (estatística, formas, IMC, exercício, cozinha), Churrasco, Textos (cifras, Morse), Afinacao (notas e instrumentos), Paginas (intervalos, livreto, numeração), ExtrairDados, DadosImagem, Numeros, Equacoes
  dados/Banco.kt               Room: Amostra (série temporal genérica; v1..v4 anuláveis, null = sem valor), ItemSalvo (listas salvas) e as listas de tarefas; versão 3 (MIGRACAO_1_2, MIGRACAO_2_3)
  dados/Tarefas.kt, Backup.kt  listas de tarefas (DAO); backup e restauração num .zip
  dados/PreferenciasApp.kt     DataStore: favoritos, recentes, filtro e ajustes por ferramenta (rememberAjusteFloat/Texto/Bool; rememberTextoSalvo para campos de texto)
  servicos/                    ServicoMedicao (standby, trajeto, log celular, teste de saúde), ServicoVelocidade, ServicoVpnDns,
                               Coleta.kt (MotorGps/MotorBateria/MotorWifi contados por dono, ServicoColeta), TesteSaude.kt,
                               TrabalhoPeriodico (WorkManager, 15 min; registrarBateria), Blocos (painel rápido), AtividadeGatilho (NFC),
                               ServicoSeletorCor (marcador sobre outros apps + MediaProjection), Timer.kt (TimerSistema: alarme do sistema + ReceptorTimer)
  widgets/                     Glance: bateria e lanterna
  ui/App.kt                    NavHost: um grafo por aba
  ui/ferramentas/Registro.kt   id do catálogo → tela (TelaDeFerramenta); um mapa por grupo
  ui/ferramentas/Kit.kt        FtColuna, FtPainel, FtInfos, FtCampo, FtBotaoMedir, FtDeslizante, FtBarra, FtAvisoVolume, FtResultado (toque copia),
                               FtComoCalcula (folha "Como é a conta"), FtLinhaMarcar, FtTituloSecao, LocalToasts
  ui/componentes/Cartoes.kt    corGrupo, FtCartaoGrade, FtGrade2, FtAtalho (a grade de cartões de Início, grupos e favoritos)
  ui/componentes/Arrastar.kt   FtGradeArrastavel (segurar e arrastar para mudar a ordem)
  ui/ferramentas/Graficos.kt   FtGraficoAoVivo, FtGraficoHistorico, FtGraficoBarras, GraficoBase (eixos, unidades, tempo)
  ui/ferramentas/<grupo>/      as telas das ferramentas de cada grupo
  ui/telas/                    Início, Grupo, Favoritos, Buscar, Ferramenta, Licenças
app/src/main/assets/           licencas/ (textos exibidos no app), tessdata/por.traineddata (OCR), mapa/paises.geojson (Natural Earth)
opendesign/                    cópia do módulo Compose do Open Design 2.2 (origem em opendesign/OPEN-DESIGN.md; não editar)
ferramentas/gerar_icones.py    gera ui/FtIcones.kt
ferramentas/simplificar_mapa.py gera assets/mapa/paises.geojson a partir do Natural Earth
ferramentas/criar_chave.sh     cria a chave de assinatura e os segredos do GitHub (uma vez)
docs/versoes/vX.Y.Z.md         notas de cada release
```

## Como adicionar ou mudar uma ferramenta

1. Entrada em `Catalogo.kt` (id, grupo, seção, ícone, requisitos, permissões, `internet`). Os requisitos decidem o cinza; as permissões aparecem nos detalhes e formam a porta de permissões.
2. Tela em `ui/ferramentas/<grupo>/<Grupo>.kt` e uma linha no mapa `telas<Grupo>()`: `"id" com { Tela() }`. A `TelaFerramenta` já põe barra superior, detalhes, favorito, toasts (`LocalToasts`) e a porta de permissões. Use `"id".com(lista) { … }` para escolher outra porta (ex.: `emptyList()` quando a permissão é opcional e a tela pede com `rememberComPermissao`).
3. Permissão nova: declarar no `AndroidManifest.xml` e em `Permissao` (com `motivoPadrao`). Nada é pedido na abertura do app.
4. Sensores como `Flow` (`fluxoSensor`); histórico em `Amostra` (série nova em `Series`); listas salvas em `ItemSalvo` (tipo novo em `Tipos`); tarefa com o app fechado em `TrabalhoPeriodico` (chave em `ChavesPeriodicas`); medição longa em `ServicoMedicao` (nova `TarefaMedicao`).
5. Os testes conferem que toda ferramenta do catálogo tem tela e a contagem por grupo (`CatalogoTest`). Ferramenta que sai vai para `removidasNaoVoltam`.

## Teste

- `./gradlew assembleDebug testDebugUnitTest lintDebug` (o mesmo do CI).
- No build de debug, `adb shell am start -n io.github.andrexagris.ferramentas.debug/io.github.andrexagris.ferramentas.MainActivity --es ferramenta <id>` abre uma ferramenta direto. Dá para percorrer todas assim (conceda permissões com `pm grant` e `appops set`; use `</dev/null` nos `adb` dentro de laços).
- v0.1.0 testada em emulador Android 13 e Android 15 (as 128 telas sem travar; serviços, VPN, áudio, OCR, exportação e teclas de volume exercitados). A v0.2.0 não rodou em emulador; a v0.3.0 abriu as 132 no emulador Android 15 sem travar.

## Releases (Obtainium)

- O Obtainium acompanha as Releases do GitHub. Para publicar: escreva `docs/versoes/vX.Y.Z.md`, commit, `git tag vX.Y.Z && git push origin vX.Y.Z`. O workflow `release.yml` testa, gera o APK assinado (`ferramentas-vX.Y.Z.apk`) e cria a release.
- A versão vem da tag: `versionName` = X.Y.Z e `versionCode` = X·10000 + Y·100 + Z (sempre crescente). Localmente, sem tag, é 0.1.0.
- A chave fica em `~/.android-chaves/` (fora do repositório) e nos segredos `FT_KEYSTORE_BASE64`, `FT_KEYSTORE_SENHA`, `FT_CHAVE_ALIAS`, `FT_CHAVE_SENHA`. Trocar a chave quebra as atualizações no celular.
- Fluxo combinado: uma versão grande por vez; o André testa no celular e volta com um pedido de correções para a versão seguinte.

## Open Design

- **Origem:** o design system vem do repositório [AndrExAgris/OpenDesign](https://github.com/AndrExAgris/OpenDesign) (clone local em `../OpenDesign`). `opendesign/` é uma cópia do módulo Compose de lá, feita pelo instalador; `opendesign/OPEN-DESIGN.md` registra a tag, o commit e o hash de cada arquivo.
- **Não edite `opendesign/`.** Componente que falta ou ajuste do design system: faça no OpenDesign (gere o Kotlin com `android/ferramentas/gerar_compose.py`, faça commit e uma tag nova) e atualize a cópia na raiz do OpenDesign com `python3 ferramentas/instalar.py android ../KitFerramentasMobile/opendesign`. O instalador para se algum arquivo da cópia tiver sido editado aqui.
- **Fundo (2.1.0, 15/12/2026):** `OdPreferencias(fundo = OdFundo.Cinza|Ardosia|Oled)`; `oled` ficou só de leitura. O app não monta preferências com `oled =`, então a atualização foi só reinstalar a cópia (a Aparência do `OdConteudoAparencia` já traz o seletor Fundo).
- **Migração para a 2.0 (13/12/2026):** famílias com nomes novos (`OdCor.Laranja`, `VerdePetroleo`, `Violeta`, `Ameixa`, `Esmeralda`, `Samambaia`, `Cobre`, `Dourado`, `Aco`, `Grafite`, `Vinho`, `AzulAbissal`); só tema escuro, com modo OLED opcional; sem cor do sistema nem cor secundária na Aparência; `OdPreferencias(familia, oled, profundidadeAoToque, movimento, densidade)`. Os cartões de `ui/componentes/Cartoes.kt` repassam para `OdCartaoAtalho`, `OdQuadroIcone` e `OdAtalho`.
- Cuidado com `toasts.mostrar(…)`: com ação, passe `aoAgir = { … }` com nome (a lambda solta cai no parâmetro `duracaoMs`).

### Regras de design

- Nenhuma cor, tamanho ou fonte escrita à mão: sempre `OdTema.cores`, `OdTema.tipografia`, `OdTema.densidade`, `OdTema.sombras` e as medidas `OdEspacos`, `OdRaios`, `OdMedidas`. Exceção única: `res/values/colors.xml`, só para a janela antes do Compose e o ícone do app, com valores de `tokens/tokens.css` do OpenDesign.
- Use os componentes `Od*` (barra inferior, `OdTelaApp`, `OdGrade`, `OdCartaoLeitura`/`OdLeitura`/`odFormatar`, `OdEstadoRecurso`/`OdChipEstado`/`OdPontoAoVivo`, `OdGraficoTempoReal`, escalas e instrumentos, `OdTelaConfiguracoes`/`OdGrupoConfig`, `OdDialogo(destrutivo = true)`, `OdFolhaInferior`, `OdSegmentado`, `OdInterruptor`, `OdBotao`, `rememberOdToasts`). O que não existir: componente no app com prefixo `Ft`, só com tokens.
- Ícones: só Tabler, traço por padrão (preenchido só no item ativo). Use `FtIcones.NomeEmPascalCase` (ex.: `FtIcones.BatteryCharging` = `battery-charging`, `FtIcones.StarFilled` = versão preenchida de `star`) e rode `python3 ferramentas/gerar_icones.py`. Os de `OdIcones` já existem.
- Cores dinâmicas do Android desligadas. A Aparência (cor de destaque, OLED, profundidade ao toque, animações, densidade) é o `OdConteudoAparencia`, em Configurações.
- `primaria` (a família de destaque) para ação principal e navegação ativa; cada grupo tem a sua família (`corGrupo`), usada no quadro do ícone.
- Estado nunca só por cor: sempre ícone e texto. Área de toque de pelo menos 48 dp.
- Escrita: botões dizem o que acontece ("Iniciar teste", "Gravar na tag"), maiúscula só no início da frase, toasts curtos no passado ("Medição salva."), erros dizem como resolver, sem emoji. Títulos de diálogo em pergunta que nomeia o objeto.
- Testar com e sem modo OLED, com fonte grande e com TalkBack.

## Código

- Nomes em português, como no Open Design (`aoClicar`, `aoVoltar`, `estado`). Composables de tela começam com `Tela`.
- Versões das bibliotecas em `gradle/libs.versions.toml`. AGP 9.5 (Kotlin embutido, não aplique `org.jetbrains.kotlin.android`), Kotlin 2.5, KSP 2.3 (Room), Compose BOM 2026.12, CameraX, WorkManager, Glance, ZXing, dnsjava, Tesseract4Android (JitPack), `compileSdk` 37.2, `targetSdk` 37, JDK 17.
- Release com R8 (`isMinifyEnabled` e `isShrinkResources`); dnsjava, Tesseract, PdfBox e MapLibre usam reflexão ou JNI e têm regras em `app/proguard-rules.pro`: biblioteca nova com reflexão precisa de regra, e o APK de release tem que ser testado (OCR, DNS, PDF, mapa). Os recursos `org/bouncycastle/pqc` ficam fora do APK. APK de release só com arm64-v8a; o de debug também tem x86_64 (emulador).
- APIs acima do Android 13 sempre atrás de `Build.VERSION.SDK_INT` (o lint acusa `NewApi`/`InlinedApi`). Ex.: o tipo `specialUse` de serviço só existe no 14+ (`TIPO_USO_ESPECIAL`).
- Teste de velocidade usa os servidores da Cloudflare (o LibreSpeed não tem lista pública estável). IP externo usa ipinfo.io.
- `applicationId` definitivo: `io.github.andrexagris.ferramentas` (o debug ganha `.debug`). Trocar quebraria as atualizações pelo Obtainium.
- Antes de commitar: `./gradlew assembleDebug testDebugUnitTest lintDebug` (o mesmo que o CI roda).

## Regras que vieram dos testes nos aparelhos (v0.2.0)

- **Só o que funciona aparece** (padrão). Ferramenta nova: ponha nos requisitos tudo o que dá para conferir antes de abrir. Se depender de um dado que o fabricante pode não preencher ou de um estado do aparelho, crie um `Requisito.Dinamico` (conferido de novo a cada volta ao app).
- **Gráfico sempre com eixos:** use `FtGraficoAoVivo` (com `Serie.linha()`), `FtGraficoHistorico` ou `FtGraficoBarras`, sempre com `eixoY` dizendo grandeza e unidade. Não use `OdGraficoTempoReal` direto (não tem escala de tempo real). Desenho próprio: `GraficoBase`.
- **Som:** `Sons.bipe` (nunca um AudioTrack por bipe). Laço que lê um valor da tela precisa de `rememberUpdatedState`, senão fica com o valor da abertura (era o bug do detector de metal). Mostre `FtAvisoVolume` onde o som importa.
- **Wi-Fi:** `rememberEstadoWifi` + `portaWifi`. O Android esconde nome, BSSID e networkId sem localização precisa ou com a localização desligada; isso não é "sem conexão".
- **GPS:** `rememberGps` + `FtEstadoGps` enquanto não há posição. Sem chip não há A-GPS: a primeira busca pode levar minutos.
- **Saúde da bateria:** `EXTRA_HEALTH` é só alerta de falha ("alerta do sistema"), nunca desgaste. Desgaste só pela saúde oficial ou como estimativa medida.
- **Rede local no Android 17+:** `Permissao.RedeLocal` nas ferramentas que falam com aparelhos da LAN.

## Regras da v0.3.0

- **Segundo plano:** GPS, bateria e Wi-Fi são "motores" contados por dono (`servicos/Coleta.kt`). Telas adquirem no `DisposableEffect` e liberam no fim; o app aberto adquire se "Medir com o app aberto" (`ChavesColeta.ABERTO`, desligado por padrão desde a v0.13.0) estiver ligado; com o app fechado, só o `ServicoColeta`, e só para as fontes ligadas dentro da ferramenta (`FtColetaFechado`). Com o app fechado nada coleta por padrão.
- **Serviço em primeiro plano:** quem chama `startForegroundService` precisa ver `startForeground` logo, mesmo se o serviço for parar; e serviço de localização só começa com o app na frente.
- **Teste de saúde da bateria:** contagem de carga na carga e no uso (método de apps abertos como o BattWatch e da literatura), combinada pela variação de nível; resistência interna por degrau só como comparação entre testes. Cálculo puro em `EstimativaSaude` (testado).
- **Emulador:** o `adb` está em `~/Android/Sdk/platform-tools/adb` (fora do PATH). AVDs `ft33` e `ft35`; `emulator -avd ft35 -no-window -no-audio` roda sem tela.

## Regras da v0.4.0

- **Mapa:** MapLibre (`org.maplibre.android`). Estilo detalhado = OpenFreeMap "liberty" (com internet ou com região baixada); sem isso, estilo local com os países do Natural Earth. Downloads de região respeitam o limite do OpenFreeMap (`MAX_BLOCOS_REGIAO`, zoom até 14) e mandam `USER_AGENT_MAPA` (sem dados pessoais). Busca por nome só quando a pessoa toca em Buscar (política do Nominatim: 1 por segundo).
- **Abrir outra ferramenta:** `LocalAbrirFerramenta.current("id")` (ex.: Coordenadas → Mapa offline, gravando antes `CHAVE_ALVO_MAPA`).
- **Início:** campo de busca (leva à aba Buscar com o teclado aberto), "Usadas recentemente" (`PreferenciasApp.recentes`, registrado pela `TelaFerramenta`), favoritas e grupos em cartões compactos.
- **Categorias:** Lanterna avançada e Gerador de códigos ficam em Utilidades (os ids continuam `camera.*` para não perder favoritos). Utilidades tem as seções Tempo e contagem, Na tela e Ferramentas.
- **Ícone:** fundo escuro (`od_laranja_sobre` = surface.base) com a caixa de ferramentas no laranja de acento.

## Regras da v0.5.0

- **Visual:** grade de cartões em duas colunas (`ui/componentes/Cartoes.kt`) como nos apps Jogos e Assistente de Tabuleiro, ícone num quadro com a cor do grupo (`corGrupo`).
- **Grupos novos:** Calculadoras (Contas, Datas, Dinheiro, Conversões, Cozinha e festa) e Texto (Estilo, Cifras e códigos, Ler e analisar). IMC e calorias ficam em Saúde > Contas. O conversor de unidades mudou para Calculadoras (o id continua `utilidades.conversor`).
- **Saíram:** frequência cardíaca (câmera e sensor), contador de repetições e pêndulo (estão em `removidasNaoVoltam` do teste). Saúde só fica com o que é conta simples ou sensor que os aparelhos têm.
- **Conta nova:** lógica em `logica/` (sem Android) com teste em `LogicaTest.kt`; a tela só chama. Explique estimativas com `FtComoCalcula`.
- **Campos de texto salvos:** `rememberTextoSalvo` (estado local, grava a cada mudança). `rememberAjusteTexto` relê o DataStore e faz o cursor pular.
- **Internet sob demanda:** índices do Banco Central (API SGS, séries 4389, 432 e 195) só ao tocar em Atualizar; guarda o último valor com a data. Nada busca sozinho.
- **Banco:** nunca grave `Double.NaN` (o SQLite troca por NULL); use `null`. Foi o que impedia o histórico da bateria em aparelhos sem corrente e a tendência da pressão sempre. Erros da tarefa periódica vão para o log (`TrabalhoPeriodico`).
- **Histórico em segundo plano:** o WorkManager pode atrasar horas com a economia de bateria (Samsung: "Apps em suspensão profunda"); a tela grava ao ligar e enquanto aberta e mostra a última leitura.
- **Câmera nas ferramentas de luz:** fonte escolhida (sensor, traseira, frontal) com a câmera em uso escrita sobre a prévia; EV pela exposição da câmera (`AjustesCamera2.aoResultado`).
- **Seletor de cor na tela:** `ServicoSeletorCor` (tipo `mediaProjection`, `startForeground` antes de `getMediaProjection`, callback registrado antes da tela virtual). O marcador tem o miolo vazado para a captura ler o pixel de baixo. Testado no emulador Android 15.
- **Afinador:** `som/Afinador.kt`, abas embaixo (Cromático e Corda a corda); notas em letras (C D E…), instrumentos em `logica/Afinacao`.
- **Scanner de documentos** (v0.11.0): acha a folha (maior região clara, `logica/Documento.kt`, testado), a pessoa acerta os 4 cantos e a página sai endireitada (`Matrix.setPolyToPoly`).

## Regras da v0.6.0

- **Investimentos:** ficam numa folha dentro de `calc.juros` (`PainelInvestimentos` em `Dinheiro.kt`); o id `calc.rendimento` saiu. Contas de resgate em `Financas.resgate`/`aliquotaIof`/`anualLiquida` (testadas). IPCA de 12 meses = série SGS 13522.
- **Escolher antes de mostrar campos:** telas com várias contas (ex.: Porcentagem) mostram a lista e depois só os campos da escolhida, no alto, para o teclado não cobrir.
- **Som de referência:** `Sons.nota(freq)` (fundamental e harmônicos que decaem). Enquanto toca, o afinador ignora o microfone.
- **Categorias:** Média, mediana e moda e Sorteador estão em Estatística (ids `calc.estatistica` e `utilidades.sorteador` mantidos).

## Regras da v0.8.0 (rodada de 13/12/2026; decisões em `~/code/PERGUNTAS.md`)

- **Saíram 16 ferramentas** (todas em `removidasNaoVoltam`): tempo restante e histórico da bateria, franquia, distância ao roteador, Wi-Fi RTT, sub-rede, certificado, sonar, contas do dia a dia, câmera térmica, termômetro ambiente, higrômetro e os 4 testes do Aparelho. A tarefa periódica ficou com pressão, apps novos e hosts.
- **Mudaram de grupo:** conversor, medidas de cozinha e churrasco foram para Utilidades (seções Conversões e Cozinha e festa); teleprompter foi para Texto (Leitura na tela). Ids mantidos.
- **Leitor rápido** (`texto.leitor-rapido`): lógica em `logica/LeitorRapido.kt` (palavras com posição, tempo por palavra com pausa na pontuação, letra de foco, volta de frase), tela em `ui/ferramentas/texto/LeitorRapido.kt`. PDF pelo PdfBox-Android (`com.tom-roush:pdfbox-android`, Apache 2.0); a posição guardada só é aplicada uma vez, depois que o DataStore responde.
- **Barra inferior:** `ABAS_DA_BARRA` em `ui/App.kt`.
- **Teste:** as 141 abertas no emulador Android 15 sem travar; leitor rápido com PDF, posição guardada e toque na caixa.

## Regras da v0.9.0

- **Toque antes de navegar** (Open Design 6.3, v2.0.4): todo botão, cartão ou linha que leva a outra tela (subtela, folha, diálogo, outra ferramenta, outro app) usa `navega = true` (`OdBotao`, `OdBotaoIcone`) ou `Modifier.odClicavel(aoClicar, navega = true)` no lugar de `Modifier.clickable`. `OdCartaoAtalho`, `OdAtalho` e `OdLinhaValor` já navegam por padrão. Ação que fica na mesma tela continua imediata.
- **Leitor rápido:** pausas só na pontuação (`PAUSA_PEQUENA` 0,5 e `PAUSA_MAIOR` 1,0 do tempo de uma palavra, em `logica/LeitorRapido.kt`); quebra de linha vale como espaço; palavra partida com hífen no fim da linha é juntada em `palavras()`. A tela da ferramenta é a configuração; a leitura é um `Dialog` em tela cheia (`TelaLeitura`). A palavra usa `PalavraCentral` (centralizada, quebra em vez de cortar).

## Regras da v0.10.0 (15/12/2026; decisões em `~/code/PERGUNTAS.md`)

- **Auditor de privacidade** (`aparelho.privacidade`, seção Privacidade do grupo Aparelho): tela em `ui/ferramentas/aparelho/Privacidade.kt`, detecção em `logica/Rastreadores.kt` (`stringsDex` lê a tabela de strings do DEX; `DetectorRastreadores` com árvore de prefixos para as classes e sufixo de host para os domínios; testada em `LogicaTest`).
- **Só o achado no código conta como rastreador** (como a análise estática do εxodus). Domínio citado no código é só indício e aparece à parte no detalhe do app: as assinaturas de rede do εxodus são para o tráfego, e casam com quase tudo (`.google.com`, `.facebook.com`).
- **Lista de rastreadores:** εxodus Privacy ETIP (AGPL-3.0, combinável com a GPL-3.0 pela seção 13; licença em `assets/licencas/Exodus-ETIP-AGPL-3.0.txt`). Embutida em `assets/privacidade/rastreadores.json`, gerada por `python3 ferramentas/rastreadores.py` (só nome, categorias, site e assinaturas). "Atualizar lista" baixa a API inteira para `files/privacidade/rastreadores.json`; resultados por app em `files/privacidade/cache.tsv` (pacote, `lastUpdateTime`, chave da lista).
- **Permissões especiais:** acessibilidade e acesso às notificações pelo serviço declarado (pedida) e por `Settings.Secure` (concedida); administrador pelo receptor `BIND_DEVICE_ADMIN` e `DevicePolicyManager.activeAdmins`; instalar apps e todos os arquivos pelo AppOps (`unsafeCheckOpNoThrow`).
- **Teste:** emulador Android 15, 244 apps auditados e varridos em menos de um minuto; lista baixada pelo botão.


## Regras da v0.11.0 (revisão geral, 22/12/2026)

- **R8:** biblioteca nova com reflexão ou JNI precisa de regra em `app/proguard-rules.pro`. Para testar o release no emulador (x86_64), gere uma cópia temporária com `x86_64` nos `abiFilters` do release, sem commit, assine com a chave de debug (`apksigner sign --ks ~/.android/debug.keystore --ks-pass pass:android`) e abra as ferramentas pela busca (o `--es ferramenta` só funciona no debug).
- **Notificações:** ids em `IdsNotificacao` (`base/Notificacoes.kt`); avisos por item usam a faixa base + `id % 1000`.
- **Microfone:** `fluxoMicrofone` não falha se outro app estiver usando; tela de microfone mostra `FtAvisoMicrofone()`.
- **Estado do sistema:** `rememberEstadoDoSistema(acao) { … }` relê ao voltar para o app e quando chega o broadcast (NFC, Bluetooth, localização).
- **Rotação:** medição em andamento fica em `rememberSaveable`.
- **Timer:** `TimerSistema` agenda o alarme exato (`USE_EXACT_ALARM`); o fim fica no DataStore; a notificação do canal `timer` é insistente.
- **Banco:** nada foi migrado; constantes sem uso saíram. Séries antigas (`bateria`, `host`) expiram em 90 dias.
- **Teste:** as 138 abertas no emulador Android 15 sem travar; release com R8 testado no emulador (DNS, OCR, mapa, PDF); scanner e timer com o app em segundo plano exercitados.

## Regras da v0.12.0 (sessão de melhorias, 24/12/2026; diário em `PROGRESSO.md`)

- **Capturas de tela:** `./gradlew testDebugUnitTest --tests '*CapturasTest' -Pcapturas=<ids|inicio|mais|grupo:som|todas> -PcapturasPasta=<nome>` grava PNG em `app/build/capturas/<nome>`. Compare antes e depois ao mexer em tela.
- **Leitura:** use `FtLeitura` (largura natural, "—" discreto) fora dos instrumentos; `OdLeitura` só dentro de `OdInstrumento`. Endereço digitado: `FtCampoEndereco` + `limparEndereco`. Ligação entre ferramentas: `FtVerTambem(ids)`.
- **Voltar:** ferramenta com passo interno (item escolhido, pasta, categoria) precisa de `BackHandler`.
- **Catálogo:** toda ferramenta tem descrição (teste). Nome com mais de 20 letras ganha título curto em `catalogo/Sinonimos.kt`, onde ficam também as palavras da busca.
- **Notificação:** passe a ferramenta (`intentAbrirApp("id")`, `notificar(…, ferramenta = "id")`).
- **GPS:** distância só com `deslocou()` (`logica/Posicao.kt`); rumo entre pontos é pelo norte verdadeiro, então some a declinação à bússola. Trajetos em `files/trajetos/*.gpx` (`base/Trajetos.kt`).
- **Tempo por app:** `usoDosApps` (eventos do sistema), nunca o agregado do `UsageStatsManager`.
- **Servidor:** um Gradle por vez, contando as outras sessões. Dois juntos enchem a memória e o swap.

## Regras da v0.13.0 (rodada de dezembro, 25/12/2026; diário em `PROGRESSO.md`, ideias em `PENDENCIAS.md`)

- **PDF e arquivos** (`Grupo.Arquivos`): telas em `ui/ferramentas/arquivos/`, uma por ferramenta, sobre `FtTelaArquivos` e um ViewModel que herda de `SessaoArquivos` (entradas, trabalho com cancelar, senha, erro, resultado). O estado fica no ViewModel para girar a tela não perder nada.
- **O original nunca muda:** todo arquivo é copiado para `cache/arquivos` ao entrar, o resultado sai em `cache/exportar` e a pessoa salva pelo seletor do Android. Sem permissão de armazenamento. Se não der para diminuir, não gera arquivo.
- **Arquivo de fora não é confiável:** o tipo vem do conteúdo (`tipoPeloConteudo`), e endereços do próprio app ou `file:` são recusados.
- **Memória com PDF grande:** o PdfBox trabalha com arquivo temporário, as imagens são reduzidas uma por vez e as miniaturas vêm do `PdfRenderer`. `PdfTest` tem um documento de quase 100 MB.
- **Função local e estado do Compose:** não passe `::funcaoLocal` que leia uma cópia da tela (`val marcadas = …`): a referência pode ficar com o valor antigo. Leia da sessão, dentro da função.
- **Banco versão 3:** listas de tarefas. Mudança de banco precisa de migração com teste a partir de todas as versões antigas (`MigracaoTest`).
- **Backup** (`dados/Backup.kt`): dado novo que a pessoa não quer perder entra no backup e no `BackupTest`. O campo `formato` só sobe se o arquivo novo não puder mais ser lido como o antigo; campo que falta vale como vazio. Antes de restaurar, guarda os dados atuais para desfazer.
- **Fileiras:** botões lado a lado usam `FtBotoes` (passa para duas colunas ou uma quando o texto não cabe) e campos lado a lado usam `FtLado`. Confira tela nova com `-PcapturasFonte=1.5` e `-PcapturasTela=pt-rBR-w800dp-h360dp-notround-land-xhdpi`.
- **Arrastar:** `FtGradeArrastavel` consome os movimentos na passagem inicial, antes da rolagem. No teste, o "segurar" do Compose conta no relógio de verdade (`ArrastarTest`).
- **Lembretes:** `servicos/Lembretes.kt` (alarme do sistema, refeito ao ligar o celular e ao restaurar o backup).
- **Também em outro grupo:** `tambemEm` em `Catalogo.kt` mostra uma ferramenta em dois grupos com o mesmo id (o scanner).
- **Capturas com conteúdo:** `id@pdf`, `id@foto`, `id@fotos` e `id@protegido` entregam um arquivo de exemplo, e `>Texto` toca no que tem aquele texto ou descrição. Ex.: `-Pcapturas='arquivos.organizar@pdf>Página 2>Girar'`.
- **Saíram:** Dividir despesas, Velocidade por acelerômetro, Inverter texto e Letras estilizadas.
