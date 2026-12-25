# Progresso das rodadas de melhorias

## Rodada de dezembro (v0.13.0), a partir de 25/12/2026

Ponto de partida: tag local `antes-rodada-dez-2026` (v0.12.0). Etapa atual: itens da seção 3 escritos, conferindo testes e telas.

| Item | Situação |
| --- | --- |
| Remover Dividir despesas, Velocidade por acelerômetro, Inverter texto e Letras estilizadas | feito |
| Grupo PDF e arquivos: Organizar, Assinar, Converter, Reduzir, Proteger, Extrair dados | escrito, falta conferir as telas |
| Receber PDF e imagem pelo Compartilhar | escrito, falta conferir a tela |
| Scanner e OCR: não perdem as páginas ao girar, aceitam foto da galeria, ligam com o grupo novo | escrito |
| Analisar número, Equações, Lista de tarefas | escrito, falta conferir as telas |
| Backup e restauração num arquivo | feito, com testes |
| Trajeto gravado no mapa | feito (o mapa não aparece nas capturas: só dá para ver no celular) |
| Reordenar favoritos arrastando | feito |
| "Medir com o app aberto" desligado por padrão | feito |
| Cinco rodadas de autocrítica | não começaram |
| Entrega da v0.13.0 | não começou |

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
