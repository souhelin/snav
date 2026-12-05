# Extensões no GeckoView

O Snav usa `org.mozilla.geckoview:geckoview:161.0.20261130185826` e um
`GeckoRuntime` compartilhado. O gerenciador utiliza `WebExtensionController`
para instalar, listar, ativar, desativar, atualizar e desinstalar. O Gecko é a
fonte de verdade para instalações persistentes, versões e permissões. O Snav
armazena somente a origem informada na instalação, sem os parâmetros do link.

## Instalação

Em **Ferramentas > Extensões**, abra o catálogo da Mozilla em uma aba do Snav
para pesquisar extensões, ou selecione um arquivo XPI local. Um clique de usuário
em um link HTTPS com caminho terminado em `.xpi` oferece a instalação nativa.
O site da Mozilla pode desabilitar a instalação por incompatibilidade ou usar
outro mecanismo que não gera esse clique direto; o funcionamento do botão no
GeckoView deve ser validado em dispositivo. Um XPI já salvo no aparelho também
pode ser selecionado no gerenciador. Downloads de
extensões enviam solicitações aos servidores envolvidos; os redirecionamentos
são limitados a cinco e cada destino deve usar HTTPS, sem credenciais.

O arquivo é copiado para o cache privado, com limites de tamanho compactado e
descompactado e verificação de estrutura. O fluxo por link não compara o arquivo
com um hash da API da Mozilla. O verificador do Snav lê o manifesto e avisa
sobre recursos de integração conhecidos que ainda são
parciais; não é uma análise completa das APIs usadas. O Gecko valida manifesto,
compatibilidade e assinatura Mozilla. O usuário confirma os avisos e, depois,
as permissões apresentadas pelo `PromptDelegate`; navegação privada não é
concedida. Quando a tela de consentimento não está ativa, a solicitação é
negada. O arquivo temporário é apagado após resultado ou cancelamento.

## Gerenciamento e limites

A tela de detalhes apresenta estado, versão, descrição, origem e permissões.
É possível revogar as permissões opcionais concedidas, não as obrigatórias.
A atualização usa `WebExtensionController.update`; novas permissões requerem
consentimento. O Snav integra ações de navegador e página e abre seus popups em
uma sessão Gecko separada, com navegação externa HTTPS por ação do usuário.
Quando disponível para uma extensão ativada, a opção **Configurações da extensão**
abre a página de opções da própria extensão, restrita à sua origem `moz-extension://`.

Ainda existem limitações: o navegador não implementa todos os delegates de
criação/gerenciamento de abas nem os menus de contexto de extensões, e não disponibiliza um canal de mensagens
nativas genérico a extensões de terceiros. Manifestos V2 e V3, event pages,
content scripts, storage, webRequest e declarativeNetRequest dependem do
suporte real do Gecko e da extensão. O verificador não garante que uma API
utilizada indiretamente esteja disponível. Não há garantia de compatibilidade
com extensões para Firefox desktop ou Chrome.

As verificações locais não substituem testes de instalação, reinicialização,
atualização, permissões e falhas com XPIs assinados, nem a avaliação em várias
versões do Android. Consulte os jobs do PR antes da distribuição.

## Desenvolver uma extensão

Use as APIs WebExtensions compatíveis com Firefox para Android, forneça
`manifest.json`, versão e um ID Gecko, solicite apenas as permissões necessárias
e faça a assinatura pela Mozilla antes de distribuir. Teste as funcionalidades no
Snav; uma instalação aceita não garante que todos os delegates estejam
implementados. Para extensões embutidas privilegiadas, a comunicação nativa tem
regras diferentes e não deve ser exposta indiscriminadamente a terceiros.

Referências oficiais: [WebExtensions no GeckoView](https://firefox-source-docs.mozilla.org/mobile/android/geckoview/consumer/web-extensions.html),
[WebExtensionController da linha Firefox 160](https://github.com/mozilla-firefox/firefox/blob/2887d9de1f69/mobile/android/geckoview/src/main/java/org/mozilla/geckoview/WebExtensionController.java),
[Catálogo de extensões Mozilla](https://addons.mozilla.org/pt-BR/firefox/extensions/) e
[documentação WebExtensions](https://developer.mozilla.org/en-US/docs/Mozilla/Add-ons/WebExtensions).
A referência de código revisada é a tag `FIREFOX_161_0_RELEASE`, não o artefato binário
exato `161.0.20261130185826`.
