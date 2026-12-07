# Cores dinâmicas e mensagens

O Snav usa as cores dinâmicas do Material Components para Android quando o
sistema e o fabricante as oferecem (Android 12 ou posterior). A preferência
**Cores dinâmicas** nas configurações permite voltar à paleta do Snav; ela é
salva e a Activity é recriada para aplicar a escolha. Em aparelhos não
compatíveis, o controle fica indisponível e a paleta do Snav é usada. O modo
claro ou escuro segue a configuração do dispositivo. As cores são aplicadas à
interface do navegador, não ao conteúdo dos sites nem ao ícone temático do
launcher, cuja opção é independente.

O Snackbar do Material é exibido na parte inferior para feedback breve e pode
ser dispensado por arrasto. Ao desafixar um atalho, **Desfazer** tenta fixá-lo
novamente, respeitando o limite de quatro atalhos; caso não seja possível, uma
mensagem informa o resultado. O tempo de exibição é gerenciado pelo componente,
incluindo ajustes de acessibilidade do Android. Operações que exigem decisão ou
alertas mais longos continuam usando seus fluxos existentes.

`MaterialFeedbackTest` verifica a ação do Snackbar e o contraste das cores de
superfície nos modos de cor disponíveis no emulador. Testes em dispositivos,
com papel de parede, modo escuro, leitor de tela, teclado e diferentes versões,
ainda são recomendados.

## Migração completa do feedback para Snackbar

Todos os 52 pontos de uso próprio de `Toast` foram substituídos: 47 na
`MainActivity`, um no gerenciador de extensões e quatro nos utilitários. As
mensagens e a distinção entre duração curta/longa foram preservadas. As ações
existentes, como **Desfazer**, continuam disponíveis. Os avisos de rastreamento
e Do Not Track também passam pelo mesmo caminho de apresentação.

A implementação usa **Material Components para Android Views**, já presente
no projeto, sem migrar telas para Compose ou adicionar dependências. Segue as
referências de [Material 3](https://m3.material.io/components/snackbar/overview)
e [Android Developers](https://developer.android.com/develop/ui/compose/components/snackbar?hl=pt-br):
feedback breve na parte inferior, duração gerenciada pelo componente e ação
opcional. O exemplo Compose é uma referência de comportamento, não a API
utilizada para reescrever o app.

### Janela, ciclo de vida e compatibilidade

- `SnavSnackbar` centraliza criação, despacho para a thread principal e seleção
  do contêiner. Dá preferência ao diálogo ou folha inferior visível; caso não
  haja modal aberto, usa o CoordinatorLayout existente da Activity. Os painéis
  internos continuam sob esse mesmo host.
- A janela é selecionada **depois** de o listener de clique retornar, para que
  uma confirmação já fechada não receba uma mensagem invisível. O rastreamento
  de diálogos não substitui seus callbacks de cancelamento/fechamento, inclusive
  os callbacks que encerram sessões GeckoView ou recusam permissões.
- Referências de Activity, Dialog e Snackbar são fracas. Ao pausar a Activity,
  o Snackbar é dispensado e ações antigas não executam operações após a saída
  da tela. Não há fila persistente de mensagens para reproduzir ao retomar.
- Chamadas de utilitários com ContextWrapper são associadas à Activity. Com
  Application context, só há exibição se existir uma janela do Snav retomada.
  Sem janela em primeiro plano, a mensagem não é exibida; Snackbar não é uma
  notificação do sistema. As notificações já existentes de downloads não foram
  removidas ou substituídas por esse mecanismo.
- A auditoria de 05/12/2026 removeu os wrappers de feedback antigos, sem
  consumidores em produção. Os testes agora exercitam diretamente `SnavSnackbar`
  e `MainActivity.showFeedback`, preservando a cobertura de ContextWrapper,
  Application context, thread de trabalho e ciclo de vida.
- Diálogos de confirmação, permissões, alertas HTTPS e revisões de instalação
  continuam sendo diálogos. Um Snackbar informativo não concede permissões,
  inicia downloads automaticamente ou substitui uma decisão de segurança.

### Segurança, privacidade e limitações

Não foram adicionados permissões, serviços, armazenamento, logs de mensagens,
telemetria ou chamadas de rede. Não há janela flutuante nem uso de permissão de
sobreposição. Strings existentes podem conter nomes de arquivos e continuam
visíveis apenas como feedback da operação; não passam a ser gravadas ou
enviadas. A alteração não modifica HTTPS/TLS, assinatura de XPI, isolamento de
origem ou as APIs do GeckoView. A revisão do diff não equivale a uma auditoria
completa nem prova que o app é livre de vulnerabilidades.

`SnackbarFeedbackTest` cobre a Activity, utilitários legados, contexto de
aplicação/thread de trabalho, alternância entre diálogo/folha/Activity,
feedback de extensão e pausa/retomada com ações antigas. `MaterialFeedbackTest`
continua cobrindo a ação de Snackbar e o tema. O teste local de política impede
novos usos da API Toast e criação de Snackbar fora do helper compartilhado.

Ainda é necessária validação visual em aparelho: teclado/IME, modo claro e
escuro, TalkBack, fonte ampliada, transições entre janelas e mensagens longas.
Gestos de dispensa dependem do contêiner Material usado pela janela; o teste
não garante acessibilidade completa ou todos os dispositivos/fabricantes.
