# Mídia em segundo plano — GeckoView + Media3

## Diagnóstico e integração

O GeckoEngineController já tinha um MediaSession.Delegate limitado a fullscreen/play/pause,
mas pausava ao trocar de aba, perder o foco da Activity ou abrir painéis; não havia sessão Android.
A versão do motor permanece **161.0.20261130185826**. A API oficial é a classe de topo
`org.mozilla.geckoview.MediaSession` associada à `GeckoSession` (não uma classe aninhada).
Fonte conferida em `mozilla-firefox/firefox`, tag `FIREFOX_161_0_RELEASE`: MediaSession,
GeckoSessionSettings e Image. Media3 conferido em `androidx/media`, tag `1.8.0`.

- O delegate existente é ampliado, não duplicado: ativação, término, metadados, recursos,
  posição e playback chegam a BrowserMediaCoordinator, em memória e na main thread.
- GeckoMediaPlayer é apenas um adaptador SimpleBasePlayer de estado/comandos para o sistema.
  **Não carrega fontes, decodifica, toca ou desenha mídia**. Não há ExoPlayer ou engine nova.
- BrowserMediaService é o único MediaSessionService de mídia; Media3 1.8.0 gera notificação,
  token, sessão de bloqueio, comandos padrão e interoperabilidade de media buttons/Bluetooth.
- A última aba que começa a tocar assume o transporte Android e pausa a anterior. Selecionar
  ou fechar outra aba não muda a propriedade. Parar/desativar/fechar a origem ou perder seu
  processo remove a sessão. Não se retoma automaticamente a aba substituída.
- Inatividade visual continua usando GeckoSession.setActive/setFocused(false), sem pausa
  explícita e com suspendMediaWhenInactive(false). Não se força toda a página a ficar visível.
- AudioManager/AudioFocusRequest (API 26+) arbitra foco; perda transitória/duck interrompe
  fontes pelo notifySystemAudioFocusChange nativo e ganho retoma apenas as interrompidas.
  Perda permanente e pausa manual não retomam automaticamente. Fones desconectados pausam.
- Um PARTIAL_WAKE_LOCK existe apenas durante reprodução real com foco e é liberado ao pausar,
  interromper, terminar ou destruir o serviço. Media3 promove/remove foreground e notificação.
- Título da mídia, host do site, progresso e recursos vêm da origem; apenas comandos suportados
  são anunciados. A imagem usa Image.getBitmap(256) oficial; compressão PNG em worker e publicação
  validada por aba/instância/revisão, limite 512 KiB, sem fetch HTTP próprio ou arquivo de cache.

## Privacidade, permissões e ciclo de vida

Só foi adicionada a dependência media3-session (com seus transitivos necessários), sem módulo
ExoPlayer. Novas permissões normais: FOREGROUND_SERVICE_MEDIA_PLAYBACK para Android 14+ e
WAKE_LOCK para streaming com tela apagada; FOREGROUND_SERVICE/POST_NOTIFICATIONS já existiam.
Notificações de sessão de mídia têm isenção Android própria; isso não concede notificações web
nem altera sua política por origem. O serviço é exportado para descoberta do sistema, mas a
sessão só aceita o próprio UID, controlador Media3 de notificação ou controlador confiável do SO.
Não há receiver de boot, retomada persistida, autoplay de links ou interfaces JS de produção.

Abas anônimas também podem continuar áudio, mantendo a notificação privada de ciclo de vida já
existente. A notificação de mídia publica somente **Mídia anônima / Snav · Navegação anônima**,
sem título/site/artist/artwork privados; nada é persistido ou logado. Fechar navegação anônima
remove só suas fontes, sem interromper uma aba normal que detenha o transporte. A sessão pública
permite comandos de controladores confiáveis enquanto reproduz mídia privada, mas sem detalhes.

O coordenador usa Context de aplicação e referências a sessões vivas, nunca Activity/View.
O engine remove todas as entradas quando destrói as sessões, limpa dados ou recebe onKill/onCrash.
Serviço START_NOT_STICKY: morte do processo não recria navegador nem playback. Remover tarefa
ou destruir de fato a Activity encerra as sessões, em conformidade com a arquitetura existente;
minimizar, onPause/onStop e apagar tela NÃO as destroem. Não se promete sobreviver a force-stop,
restrições OEM, Activity destruída pelo SO ou página que escolhe pausar ao ficar oculta.

A primeira reprodução inicia serviço enquanto o app está visível; Media3 promove a foreground
quando a sessão/notificação está pronta. Se o SO negar início/promoção/foco, a mídia é pausada,
sem tentativa de contornar restrições de background. Nenhum bypass de HTTPS/TLS, política de
autoplay, isolamento de cookies, permissões de sites ou segurança Gecko foi introduzido.

## Validação

- Build local tentado: `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest`.
  Sandbox sem Java/JAVA_HOME: validação Android depende do CI, não do parser.
- Testes Python estruturais não comprovam áudio nem integração Android.
- BackgroundMediaTest tem cinco testes: três de transporte delegado/identidade, descarte de
  callbacks, comandos suportados, privacidade e ciclo de vida; dois de reprodução real pelo
  Gecko (áudio WAV e vídeo WebM VP8/Vorbis), iniciada por toque, sem decoder/player de teste.
- Ambos os testes reais verificam progresso após troca/fechamento de outra aba, Activity parada,
  tela apagada, media keys play/pause, next/previous, seek absoluto com posição devolvida ao SO,
  título/site/artwork, foco transitório/permanente, término natural, replay e stop sem notificação órfã.
  São observações de estado nativo em emulador; não uma avaliação perceptiva de som audível.
- Fixture WebExtension/WAV/WebM sintética fica somente no APK de teste; não é distribuída em
  produção. HTTPS externo example.com é usado como origem, sem ignorar certificados.
- Código validado: `1faaf1e`. [API 26 mínima aprovada](https://github.com/souhelin/snav/actions/runs/47674911748).
  [Build Gecko aprovado](https://github.com/souhelin/snav/actions/runs/47674911682).
  [CI completo do push aprovado](https://github.com/souhelin/snav/actions/runs/47674905840):
  build/unitários, seleção API 29 e suíte completa API 35, incluindo regressões de navegação,
  abas/formulários e restauração em processos separados com morte real do processo.
  Todos esses resultados são do mesmo SHA de código `1faaf1e`.
- Transparência: a execução paralela do [CI PR](https://github.com/souhelin/snav/actions/runs/47674911660)
  aprovou build/API 29, mas sua primeira API 35 perdeu foco em vários testes de toque. O diagnóstico
  mostrou **Application Not Responding: com.google.android.apps.nexuslauncher** sobre o navegador.
  Foi solicitada reexecução isolada desse job, sem alterar código/asserts, depois cancelada pela
  regra de concorrência ao publicar apenas esta documentação. A execução completa paralela do
  push, acima, já havia terminado aprovada. Não se ocultou a falha nem se tratou o primeiro job
  como aprovado.
- 49 testes Python locais, análise sintática dos 72 arquivos Java, `node --check` da fixture e
  `git diff --check` aprovados. Parser/testes estruturais não substituem compilação ou playback.
- As rodadas anteriores detectaram falhas reais e de fixture: permissão da extensão, sincronização
  de metadados, limpeza de serviços em substituição, recursos preservados no replay e publicação
  imutável de posição. O toque de replay também era interceptado pelo painel de abas aberto
  intencionalmente pelo fechamento; o teste agora retorna à página com Back, sem alterar a UI.
  A restauração da tarefa preserva a identidade do Intent monitorado pelo ActivityScenario.
- Bluetooth físico, desconexão de fone, telefonia real, políticas agressivas de bateria e todos
  os OEMs não foram verificados em hardware. MediaController/media keys/foco no emulador cobrem
  o protocolo do SO, não demonstram todos esses cenários físicos. Não se declara aceitação
  física universal, auditoria de heap prolongada ou sobrevivência a force-stop.
