package io.github.andrexagris.ferramentas.catalogo

import androidx.compose.ui.graphics.vector.ImageVector
import io.github.andrexagris.ferramentas.catalogo.SeusAparelhos.AparelhoFuturo
import io.github.andrexagris.ferramentas.catalogo.SeusAparelhos.OsDois
import io.github.andrexagris.ferramentas.catalogo.SeusAparelhos.OsDoisLimitado
import io.github.andrexagris.ferramentas.catalogo.SeusAparelhos.SoA24
import io.github.andrexagris.ferramentas.catalogo.SeusAparelhos.Verificar
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.opendesign.OdIcones

/**
 * Catálogo central: as ferramentas do README, na mesma ordem, mais as pedidas depois (Estatística, texto gigante, sorteador). Alimenta a grade de grupos, as listas por
 * seção, a busca, os favoritos e a disponibilidade. Quando a coluna "Quero?" da planilha for preenchida,
 * as que ficarem de fora saem daqui.
 */
object Catalogo {
    val ferramentas: List<Ferramenta> = buildList {
        grupo(Grupo.Bateria) {
            f("bateria.painel", "Painel ao vivo", "Nível, carregando ou descarregando, fonte, temperatura e voltagem", "Ao vivo", FtIcones.BatteryCharging, OsDois, "ACTION_BATTERY_CHANGED")
            f("bateria.corrente", "Corrente e potência", "Corrente e potência instantâneas, em mA e W", "Ao vivo", FtIcones.Bolt, OsDois, "BATTERY_PROPERTY_CURRENT_NOW",
                "Sinal e unidade (µA ou mA) variam por fabricante: autodetectar", listOf(Requisito.CorrenteBateria))
            f("bateria.tecnologia", "Tecnologia e saúde básica", "Tipo de bateria, capacidade de fábrica e alerta de falha do sistema", "Saúde", FtIcones.Battery2, OsDois, "EXTRA_TECHNOLOGY, EXTRA_HEALTH",
                "O sistema só diz \"Li-ion\"; Li-Po e capacidade de fábrica vêm de uma tabela interna por modelo")
            f("bateria.capacidade", "Capacidade estimada", "mAh atuais contra os de fábrica", "Saúde", OdIcones.Medidor, OsDois, "Corrente somada durante uma carga + CHARGE_COUNTER",
                "Estimativa: confiável numa carga longa (ex.: de 30% a 80%)", listOf(Requisito.CorrenteBateria))
            f("bateria.ciclos", "Ciclos de carga", "Quantas cargas completas a bateria já teve", "Saúde", FtIcones.Refresh, SoA24, "EXTRA_CYCLE_COUNT (Android 14+)",
                "Samsung pode não preencher", requisitos = listOf(Req.Android14, Requisito.CiclosBateria))
            f("bateria.saude-oficial", "Saúde oficial (SoH)", "Percentual oficial de saúde da bateria", "Saúde", FtIcones.HeartRateMonitor, SoA24, "BATTERY_PROPERTY_STATE_OF_HEALTH (Android 14+)",
                "Exige BATTERY_STATS via ADB ou Shizuku", requisitos = listOf(Req.Android14), permissoes = listOf(Permissao.EstatisticasBateria))
            f("bateria.teste-saude", "Teste de saúde", "Estimativa guiada do desgaste: carga e uso de meia hora cada", "Saúde", FtIcones.HeartRateMonitor, OsDois,
                "Contagem de carga (CURRENT_NOW) + nível, resistência interna por degrau", "Estimativa; mais confiável começando abaixo de 60%",
                listOf(Requisito.CorrenteBateria), listOf(Permissao.Notificacoes))
            f("bateria.standby", "Teste de consumo em standby", "mA médio, %/hora e autonomia com a tela apagada", "Testes", FtIcones.Moon, OsDois, "Foreground service + CHARGE_COUNTER e CURRENT_NOW",
                "Você escolhe a duração (ex.: 10 min) e apaga a tela. Mede consumo, não saúde", permissoes = listOf(Permissao.Notificacoes))
            f("bateria.carregador", "Teste de carregador e cabo", "Compara carregadores e cabos pela potência que chega", "Testes", FtIcones.PlugConnected, OsDois, "CURRENT_NOW + voltagem",
                "Comparar na mesma faixa de nível", listOf(Requisito.CorrenteBateria))
            f("bateria.por-app", "Consumo por app", "Quais apps ficaram mais tempo abertos e gastaram mais", "Histórico", FtIcones.Apps, OsDoisLimitado, "UsageStatsManager",
                "Sem API pública; aproximado pelo tempo em primeiro plano", permissoes = listOf(Permissao.UsoDoApp))
        }

        grupo(Grupo.Internet) {
            val wifiScan = listOf(Permissao.Localizacao, Permissao.WifiProximo)
            f("internet.uso-por-app", "Uso de dados", "Baixado e enviado por dia, semana e mês, por rede e por app", "Uso de dados", FtIcones.ChartPie, OsDois, "NetworkStatsManager + PACKAGE_USAGE_STATS",
                "Números iguais aos do sistema, em blocos de tempo", permissoes = listOf(Permissao.UsoDoApp))
            f("internet.velocidade-barra", "Velocidade ao vivo na barra", "Download e upload numa notificação enquanto usa o celular", "Uso de dados", FtIcones.ArrowsDownUp, OsDois, "TrafficStats",
                permissoes = listOf(Permissao.Notificacoes))
            f("internet.conexoes", "Conexões por app em tempo real", "Com quais servidores cada app está falando agora", "Uso de dados", FtIcones.Network, OsDois, "VpnService local, sem servidor",
                "Não roda junto com outra VPN. Base: PCAPdroid", permissoes = listOf(Permissao.Vpn))
            f("internet.app-novo", "Aviso de app novo usando rede", "Notifica quando um app usa a internet pela primeira vez", "Uso de dados", OdIcones.Notificacoes, OsDois, "NetworkStatsManager periódico",
                "Com atraso; na hora só com a VPN local", permissoes = listOf(Permissao.UsoDoApp, Permissao.Notificacoes))
            f("internet.wifi-info", "Info da conexão Wi-Fi", "SSID, canal, RSSI, IP, gateway e DNS", "Wi-Fi", OdIcones.Wifi, OsDois, "WifiManager, ConnectivityManager",
                "O nome da rede (SSID) exige localização", listOf(Req.Wifi), listOf(Permissao.Localizacao))
            f("internet.redes-proximas", "Redes próximas e gráfico de canais", "Sinal, canal e segurança das redes em volta", "Wi-Fi", FtIcones.Radar, OsDois, "WifiManager.startScan",
                "Limite de 4 varreduras a cada 2 min", listOf(Req.Wifi), wifiScan)
            f("internet.melhor-canal", "Melhor canal", "O canal menos ocupado para pôr no roteador", "Wi-Fi", FtIcones.TargetArrow, OsDois, "Dados da varredura", requisitos = listOf(Req.Wifi), permissoes = wifiScan)
            f("internet.ponto-cego", "Caça ao ponto cego", "Sinal do Wi-Fi enquanto você anda", "Wi-Fi", FtIcones.MapPinSearch, OsDois, "RSSI", requisitos = listOf(Req.Wifi))
            f("internet.wifi-qr", "Compartilhar Wi-Fi por QR", "A visita aponta a câmera e entra na rede", "Wi-Fi", FtIcones.Qrcode, OsDois, "ZXing", "Você digita a senha")
            f("internet.lan", "Scanner de dispositivos na LAN", "Que aparelhos estão ligados na sua rede", "Diagnóstico", FtIcones.DevicesSearch, OsDoisLimitado, "Ping sweep, mDNS, NetBIOS, SSDP",
                "Sem tabela ARP desde o Android 10: o MAC raramente aparece", permissoes = listOf(Permissao.RedeLocal))
            f("internet.ping", "Ping", "Latência, perda e jitter", "Diagnóstico", FtIcones.ActivityHeartbeat, OsDois, "ping do sistema / InetAddress")
            f("internet.traceroute", "Traceroute", "Por onde os dados passam até chegar a um site", "Diagnóstico", FtIcones.Route2, OsDois, "Ping com TTL crescente")
            f("internet.portas", "Scanner de portas", "Que portas estão abertas num aparelho seu", "Diagnóstico", FtIcones.LockOpen, OsDois, "Sockets TCP", "Só em redes próprias", permissoes = listOf(Permissao.RedeLocal))
            f("internet.dns", "Consulta DNS", "Registros de um domínio: IP, e-mail e outros", "Diagnóstico", FtIcones.WorldSearch, OsDois, "dnsjava", internet = true)
            f("internet.whois", "Whois", "Quem registrou um domínio e quando vence", "Diagnóstico", FtIcones.IdBadge, OsDois, "Socket na porta 43", internet = true)
            f("internet.ip-externo", "IP externo e provedor", "Seu endereço na internet, provedor e cidade aproximada", "Diagnóstico", FtIcones.World, OsDois, "Base GeoIP offline ou API", "Preferir base offline", internet = true)
            f("internet.velocidade", "Teste de velocidade", "Download, upload e latência da sua internet", "Diagnóstico", FtIcones.BrandSpeedtest, OsDois, "Servidores de teste da Cloudflare", internet = true)
            f("internet.wake-on-lan", "Wake-on-LAN", "Liga pela rede um computador desligado", "Diagnóstico", FtIcones.Power, OsDois, "UDP broadcast", permissoes = listOf(Permissao.RedeLocal))
            f("internet.servicos", "Descoberta de serviços", "Impressoras, TVs e outros aparelhos da rede", "Diagnóstico", FtIcones.Printer, OsDois, "NsdManager, SSDP", permissoes = listOf(Permissao.RedeLocal))
            f("internet.monitor-hosts", "Monitor de disponibilidade de hosts", "Avisa quando um site ou servidor sai do ar", "Diagnóstico", FtIcones.ServerCog, OsDois, "WorkManager",
                "Verifica no mínimo a cada 15 min", permissoes = listOf(Permissao.Notificacoes))
        }

        grupo(Grupo.Sinais) {
            f("sinais.celular", "Info da rede celular", "4G/5G, banda, RSRP, RSRQ, SINR e torre", "Rede celular", FtIcones.AntennaBars5, OsDois, "TelephonyManager.getAllCellInfo",
                "Detalhe varia por chip", listOf(Req.Telefonia, Requisito.Chip), listOf(Permissao.Localizacao))
            f("sinais.log-celular", "Log de sinal celular", "Com posição do GPS e exportação em CSV", "Rede celular", FtIcones.FileSpreadsheet, OsDois, "CellInfo + GPS",
                requisitos = listOf(Req.Telefonia, Requisito.Chip, Req.Gps), permissoes = listOf(Permissao.Localizacao))
            f("sinais.ble", "Scanner Bluetooth LE", "Aparelhos Bluetooth em volta, com sinal e fabricante", "Bluetooth", FtIcones.Bluetooth, OsDois, "BluetoothLeScanner",
                requisitos = listOf(Req.BluetoothLe), permissoes = listOf(Permissao.Bluetooth))
            f("sinais.achar", "Achar dispositivo perdido", "Quente ou frio pelo sinal do Bluetooth", "Bluetooth", FtIcones.BluetoothConnected, OsDois, "RSSI do BLE",
                requisitos = listOf(Req.BluetoothLe), permissoes = listOf(Permissao.Bluetooth))
            f("sinais.bluetooth-info", "Info do Bluetooth", "Pareados, codec e bateria de fones", "Bluetooth", FtIcones.DeviceAirpods, OsDoisLimitado, "BluetoothAdapter",
                "Bateria só se o fone informar", listOf(Req.Bluetooth), listOf(Permissao.Bluetooth))
        }

        grupo(Grupo.Nfc) {
            val nfc = listOf(Req.Nfc)
            val mifare = listOf(Req.Nfc, Req.MifareClassic)
            val obsA24 = "No A24 o NFC depende do mercado"
            f("nfc.ler-tag", "Ler tag", "UID, chip, tecnologias, ATQA/SAK e memória", "Ler", FtIcones.Nfc, Verificar, "NfcAdapter, Tag", obsA24, nfc)
            f("nfc.ndef", "Ler conteúdo NDEF", "O link, texto ou contato gravado na tag", "Ler", FtIcones.FileText, Verificar, "Ndef", obsA24, nfc)
            f("nfc.cartao", "Leitor de cartão por aproximação", "Só os dados públicos", "Ler", FtIcones.CreditCard, Verificar, "IsoDep (EMV)", "Não guarda nada", nfc)
            f("nfc.escrever", "Escrever NDEF", "Link, texto, contato, Wi-Fi ou abrir app", "Gravar", FtIcones.Writing, Verificar, "Ndef.writeNdefMessage", obsA24, nfc)
            f("nfc.apagar", "Apagar ou formatar tag", "Deixa a tag vazia, pronta para gravar de novo", "Gravar", FtIcones.Eraser, Verificar, "Ndef, NdefFormatable", obsA24, nfc)
            f("nfc.copiar", "Copiar tag", "Copia o conteúdo, não o UID", "Gravar", FtIcones.Copy, Verificar, "Ndef", obsA24, nfc)
            f("nfc.travar", "Travar como somente leitura", "Ninguém mais altera a tag; não dá para desfazer", "Proteger", OdIcones.Cadeado, Verificar, "Ndef.makeReadOnly", "Irreversível: confirmação dupla", nfc)
            f("nfc.senha", "Senha em NTAG21x", "Protege a tag contra gravação", "Proteger", FtIcones.Key, Verificar, "NfcA.transceive (PWD_AUTH)", obsA24, nfc)
            f("nfc.dump", "Dump de memória em hex", "Todas as páginas da tag, em hexadecimal", "Avançado", FtIcones.Binary, Verificar, "NfcA, MifareUltralight", obsA24, nfc)
            f("nfc.mifare", "MIFARE Classic com chaves", "Lê setores com chaves conhecidas", "Avançado", FtIcones.Cards, Verificar, "MifareClassic",
                "Não funciona em muitos Galaxy por causa do controlador NFC. Base: MIFARE Classic Tool", mifare)
            f("nfc.clonar-uid", "Clonar UID para tag \"mágica\"", "Grava um UID em tag própria para isso", "Avançado", FtIcones.Fingerprint, Verificar, "MifareClassic", null, mifare)
            f("nfc.apdu", "Comandos brutos (APDU)", "Envia comandos à tag e mostra a resposta", "Avançado", FtIcones.Terminal2, Verificar, "IsoDep, NfcA.transceive", obsA24, nfc)
            f("nfc.gatilho", "Tag como gatilho de ação", "Encostar na tag abre app, link ou liga a lanterna", "Automação", FtIcones.HandClick, Verificar, "Intent filter NDEF", "Ações de sistema limitadas sem root", nfc)
        }

        grupo(Grupo.Localizacao) {
            val local = listOf(Permissao.Localizacao)
            f("localizacao.mapa", "Mapa offline", "Mapa-múndi sem internet, sua posição, coordenadas e regiões baixadas", "Mapa", FtIcones.Map, OsDois,
                "MapLibre + Natural Earth (embutido) + OpenFreeMap/OpenStreetMap (regiões)", "O mapa-múndi funciona sem internet; baixar regiões e buscar por nome precisam de conexão",
                internet = true)
            f("localizacao.gnss", "Status do GNSS", "Satélites, sinal, mapa do céu e precisão", "Posição", FtIcones.Satellite, OsDois, "GnssStatus, GnssMeasurement",
                "Base: GPSTest", listOf(Req.Gps), local)
            f("localizacao.coordenadas", "Coordenadas e altitude", "Latitude, longitude e altitude para copiar ou compartilhar", "Posição", FtIcones.MapPin, OsDois, "LocationManager", "A altitude erra 10 m ou mais", listOf(Req.Gps), local)
            f("localizacao.altimetro", "Altímetro barométrico", "Altitude pela pressão do ar", "Posição", FtIcones.Mountain, AparelhoFuturo, "TYPE_PRESSURE", requisitos = listOf(Req.Pressao))
            f("localizacao.dupla-frequencia", "GNSS de dupla frequência (L1/L5)", "Se o GPS recebe também o sinal L5, mais preciso", "Posição", FtIcones.Antenna, Verificar, "GnssMeasurement.getCarrierFrequencyHz",
                "Depende do chip de GPS", listOf(Req.Gps, Requisito.GnssDuplaFrequencia), local)
            f("localizacao.bussola", "Bússola", "Norte magnético e verdadeiro", "Direção", FtIcones.Compass, OsDois, "Rotation vector + GeomagneticField",
                "Calibrar movendo em 8", listOf(Req.Magnetometro, Req.Acelerometro))
            f("localizacao.voltar-ponto", "Marcar e voltar ao ponto", "Guarda onde parou o carro e aponta o caminho de volta", "Direção", FtIcones.Flag, OsDois, "GPS + bússola",
                requisitos = listOf(Req.Gps, Req.Magnetometro), permissoes = local)
            f("localizacao.velocimetro", "Velocímetro GPS", "Velocidade, máxima e distância pelo GPS", "Trajeto", FtIcones.Gauge, OsDois, "Location.getSpeed", "Funciona melhor a céu aberto", listOf(Req.Gps), local)
            f("localizacao.area", "Medidor de área", "Área de um terreno marcando os cantos", "Trajeto", FtIcones.Polygon, OsDois, "LocationManager", "O erro pesa em áreas pequenas", listOf(Req.Gps), local)
            f("localizacao.trajeto", "Odômetro e trajeto em GPX", "Grava o caminho com a tela apagada e exporta", "Trajeto", FtIcones.Route, OsDois, "LocationManager", requisitos = listOf(Req.Gps), permissoes = local)
        }

        grupo(Grupo.Medicao) {
            val cam = listOf(Permissao.Camera)
            f("medicao.regua", "Régua na tela", "Milímetros e polegadas", "Tela", FtIcones.Ruler, OsDois, "DisplayMetrics + calibração", "Calibrar com um cartão de 85,6 mm")
            f("medicao.paquimetro", "Paquímetro de tela", "Mede um objeto pequeno encostado na tela", "Tela", FtIcones.Ruler3, OsDois, "DPI calibrado")
            f("medicao.transferidor", "Transferidor", "Mede ângulos em graus na tela", "Tela", FtIcones.Angle, OsDois, "Tela, câmera")
            f("medicao.nivel", "Nível de bolha", "Mostra se uma superfície está nivelada", "Inclinação", FtIcones.Bubble, OsDois, "Sensor de gravidade", "Calibrar o zero", listOf(Req.Acelerometro))
            f("medicao.inclinometro", "Inclinômetro pela câmera", "Ângulo do que você mira com a câmera", "Inclinação", FtIcones.CameraRotate, OsDois, "Rotation vector + câmera",
                requisitos = listOf(Req.Acelerometro, Req.Camera), permissoes = cam)
            f("medicao.altura", "Altura por trigonometria", "Altura de prédio ou árvore, mirando base e topo", "Distância e altura", FtIcones.BuildingSkyscraper, OsDois, "Rotation vector",
                "Precisa da distância até o objeto; mira pela câmera", listOf(Req.Acelerometro, Req.Camera), cam)
            f("medicao.trena-profundidade", "Trena por sensor de profundidade", "Distância até um objeto pela câmera de profundidade", "Distância e altura", FtIcones.Scan, AparelhoFuturo, "Camera2 DEPTH16",
                requisitos = listOf(Requisito.CameraProfundidade), permissoes = cam)
        }

        grupo(Grupo.Movimento) {
            f("movimento.acelerometro", "Acelerômetro e medidor de G", "Aceleração nos três eixos e força G", "Sensores", FtIcones.ArrowsMove, OsDois, "TYPE_ACCELEROMETER",
                "Gráfico com eixos X, Y e Z", listOf(Req.Acelerometro))
            f("movimento.vibrometro", "Vibrômetro e sismógrafo", "Força e frequência de uma vibração", "Sensores", FtIcones.WaveSine, OsDois, "Acelerômetro + FFT",
                "A taxa do sensor limita as frequências", listOf(Req.Acelerometro), listOf(Permissao.AltaTaxa))
            f("movimento.giroscopio", "Giroscópio e rotação (RPM)", "Velocidade de rotação em voltas por minuto", "Sensores", FtIcones.RotateClockwise2, OsDois, "TYPE_GYROSCOPE", requisitos = listOf(Req.Giroscopio))
            f("movimento.andares", "Contador de andares", "Quantos andares você subiu ou desceu", "Sensores", FtIcones.StairsUp, AparelhoFuturo, "TYPE_PRESSURE", requisitos = listOf(Req.Pressao))
        }

        grupo(Grupo.Ambiente) {
            f("ambiente.metais", "Detector de metais", "Acha ferro e aço, como pregos na parede", "Magnetismo", FtIcones.Magnet, OsDoisLimitado, "Magnetômetro (µT)", "Só metais ferromagnéticos", listOf(Req.Magnetometro))
            f("ambiente.magnetometro", "Magnetômetro 3 eixos", "Campo magnético nos eixos X, Y e Z", "Magnetismo", FtIcones.CircleDashed, OsDois, "TYPE_MAGNETIC_FIELD", requisitos = listOf(Req.Magnetometro))
            f("ambiente.luximetro", "Luxímetro", "Quanta luz há no lugar, em lux", "Luz", FtIcones.SunHigh, OsDois, "TYPE_LIGHT", "Calibrável", listOf(Req.Luz))
            f("ambiente.fotometro", "Fotômetro", "Abertura, velocidade e ISO", "Luz", FtIcones.Aperture, OsDois, "Sensor de luz ou câmera", requisitos = listOf(Req.Luz))
            f("ambiente.barometro", "Barômetro", "Pressão do ar agora", "Clima", FtIcones.Gauge, AparelhoFuturo, "TYPE_PRESSURE", requisitos = listOf(Req.Pressao))
            f("ambiente.tendencia", "Tendência do tempo pela pressão", "Se o tempo tende a firmar ou a virar", "Clima", FtIcones.CloudRain, AparelhoFuturo, "TYPE_PRESSURE + histórico", requisitos = listOf(Req.Pressao))
        }

        grupo(Grupo.Som) {
            val mic = listOf(Req.Microfone)
            val permMic = listOf(Permissao.Microfone)
            f("som.decibelimetro", "Decibelímetro", "dB(A) e dB(Z)", "Medir", FtIcones.Ear, OsDois, "AudioRecord (fonte UNPROCESSED)",
                "Calibrável; não é instrumento certificado", mic, permMic)
            f("som.espectro", "Analisador de espectro e espectrograma", "Frequências do som ao vivo, picos e espectrograma", "Medir", FtIcones.Waveform, OsDois, "AudioRecord + FFT", requisitos = mic, permissoes = permMic)
            f("som.cronometro-acustico", "Cronômetro acústico", "Começa e para com um som alto, como uma palma", "Medir", FtIcones.Stopwatch, OsDois, "AudioRecord", requisitos = mic, permissoes = permMic)
            f("som.afinador", "Afinador", "Cromático e corda a corda: violão, baixo, ukulele, cavaquinho e outros", "Música", FtIcones.GuitarPick, OsDois, "Pitch YIN", requisitos = mic, permissoes = permMic)
            f("som.metronomo", "Metrônomo", "Marca o ritmo de 30 a 240 batidas por minuto", "Música", FtIcones.Metronome, OsDois, "AudioTrack")
            f("som.bpm", "Detector de BPM", "Ouve a música e estima as batidas por minuto", "Música", FtIcones.Music, OsDois, "AudioRecord", requisitos = mic, permissoes = permMic)
            f("som.tom", "Gerador de tom e varredura", "Toca uma frequência fixa ou uma varredura", "Gerar", FtIcones.WaveSquare, OsDois, "AudioTrack")
            f("som.ruido", "Gerador de ruído", "Branco, rosa e marrom", "Gerar", FtIcones.Volume, OsDois, "AudioTrack")
            f("som.alto-falantes", "Teste de alto-falantes", "Confere cada saída de som", "Testes", FtIcones.Speakerphone, OsDoisLimitado, "AudioTrack", "O A24 é mono")
        }

        grupo(Grupo.Camera) {
            val cam = listOf(Req.Camera)
            val permCam = listOf(Permissao.Camera)
            f("camera.leitor", "Leitor de código de barras e QR", "Pela câmera ou de uma imagem da galeria", "Códigos", FtIcones.Barcode, OsDois, "ZXing-C++", "Base: Binary Eye", cam, permCam)
            f("camera.cores", "Seletor de cores", "Pela câmera ou por cima de qualquer app: HEX, RGB e nome da cor", "Imagem", FtIcones.ColorPicker, OsDois,
                "CameraX; MediaProjection + sobreposição no modo tela", "O modo tela pede para mostrar sobre outros apps e para capturar a tela", cam, permCam)
            f("camera.lupa", "Lupa", "Aumenta letras e objetos pequenos, com luz", "Imagem", FtIcones.ZoomIn, OsDois, "CameraX", requisitos = cam, permissoes = permCam)
            f("camera.documentos", "Scanner de documentos (PDF)", "Fotografa, endireita a folha e gera o PDF", "Documentos", FtIcones.FileTypePdf, OsDois, "OpenCV", requisitos = cam, permissoes = permCam)
            f("camera.ocr", "OCR", "Reconhecer texto em fotos", "Documentos", FtIcones.TextRecognition, OsDois, "Tesseract", requisitos = cam, permissoes = permCam)
            f("camera.estroboscopio", "Estroboscópio e tacômetro", "Luz piscando para medir rotação", "Flash", FtIcones.Bolt, OsDoisLimitado, "CameraManager.setTorchMode", requisitos = listOf(Req.Flash))
        }

        grupo(Grupo.Saude) {
            f("saude.pedometro", "Pedômetro", "Passos dados, pelo sensor do celular", "Atividade", FtIcones.Walk, OsDois, "TYPE_STEP_COUNTER",
                requisitos = listOf(Req.Passos), permissoes = listOf(Permissao.Atividade))
            f("saude.imc", "IMC", "Índice de massa corporal pela altura e pelo peso, com a faixa", "Contas", FtIcones.Scale, OsDois, "Cálculo puro (OMS)")
            f("saude.calorias", "Calorias de exercício", "Estimativa pela energia do movimento: peso, deslocamento e repetições", "Contas", FtIcones.Flame, OsDois,
                "Cálculo puro (trabalho mecânico ÷ eficiência)", "Estimativa: o corpo gasta mais do que o trabalho mecânico mostra")
        }

        grupo(Grupo.Aparelho) {
            f("aparelho.hardware", "Informações do hardware", "Processador, memória, tela, câmeras e sistema", "Informações", FtIcones.Cpu, OsDois, "Build, ActivityManager", "Base: CPU Info")
            f("aparelho.sensores", "Lista e teste de sensores", "Todos os sensores, com os valores ao vivo", "Informações", FtIcones.ListDetails, OsDois, "SensorManager")
            f("aparelho.temperaturas", "Temperaturas", "Bateria e quanto falta para o sistema frear", "Desempenho", FtIcones.Thermometer, OsDoisLimitado, "Bateria, getThermalHeadroom", "A CPU não é exposta")
            f("aparelho.ram", "Monitor de RAM", "Memória usada e livre agora", "Desempenho", FtIcones.Database, OsDoisLimitado, "ActivityManager")
            f("aparelho.tempo-de-tela", "Tempo de tela por app", "Quanto tempo cada app ficou aberto", "Uso e armazenamento", FtIcones.ClockHour3, OsDois, "UsageStatsManager",
                permissoes = listOf(Permissao.UsoDoApp))
            f("aparelho.armazenamento", "Analisador de armazenamento", "O que ocupa espaço, pastas e arquivos grandes", "Uso e armazenamento", FtIcones.Folders, OsDois, "MANAGE_EXTERNAL_STORAGE",
                permissoes = listOf(Permissao.Armazenamento))
            f("aparelho.apps", "Gerenciador de apps", "Tamanho, versão e permissões dos apps instalados", "Uso e armazenamento", FtIcones.Package, OsDois, "PackageManager",
                permissoes = listOf(Permissao.ListarApps))
            f("aparelho.privacidade", "Auditor de privacidade", "Permissões sensíveis e rastreadores de cada app", "Privacidade", FtIcones.ShieldLock, OsDois,
                "PackageManager, AppOps e leitura dos APKs", "Lista de rastreadores do εxodus Privacy embutida; só usa a internet ao tocar em Atualizar lista",
                permissoes = listOf(Permissao.ListarApps), internet = true)
        }

        grupo(Grupo.Arquivos) {
            f("arquivos.organizar", "Organizar PDF", "Juntar, separar, remover, girar, reordenar e numerar páginas, ou montar um livreto", "PDF", FtIcones.Files, OsDois, "PdfBox-Android e PdfRenderer",
                "O arquivo original não muda: sai sempre um PDF novo")
            f("arquivos.assinar", "Assinar PDF", "Desenhe a assinatura com o dedo e ponha na página", "PDF", FtIcones.Signature, OsDois, "PdfBox-Android e PdfRenderer",
                "É o desenho da assinatura, não um certificado digital")
            f("arquivos.converter", "Converter arquivos", "Imagens em PDF, páginas de PDF em imagem, e imagem entre JPG, PNG e WebP", "Converter e reduzir", FtIcones.FileExport, OsDois, "PdfBox-Android, PdfRenderer e ImageDecoder")
            f("arquivos.reduzir", "Reduzir arquivos", "Comprimir PDF e imagem, redimensionar imagem e mudar o tamanho da página", "Converter e reduzir", FtIcones.FileZip, OsDois, "PdfBox-Android e ImageDecoder",
                "Mostra o tamanho antes e depois; se não der para diminuir, avisa e não gera arquivo")
            f("arquivos.proteger", "Proteger arquivos", "Pôr ou tirar a senha de um PDF e apagar os dados escondidos de uma foto", "Proteger e extrair", FtIcones.FileLock, OsDois, "PdfBox-Android (AES de 256 bits)")
            f("arquivos.extrair", "Extrair dados", "Acha telefones, e-mails, datas, links, valores, CPF e CNPJ num PDF, imagem ou texto", "Proteger e extrair", FtIcones.FileSearch, OsDois, "PdfBox-Android, Tesseract e expressões regulares",
                "Documento escaneado passa pelo OCR antes")
        }

        grupo(Grupo.Calculadoras) {
            f("calc.calculadora", "Calculadora", "Com parênteses, potência, raiz, porcentagem e histórico", "Contas", FtIcones.Calculator, OsDois, "Cálculo puro")
            f("calc.porcentagem", "Porcentagem e regra de 3", "Quanto é X% de Y, aumento, desconto, variação e regra de 3", "Contas", FtIcones.Percentage, OsDois, "Cálculo puro")
            f("calc.formas", "Área e perímetro", "Quadrado, retângulo, círculo, triângulo, trapézio e outras", "Contas", FtIcones.Shape, OsDois, "Cálculo puro")
            f("calc.numero", "Analisar número", "Se é primo, perfeito, quadrado, triangular ou de Fibonacci; fatores, divisores e romano", "Contas", FtIcones.ZoomQuestion, OsDois, "Cálculo puro (Miller-Rabin e rho de Pollard)")
            f("calc.equacoes", "Equações", "1º grau, 2º grau e sistemas de 2 e 3 incógnitas, com passo a passo", "Contas", FtIcones.Equal, OsDois, "Cálculo puro (frações exatas)")
            f("calc.diferenca-datas", "Diferença entre datas", "Idade ou tempo entre duas datas, em anos, meses e dias", "Datas", FtIcones.CalendarStats, OsDois, "java.time")
            f("calc.contagem-regressiva", "Contagem regressiva", "Quanto falta até uma data", "Datas", FtIcones.HourglassHigh, OsDois, "java.time")
            f("calc.somar-dias", "Somar ou subtrair dias", "Que dia cai daqui a N dias, semanas, meses ou dias úteis", "Datas", FtIcones.CalendarPlus, OsDois, "java.time")
            f("calc.juros", "Juros e investimentos", "Juros simples e compostos, com poupança, CDB, LCI, Tesouro e as taxas do Banco Central", "Dinheiro", FtIcones.Coins, OsDois,
                "Cálculo puro; API SGS do Banco Central", "Os índices só são baixados ao tocar em Atualizar; o último valor fica guardado", internet = true)
            f("calc.bases", "Bases numéricas", "Binário, octal, decimal e hexadecimal", "Conversões", FtIcones.Binary, OsDois, "Cálculo puro")
        }

        grupo(Grupo.Texto) {
            f("texto.simbolos", "Emojis e símbolos", "Emojis, emoticons e símbolos para copiar", "Símbolos", FtIcones.MoodSmile, OsDois, "Unicode")
            f("texto.cifras", "Criptografia simples", "César, Vigenère, Atbash, Base64, hexadecimal, binário e outras", "Cifras e códigos", FtIcones.Lock, OsDois, "Cálculo puro")
            f("texto.morse", "Código Morse", "Traduz e transmite pela lanterna, pela tela, pelo som ou pela vibração", "Cifras e códigos", FtIcones.Bulb, OsDois,
                "CameraManager.setTorchMode, AudioTrack")
            f("texto.senhas", "Gerador de senhas", "Senhas aleatórias com letras, números e símbolos", "Cifras e códigos", FtIcones.Key, OsDois, "SecureRandom")
            f("texto.regex", "Testador de regex", "Expressão regular, texto de teste e os trechos que casam", "Ler e analisar", FtIcones.Regex, OsDois, "java.util.regex")
            f("texto.contador", "Contar e transformar", "Caracteres, palavras e linhas; maiúsculas, minúsculas e sem acentos", "Ler e analisar", FtIcones.Abc, OsDois, "Cálculo puro")
            f("texto.voz", "Leitura em voz alta", "O leitor de voz do Android lê o texto, com velocidade ajustável", "Ler e analisar", FtIcones.Speakerphone, OsDois, "TextToSpeech")
            f("texto.leitor-rapido", "Leitor rápido", "Uma palavra por vez no centro da tela, de 100 a 1.000 por minuto; texto colado, .txt ou PDF", "Leitura na tela", FtIcones.Eye, OsDois, "Compose + PDFBox")
            f("utilidades.teleprompter", "Teleprompter", "O texto rola na tela numa velocidade ajustável", "Leitura na tela", FtIcones.Presentation, OsDois, "Compose")
        }

        grupo(Grupo.Estatistica) {
            f("estatistica.dados", "Dados", "Curva de resultados de 2d6, 1d20+3, 3d6+1d4, 4d6kh3...", "Probabilidade", FtIcones.Dice5, OsDois, "Cálculo puro (convolução)",
                "Inspirado no AnyDice")
            f("estatistica.moedas", "Moedas", "Chance de X caras em N lançamentos", "Probabilidade", FtIcones.Coin, OsDois, "Distribuição binomial")
            f("estatistica.cartas", "Compra de cartas", "Chance de vir pelo menos uma carta do tipo que interessa", "Probabilidade", FtIcones.Cards, OsDois, "Distribuição hipergeométrica",
                "Ex.: terrenos no Magic, cartas ruins no Munchkin")
            f("estatistica.proxima-carta", "Próxima carta", "Chance da próxima ser de um naipe, cor ou valor, contando as que já saíram", "Probabilidade", FtIcones.PlayCard, OsDois,
                "Contagem de cartas", "Baralho comum, com curingas, dois baralhos, truco, Uno ou personalizado")
            f("utilidades.sorteador", "Sorteador", "Número, lista, letra, país, data, moeda, dado e sim ou não", "Sorteio", FtIcones.ArrowsShuffle, OsDois, "SecureRandom")
            f("calc.estatistica", "Média, mediana e moda", "De uma lista de números, com desvio-padrão", "Números", FtIcones.MathAvg, OsDois, "Cálculo puro")
        }

        grupo(Grupo.Utilidades) {
            f("utilidades.contador", "Contador de cliques", "Por toque ou pelos botões de volume", "Tempo e contagem", FtIcones.Tallymarks, OsDois, "Toque e KeyEvent")
            f("utilidades.cronometro", "Cronômetro e timer", "Com voltas, e aviso no fim do timer", "Tempo e contagem", FtIcones.Stopwatch, OsDois, "SystemClock")
            f("utilidades.texto-gigante", "Texto gigante e letreiro", "Texto na tela toda ou passando com o celular deitado", "Na tela", FtIcones.TextSize, OsDois, "TextMeasurer + tela cheia")
            f("camera.gerador", "Gerador de códigos", "QR Code, EAN-13, Code 128 e outros para mostrar ou compartilhar", "Na tela", FtIcones.Qrcode, OsDois, "ZXing")
            f("utilidades.notas", "Bloco de notas", "Um texto só, salvo a cada letra", "Anotações", FtIcones.Notebook, OsDois, "DataStore")
            f("utilidades.tarefas", "Lista de tarefas", "Várias listas para marcar, com lembrete. Serve também para compras", "Anotações", FtIcones.Checklist, OsDois, "Room e AlarmManager")
            f("utilidades.quadro", "Quadro branco", "Desenhe com o dedo", "Anotações", FtIcones.Brush, OsDois, "Canvas")
            f("utilidades.conversor", "Conversor de unidades", "Comprimento, massa, volume, energia, potência, consumo e outras", "Conversões", FtIcones.ArrowsExchange, OsDois, "Cálculo puro")
            f("calc.cozinha", "Medidas de cozinha", "Xícara, colheres, gotas, mL e g", "Cozinha e festa", FtIcones.ChefHat, OsDois, "Cálculo puro (água como referência)")
            f("calc.churrasco", "Churrasco", "Lista de compras pelas carnes, acompanhamentos, bebidas e convidados", "Cozinha e festa", FtIcones.Grill, OsDois, "Cálculo puro")
            f("camera.lanterna", "Lanterna avançada", "Intensidade, SOS e Morse", "Ferramentas", FtIcones.Bulb, OsDois, "setTorchStrengthLevel", requisitos = listOf(Req.Flash))
        }
    }

    /** Ferramentas que aparecem também em outro grupo, com a seção de lá. O id, a tela e o favorito são os mesmos. */
    private val tambemEm: Map<Grupo, Map<String, String>> = mapOf(Grupo.Arquivos to mapOf("camera.documentos" to "Digitalizar"))

    private val porId: Map<String, Ferramenta> = ferramentas.associateBy { it.id }

    fun porId(id: String?): Ferramenta? = porId[id]

    /** As do grupo e as de outros grupos que também aparecem nele. */
    fun doGrupo(grupo: Grupo): List<Ferramenta> = ferramentas.filter { it.grupo == grupo } + tambemEm[grupo].orEmpty().keys.map { porId.getValue(it) }

    /** A seção em que a ferramenta aparece dentro de [grupo]. */
    fun secaoEm(grupo: Grupo, f: Ferramenta): String = tambemEm[grupo]?.get(f.id) ?: f.secao

    init {
        require(porId.size == ferramentas.size) { "Há ids repetidos no catálogo." }
        ferramentas.forEach { require(it.secao in it.grupo.secoes) { "Seção \"${it.secao}\" não existe no grupo ${it.grupo.nome} (${it.id})." } }
    }
}

private class ConstrutorGrupo(private val grupo: Grupo, private val destino: MutableList<Ferramenta>) {
    fun f(
        id: String,
        nome: String,
        descricao: String?,
        secao: String,
        icone: ImageVector,
        aparelhos: SeusAparelhos,
        api: String,
        observacao: String? = null,
        requisitos: List<Requisito> = emptyList(),
        permissoes: List<Permissao> = emptyList(),
        internet: Boolean = false,
    ) {
        destino += Ferramenta(id, grupo, secao, nome, descricao, icone, aparelhos, api, observacao, requisitos, permissoes, internet)
    }
}

private fun MutableList<Ferramenta>.grupo(grupo: Grupo, bloco: ConstrutorGrupo.() -> Unit) {
    ConstrutorGrupo(grupo, this).bloco()
}
