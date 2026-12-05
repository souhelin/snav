# Configurações, downloads e extensões — MD3 tradicional

## Escopo

Ajuste de apresentação dos recursos existentes, sem copiar a interface, as cores ou a mascote do Firefox. Reutiliza Java, Views, Material Components, os temas claro/escuro, a preferência existente de cores dinâmicas e os ícones do Snav. Não adiciona dependências ou migra telas para Compose.

- O acesso antes chamado **Ferramentas** passa a se chamar **Configurações**. Aparência e privacidade usam itens de lista com título e texto de apoio. Atalhos e downloads recebem acessos aos seus fluxos existentes. Navegador padrão, extensões e diagnóstico são preservados.
- Downloads usam itens de lista MD3, estado vazio com o ícone existente de download e mensagens distintas para falha de leitura e ausência de arquivos. A exclusão continua exigindo confirmação, agora em dialog Material 3. A abertura trata também a recusa de acesso pelo Android.
- O botão de informações dos downloads explica a pasta fixa e as ações reais. A tela é somente informativa: não simula mudança de diretório, remoção de histórico ou gerenciador externo, pois esses controles não existem no Snav.
- Extensões passam do menu em dialog para um destino com lista das instaladas e estado real informado pelo GeckoView. Ações, instalação XPI, aviso de compatibilidade e catálogo Mozilla permanecem disponíveis. Não há recomendações, avaliações ou estatísticas fictícias. A lista é atualizada após instalação/atualização quando o gerenciador continua aberto.

## Arquivos e justificativa

- `MainActivity.java`: apresentação compartilhada das listas, downloads e navegação já existente.
- `ExtensionManager.java`: apresentação do gerenciador e atualização da lista visível; preserva instalação e validações existentes.
- `res/layout/main.xml`: título Configurações com tipografia do tema e largura adaptável.
- `BrowserChromeRegressionTest.java` e `ExtensionManagerUiTest.java`: atualização dos testes afetados pelo novo título e pela substituição do dialog de extensões.
- `SettingsDestinationsTest.java`: regressões de navegação, opções reais, linhas informativas e ações dos downloads.
- Este documento: evidências, escopo e pendências. O acréscimo em `AGENTS.md` pertence à solicitação anterior e foi preservado.

## Revisão de segurança e privacidade

1. **Permissões:** manifesto e solicitações existentes não foram ampliados. No Android 8/9, a leitura de downloads ainda depende da permissão legada de armazenamento, solicitada após ação do usuário.
2. **Dados sensíveis:** o diff não acrescenta tokens, senhas, chaves, telemetria ou logs com conteúdo de arquivos. Nomes, tamanhos e descrições são apresentados como texto, não como HTML executável. Isso não constitui auditoria completa do repositório.
3. **Armazenamento:** não adiciona banco ou preferência com dados de downloads. A listagem continua baseada no MediaStore, limitada ao que o Android permite acessar; não é um histórico separado nem uma garantia de mostrar somente arquivos baixados pelo Snav. Excluir remove o arquivo mediante confirmação, não apenas um registro visual.
4. **Transmissão:** carregar a lista instalada usa o controlador local do GeckoView, sem buscar um catálogo remoto automaticamente. Abrir o catálogo continua sendo uma ação explícita e provoca navegação HTTPS para a Mozilla. Os fluxos existentes de instalação e atualização podem transmitir solicitações, como antes.
5. **Proteções:** não altera HTTPS-only, validação TLS, confirmação de permissões, validação/assinatura de XPI ou isolamento das sessões. Abrir um arquivo mantém a concessão temporária de leitura do URI, sem adicionar permissão de escrita ao aplicativo externo.
6. **GeckoView:** mantém as APIs existentes de listagem e gerenciamento de extensões. Reutiliza BrowserPanel para manter a sessão sob a tela e retomar sua atividade ao sair; callbacks da listagem ignoram painel fechado e Activity destruída. A compatibilidade efetiva ainda depende de execução Android.

Não foi identificada nova exposição de credenciais na revisão deste diff. Isso não demonstra ausência de vulnerabilidades nem autoriza classificar a implementação como segura.

## Verificações e limitações

Executado no ambiente de edição:

- `python3 -m unittest discover -s .github/scripts/tests -v`: **9 testes passaram**. São testes dos scripts de CI, não testes do aplicativo.
- Parser Java (`javalang`) nos dois arquivos de produção alterados e nos 16 arquivos de testes instrumentados: sintaxe aceita. Não substitui compilação ou validação de tipos/API.
- XML de `res/layout/main.xml`, referências locais de ícones usados pelas novas listas e `git diff --check`: verificados.
- Preservação literal do conteúdo anterior de `AGENTS.md`: verificada.

Tentativa de `gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug`: bloqueada com `gradle: command not found`. O checkout não fornece wrapper e o ambiente não dispõe de Java, Gradle ou ferramentas Android nos caminhos de execução. Nenhum APK foi gerado ou assinado.

### Pendências

- Executar `gradle --no-daemon :app:testDebugUnitTest :app:assembleDebug` em ambiente com o JDK, Gradle e Android SDK exigidos pelo projeto.
- Executar os testes instrumentados, incluindo `SettingsDestinationsTest`, `ExtensionManagerUiTest`, `BrowserChromeRegressionTest` e `AdaptiveDestinationsTest`, em dispositivo/emulador.
- Validar visualmente modo claro/escuro, cores dinâmicas, fonte ampliada, TalkBack, rotação e larguras pequenas/tablet. Sem emulador disponível, não há evidência visual destas telas em execução.
- Validar downloads existentes/vazios, recusa de permissão, arquivos inacessíveis, exclusão cancelada/confirmada, catálogo, XPI assinado e atualização de extensão. As garantias de compatibilidade GeckoView não foram testadas em runtime neste ambiente.
- A consulta e a criação das linhas de downloads continuam síncronas, como antes; pastas grandes podem causar lentidão. Paginação/processamento em segundo plano não foi incluído nesta alteração de interface.
