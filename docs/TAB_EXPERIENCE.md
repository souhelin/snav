# Abas — etapa 3: carregamento e miniaturas

## Implementação

- Cada cartão usa o progresso da sua própria `GeckoSession`. Um indicador circular MD3 determinado ocupa o espaço do favicon durante a carga. Ao parar, falhar ou perder o processo de conteúdo, o favicon retorna. A descrição acessível informa “Carregando”.
- Progresso, título, domínio e miniatura atualizam somente os bindings visíveis. A grade ainda é reconstruída ao alterar sua estrutura ou resultados da pesquisa; não a cada evento de progresso.
- Uma única captura nativa/redução pode ficar em andamento. Eventos concorrentes são agrupados em uma nova tentativa, sem polling. Uma miniatura limpa é reutilizada. Abrir o painel ou concluir/pintar uma página agenda captura, sem recarregar páginas nem criar sessões para prévia.
- `GeckoView.capturePixels()` é chamado na UI, conforme a API oficial GeckoView 161. A redução/corte ocorre em executor de um worker. O resultado RGB_565 mede no máximo 360 × 414, até 298.080 bytes de pixels por aba (12 abas ≈ 3,4 MiB, excluindo overhead e cópias transitórias).
- A API pública utilizada captura primeiro o viewport completo: há custo e memória transitória nativa que o limite da miniatura NÃO elimina. Não há alegação de benchmark ou melhora medida de FPS/latência.
- Resultados só são publicados com Activity retomada, mesma aba ainda aberta e selecionada, mesma sessão anexada, URL e revisão do documento/rolagem, sem leitor/carga/recuperação de conteúdo. Navegação, pausa e fechamento invalidam capturas em trânsito. A última miniatura válida pode continuar visível até a atualização da página.
- Bitmaps brutos e resultados rejeitados não publicados são reciclados. Bitmaps publicados são desanexados/liberados sem `recycle()`, pois o RenderThread pode ainda utilizá-los. Fechamento, descarte do painel e destruição liberam bindings; o executor encerra após trabalho pendente.

## Privacidade e compatibilidade

Miniaturas são apenas de abas normais HTTPS e apenas na memória do processo. Não entram em preferências, checkpoints, arquivos, backup, logs ou transmissão. Abas anônimas não iniciam captura e o binding também recusa miniaturas privadas. Não foram alteradas permissões, dependências, assinatura, versão do Gecko, runtime compartilhado, isolamento de sessões/cookies/storage ou proteções HTTPS/ETP.

Favicon continua usando o carregamento/cache HTTPS preexistente para abas normais; a conclusão atualiza cartões visíveis. Não foi introduzido serviço externo de screenshots. Pixels de abas normais podem conter dados sensíveis em memória; esta implementação não promete apagamento forense, prevenção de screenshots do sistema ou limpeza imediata pelo GC.

API conferida na fonte oficial `FIREFOX_161_0_RELEASE`: `GeckoView.capturePixels()`, `ContentDelegate.onFirstContentfulPaint(GeckoSession)` e delegates de progresso existentes. Não há captura de aba em background sem display; ela mantém sua última prévia até voltar à frente. Vídeo/animação não tem captura periódica. Casos de compositor que recusam captura mantêm placeholder/última prévia, sem loop de retentativas.

## Validação

- 44 testes Python locais passaram, incluindo cinco verificações estruturais novas. Análise sintática Java passou; não substitui typecheck.
- Tentativa local de `./gradlew :app:testDebugUnitTest :app:assembleDebug :app:connectedDebugAndroidTest` bloqueada: não há Java/JAVA_HOME no sandbox.
- `TabExperienceTest` adiciona sete testes Android: progresso independente/identidade dos cartões; metadados/domínio; validação contra sessão/navegação/pausa/fechamento; barreira privada; dimensões/config/pixels da redução; captura real do compositor/reutilização/rolagem; perda de conteúdo/callback tardio.
- Código validado **`5bcbc96`**: [CI PR 47657661479](https://github.com/souhelin/snav/actions/runs/47657661479) e [CI push 47657656654](https://github.com/souhelin/snav/actions/runs/47657656654) aprovados. `verify` executou unitários Java + `assembleDebug`; a suíte completa API 35 inclui os sete testes novos e as regressões existentes, seguida das duas fases de restauração com morte real do processo. `material-legacy` API 29 aprovou sua seleção existente (não os sete novos testes).
- [GeckoView Android build 47657661192](https://github.com/souhelin/snav/actions/runs/47657661192) aprovado; todos os seis checks do PR estavam verdes. As rodadas PR/push passaram sem reexecução. Permanecem avisos de depreciação das Actions, fora do escopo.
- A confirmação acima vem do status dos jobs/steps do CI. O download agregado dos logs por `gh run view --log` retornou EOF neste sandbox; não se atribui um total de casos além dos arquivos/seleções efetivamente configurados.

Limites: asserts determinísticos de delegates não simulam toda ordenação nativa; a captura real depende do compositor e de HTTPS externo. Ainda é necessária avaliação visual/manual em dispositivos físicos claros/escuros e de pouca memória, além de profiling para quantificar ganhos.
