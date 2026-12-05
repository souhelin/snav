# Seletores nativos de opções do GeckoView

## Compatibilidade e desenho

Implementação em `GeckoPromptController.onChoicePrompt()`, na arquitetura Java/Views existente.
Sem mudança de versão: GeckoView `160.0.20261116130455`, Material Components `1.13.0`.

Antes de implementar, foram examinadas as APIs no código oficial da **versão 160.0**:

- [GeckoSession.java, tag FIREFOX_160_0_RELEASE](https://github.com/mozilla-firefox/firefox/blob/FIREFOX_160_0_RELEASE/mobile/android/geckoview/src/main/java/org/mozilla/geckoview/GeckoSession.java).
- [Exemplo oficial de prompts, mesma tag](https://github.com/mozilla-firefox/firefox/blob/FIREFOX_160_0_RELEASE/mobile/android/geckoview_example/src/main/java/org/mozilla/geckoview_example/BasicGeckoViewPrompt.java), consultado para o contrato de atualização/submenus, não para copiar sua interface.

A documentação `mozilla-central` indicada no pedido estava na versão 164, portanto não foi usada como única prova de compatibilidade.
A compilação e os testes Android da branch validam os métodos contra o artefato realmente fixado pelo projeto.

Superfície flutuante `MaterialAlertDialogBuilder`, com tema MD3 Baseline existente; lista virtualizada, `MaterialRadioButton`, `MaterialCheckBox`, `MaterialTextView` e `MaterialDivider` oficiais.
A API de `ChoicePrompt` não fornece uma âncora/retângulo do elemento HTML: não se inventa uma posição de popup sobre o documento.
O modo MENU usa a superfície modal flutuante do controlador, não um menu ancorado ficticiamente à barra do navegador.
Não há migração para Compose, dependência adicional, estilo Expressive nem cópia da interface de outro navegador.

| Modo | Comportamento |
| --- | --- |
| MENU | Ação confirma imediatamente a folha selecionada; checkmark nas opções inicialmente marcadas, divisores, submenus navegáveis e botão Voltar dentro do submenu. |
| SINGLE | Lista de radios com seleção inicial; tocar em uma opção habilitada confirma imediatamente seu ID. |
| MULTIPLE | Checkboxes com seleção inicial; alterações ficam locais até Confirmar. Envia todos os IDs selecionados, inclusive array vazio. |

Grupos de SINGLE/MULTIPLE são títulos, não valores selecionáveis. A desabilitação de grupos é propagada aos descendentes.
Opções desabilitadas não aceitam interação; seleções desabilitadas preexistentes são preservadas na confirmação múltipla.
Rótulos repetidos não confundem o resultado: retornam os IDs do Gecko, nunca os textos da lista.

## Ciclo de vida

A requisição usa o mesmo `Pending`, `GeckoResult` e finalizador já existentes. Cancelar, Back do Android, toque externo ou descarte da janela chamam `dismiss()`; não confirmam seleções provisórias.
Trocar/desanexar aba, fechar o controlador e receber `onPromptDismiss` encerram a interface antiga sem resposta duplicada.
Ao sair da Activity, apenas prompts de escolha são cancelados: não se cancela por engano o seletor externo de arquivos.

`onPromptUpdate` substitui o objeto e a interface, mas conserva o `GeckoResult` original. A nova lista e a seleção vêm do novo prompt Gecko, evitando confirmar IDs removidos/desabilitados por mudanças no DOM.
Isso reinicializa alterações múltiplas ainda não confirmadas quando a página fornece uma atualização; não há tentativa de reaplicar estado potencialmente obsoleto.

## Verificações

- `ChoicePromptTest`: os três modos, classes oficiais dos controles, seleção inicial, IDs com rótulos duplicados, grupos, bloqueios, array vazio, submenu/Voltar, atualizações, cancelamento único, troca de aba, rejeição de sessão inativa e altura da lista.
- `ChoiceGeckoIntegrationTest`: formulário HTML local servido via `data:`, toque real no `<select>`, retorno ao DOM, eventos `input`/`change`, valor de `FormData`, cancelamento e navegação com prompt aberto.
- Testes anteriores de chrome, Snackbar, extensões e refresh continuam no mesmo comando `connectedDebugAndroidTest`.
- Verificação local de sintaxe Java e testes Python de políticas/CI. O ambiente local não possui Gradle/JDK/SDK; compilação e execução Android dependem do CI.

## Segurança e privacidade

Sem novas permissões, endpoints, armazenamento, telemetria, logs de valores de formulário, JavaScript injetado, ponte JS ou alteração das proteções de origem/HTTPS.
Rótulos são texto nativo, não HTML. O título da janela continua sendo o host da sessão, não um título arbitrário fornecido pela página.
Ícones remotos opcionais de `Choice.icon` não são baixados: evita-se tráfego fora das políticas de rede do Gecko e risco adicional de rastreamento.
Seleções são enviadas somente pelo `confirm()` do prompt original/atualizado; cancelar usa `dismiss()`.

Limitações de validação manual: TalkBack, fontes muito grandes, RTL, aparelhos físicos, listas enormes e mudanças rápidas de DOM ainda precisam de inspeção visual/interativa. Os testes automatizados não demonstram ausência de todas as vulnerabilidades nem substituem essa inspeção.
