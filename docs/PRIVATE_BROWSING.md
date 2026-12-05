# Navegação anônima nativa — GeckoView 161

## Implementação e acesso

`Nova aba anônima`, no menu principal (início/página) e no menu de abas, chama
um único fluxo de criação. Reutiliza a mesma tela inicial, pesquisa, GeckoView,
barra, leitor e navegação. A tela inicial mostra “Anônimo” e a explicação de
“Navegação anônima”; a barra e os cartões de abas recebem identificação textual.
O símbolo `domino_mask` é Material Symbols Rounded oficial, 24 px, do mesmo
commit Google `10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7`, Apache-2.0.
Não há nova paleta, redesenho da interface normal nem nova biblioteca.

Os atalhos e as sugestões de histórico/pesquisas normais não são exibidos na
entrada privada. O botão `Nova aba` continua criando uma aba **normal**; links,
imagens e popups de sites privados permanecem privados. Links externos Android
são abertos em navegação normal, sem reutilizar uma sessão privada.

## Isolamento e dados

- Cada aba usa `GeckoSessionSettings.Builder.usePrivateMode(true)` **antes de
  abrir a GeckoSession**. Não é um WebView, perfil normal limpo a posteriori,
  substituto do Gecko ou modo visual simulado.
- Um `contextId` aleatório, em memória, é compartilhado somente pelas abas de
  uma mesma sessão anônima. O bit nativo de navegação privada continua ativo;
  contextos por si só **não** substituiriam esse bit. Uma nova sessão anônima
  ganha outro contexto, mesmo que a limpeza nativa anterior ainda esteja sendo
  processada. Sessões normais não recebem esse contexto.
- Cookies, cache e armazenamento de sites privados seguem o modo privado do
  Gecko. O Snav não serializa o estado/URL/título privado em preferências nem
  em `savedInstanceState`, não adiciona visitas/pesquisas ao histórico e não
  captura miniaturas privadas. Não há implementação própria de cookies/cache.
- O encerramento fecha todas as GeckoSessions privadas e chama exclusivamente
  `StorageController.clearDataForSessionContext` para o contexto encerrado.
  Essa API oficial é `void`: despacha a limpeza, **não fornece confirmação de
  conclusão nem promessa de apagamento forense**. Nunca se chama limpeza global
  para fingir limpeza privada. A ação de limpar um site, em uma aba anônima,
  oferece encerrar toda a sessão privada em vez de apagar a origem normal.
- Pedidos de permissão usam o contexto e o indicador privado nas consultas
  nativas. Notificações web e armazenamento persistente são negados no privado.
  Consentimentos de câmera/microfone/localização continuam contextuais, HTTPS e
  dependentes do Android; são cancelados ao encerrar a sessão. Não é concedida
  permissão privada permanente via `setPrivateBrowsingPermanentPermission`.
- `FLAG_SECURE` permanece ativo enquanto houver abas privadas (incluindo a
  grade mista). Autofill/Content Capture Android são desativados no GeckoView
  selecionado em modo privado; o teclado recebe `NO_PERSONALIZED_LEARNING`.
  A entrada de pesquisa é limpa na troca entre modos. Os diagnósticos do app
  não gravam mensagens/stack traces de exceção durante uma sessão privada.
- Não são oferecidas ações/popups normais de extensões sobre páginas privadas.
  A instalação por link privado exige usar uma aba normal. O Snav não concede
  automaticamente acesso privado a extensões. A navegação normal e o gerenciador
  existente permanecem disponíveis.

## Notificação e ciclo de vida

`PrivateBrowsingService` tem responsabilidade exclusiva de ciclo de vida e
notificação; as sessões continuam em `GeckoEngineController`, no runtime
compartilhado existente. Não abre outro GeckoRuntime/processo de navegação,
não possui executor de navegação e não usa wake lock.

É um serviço de primeiro plano `specialUse` (Android 14+) porque a sessão
privada iniciada explicitamente pelo usuário precisa manter uma notificação
acionável e receber remoção da tarefa. As permissões adicionadas são somente
`FOREGROUND_SERVICE` e `FOREGROUND_SERVICE_SPECIAL_USE`; o manifesto justifica
seu uso. O canal de sessão é separado do canal de sites e do de downloads.
`POST_NOTIFICATIONS` já existia. A Play Store pode exigir declaração/revisão de
FGS specialUse; aprovação da loja não é demonstrada por um build.

Antes de abrir a primeira aba privada, o app verifica permissão e canal. No
Android 13+, solicita a permissão se necessário; sem autorização/canal visível,
**não inicia silenciosamente uma sessão sem notificação**. A UI explica como
permiti-la. Se o usuário bloquear as notificações durante a sessão, o retorno
ao app encerra as abas privadas.

A notificação é contínua, silenciosa e secreta na tela bloqueada; contém apenas
texto genérico de sessão, nunca URL/título de página, termo pesquisado ou nome
de arquivo. Seu `PendingIntent` é explícito e imutável, para receiver não
exportado. Toque (ou remoção pelo sistema quando permitida) fecha **somente**
as abas privadas, remove a notificação e para o serviço. O serviço e receiver
não aceitam comandos externos exportados.

Fechar a última aba privada, usar `Encerrar navegação anônima`, sair por Voltar,
finalizar/remover a tarefa ou destruir/recriar a Activity fecha o grupo privado.
Ele não é restaurado após recriação ou morte do processo; `START_NOT_STICKY`
impede reinício do serviço para ressuscitar uma sessão. Sair momentaneamente
para outro app não significa sair completamente: as sessões ficam inativas,
a mídia privada é suspensa e a notificação continua permitindo encerrá-las.
Apenas a seleção visível recebe ativação/foco. Não se promete congelar todos
os timers/requisições internos do Gecko por `setActive(false)`.

## Arquivos, downloads e saídas explícitas

A navegação anônima não é uma sandbox contra ações explícitas de exportação:

- Downloads continuam exigindo confirmação. No privado, o aviso explica que
  arquivos **concluídos** na pasta Downloads permanecem após encerrar a sessão.
  Downloads privados não colocam nomes/URLs em notificações de download nem
  na lista de transferências em memória compartilhada com a UI normal.
- Respostas de download/imagem privadas são registradas em memória e fechadas
  no encerramento; workers revalidam a sessão antes de gravar/publicar. Arquivos
  incompletos são removidos no tratamento de cancelamento/erro. Downloads
  normais não são cancelados pela limpeza privada.
- Cópias temporárias de upload/câmera privadas são separadas em diretórios
  aleatórios `site_uploads/private-*`, não usados por uploads normais. Sua
  geração é invalidada no encerramento; a limpeza é enfileirada no worker após
  operações em andamento e callbacks antigos não completam uma nova seleção.
- Imagens privadas copiadas/compartilhadas usam o staging existente, são
  removidas na limpeza e têm grants FileProvider revogados. Restos privados de
  upload/imagem de uma interrupção anterior são removidos na próxima abertura.
- Favoritos salvos, arquivos exportados e conteúdo copiado/compartilhado por
  decisão do usuário podem permanecer no sistema ou em outros aplicativos.
  Não é possível apagar cópias já recebidas por terceiros. A tela privada
  explica esses limites; não altera arquivos originais escolhidos para upload.

Nenhum Android app pode garantir callbacks de limpeza quando o sistema mata
abruptamente o processo, no force-stop ou na perda de energia. O estado nativo
privado não é restaurado; resíduos de arquivos temporários podem exigir a
limpeza da próxima abertura. Tampouco se promete apagamento físico seguro do
armazenamento. Downloads explicitamente exportados não são dados secretos
protegidos contra o proprietário do dispositivo/sistema operacional.

## APIs verificadas e testes

Dependência preservada: `org.mozilla.geckoview:geckoview:161.0.20261130185826`.
Assinaturas conferidas nas fontes oficiais `FIREFOX_161_0_RELEASE`:

- `GeckoSessionSettings.Builder.usePrivateMode`, `contextId`,
  `suspendMediaWhenInactive`, `getContextId`;
- `StorageController.getPermissions(uri, contextId, privateMode)` e
  `clearDataForSessionContext`;
- `GeckoSession.close` e modo privado nativo já integrado.

Fontes: [GeckoSessionSettings.java](https://github.com/mozilla-firefox/firefox/blob/FIREFOX_161_0_RELEASE/mobile/android/geckoview/src/main/java/org/mozilla/geckoview/GeckoSessionSettings.java)
e [StorageController.java](https://github.com/mozilla-firefox/firefox/blob/FIREFOX_161_0_RELEASE/mobile/android/geckoview/src/main/java/org/mozilla/geckoview/StorageController.java).
A tag serve para conferir a API, não como alegação de binário idêntico ao Maven.

- `PrivateBrowsingTest`: entradas nos dois menus, identificação de modo,
  sessão nativa/contextos, nova aba normal, notificação real e seu PendingIntent,
  fechamento seletivo, arquivos temporários, ausência de persistência em
  histórico/preferências/estado Android, recriação, última aba, término da
  tarefa, aviso e cancelamento de download privado incompleto.
- `PrivateGeckoIsolationTest`: cookies/localStorage e CacheStorage reais em DOM
  HTTPS com marcadores aleatórios sintéticos em `https://example.com/`.
  Verifica isolamento bidirecional normal/privado, compartilhamento somente
  entre abas do mesmo grupo, fechamento/reabertura sem dados anteriores e
  preservação do estado normal. CacheStorage pode ser negado pelo próprio modo
  privado; nesse caso é verificada a ausência de exposição do cache normal.
  A sondagem usa uma extensão built-in de teste com native messaging por sessão,
  empacotada somente no debug com `-PsnavEmulatorTest` e removida no `finally`.
  Não há exceção TLS nem ponte JavaScript na produção. O teste requer rede e
  falha se o fixture HTTPS não carregar.

- Suíte preexistente: navegação, permissões, upload, leitores, extensões,
  bibliotecas, pesquisa, configurações e temas. O job legado inclui também os
  testes de UI privada para exercitar o serviço antes do Android 14.

### Resultado registrado

CI da implementação `35f9b3bb2bcbb4636dcc83806d9c0074cf0622d0`:
[Android PR verification, execução 47578372499](https://github.com/souhelin/snav/actions/runs/47578372499).
Os três jobs concluíram com **sucesso**:

- `verify`: 20 testes Python de política/infraestrutura, testes unitários Android
  e `:app:assembleDebug` via wrapper, Java 17.
- `emulator`: suíte instrumentada no Android 15/API 35, incluindo o teste DOM
  real de cookies/localStorage/CacheStorage, encerramento por PendingIntent,
  término da última aba/tarefa e cancelamento de download privado.
- `material-legacy`: UI Material e `PrivateBrowsingTest` no Android 10/API 29.
  O método Android de Content Capture é chamado somente na API 30+; Autofill
  e `FLAG_SECURE` continuam aplicados conforme suporte da plataforma.

As rodadas anteriores detectaram um timeout de promoção do foreground service,
a chamada incompatível de Content Capture na API 29 e problemas do harness de
testes; foram corrigidos antes desta rodada verde. Não foram removidas as
asserções de foco dos testes preexistentes, que também passaram nesta rodada.
O teste baseado em `appops POST_NOTIFICATION ignore` não alterava de fato o
estado observado pelo Android; foi retirado em vez de registrar falsa cobertura
para permissão negada. A verificação manual desse cenário continua pendente.

Localmente, os 20 testes Python, análise sintática Java/XML e `node --check`
do fixture passaram. `./gradlew assembleDebug` foi tentado, mas o sandbox não
tem Java/JAVA_HOME; o resultado de compilação acima é do CI, não local.
Não foi executada nem assinada build release nesta tarefa.

Essa cobertura demonstra os fluxos exercitados, não apagamento forense, auditoria
completa de todos os stores Gecko (por exemplo IndexedDB/Service Workers) ou
compatibilidade com todos os fabricantes. Esses stores usam o mesmo modo
privado nativo; não foram substituídos por armazenamento próprio do aplicativo.

Revisão do escopo: sem nova dependência/engine, credenciais ou endpoint de
execução; HTTPS, validação de certificados, backup desativado e isolamento do
Gecko preservados. Requer ainda validação manual de TalkBack, fontes grandes,
permissão/canal de notificação negados, task manager/force-stop e políticas de
bateria em OEMs. Não confundir navegação privada com anonimato de rede: sites,
logins, provedor/rede e arquivos deliberadamente entregues a terceiros ficam
fora dessa proteção.
