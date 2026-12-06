# Histórico de alterações — Snav Browser

Este arquivo registra mudanças confirmadas no repositório em ordem cronológica decrescente. Itens de especificação histórica permanecem identificados separadamente dos recursos implementados.

## Não lançado — Extensões

- O gerenciador nativo abre o catálogo da Mozilla em uma aba, mantém a instalação por arquivo XPI e os controles das extensões instaladas. A disponibilidade da instalação pelo site depende da Mozilla e deve ser verificada em dispositivo.
- Corrigida a colisão entre os códigos de retorno do seletor XPI e da escolha de navegador padrão.

## Não lançado — Site de computador

- Opção no menu de navegação para alternar o user agent e o viewport do Gecko entre computador e celular, com recarregamento e preferência independente por aba.

## Não lançado — Navegador padrão

- Registro de links HTTP e HTTPS e tratamento de intents externos na abertura e em Activity existente, com abas preservadas e confirmação antes de tentar HTTPS para links HTTP.
- Opção em **Ferramentas > Navegador padrão** para solicitar a escolha no Android ou abrir as configurações de aplicativos padrão, com estado consultado no sistema.
- O seletor de outro navegador exclui a própria Activity do Snav. Adicionados testes instrumentados para intents, retomada e confirmação HTTP; a execução em dispositivo/CI continua necessária.

## 2026-12-01 — Redesenho em Material Design 3 Tradicional, barra dinâmica fluida, vídeo em tela cheia/PiP, tela dedicada de pesquisa e remoção do Unsplash

### Adicionado
- **Tela dedicada de pesquisa em Material Design 3 Tradicional (`tela_pesquisa`)**: cabeçalho adaptativo com botão voltar e pílula de entrada MD3 (`ic_snav_search`, campo de endereço/pesquisa, botão limpar e ação ir), operando de forma 100% local sem envio de teclas digitadas à rede.
- **Sugestões e histórico local de pesquisas (`BrowserLibraryStore`)**: seção **Pesquisas recentes** persistida localmente apenas para consultas de busca, com preenchimento rápido no campo (`↖`), remoção individual por toque longo com opção *Desfazer*, botão *Limpar* e exclusão automática ao limpar os dados de navegação; cartão contextual da página HTTPS atual (*Editar endereço*, *Copiar* e *Compartilhar*); seção **Visitados recentemente** e filtragem instantânea de pesquisas recentes, páginas fixadas, favoritos e histórico durante a digitação.
- **Suporte completo a vídeo em tela cheia e Picture-in-Picture no GeckoView (`GeckoFullScreenController`)**: modo imersivo com ocultação e restauração das barras do sistema (`WindowInsetsControllerCompat`), aproveitamento da área do entalhe (*display cutout*), fundo preto dedicado, manutenção da tela acesa (`FLAG_KEEP_SCREEN_ON`), orientação automática pela proporção real do vídeo (`MediaSession.ElementMetadata`), saída limpa pelo botão/gesto Voltar e entrada automática em *Picture-in-Picture* ao minimizar com vídeo em tela cheia em reprodução.
- **Pílula de privacidade na tela inicial (`button_home_privacy`)**: exibe o estado real da proteção contra rastreamento e abre diretamente o painel **Privacidade e conteúdo**.

### Alterado
- **Nova barra de endereço do navegador (`linear_b`) em Material Design 3 Tradicional**: pílula tonal MD3 (`browser_address_pill`) com botão **Informações e segurança do site** (`ic_site_info_round`), exibição do endereço destacando o domínio principal em negrito e o `/caminho` em cor secundária (`formatAddressForToolbar`) e atalho contextual de **Modo de leitura** (`ms_text_snippet`, exibido exclusivamente quando a página carregada é compatível com `PageExtractionController.PageMetadata.isReaderable` ou quando o modo de leitura está ativo), acompanhada pelas ações rápidas de **Nova aba** (`+`), **Abas** com contador sincronizado e **Menu** (`⋮`).
- **Separação de Favoritos e Histórico em telas próprias em Material Design 3 Tradicional (`showBookmarksScreen` e `showHistoryScreen`)**:
  - **Favoritos**: destino próprio (`BrowserPanel` *Favoritos*) com pesquisa local instantânea, ordenação persistente pelos campos reais do Snav (*Mais recentes*, *Mais antigos*, *De A a Z* e *De Z a A*), menu superior de importação/exportação em HTML Netscape (e salvamento da página HTTPS atual quando disponível), cartões tonais MD3 com favicon e folha de ações por item (*Abrir*, *Abrir em nova aba*, *Fixar/Desafixar dos atalhos*, *Copiar endereço*, *Compartilhar* e *Remover dos favoritos* com *Desfazer*).
  - **Histórico**: destino próprio (`BrowserPanel` *Histórico*) com agrupamento por data (*Hoje*, *Ontem* e datas anteriores) em cartões tonais MD3, pesquisa local instantânea, remoção individual por botão `✕` em cada linha, folha contextual por toque longo e ação superior de limpeza com confirmação.
- **Tela inicial (`tela1`) organizada em Material Design 3 Tradicional**: barra superior em repouso que aciona `tela_pesquisa` integrada ao contador de abas e ao botão de menu, cabeçalho de marca Snav e cartão unificado de **Atalhos** em grade de 4 colunas (fixados com selo visual + visitados recentemente sem duplicação e expansão *Mostrar tudo* / *Mostrar menos*).
- **Painel de abas (`showTabsBottomSheet`) em Material Design 3 Tradicional**: cabeçalho com contador de abas, botão *Nova aba* e menu de ações, campo de busca instantânea para filtrar abas abertas e grade adaptativa (2 colunas em retrato, 3 em paisagem/telas amplas) de cartões MD3 com miniatura real da página (`capturePixels`), favicon, destaque da aba ativa e estado vazio dedicado.
- **Menu principal de três pontos (`showMenuBottomSheet`) em Material Design 3 Tradicional**: cabeçalho contextual com título/domínio da página e barra rápida horizontal (*Voltar*, *Avançar*, *Recarregar/Parar*, *Favoritar* e *Compartilhar*), seguida de cartões agrupados MD3 para ações da página, biblioteca/extensões e ferramentas.

### Corrigido
- **Isolamento real de sessão (`GeckoSession`) por aba (`GeckoEngineController`, `MainActivity`, `GeckoPromptController` e `ExtensionManager`)**: cada aba aberta agora instancia e mantém sua própria `GeckoSession` independente (com histórico Voltar/Avançar, estado de DOM/rolagem, delegates de prompts/permissões/seleção/tradução/extensões e ciclo de vida `setActive`/`close` próprios), eliminando o compartilhamento de sessão única que misturava navegação, histórico e eventos assíncronos entre abas.
- **Visibilidade condicional do ícone de Modo de leitura na barra de endereço (`button_toolbar_reader`)**: o botão de leitura na pílula de endereço agora consulta `PageExtractionController.PageMetadata` (`isReaderable`) ao concluir o carregamento da página e permanece oculto em páginas incompatíveis, durante o carregamento ou na tela inicial.
- **Fluidez da barra de endereço dinâmica durante rolagem (`BrowserToolbarController` e `BrowserChromeLayout`)**: eliminado o `requestLayout()` por quadro sobre o `GeckoView`, substituindo margens variáveis por `translationY` em GPU, recorte nativo via `setDynamicToolbarMaxHeight` e rastreamento 1:1 de toque em coordenadas estáveis da janela antes do despacho ao navegador.
- Prevenção de transições residuais do teclado virtual ao fechar rapidamente a tela de pesquisa ou abrir painéis a partir da tela inicial.

### Removido
- **Papel de parede do Unsplash**: removidos `UnsplashWallpaperManager`, interruptor em *Aparência* (`checkbox_wallpaper`), botão de atribuição fotográfica na tela inicial (`wallpaper_credit`), ajustes de contraste sobre foto em `MainActivity` e preferências/arquivos legados em cache (`wallpaper_enabled`, `unsplash_wallpaper` e diretório `unsplash_wallpapers`).

### Verificação
- Workflows de verificação aprovados no GitHub Actions (`verify`, `material-legacy` em Android API 29 e `emulator` instrumentado em Android API 35), cobrindo menu MD3, barra dinâmica sem espaço residual, painel de abas, vídeo em tela cheia, tela inicial, nova barra de endereço, tela dedicada de pesquisa, `BrowserLibraryStore` e remoção completa do Unsplash.

## 2026-11-27 a 2026-11-28 — Documentação para GeckoView, licença MIT e otimização do CI

### Adicionado
- Arquivo de licença `MIT` oficial do projeto e aviso de status de desenvolvimento e manutenção na documentação principal.

### Alterado
- Atualização de `AGENTS.md` e `README.md` para refletir o motor Mozilla GeckoView e o estilo Material Design 3 Tradicional adotado pelo Snav.
- Otimização do consumo de minutos dos workflows Android no GitHub Actions.

## 2026-11-24 a 2026-11-26 — Destinos adaptativos, permissões por site, notificações web e compartilhamento de imagens

### Adicionado
- Destinos adaptativos (`BrowserPanel`) preservados durante rotação de tela e integrados ao botão Voltar para *Abas*, *Biblioteca*, *Downloads*, *Aparência* e *Privacidade e conteúdo*.
- Ações contextuais para links e imagens no navegador, com compartilhamento seguro de imagens por meio de `FileProvider` temporário e isolado em cache (`content://`).
- Gerenciamento independente de permissões de conteúdo do GeckoView (reprodução automática com e sem som, localização, câmera, microfone e notificações) e ponte privada não exportada para notificações web (`WebNotificationBridge`).
- Notificações de progresso e conclusão para downloads realizados pelo navegador.

### Alterado
- Migração e consolidação da identidade do pacote Android para `io.github.souhelin.snav`.
- Abertura de páginas de opções de extensões restrita à própria origem `moz-extension://` de cada complemento.

### Corrigido
- Alinhamento do contrato de atualização por gesto em páginas curtas, foco de janela em emulador e relatório automatizado de falhas de testes instrumentados no CI.

## 2026-11-23 — Material You, ícone temático, extensões WebExtensions e gestos no GeckoView

### Adicionado
- Suporte opcional a cores dinâmicas Material You (`DynamicColors`) no Android 12+ com fallback legível na paleta oficial do Snav em versões anteriores (`minSdk 26`), preservando a tela visível ao alternar a preferência.
- Ícone de aplicativo adaptativo e monocromático (*themed launcher icon*) compatível com Material You.
- Feedback visual por `Snackbar` Material 3 com suporte a ação opcional (*Desfazer*).
- Gerenciador de extensões WebExtensions (`ExtensionManager`) com validação de pacotes locais, verificação de compatibilidade e testes instrumentados do ciclo de vida no GeckoView.
- Seção inicial de atalhos na tela inicial (páginas fixadas e visitadas recentemente) e ocultação dinâmica da barra superior durante rolagem.

### Alterado
- Rotação da chave de assinatura de release para novo keystore RSA-3072 no workflow de publicação Android.

### Corrigido
- Coordenação conservadora do gesto *Pull to Refresh* (`RefreshComposeHost` e `RefreshAwareGeckoView`) com as decisões de toque do GeckoView, preservando seleção de texto e gestos internos das páginas web.

## 2026-11-22 — Menu inferior do botão de três pontos

### Adicionado
- Modal Bottom Sheet no menu de três pontinhos usando os componentes MD3 existentes (`BottomSheetDialog` e `BottomSheetDragHandleView`), com as opções já disponíveis no projeto: "Gerenciar abas", "Biblioteca", "Carregar / interromper" e "Ferramentas" (abertura da tela 3).
- Linhas do menu com os ícones do próprio projeto (`ms_tab`, `ms_menu_book`, `ms_refresh`, `ms_build`), cores `snav_on_surface` e `snav_on_surface_variant` e alturas na mesma medida das linhas da tela de ferramentas.

### Alterado
- O botão de três pontinhos passou a abrir o menu inferior em vez de abrir direto a tela de ferramentas; a tela de ferramentas continua acessível pela opção "Ferramentas" do menu.
- A lógica de carregar/interromper foi extraída para o método `performLoadStop()`, compartilhado entre o botão da barra de endereço e a nova opção do menu, sem duplicar lógica.

### Verificação
- Compilação e testes locais ainda não foram executados neste ambiente (sem JDK/Gradle disponíveis); validar com `./gradlew test assembleDebug` antes de integrar à `main`.

## 2026-11-20 a 2026-11-21 — Biblioteca local, gerenciador de abas, downloads, Modo de Leitura nativo e splits por ABI

### Adicionado
- Armazenamento local limitado (`BrowserLibraryStore`) para favoritos e histórico de navegação agrupado por data, com validação de origens HTTPS, remoção individual de itens e importação/exportação de favoritos em HTML Netscape.
- Gerenciador de abas baseado em `GeckoSession.SessionState`, com persistência entre aberturas do aplicativo, restauração da aba ativa, limite seguro de abas e abertura de links `target="_blank"` iniciados pelo usuário em abas gerenciadas.
- Gerenciador de downloads Material com listagem e exclusão segura de arquivos, incluindo suporte legado no Android 8 e 9.
- Modo de Leitura nativo com extração de artigos pelo GeckoView (`PageExtractionController`) e indicador Material de atualização sobre o conteúdo do navegador.
- Apresentação de abas, biblioteca e seções de ferramentas como páginas dedicadas em tela cheia.
- *Splits* de APK por ABI e validação de assinatura com `apksigner` para cada APK gerado no release.

### Corrigido
- Redimensionamento de formulários com teclado virtual (`IME`) e *insets* *edge-to-edge* no GeckoView.
- Preservação do cabeçalho *Do Not Track* em navegações elegíveis e saída limpa do Modo de Leitura ao recarregar ou voltar.

## 2026-11-19 — Migração para GeckoView 160, tradução local e folhas modais MD3

### Adicionado
- Migração do motor de renderização para **Mozilla GeckoView 160** (`minSdk 26`), empacotamento otimizado para arquiteturas ARM suportadas e geração de Android App Bundle (`.aab`).
- Tradução nativa local de páginas via `TranslationsController` do GeckoView com seletores de idioma em *exposed dropdowns* Material 3.
- Substituição de diálogos flutuantes por folhas modais Material Design 3 padronizadas do Snav (`BottomSheetDialog` com *drag handle* acessível), incluindo *prompts* do GeckoView e painel de informações do site.

### Corrigido
- Exibição consistente do início do domínio na barra de endereço, tratamento seguro de URIs `about:reader`, validação de fontes de mídia e limpeza de permissões/downloads pendentes no ciclo de vida da `Activity`.
- Alinhamento da toolchain de CI com Gradle 9.3.1, AGP 9.1 e Android SDK 37.

## 2026-11-19 — Wallpaper Unsplash e atualização por gesto

### Adicionado
- Fonte exclusiva de wallpapers em imagens hospedadas no CDN oficial `images.unsplash.com`, com fotografias de natureza, paisagens e lugares.
- Switch persistente para ativar ou desativar o wallpaper na tela de ferramentas.
- Cache local persistente limitado a oito imagens, baixadas em segundo plano por HTTPS e reutilizadas sem conexão.
- Enquadramento central proporcional com recorte para preencher a tela, sem deformar as imagens.
- Controle único de carregar/interromper alinhado à direita da barra de endereço, sem animação própria ao alternar entre atualizar e interromper.
- Gesto Pull to Refresh no topo da página, com rotação vinculada ao gesto e retorno por SpringAnimation usando o token Material `motionSpringFastSpatial`, incluindo velocidade inicial do arrasto.
- Dependência AndroidX Dynamic Animation declarada explicitamente para usar a API de mola recomendada pelo Material Components para Views.

### Corrigido
- Contraste do texto digitado no campo de pesquisa no tema claro.

### Verificação
- Compilação e testes locais ainda não foram executados neste ambiente; validar com `./gradlew test assembleDebug` antes de integrar à `main`.

## 2026-11-19 — Base MD3 e estabilidade

### Adicionado
- Redesign das telas principais com layout Material Design 3 contido.
- Papéis semânticos de cores MD3 e suporte ao tema escuro.
- Campo de pesquisa com superfície e contraste ajustados.
- Bottom sheet de informações do site.
- Barra linear de progresso de carregamento, posicionada abaixo da barra de endereço, com atualização suave.
- Recursos oficiais Material Symbols Rounded para ações da interface e navegação inferior.
- Ripple MD3 nas áreas interativas.
- Diagnósticos locais com limite de tamanho e relatório de falhas pendentes.
- Verificação de interface Android por workflow.
- Workflow de release com validação dos segredos, geração e verificação da assinatura do APK.

### Corrigido
- Ação de pesquisa para enviar consultas à web e abrir o teclado ao tocar no campo.
- Navegação de pesquisa e estados da tela.
- Cores e tint dos ícones da navegação inferior.
- Recorte horizontal de ferramentas e espaçamento lateral.
- Progresso de carregamento: hierarquia do layout, acessibilidade e callbacks atrasados durante transições.
- Referências de atributos de tema e recursos de ripple.
- Compatibilidade dos diagnósticos com minSdk 21.
- Configurações padrão de segurança do manifesto e WebView.
- Fluxo legado de permissão de armazenamento para downloads.

### Build e distribuição
- R8/ProGuard e redução de recursos habilitados para release.
- Regras R8 reduzidas e modo otimizado padrão.
- Release CI exige os quatro segredos de assinatura e valida a assinatura com apksigner.
- APK debug pode ser publicado como artefato do workflow de verificação de UI.
- Diretório beta removido.

## 2026-11-19 — Proteções de privacidade no WebView

### Implementado nesta branch
- Permissão cleartext no manifesto habilitada como requisito técnico para a exceção HTTP; o uso é mediado pelos avisos de navegação e confirmação de download e deve ser auditado em futuras integrações de rede.
- Bloqueio de cookies de terceiros por padrão, com preferência persistente para o usuário permitir.
- Diálogo de aviso antes de navegações HTTP; a decisão de continuar vale somente para aquela navegação.
- Erros de certificado TLS continuam sendo cancelados, inclusive nos modos de leitura.
- Solicitações de câmera e microfone exigem origem HTTPS, confirmação do usuário e concessão das permissões Android correspondentes.
- Solicitações de localização exigem origem HTTPS, confirmação e permissão Android em tempo de execução, sem persistir a autorização do site.
- Downloads validam esquema HTTP(S), host e credenciais embutidas; a confirmação vem antes do download e o fluxo legado aguarda a permissão de armazenamento.
- Cabeçalhos Cookie e User-Agent só são anexados ao download quando possuem valor.

### Ainda não implementado
- Bloqueio de rastreadores por listas de filtros.
- Do Not Track.
- Limpeza completa de dados por site e controle de armazenamento por origem.
- Preferências e exceções persistentes por origem para notificações e outras permissões.

## 2026-11-19 — Política de privacidade (especificação)

### Documentado
- Política desejada para cookies first-party e de terceiros.
- Requisitos para bloqueio de rastreadores, Do Not Track e HTTPS-First.
- Padrões de permissões: notificações bloqueadas, downloads com confirmação e permissões sensíveis sob solicitação contextual.
- Requisitos para limpeza de dados por origem e controle de armazenamento local.
- Diretrizes MD3 para listas, texto secundário, badges, dialogs e snackbars.
- Critérios de aceite e limitações técnicas do Android WebView.

**Importante:** esta entrada registra documentação e planejamento. Não significa que os bloqueadores, controles por site ou novos fluxos de permissão já estejam implementados.

## Próximos passos sugeridos (histórico)

1. Auditar e implementar política de cookies de terceiros.
2. Implementar confirmação de downloads e revisão de permissões de origem.
3. Implementar limpeza por site com indicação explícita dos tipos de dados removidos.
4. Avaliar um bloqueador leve de rastreadores, medindo impacto e compatibilidade.
5. Adicionar HTTPS-First e Do Not Track somente após validar cobertura e limitações do WebView.

## Proteções de privacidade — feature/privacy-protection-and-policies

- Adicionado filtro local e desativável para domínios conhecidos de rastreadores de terceiros.
- Adicionada preferência Do Not Track opcional para navegações iniciadas pelo Snav.
- A ação de limpeza por site agora tenta expirar cookies visíveis no caminho raiz além de remover DOM storage.
- Corrigidas as descrições das permissões no painel de informações do site.
- Documentadas limitações de cobertura do filtro, cabeçalho DNT, limpeza por origem e permissão global de cleartext.

## Revisão das seis pendências de privacidade

- Filtro local aplicado também ao cliente de Service Worker em Android API 24+, quando há Referer disponível.
- Política de rede endurecida: cleartext global desativado; navegação HTTP só tenta upgrade HTTPS; downloads HTTP rejeitados.
- Tela de informações do site ganhou atalho às configurações Android e limpeza da autorização de geolocalização WebView para a origem.
- Documentadas limitações não contornáveis com as APIs públicas do Android WebView: cabeçalho DNT universal, remoção integral de cookies por origem, revogação individual de câmera/microfone e notificações web por origem.

## Correção — crash na animação Pull to Refresh

- Corrigido o uso da `SpringForce` resolvida pelo Material Motion: agora os parâmetros oficiais de damping e stiffness são aplicados à mola da `SpringAnimation` que já possui posição final definida em 0°.
- Evita iniciar a animação com a posição final não inicializada, causa do crash `Final position of the spring cannot be greater than the max value` registrado no Android 16.
