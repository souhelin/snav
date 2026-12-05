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
| Privacidade e conteúdo | `shield` (escudo) |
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

`ms_notifications.xml` usa o símbolo oficial Rounded `notifications_24px.svg`, do mesmo commit fixado `10ecc14790612ca8fd164e3f4ffe9c16fc50d5b7` em `google/material-design-icons`, Apache-2.0, para a categoria real de notificações. Os ícones de navegação existentes permanecem inalterados.
