# Renderização e Configurações MD3 tradicional

## Diagnóstico e correções

Inspeção do GeckoView **160.0.20261116130455** (fontes `FIREFOX_160_0_RELEASE`):

- `GeckoView.BACKEND_SURFACE_VIEW` é o padrão. Sua documentação declara que esse backend não permite animar GeckoView, enquanto `BACKEND_TEXTURE_VIEW` permite transformações. O Snav já aplica translações contínuas ao ancestral da superfície na barra dinâmica e aplicava alpha 0,5 ao GeckoView. `RefreshAwareGeckoView` agora escolhe o backend oficial TextureView antes de anexar sessões, preservando a barra/gestos. Nenhuma aceleração gráfica foi desativada.
- O branco inicial do wrapper da superfície não era configurado pela cor de fundo do View pai. `coverUntilFirstPaint(colorSurface)` agora define a cor inicial e o clear color do compositor com o tema existente. O próprio Gecko remove a cobertura no primeiro composite. Não reaplicar a cobertura em cada resume ou navegação: isso poderia ocultar um documento já pintado.
- Escurecimento de páginas mantém a preferência `Dados/brilho`, mas usa um scrim preto nativo não clicável, sem foco e fora da árvore de acessibilidade, em vez de modificar o alpha do compositor. Reader, erros e aviso de tradução permanecem acima dele.
- O contrato de `ContentDelegate.onCrash/onKill` diz que a sessão está fechada e precisa ser aberta novamente. O código anterior só chamava reload em onCrash e ignorava onKill. Ambos agora invalidam estado de mídia/leitura/tradução e prompts daquela sessão, preservam o endereço e mostram recuperação explícita quando a aba está ativa. Não há reload automático nem loop de restauração; a ação do usuário reabre e reanexa a mesma sessão com os delegates existentes e carrega o endereço pela validação HTTPS já existente. Abas interrompidas em segundo plano não são reabertas automaticamente.
- Métodos de foco/atividade/voltar/parar e troca de abas toleram sessões fechadas. A memória de formulários/DOM do processo morto não é recuperável; não prometer restauração de alterações não salvas.

Fontes verificadas: `mobile/android/geckoview/src/main/java/org/mozilla/geckoview/GeckoView.java` e `GeckoSession.java`, no repositório `mozilla-firefox/firefox`, tag acima. APIs reais, sem dependência adicional.

## Configurações

- Barra pequena fixa `MaterialToolbar`, com voltar, e lista plana, sem cartões de configurações, sombras extras, chips, FAB ou novos bottom sheets.
- Categorias: Geral, Aparência, Pesquisa, Privacidade, Segurança, Downloads, Notificações, Avançado e Sobre o Snav.
- Subpáginas usam o `BrowserPanel` nativo já existente. Downloads abre seu gerenciador existente. Pesquisa é uma informação diretamente na lista: Google continua fixo porque não existe preferência implementada para escolher outro mecanismo.
- Os mesmos controles são movidos, não duplicados: escurecimento/cores em Aparência; rastreamento/DNT/dados em Privacidade; permissões em Segurança; solicitação de notificações em Notificações; JavaScript/extensões/diagnóstico em Avançado. Navegador padrão permanece ligado à API de papel do Android.
- Geral descreve a tela inicial existente e mantém o navegador padrão. Não cria outro editor de atalhos: a edição continua somente na tela inicial.
- Sobre usa a versão obtida do PackageManager e créditos dos componentes realmente usados. Não adiciona verificações de atualização, sincronização ou outras funções fictícias.
- Campos informativos não são switches nem ações falsas; só linhas que navegam recebem seta. Mantida a SearchBar inferior já solicitada, útil para os controles agora distribuídos em subpáginas; a busca continua local e abre os controles reais.
- Tipografia Material3, tamanhos mínimos de toque, alturas ajustáveis ao conteúdo e cores semânticas do tema claro/escuro. Mantidos os símbolos Rounded existentes, consistentes com a identidade do Snav, e acrescentado apenas o símbolo oficial de notificações.
- Material Components Views 1.13.0 não oferece um `ListItem` Java equivalente ao composable: reaproveita-se a linha plana existente com MaterialTextView, tipografia/cores MD3 e ripple. Não há migração para Compose nem Material3 Expressive.

## Segurança, privacidade e desempenho (AGENTS seção 18)

- Nenhuma nova permissão, endpoint, dependência, serviço, JS bridge ou armazenamento de credenciais. Manifesto, validação HTTPS/TLS, isolamento e filtros do Gecko não foram flexibilizados.
- Recuperação não contorna o validador de URLs e não reenvia formulários automaticamente; prompts e consentimento transitório do processo perdido são descartados. Preferências usam as chaves existentes; ativar solicitações de notificações não concede autorização ao site ou ao Android.
- Não foram adicionados logs de conteúdo, URLs completas, tokens ou consultas. A nova mensagem de diagnóstico é genérica. Versão/créditos são locais.
- TextureView tem custo adicional de composição/GPU/memória comparado a SurfaceView; é uma troca deliberada para compatibilidade com as transformações já usadas, não uma promessa de melhoria de desempenho. Ainda requer avaliação em aparelhos de pouca memória, vídeos/DRM, tela cheia/PiP e GPUs de fabricantes diferentes.
- Não se afirma que toda tela preta/branca é corrigida: páginas podem ter fundos vazios legítimos e problemas de GPU, rede, sites ou motor exigem diagnóstico no aparelho afetado.

## Verificação

- Parsing de todos os fontes Java/XML e `git diff --check`: passaram.
- 12 testes Python de políticas/infraestrutura: passaram.
- Testes atualizados para as novas categorias/lista plana, ícones semânticos e busca existente.
- `SettingsThemePersistenceTest`: claro/escuro, contraste semântico, posição dos controles e persistência entre Activities.
- `RenderingRecoveryTest`: backend compatível, scrim sem roubo de toque, sessões ativas e de fundo interrompidas, reabertura explícita e renderização de uma página real verificada por screenshot após transformação/ocultação/reattach. Simulação de onCrash/onKill respeita a sessão fechada documentada, não provoca uma falha nativa deliberada.
- Compilação e testes Android serão conferidos no CI e seus resultados registrados no relatório do PR. Parsing não comprova compilação Android.
- Não executados localmente: emulador/Gradle (SDK/Gradle indisponíveis no sandbox). Não comprovados: reprodução no aparelho original sem seus passos/diagnóstico, crash nativo real, várias GPUs/OEMs, sessão longa com pressão de memória, DRM/PiP/vídeo físico, TalkBack e inspeção visual manual em todas as escalas de fonte/tamanhos.
