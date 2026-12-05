# Símbolos do Material

Os drawables `ms_*.xml` são derivados dos SVGs oficiais **Material Symbols
Rounded**, 24 px, do repositório [google/material-design-icons](https://github.com/google/material-design-icons),
distribuídos sob a [licença Apache 2.0](MATERIAL_SYMBOLS_LICENSE.txt).
A versão de referência é o commit `10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7`.
Os caminhos dos SVGs são mantidos; apenas o `viewBox` é transladado para o
sistema de coordenadas do VectorDrawable do Android. As imagens de sites são
favicons dos próprios sites, não símbolos de interface. Quando não há favicon,
o Snav usa o símbolo oficial `language`.

## Ícones semânticos das opções

As opções não devem reutilizar o desenho de ajustes como símbolo genérico.
Os símbolos abaixo seguem a mesma família Rounded, 24 px, peso padrão e o
mesmo commit de referência acima. Não houve troca de biblioteca, fonte de
ícones ou paleta.

| Opção | Símbolo oficial |
|---|---|
| Configurações e gerenciamento de uma extensão | `settings` (engrenagem) |
| Aparência | `palette` (paleta) |
| Privacidade e entrada para suas configurações na tela inicial | `privacy_tip` (escudo com informação) |
| Segurança | `shield` (escudo) |
| Cookies | `cookie` |
| Conexões HTTPS | `lock` (cadeado) |
| Downloads | `download` (seta de download existente) |
| Local/acesso aos arquivos | `folder` (pasta) |
| Arquivo na lista de downloads | `description` (documento) |
| Navegador padrão | `web` (janela de navegador) |
| Extensões | `extension` (peça de quebra-cabeça existente) |
| Ações das extensões | `bolt` (raio) |
| Instalar arquivo XPI | `upload_file` (arquivo com seta de envio) |
| Informações e compatibilidade | `info` (letra i em círculo) |
| Configurar atalhos na tela inicial | `edit_square` (edição existente) |
| Copiar diagnóstico | `content_copy` (cópia existente) |

O recurso legado `ic_site_info_round` desenha controles de ajuste, não uma
letra i. Continua preservado no controle de informações/permissões do site,
mas não é mais reutilizado para privacidade, informações de downloads ou
compatibilidade. `ms_tune` também não é mais usado como símbolo de aparência.

Repetir o **mesmo significado** em telas diferentes mantém o mesmo símbolo
(por exemplo, informações usa `info`). Isso é intencional; não se deve trocar
aleatoriamente o desenho de uma mesma ação somente para evitar repetição.
Os ícones próprios das extensões continuam sendo carregados pelo GeckoView,
sem tintura; o quebra-cabeça é apenas o fallback quando estão indisponíveis.

### Verificação

`SemanticIconsTest` compara as silhuetas dos ícones renderizados na mesma cor,
para que nomes ou tinturas diferentes não escondam desenhos idênticos. Também
confere a ligação dos ícones aos itens de configurações, menu, informações de
downloads e gerenciamento de extensões.

Esta alteração se limita a recursos vetoriais e referências de apresentação.
Não adiciona permissões, dependências, URLs de execução, armazenamento ou
transmissão de dados. Não muda delegates/APIs, assinatura ou isolamento do
GeckoView. Não foram acrescentadas credenciais no diff revisado; essa revisão
não equivale a uma auditoria completa de segurança. Ainda é necessária revisão
visual no aparelho com temas claro/escuro, fonte ampliada e TalkBack.

`ms_notifications.xml` usa o símbolo oficial Rounded `notifications_24px.svg`, do mesmo commit fixado `10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7` em `google/material-design-icons`, Apache-2.0, para a categoria real de notificações. Os ícones da navegação principal permanecem preservados; os indicadores de subpágina usam `chevron_right`, como registrado abaixo.


## Auditoria integral de referências — 05/12/2026

Escopo inspecionado: o layout principal e todos os pontos de atribuição de
ícones nas fontes de produção (`setImageResource`, `setImageDrawable`,
`setImageBitmap`, `setIconResource`, `setIcon`, `setSmallIcon`, ícones de toolbar
e parâmetros dos construtores de linhas). A revisão cobre início/atalhos,
endereço/pesquisa/sugestões, menu da página, abas, favoritos, histórico,
downloads, as nove categorias de configurações e suas subpáginas, extensões,
tradução, prompts Gecko e notificações. Trata-se de auditoria de código e
recursos; não de inspeção visual exaustiva de todas as telas num aparelho.

### Correções localizadas

| Contexto | Antes | Depois / motivo |
|---|---|---|
| Privacidade e entrada na tela inicial | `visibility_off` / `tune` | `privacy_tip`; não confundir privacidade com ocultar atalhos ou controles do site |
| Cookies | `web` | `cookie`; janela de navegador fica reservada ao navegador padrão |
| Conexões HTTPS | `shield` | `lock`; informação específica de conexão, sem repetir o símbolo da categoria Segurança |
| Importar favoritos (botão vazio e menu) | `download` | `file_open`; seleciona/lê arquivo local, não baixa da rede |
| Exportar favoritos | `open_in_browser` | `file_export`; grava arquivo, não abre página |
| Remover dos recentes / remover entrada do histórico | `history` / `close` | `delete`; exclusão de registro, não acesso ao histórico nem fechamento de aba |
| Abrir favorito/registro em nova aba | `tab` | `tab_duplicate`; mesmo desenho já usado para abrir um atalho em nova aba |
| Fechar todas as abas | `delete` | `close`; fechamento de abas, não limpeza dos dados de navegação |
| Abrir arquivo baixado em aplicativo compatível | `open_in_browser` | `open_in_new`; destino externo, não necessariamente navegador |
| Falha ao ler downloads | `info` | `error`; estado de erro, não informação geral |
| Subpágina de configurações / submenu Gecko | `arrow_forward` | `chevron_right`; aprofundamento, não avanço no histórico |
| Enviar pesquisa | `arrow_forward` | `search`; significado do botão e de seu rótulo acessível |
| Notificação de site / download | pictogramas de sistema Android | `notifications` / `download`, da mesma família Rounded |

Os oito novos vetores são os SVGs oficiais
`symbols/web/<nome>/materialsymbolsrounded/<nome>_24px.svg` do mesmo commit
fixado acima: `privacy_tip`, `cookie`, `lock`, `file_open`, `file_export`,
`chevron_right`, `error` e `open_in_new`. São mantidos os caminhos originais,
24 dp, viewport 960 e translação Y=960, sem redesenho ou mistura de famílias.
Os símbolos já existentes não foram apagados, inclusive os legados, porque
não é uma tarefa de remoção de recursos/código.

### Remoções de decoração sem mudar geometria

- O campo de entrada da tela de pesquisa deixa de repetir a lupa que agora
  identifica seu botão de envio. O `ImageView` inicial permanece com 18×18 dp,
  sem drawable; margem do texto e todos os demais atributos são preservados.
- As três linhas somente informativas de versão/créditos em Sobre o Snav não
  repetem `info`, `web` e `palette`. Mantêm os `ImageView`s originais de 24×24 dp,
  margem final de 16 dp, textos, componentes, altura e não interatividade.
  Não se passa ícone zero ao construtor, pois isso removeria o espaço da linha.

Não houve `GONE`, troca de componente, movimentação de rótulos, alteração de
cores/tints, dimensões, paddings/margens, layout ou listeners. Foram preservados
os ícones funcionais de busca, fechar/limpar, voltar/avançar, seleção,
fixar/desafixar, favoritos, cópia, compartilhamento, leitor, tradução e estados
de expansão. A repetição de um significado em diferentes telas é intencional.
O ajuste legado de informações/permissões do site permanece nesse contexto.
Marca do app, favicons, ícones reais de extensões e controles do Android/Gecko
são conteúdo/identidade ou UI da plataforma, não decoração a substituir.
Os menus nativos de contexto e de upload que já são textuais não ganharam
novos ícones. Não foram inventados controles nem símbolos para abas privadas.

### Cobertura e limites

- `SemanticIconsTest`: silhuetas normalizadas distintas, ligação real dos
  símbolos nas categorias, Cookies, HTTPS, downloads/extensões, botão de
  pesquisa e entrada de privacidade; preservação dos slots sem desenho,
  tamanhos/margens, acessibilidade e não interatividade dos créditos.
- `.github/scripts/tests/test_semantic_icons.py`: geometria dos oito vetores e
  do campo de pesquisa, referências das ações de biblioteca, notificações e
  submenu. É teste estático, não substitui renderização Android.
- A suíte existente de pesquisa/navegação, prompts, uploads, permissões,
  bibliotecas e temas continua necessária para verificar regressões de fluxo.

Revisão de segurança/privacidade do diff: sem novas permissões, dependências,
credenciais, URLs de execução, armazenamento ou transmissão; sem mudanças em
intents, consentimento, isolamento privado, HTTPS ou APIs/configurações do
GeckoView. Notificações mudam somente o recurso de `smallIcon`, preservando
canais, consentimentos e ações. Nenhuma vulnerabilidade nova foi identificada
nessa revisão restrita; isso não é garantia de segurança nem auditoria completa.
Ainda precisam de conferência visual manual os temas claro/escuro, fonte
ampliada, TalkBack e a renderização das notificações em diferentes OEMs.
