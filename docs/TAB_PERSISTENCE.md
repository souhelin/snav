# Abas — etapa 2: persistência nativa

## Escopo e API oficial

Esta etapa complementa o [gerenciamento da etapa 1](TAB_MANAGEMENT.md), sem
implementar miniaturas, indicadores ou otimizações de captura da etapa 3.
Não cria outro gerenciador de sessões: a lista `BrowserTab` e o
`GeckoEngineController` continuam sendo os donos das abas/sessões.

O GeckoView **161.0.20261130185826** permanece inalterado. Na fonte oficial
[`FIREFOX_161_0_RELEASE/GeckoSession.java`](https://github.com/mozilla-firefox/firefox/blob/FIREFOX_161_0_RELEASE/mobile/android/geckoview/src/main/java/org/mozilla/geckoview/GeckoSession.java),
`SessionState.toString()` e `SessionState.fromString(String)` formam a API pública
suportada de serialização. A aplicação usa essas APIs e o `restoreState` existente.
Não faz marshalling manual de `Parcelable`, não inventa um binário do Gecko e não
edita o JSON interno do estado. O envelope de arquivo abaixo pertence ao Snav,
não é um novo formato de sessão.

## Dados e restauração

- Cada aba tem UUID lógico estável; duplicatas e novas abas têm IDs novos.
- Os metadados normais existentes (`browser_tabs_v1`) continuam contendo
  título, URL, ordem e modo desktop, agora com ID. O índice antigo é mantido e
  a seleção também é registrada por ID, para sobreviver à filtragem de entradas
  inválidas. Dados antigos sem ID são migrados sem recriar abas duplicadas.
- Metadados persistidos são a autoridade; um Bundle antigo não pode ressuscitar
  uma aba fechada/limpa depois de sua captura. O Bundle guarda apenas metadados,
  não estados nativos grandes sujeitos ao limite de transação Binder.
- `TabStateStore` é apenas I/O: estados são copiados em memória, serializados,
  criptografados e gravados numa fila de trabalho; leitura/decriptação/parsing
  também ocorrem fora da main thread. As gravações são agrupadas por 400 ms.
- Eventos nativos de estado da aba ativa **e** das abas em segundo plano
  alimentam checkpoints, mesmo sem alteração de título/URL. Pausa, salvamento
  de instância e destruição solicitam flush/checkpoint sem bloquear a UI.
- A sessão inicial aguarda a leitura assíncrona antes de carregar a página, sem
  primeiro carregar a URL e depois restaurar o mesmo documento. Abas em segundo
  plano permanecem sem sessão materializada até a seleção.
- Um estado só é aplicado se ID, URL e entrada atual do histórico nativo
  corresponderem. Se o usuário já navegou, fechou a aba ou destruiu a Activity,
  o callback pendente não substitui a navegação nem recria a aba.
- Estado ausente, corrompido, grande demais ou chave indisponível resulta em
  restauração somente da URL HTTPS válida, nunca bypass de segurança.

## Segurança e limites

O snapshot nativo pode conter dados sensíveis de navegação/formulários. Por isso:

- O arquivo `no_backup/tab-checkpoints-v1.enc` usa AES-GCM autenticado, IV aleatório
  e chave não exportada pelo Android Keystore, sem dependência adicional. Não
  existe fallback de escrita em texto puro. `AtomicFile` preserva o checkpoint
  anterior em caso de escrita incompleta.
- O arquivo fica no armazenamento interno excluído de backup; o manifesto já
  desativa backup. Os metadados de título/URL continuam no SharedPreferences
  interno existente, não são criptografados por esta etapa e não equivalem a
  proteção contra acesso a um aparelho desbloqueado/root. Nada é enviado a um
  serviço externo nem incluído em logs pelo componente de persistência.
- Abas anônimas são excluídas **antes** da coleta/cópia para disco e não recebem
  restauração. Recentes da etapa 1 continuam somente em memória. Identificadores
  novos e correspondência por URL impedem associação a estados de abas removidas.
- Limite de 12 abas, 256 Ki caracteres por estado nativo e 4 MiB por arquivo.
  Estados que não caibam não são gravados: a recuperação pode usar a URL ou
  um checkpoint durável anterior ainda válido, não o estado excedente.
- Flush do Gecko e gravação em disco são assíncronos: um SIGKILL/falta de energia
  antes do checkpoint durável pode perder alterações recentes. A recuperação é
  do **último estado gravado**, não uma garantia de preservar cada tecla/ação.
- Estado nativo não garante restauração perfeita de formulários, mídia, páginas
  com POST, sites alterados ou histórico entre versões futuras do Gecko. Perda
  da chave/arquivo e incompatibilidade do estado também levam ao fallback URL.
- Não há garantia de apagamento forense de blocos antigos: exclusão de uma aba
  retira sua associação nos metadados imediatamente e seu estado no próximo
  checkpoint. Limpar dados/fechar todas não pode recuperá-la por um Bundle antigo.
- Nenhuma nova permissão, dependência, configuração de assinatura, cor, ícone,
  tipografia ou estrutura visual. Políticas de cookies/TLS/isolamento mantidas.

## Testes

- `TabStateStoreUrlTest`: unitários de validação de URLs/metadados.
- `TabPersistenceTest`: histórico real após recriação da Activity, IDs/migração,
  seleção/desktop, adulteração GCM com fallback, exclusão de estados privados
  realmente carregados, limpeza e prioridade de navegação do usuário sobre uma
  leitura de restauração pendente.
- `TabProcessDeathTest`: fases separadas `seed`/`restore`, executadas pelo script
  `tab-process-restore-test.sh` num emulador descartável. Entre as fases o host
  relança o aplicativo fora do runner e envia SIGKILL ao PID principal real.
  A verificação roda em outro processo e confere duas abas/históricos
  independentes, seleção, ordem, modo desktop e ausência de abas privadas.
  Os checkpoints são aguardados na preparação; o teste não promete recuperação
  de eventos que ainda não foram gravados. Não é só `ActivityScenario.recreate()`.
- O job principal exclui essa classe multifase da execução automática não
  ordenada e executa explicitamente ambas as fases, sem skips/asserts removidas.
  O script valida o resultado da instrumentação, não só o exit code do `adb`.
- Testes Python conferem invariantes e exercitam o script com ferramentas falsas;
  não substituem o Gecko real, Android Keystore nem a morte real do processo.

Build/testes Android locais tentados: indisponíveis por falta de Java/JAVA_HOME.
Resultados Android desta revisão devem ser obtidos no CI. Não foi feita análise
de heap de longa duração nem validação de perda física de energia/disco cheio.

## Resultado confirmado

Código validado: **`042afbb`**, sem mudanças posteriores de produção nesta entrega.

- [Android PR verification — PR 47645824891](https://github.com/souhelin/snav/actions/runs/47645824891):
  todos os jobs passaram (`verify`, `emulator`, `material-legacy`).
- [Android PR verification — push 47645821200](https://github.com/souhelin/snav/actions/runs/47645821200):
  todos os jobs passaram.
- [GeckoView Android build 47645824966](https://github.com/souhelin/snav/actions/runs/47645824966): passou.
- Os **6 testes novos** de `TabPersistenceTest` e as **2 fases** de
  `TabProcessDeathTest` passaram na API 35, inclusive SIGKILL real, prioridade de
  navegação do usuário, troca de abas antes de terminar a leitura, autenticação
  GCM rejeitando adulteração e exclusão de um estado privado realmente carregado.
- Os **2 unitários novos** de `TabStateStoreUrlTest` passaram no job `verify`,
  junto dos unitários existentes e `assembleDebug`. O job API 29 mantém a seleção
  preexistente de testes; não se afirma que toda a nova cobertura rodou nessa API.
- Local: **39 testes Python passaram**, parsing de **67 Java/84 XML**, shell
  `bash -n` e whitespace dos arquivos desta alteração passaram. O parser não é
  prova de compilação Android; essa evidência vem dos jobs acima.

A primeira rodada passou nos testes da suíte principal, mas não iniciou a fase
multifase porque o Gradle havia desinstalado os pacotes de teste. O script foi
corrigido para reinstalar os mesmos APKs construídos antes das fases. Nenhum teste
existente foi removido ou enfraquecido para aprovar a entrega. Permanecem os
avisos não fatais já existentes sobre versões das Actions.
