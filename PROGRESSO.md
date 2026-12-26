# Progresso das rodadas de melhorias

## Rodada de dezembro (v0.13.0), a partir de 25/12/2026

Ponto de partida: tag local `antes-rodada-dez-2026` (v0.12.0). Etapa atual: entrega.

| Item | Situação |
| --- | --- |
| Remover Dividir despesas, Velocidade por acelerômetro, Inverter texto e Letras estilizadas | feito |
| Grupo PDF e arquivos: Organizar, Assinar, Converter, Reduzir, Proteger, Extrair dados | feito, telas vistas em captura |
| Receber PDF e imagem pelo Compartilhar | feito, com teste |
| Scanner e OCR: não perdem as páginas ao girar, aceitam foto da galeria, ligam com o grupo novo | feito |
| Analisar número, Equações, Lista de tarefas | feito, com testes |
| Backup e restauração num arquivo | feito, com testes |
| Trajeto gravado no mapa | feito (o mapa não aparece nas capturas: só dá para ver no celular) |
| Reordenar favoritos arrastando | feito, com teste de toque |
| "Medir com o app aberto" desligado por padrão | feito |
| Cinco rodadas de autocrítica | prontas |
| Entrega da v0.13.0 | main e tag `v0.13.0` enviadas depois de build, 187 testes e lint sem erro; a release sai pelo GitHub Actions |

Achados ao conferir a seção 3: "Girar" só girava a primeira página marcada (referência a função com a marcação antiga); o arraste podia ser roubado pela rolagem da lista num movimento rápido (o gesto agora consome os movimentos antes da rolagem); girar a tela cancelava o salvar e o backup; um segundo Compartilhar podia misturar arquivos; reabrir pelos apps recentes repetia o Compartilhar.

### Rodada 1: pedido e regras

Comparação item por item com a seção 3.2: tudo presente; as contas foram conferidas por leitura e pelos testes (`ContasNovasTest`, `ArquivosLogicaTest`, `PdfTest`).

- Redimensionar para menos pontos podia gerar um arquivo com mais MB (JPG já muito comprimido): agora baixa a qualidade até caber no tamanho do original, e se não der avisa e não gera.
- Mudar o tamanho da página não mostrava antes e depois: mostra.
- Comprimir imagem maior que a memória diminuía os pontos sem dizer: avisa. Ampliar além da memória é recusado com aviso.
- Raiz de fração no passo a passo sem parênteses ("√16/9"): "√(16/9)".

### Rodada 2: erros e dados

- Um PDF danificado de um jeito que o PdfBox não prevê interrompia a abertura dos outros escolhidos: cada arquivo agora falha sozinho, com o nome dele no aviso.
- Testes novos com 60 PDFs estragados ao acaso, 80 backups estragados, textos feitos para travar as buscas, senha errada, cancelar no meio, Compartilhar e reabrir pelos apps recentes: nada travou e os dados ficaram inteiros.
- Conferido sem mudança: migração 1 para 3 e 2 para 3, backup de formato mínimo, arquivo de backup com campo errado, girar a tela (estado nos ViewModels), falta de espaço, e desfazer da lista de tarefas depois de voltar às listas.

### Rodada 3: uso e aparência

Vistas em imagem (Robolectric, não celular) as telas novas em tamanho normal, com letra 1,5, tela de 320 dp e celular deitado.

- Com letra grande, os botões lado a lado cortavam o texto ("Remov", "Compartilh"): `FtBotoes` agora passa para duas colunas ou uma quando não cabe. Vale para o app todo; campos lado a lado usam `FtLado`.
- Deitado, as duas fileiras de botões de Organizar PDF escondiam as páginas (agora é uma), a página de Assinar não cabia na altura e o relógio do lembrete passava do diálogo (agora digita a hora).
- Sem assinatura salva, "Desenhar assinatura" ficava depois da página: subiu.
- Textos mais curtos em Reduzir, Converter, Separar e "Medir com o app aberto"; "Sobra 1 em branco" no singular.
- Leitor de tela: arrastar tem as ações "Mover para antes" e "Mover para depois"; assinatura tem ações para mover; botões com pelo menos 48 dp.

### Rodada 4: desempenho

Medido no computador (JVM), não no celular.

- Rolar depressa um PDF comprido punha na fila páginas que já tinham saído da tela: a espera agora pode ser cancelada. Fechar o PDF esperava a página em desenho na thread da tela: passou para outra.
- PDF de 97 MB: juntar 120 páginas em 1,2 s e comprimir 60 em 5,8 s, com pico de 126 MB de memória. Número de 18 dígitos: o pior caso sai em menos de 5 s com folga (todos os do teste juntos).
- Bateria: nada novo roda em segundo plano (o lembrete é um alarme do sistema), e "Medir com o app aberto" vem desligado.
- APK de release sem assinatura: 41.847.043 bytes, contra 41.350.485 da v0.12.0 (1,2% a mais). Nenhuma biblioteca nova.

### Rodada 5: revisão final

- Das 143 ferramentas, 140 abriram e foram vistas em imagem; mapa, info de hardware e armazenamento não abrem no Robolectric porque ele não tem a biblioteca nativa, a tela e o disco de verdade.
- Em Moedas, "exatamente" quebrava no meio da palavra: foi para o título.
- Procurado código sem uso nos arquivos novos e o que sobrou das ferramentas removidas: nada a tirar (`Textos.inverter` continua, a cifra Reverso usa).
- Textos sem travessão, créditos com a licença do Bouncy Castle, README, CLAUDE.md, PENDENCIAS.md e notas conferidos.

Onde está o código: `base/arquivos/` (PDF, imagem, OCR, copiar e salvar), `ui/ferramentas/arquivos/` (telas; `Sessao.kt` é o ViewModel comum), `ui/componentes/Arrastar.kt` (arrastar), `dados/Tarefas.kt`, `dados/Backup.kt`, `servicos/Lembretes.kt`.

## Sessão de 24/12/2026 (v0.12.0)

Início: 24/12/2026, 18:09 UTC (15:09 de Brasília). Ponto de partida: tag `pre-melhorias` (v0.11.0). Versão a publicar no fim: v0.12.0.

Ciclo por área: criticar, pesquisar, implementar, verificar (build, testes, lint, capturas), commit e push.

| Área | Rodada 1 | Rodada 2 |
| --- | --- | --- |
| Bateria | feita | só o visual (capturas) |
| Uso de dados por app | feita | só o visual (capturas) |
| Rede | feita | feita (código revisto; monitor de hosts) |
| NFC | feita | feita (código revisto, sem mudanças) |
| Sensores e medições | feita | feita |
| Tela inicial e busca | feita | feita |
| Navegação | feita | não |
| Configurações | feita | não |

Encerrada a pedido do André antes do critério de três ciclos seguidos sem achados.

### O que mudou

- **Infra:** capturas de tela com Roborazzi (`CapturasTest`); notificação abre a própria ferramenta.
- **Bateria:** corrente 0 conta como medida; standby encerra com resultado se parar antes, e não roda no carregador; teste de saúde reconhece o limite de carga (80/85%); capacidade salva sozinha ao fim da carga; teste de carregador com janela limpa; tempo por app pelos eventos do sistema; toque certo nas barras dos gráficos.

- O resto está em `docs/versoes/v0.12.0.md`.

### Sugestões grandes (não implementadas)

- "Medir com o app aberto" vem ligado e mantém o GPS ligado em qualquer tela: gasta bateria. (Feito na v0.13.0.)
- Corrigir no próprio Open Design o `OdLeitura`, que reserva um dígito inteiro para a vírgula.
- Cópia de segurança e restauração dos dados do app num arquivo.
- Ordenar os favoritos arrastando.
- Mostrar no mapa o trajeto gravado.
