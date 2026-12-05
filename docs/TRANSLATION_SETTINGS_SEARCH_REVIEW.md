# Oferta de tradução e pesquisa nas configurações

## Implementação

- Aviso dentro do navegador, no topo do conteúdo: `MaterialCardView`, `MaterialTextView`, `MaterialButton` e `SwipeDismissBehavior` da dependência Material 1.13.0 existente. Não é uma notificação Android e não solicita `POST_NOTIFICATIONS`.
- Os delegates oficiais de tradução do GeckoView 160 informam a oferta e o idioma detectado. Só páginas HTTPS, em primeiro plano, com idioma diferente do idioma dos recursos Android e suporte de origem/destino recebem a oferta. Variantes regionais da mesma língua não geram aviso.
- A oferta não traduz automaticamente. A ação **Traduzir** permite ao Gecko baixar os modelos necessários. A listagem de idiomas utiliza a infraestrutura do Gecko e pode consultar metadados de disponibilidade; não equivale a iniciar tradução/model download por este controlador.
- **Cancelar** oculta a oferta naquele documento. Uma navegação/recarregamento a habilita novamente. Deslizar para qualquer lado suprime ofertas naquela origem HTTPS; a ação de acessibilidade de dispensar do componente oferece a mesma operação. Snackbar permite desfazer. A tradução manual existente no menu continua disponível.
- `SearchBar` fixa na parte inferior das configurações e `SearchView` oficiais. Busca local pelos rótulos e seções de controles existentes, sem acentos e com correspondência de todos os termos. Selecionar um resultado abre a seção e solicita foco/rolagem até o controle; não executa seu clique nem altera sua preferência.

## Revisão de segurança e privacidade (AGENTS seção 18)

- Nenhuma nova permissão, dependência, interface JavaScript, endpoint próprio ou relaxamento de HTTPS/TLS. Manifesto e políticas do motor não foram alterados.
- O controlador de tradução mantém estado por sessão/documento apenas em memória, invalida-o no início de navegações inclusive nas abas em segundo plano e no descarte da sessão; callbacks enfileirados na UI verificam a geração de navegação. A ação de tradução captura a sessão e revalida o documento antes da execução assíncrona. Fechamento da Activity impede atualizações posteriores.
- A API de tradução do Gecko não fornece um identificador de documento nesses callbacks; portanto a integração depende da ordem dos eventos do Gecko. Não se promete eliminação de toda corrida possível entre navegação e comandos ao processo de conteúdo.
- Não são adicionados logs de URLs, conteúdo, consultas, credenciais ou tokens. Consultas da busca ficam em memória, não são enviadas à busca web nem salvas no estado da tela. O teclado recebe `IME_FLAG_NO_PERSONALIZED_LEARNING`; teclados de terceiros ainda podem ignorar essa sugestão.
- A preferência `Dados/translation_offer_dismissed_sites` armazena até 256 hashes SHA-256 de origens (esquema, host e porta), não caminhos, consultas ou texto de páginas. Hashes de domínios não são anônimos: podem ser correlacionados por tentativa de domínios conhecidos. Permanecem no armazenamento privado de preferências, com a política de backup já existente do aplicativo. Desfazer remove a entrada; limpar os dados do aplicativo também remove. Não foi adicionada uma nova tela de gerenciamento.
- A tradução usa o mecanismo e os modelos do GeckoView já adotado pelo Snav, com as limitações de disponibilidade, dispositivo, idiomas e detecção desse motor. Não foi implementado serviço remoto próprio nem fallback que envie texto a terceiros.
- Índice da busca contém rótulos de configurações existentes, não histórico de navegação ou conteúdo de páginas. Nenhuma preferência é alterada apenas pela pesquisa ou seleção de resultado.
- Cores e ícones existentes preservados; componentes recebem o tema Material 3 do aplicativo, sem imitar outro navegador.

## Verificação

- Parsing de todos os fontes Java e XML de recursos e `git diff --check` executados sem erro.
- 12 testes Python de políticas/infraestrutura de CI executados com sucesso.
- Novos testes instrumentados: `TranslationOfferTest` cobre idioma igual/diferente, ação explícita, cancelamento por documento, dispensa acessível persistente por origem, navegação, invalidação de trabalho atrasado, callbacks atrasados da lista de idiomas, aba em segundo plano e origem/idioma sem suporte. `SettingsSearchTest` cobre normalização, busca dos controles dentro dos cartões, barra abaixo da lista, navegação sem mudança de preferências e retorno.
- A compilação Android e a execução instrumentada devem ser verificadas no CI desta alteração; parsing não comprova compatibilidade de APIs/recursos Android. Resultados finais serão registrados após a execução.
- Limites de validação manual: tradução real com download de modelos, swipe físico, TalkBack em dispositivo, teclado de terceiros, orientação/tamanho de fonte e variação OEM não são comprovados por testes de controlador. Não se declara segurança universal ou compatibilidade universal de idiomas/sites.
