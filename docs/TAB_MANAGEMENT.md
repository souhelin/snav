# Gerenciamento nativo de abas — etapa 1

> Este documento registra a entrega da etapa 1. A persistência ampliada da
> etapa 2 e seus resultados estão em [TAB_PERSISTENCE.md](TAB_PERSISTENCE.md).
> A entrega posterior da etapa 3 (progresso/miniaturas) está em
> [TAB_EXPERIENCE.md](TAB_EXPERIENCE.md).

## Inspeção e escopo

A branch já usava uma `GeckoSession` por aba materializada, um único
`GeckoRuntime`, delegates por sessão e a lista `browserTabs` da `MainActivity`.
`switchBrowserTab`/`activateSelectedBrowserTab` preservam as sessões abertas;
`GeckoEngineController.closeTabSession` descarta a sessão e aciona a limpeza e os
listeners existentes. Abas restauradas dos metadados são materializadas quando
selecionadas. A pesquisa, nova aba normal/anônima, fechamento individual/todas,
contador e notificações privadas já existiam e não foram recriados.

Esta entrega cobre **somente gerenciamento (etapa 1)**. Não implementa a etapa 2
(persistência ampliada/recuperação de processo) nem a etapa 3 (miniaturas,
indicadores de carregamento ou otimizações de captura).

## Operações adicionadas

- **Reordenar:** segurar e arrastar um cartão sobre outro, fora da pesquisa. O
  objeto inteiro é movido na mesma lista; a seleção é recalculada por identidade.
  Não se seleciona, restaura nem recarrega uma sessão durante a reorganização.
  A ordem e o índice normal selecionado são gravados pelo mecanismo de metadados
  existente. Há ações de acessibilidade “Mover aba para antes/depois”.
- **Duplicar aba atual:** no menu existente de abas. Cria uma nova aba/sessão pelo
  controlador existente, no mesmo modo normal/privado e com o modo desktop da
  origem. Copia o último `SessionState` nativo disponível em memória; sem estado
  correspondente à URL atual, abre a URL (não restaura um documento anterior). Não compartilha a sessão nem a miniatura da origem.
- **Fechar outras abas:** mantém a sessão exata selecionada e encerra todas as
  demais, inclusive privadas, pelos caminhos nativos de descarte já existentes.
- **Reabrir última aba fechada:** no mesmo menu, quando houver uma aba normal
  recente. A pilha LIFO guarda até 12 snapshots sem sessões abertas ou bitmaps,
  somente durante a vida da Activity. Fechar individualmente, fechar outras e
  fechar todas alimentam essa pilha. Repetir a ação recupera as anteriores.
  O limite de 12 abas abertas não consome o snapshot quando impede reabrir.

Os botões de selecionar/fechar resolvem o índice atual a partir da identidade da
aba, inclusive se uma referência antiga do cartão sobreviver à reordenação.
O menu recebeu rolagem para acomodar as ações adicionais sem cortar opções.
Não houve mudança de paleta, ícones existentes, tipografia ou grade.

## Privacidade, ciclo de vida e limites

- Abas anônimas **nunca entram na pilha de recentes**, inclusive em fechamentos
  em lote. Duplicatas privadas continuam com `usePrivateMode`, contexto nativo
  privado e notificação/encerramento já existentes. Nada privado é persistido.
- Snapshots normais de recentes não são serializados nem enviados a serviços.
  São descartados ao destruir a Activity e na limpeza dos dados de navegação.
  O payload de arraste é vazio e local: não contém URL/título nem flag global.
- O estado nativo é assíncrono: o último snapshot disponível pode não conter a
  navegação/formulário mais recente. A cópia usa apenas o construtor público
  `GeckoSession.SessionState(SessionState)` e o `restoreState` já existente.
  Não promete reconstrução exata de toda página nem sobrevida dos recentes à
  recriação da Activity/morte do processo. Não há `Parcel` manual ou binário novo.
- Persistência atual continua sendo título/URL/desktop/ordem/índice das abas
  normais. Nenhuma recuperação ampliada de processo foi antecipada nesta etapa.
- Sem novas dependências, permissões, configuração de assinatura ou versão do
  GeckoView (mantido `161.0.20261130185826`). Sem enfraquecimento de HTTPS/TLS,
  isolamento, permissões, downloads ou tratamento de falhas do processo Gecko.
- Não foi realizada análise de heap de longa duração nem auditoria universal de
  vazamentos. A revisão e os testes verificam ausência de sessões/bitmaps nos
  snapshots e descarte de sessões; não equivalem a prova geral de ausência de
  vazamentos em todo o aplicativo.

## Verificação

`TabManagementTest` cobre identidades e seleção na reordenação, ordem no
armazenamento existente/recriação da Activity, menu de duplicar/reabrir/fechar
outras, modo desktop, pilha limitada/LIFO, limite de 12, isolamento privado,
pesquisa após reorganização, callbacks após fechamento, ações de acessibilidade,
arraste por eventos reais de ponteiro e histórico nativo com páginas HTTPS.
Os testes Python de política conferem invariantes adicionais sem executar Gecko.

Execução local de `./gradlew :app:testDebugUnitTest :app:assembleDebug
:app:connectedDebugAndroidTest` tentada: bloqueada antes da compilação por falta
de Java/JAVA_HOME neste ambiente. Resultados Android devem ser conferidos na
rodada do CI correspondente; não são inferidos de testes estáticos.

### Resultado confirmado no CI

Código validado: **`95f7df7`**.

- [Android PR verification — push 47637709412](https://github.com/souhelin/snav/actions/runs/47637709412):
  `verify`, `material-legacy` (API 29) e suíte completa `emulator` (API 35) passaram.
- [Android PR verification — PR 47637713109, tentativa 2](https://github.com/souhelin/snav/actions/runs/47637713109/attempts/2):
  todos os jobs passaram. A primeira tentativa teve timeouts HTTPS externos tanto
  nos testes existentes de armazenamento/rastreamento quanto no teste novo de
  histórico; o job foi reexecutado **sem alteração de código ou asserções** e passou.
  A dependência desses testes de rede externa continua sendo uma limitação do CI.
- [GeckoView Android build 47637713112](https://github.com/souhelin/snav/actions/runs/47637713112): passou.
- Os **8 testes novos** de `TabManagementTest` passaram na suíte API 35, incluindo
  arraste real, histórico nativo e rejeição de snapshot de documento anterior.
  O job API 29 continua exercitando sua seleção preexistente de testes; não se
  afirma que os novos testes de abas rodaram também nessa API.
- Localmente: **33 testes Python passaram** (5 novos de política de abas),
  análise sintática de 63 Java/84 XML e verificação de whitespace dos arquivos
  desta alteração passaram. Build/unitários Android foram confirmados pelo CI,
  não pelo parser local. Permanecem avisos não fatais de depreciação das Actions.
