# Contexto nativo, busca e abas privadas

## Implementação

- GeckoView **160.0.20261116130455**, sem mudanças internas ou dependências novas.
  `ContentDelegate.onContextMenu` → `WebContextActions` → diálogo Material3 já
  usado pelo app. Link, imagem e imagem com link são compostos a partir do
  hit-test nativo. O diálogo oferece apenas as operações aplicáveis, fecha ao
  navegar/trocar aba/sair da Activity e rejeita ações de documento obsoleto.
- Texto comum: `BasicSelectionActionDelegate` mantém seleção, selecionar tudo,
  copiar/recortar/colar nativos e acrescenta compartilhar/pesquisar para seleção
  copiável não vazia e não-senha. `title`/`altText` nunca viram texto selecionado.
  Texto de link, quando informado pelo Gecko, tem ações identificadas como tal.
- Copiar **imagem** e compartilhar usam o mesmo fetch Gecko, HTTPS/TLS, sem
  redirects, checagem de status/MIME, timeout de leitura de 30 s, staging em
  cache privado (`ContextImageStore`), limite de 20 MiB por imagem/64 MiB agregado.
  Clipboard recebe `ClipData.newUri`, não a URL nem texto; ACTION_SEND usa
  EXTRA_STREAM + ClipData + concessão temporária de leitura por FileProvider.
  Não há concessão de escrita ou exposição de diretório adicional.
- Download reutiliza confirmação, checagem HTTPS/status, permissão legada,
  progresso, MediaStore e limpeza em erro já existentes. Não pede permissão de
  armazenamento para copiar/compartilhar. O usuário é avisado de que downloads
  explícitos continuam na pasta Downloads após fechar a aba privada.
- Abas privadas: `GeckoSessionSettings.Builder.usePrivateMode(true)` **antes de
  abrir** a sessão, indicação textual na barra/lista de abas; abas normais e
  privadas usam os mesmos delegates/recovery/limite de 12 abas. Novas abas
  abertas pela página herdam o modo; a ação explicitamente normal abre normal.
  Fetch de imagem/download usa `FETCH_FLAGS_PRIVATE` na origem privada.
- Google (padrão e fallback), Brave Search, DuckDuckGo e Bing: endpoints HTTPS
  fixos e consulta codificada em UTF-8. Preferência `search_engine` em Dados;
  seleção única com Cancelar/Salvar e resumo atualizado. Omnibox, sugestões
  locais e pesquisa do texto selecionado reutilizam `buildSearchUrl`. Não se
  acrescentam sugestões remotas, telemetria ou consultas em segundo plano.
- Busca das Configurações: scrim transparente **somente no tema local da
  SearchView**, fundo semântico `colorSurface`, abertura/fechamento instantâneo
  pela API pública (sem morph a partir da barra inferior). O overlay inteiro
  fica INVISIBLE quando fechado, inclusive no fechamento sem animação. Isso
  evita resíduos da camada de scrim que `setVisible(false)` não oculta por si.
  Não muda o escurecimento opcional de páginas nem scrims de outros diálogos.

## Revisão de privacidade e segurança

- Abas privadas não entram em `browser_tabs_v1`, Bundle de restauração, histórico
  de visitas ou pesquisas recentes; GeckoView/campo de endereço não usam o
  estado automático da hierarquia. Estado privado de sessão só vive em memória.
- Não se capturam thumbnails privados nem favicons privados por HTTP separado.
  `FLAG_SECURE` enquanto existir qualquer aba privada evita captura/miniatura
  do sistema. Logs de navegação privada não incluem host/URL. Notificações de
  sites privados são negadas para não chegar à ponte persistente do Android.
  Consultas de permissões usam o namespace privado correto do Gecko.
- Ofertas automáticas de tradução ficam ocultas no modo privado para não
  persistir decisões por site; tradução explicitamente solicitada continua
  usando o fluxo já existente. Aprendizado personalizado do teclado do campo
  de endereços é desaconselhado via IME_FLAG_NO_PERSONALIZED_LEARNING.
- Exportações privadas de imagem são apagadas ao fechar a última aba privada,
  destruir a Activity ou iniciar outra Activity principal após interrupção.
  O URI copiado privado deixa então de ser utilizável. Cache normal expira
  durante o próximo staging (24 h) e é limitado em volume.
- Compartilhar/copiar/baixar é exportação **explícita**: aplicativos receptores,
  clipboard do Android, arquivos salvos e favoritos salvos manualmente não
  fazem parte da limpeza da aba privada. Modo privado não significa anonimato
  de rede; sites/operador e extensões autorizadas continuam sujeitos às regras
  do Gecko. Não se alterou TLS, HTTPS-only, bloqueadores, permissões de extensão,
  isolamento ou armazenamento interno do Gecko para contornar limitações.

## Limites e verificação

Gecko não entrega seleção de texto arbitrário a onContextMenu: usa seu delegate
próprio. URLs `blob:`, `data:`, HTTP, URLs com credenciais e imagens sem resposta
HTTPS/MIME de imagem não são baixadas por ponte JS ou por bypass de TLS. Há aviso
de indisponibilidade/erro; link seguro de imagem local ainda mantém ações de link.
Redirects de imagem são recusados, não seguidos silenciosamente. Aplicativos de
destino precisam aceitar URIs de imagem da área de transferência/compartilhamento.

Testes adicionados: endpoints/codificação/fallback (JVM); composição de ações por
hit-test, callback privado real, Bundle/prefs sem aba privada, flag de janela,
persistência e confirmação/cancelamento do buscador, overlay fechado, cópia pelo
clipboard real, FileProvider com bytes reais/limpeza em erro e composição do menu
de seleção nativa com proteção de senha (instrumentação). Callbacks de contexto são injetados em teste, não um
gesto físico de longa pressão. Seleção/TalkBack, IMEs/OEMs, ambos os temas com
fonte grande, permissionamento Android 26–28 e aplicativos receptores de imagem
precisam também de validação manual. Resultados de execução devem ser informados
separadamente: existência de teste não significa aprovação nem teste físico.
