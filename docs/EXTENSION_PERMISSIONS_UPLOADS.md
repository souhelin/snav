# Correções: seletores de extensões, permissões e uploads

## Causas encontradas

- As sessões próprias das janelas de extensão não tinham `GeckoSession.PromptDelegate`. O controlador de escolhas da aba comum não recebe eventos dessas sessões.
- Todos os uploads usavam `ACTION_OPEN_DOCUMENT`, `*/*`, sem distinguir `accept`/`capture`. O Android abria seu provedor de documentos (frequentemente na última pasta, Downloads), inclusive em pedidos de imagem/captura.
- O callback Android do Gecko podia pedir acesso ao dispositivo antes da confirmação nativa do site. Consultas de política de autoplay audível também abriam diálogo e decisões previamente armazenadas não eram reaproveitadas pelo delegate.

## Implementação

### Extensões

Cada janela de extensão possui seu próprio `GeckoPromptController`, com sessão, identificação de extensão, janela visível e códigos de resultado distintos dos da aba comum. Fechar a janela fecha o controlador e completa prompts pendentes. Nenhuma proteção de navegação `moz-extension`/HTTPS foi relaxada.

Durante um seletor externo/câmera/autorização de câmera iniciado pela extensão, o `onPause` não destrói a janela de origem. Resultados são encaminhados ao controlador correto. Fora desse fluxo a política anterior de fechar a janela ao deixar o app permanece.

### Permissões

- Nenhuma autorização é pedida ao abrir o app, configurações ou alternar preferências. Continuam baseadas nos callbacks reais de solicitação do Gecko, não em tentativa de inferir semanticamente se um site “precisa” de algo.
- Câmera/microfone/localização: a confirmação do site precede uma autorização Android ainda ausente. Se já concedida no Android, isso não autoriza automaticamente uma nova captura do site.
- O consentimento anterior à autorização Android pode ser consumido uma única vez pelo pedido de mídia correspondente, por até 30 segundos, na mesma sessão/origem e apenas para os recursos aceitos. Evita dois diálogos nativos para o mesmo pedido; não cria autorização persistente de mídia.
- Mudanças de documento/aba invalidam consentimentos transitórios. Retornos Android verificam sessão, origem e geração do documento; diálogos de site são descartados com recusa ao navegar/sair.
- Decisões de conteúdo ALLOW/DENY já informadas pelo Gecko são respeitadas, ainda sujeitas às preferências do Snav e às autorizações Android necessárias. Nenhuma nova decisão global de câmera/microfone é persistida.
- Autoplay inaudível segue sua preferência, sem diálogo. Autoplay audível sem decisão de permitir é negado silenciosamente, não liberado automaticamente. Reprodução iniciada pelo usuário não é essa solicitação de autoplay.

### Arquivos, galeria e câmera

`GeckoFilePicker` respeita tipos MIME e seleção única/múltipla:

- **Arquivos:** seletor de documentos filtrado pelo tipo aceito, sem forçar pasta Downloads. O provedor Android pode lembrar sua última pasta; o Snav não deve sobrescrever essa preferência.
- **Galeria:** Photo Picker do Android 13+; fallback de conteúdo visual em versões/provedores sem suporte. Sem READ_MEDIA_IMAGES, READ_MEDIA_VIDEO ou acesso amplo ao armazenamento.
- **Câmera:** `ACTION_IMAGE_CAPTURE` ou `ACTION_VIDEO_CAPTURE`, com saída `FileProvider` privada e grants temporários por URI. `capture` de imagem/vídeo abre captura; caso contrário o usuário escolhe Galeria/Câmera/Arquivos quando os tipos aceitam mídia (inclusive uploads genéricos sem `accept`). Tipos mistos, como imagem/PDF, continuam disponíveis na opção Arquivos sem ficarem limitados à galeria. O atributo `capture=user` fornece uma preferência de câmera frontal, que o app de câmera pode ignorar.
- Permissão CAMERA existente solicitada apenas ao escolher captura. Respeita o bloqueio `allow_camera`. O fluxo externo não pede microfone do navegador para um gravador de vídeo de outro app.
- Aceita resultado bem-sucedido de câmera sem `Intent data`, usando a saída criada pelo próprio Snav. Resultado externo arbitrário `file://`/rede é rejeitado. URIs do próprio FileProvider retornadas por um seletor externo também são recusadas, evitando que um provedor malicioso faça o Snav reenviar arquivos internos previamente preparados.

Gecko160 converte URIs para caminhos reais; Photo Picker/provedores cloud frequentemente não possuem coluna `_data`. Os conteúdos explicitamente escolhidos são copiados em worker para cache privado antes de `FilePrompt.confirm()`. Nomes são sanitizados e preservados sem caminhos do provedor. Não são aceitos caminhos arbitrários vindos do Intent.

Limites explícitos: até 100 itens e 256 MiB por seleção copiada, com reserva mínima de 32 MiB de disco; não há truncamento silencioso. Falhas/cancelamentos não enviam arquivos ao site. Pastas (`webkitdirectory`) e captura de áudio isolada continuam fora desta implementação.

## Segurança, armazenamento e limitações

Não há novas permissões no manifesto, novas dependências, logs de arquivos/valores, endpoints ou alterações em TLS/origens. O FileProvider existente continua não exportado; acrescentou-se somente o subdiretório privado `site_uploads/`, não raízes amplas de armazenamento.

Grants de captura são revogados após o retorno. Cópias/capturas concluídas permanecem temporariamente no cache privado para não apagar arquivos enquanto Gecko os lê; arquivos antigos são elegíveis à limpeza após 24h, executada ao inicializar o seletor ou ao preparar novo upload. Isso não é um apagamento agendado garantido; o Android também pode limpar cache. Não se retém grant persistente de galeria/documentos. Arquivos de seleções falhas são removidos.

Testes novos cobrem intents/filtros, Photo Picker, cópia de content URI sem `_data`, saída de câmera com retorno nulo, rejeição de `file://` externo, confirmação anterior à permissão Android, ausência de diálogo em autoplay, descarte de consentimento e delegates/cancelamento em sessão real de extensão instalada. Os testes de câmera interceptam o Intent e simulam a gravação: não substituem câmera física. Um ContentProvider exclusivo do APK de testes expõe apenas quatro bytes sintéticos e nome fixo, sem `_data`; não é incluído no app distribuído. Os testes de permissão usam uma origem HTTPS de fixture no delegate; não desativam TLS nem usam servidor remoto.

Ainda requerem testes manuais: provedores cloud de terceiros, lentes frontal/traseira em fabricantes distintos, hardware de áudio/vídeo, seleção muito grande, TalkBack, fontes grandes e extensão específica do relato (não informada).

### Correção do seletor de origem — 05/12/2026

O diálogo de upload configurava `setMessage` junto com `setItems`. No
AlertController usado pelo AppCompat/Material, uma mensagem ocupa o painel que
receberia a lista: a janela abria, mas Galeria/Câmera/Arquivos não ficavam tocáveis.
O pedido de arquivo agora usa a mesma lista e o mesmo título de origem, sem a
mensagem concorrente. Não se alteraram permissões, cores, ícones, layouts, APIs
Gecko, consentimento, grants ou o tratamento de arquivos selecionados.

O teste de galeria agora espera uma linha visível, com foco e bounds reais, e
injeta um toque nela antes de verificar o Intent de mídia e o arquivo devolvido
ao Gecko. Um novo teste faz o mesmo para Arquivos em upload sem `accept`,
verificando `ACTION_OPEN_DOCUMENT` e a entrega dos bytes selecionados. Isso evita
o falso positivo de `performItemClick` em uma lista oculta/desanexada. Os testes
interceptam a Activity externa e devolvem URI de fixture: cobrem o lançamento e o
retorno, mas não substituem uso manual de galerias/provedores cloud de terceiros.
