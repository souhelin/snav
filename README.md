# Snav Browser

Um navegador para Android com foco em navegação simples, privacidade e uma interface própria. O Snav usa **GeckoView**, componente da Mozilla para exibir conteúdo da web.

![Logo do Snav](image/logo.png)

> [!WARNING]
> **O Snav ainda está em desenvolvimento.** O projeto não está concluído e nem todas as funcionalidades estão prontas. Por isso, podem existir bugs, falhas e comportamentos inesperados. Use sabendo que ainda é uma versão em desenvolvimento.

## Sobre o desenvolvimento

O Snav parte de um projeto que comecei há alguns anos e que estou retomando e desenvolvendo novamente. Atualmente, utilizo ferramentas de inteligência artificial como apoio no desenvolvimento. Ainda assim, reviso as alterações e verifico o que foi produzido para avaliar se está correto e se faz sentido para o projeto. Isso não garante que tudo esteja livre de erros.

A manutenção é feita somente por mim, como um projeto pessoal e de hobby. Tento manter o projeto em evolução, mas a frequência das atualizações pode variar: algumas podem sair em intervalos curtos, enquanto outras podem demorar ou não acontecer por um período, dependendo do tempo e das limitações que tenho.

> A documentação descreve o código desta branch. Isso não significa que todos os recursos estejam disponíveis em uma versão distribuída do aplicativo.

## Princípios do projeto

- Preservar a identidade visual original do Snav.
- Usar Material Design 3 sem excesso de componentes.
- Priorizar estabilidade, segurança, privacidade e desempenho.
- Evitar dependências desnecessárias.
- Manter compatibilidade com a arquitetura Android nativa existente.

## Visão geral

O Snav mantém uma interface enxuta e controles acessíveis no próprio aplicativo. A organização visual segue os princípios do **Material Design 3 tradicional**, adaptados à identidade do navegador:

- Hierarquia clara de títulos e informações.
- Cores organizadas por funções semânticas, com suporte aos temas claro e escuro.
- Tipografia legível e níveis de ênfase consistentes.
- Superfícies e cantos moderados, sem decoração desnecessária.
- Estados de interação perceptíveis e feedback breve.
- Componentes usados quando ajudam na navegação, sem ocupar espaço à toa.

A aparência acompanha o tema do dispositivo. Em aparelhos compatíveis, **Cores dinâmicas** pode usar a paleta do sistema; a opção também pode ser desativada para manter as cores do Snav. Quando o recurso não está disponível, o aplicativo usa sua própria paleta. As mensagens breves usam Snackbar, incluindo a opção de desfazer ao desafixar uma página.

Veja [cores e mensagens](docs/MATERIAL_COLOR_E_SNACKBAR.md) para os detalhes da implementação visual.

## Navegação

- Pesquise ou abra endereços pela tela de pesquisa.
- Acesse abas, favoritos, histórico e downloads pelo menu. Cada aba usa uma sessão Gecko independente; a integração de abas com extensões ainda é limitada.
- A tela inicial exibe até quatro atalhos fixados e quatro páginas recentes. Os atalhos podem ser editados e gerenciados.
- Puxe a página para baixo a partir do topo para tentar atualizá-la. O gesto depende da resposta do Gecko e pode ser rejeitado para evitar atualizações acidentais. Em páginas curtas, sem rolagem, o gesto não funcionou no emulador testado; nesse caso, use a opção de recarregar no menu. Consulte [atualização por arrasto](docs/PULL_TO_REFRESH.md).
- Consulte informações do site e use o modo de leitura ou a tradução quando estiverem disponíveis. O resultado depende da página e dos serviços envolvidos.
- No menu de três pontos, ative **Site de computador** para solicitar a versão para desktop e usar um viewport mais amplo. A página é recarregada; a escolha fica na aba atual, inclusive após restaurá-la. Alguns sites ainda podem exibir a versão móvel.

As correções de interface, permissões e lacunas conhecidas da integração estão registradas na [revisão do GeckoView](docs/REVISAO_GECKOVIEW_E_INTERFACE.md).

## Extensões

Em **Ferramentas > Extensões**, o gerenciador nativo abre o catálogo da Mozilla em uma aba para pesquisar extensões e também permite selecionar um arquivo XPI. Links diretos HTTPS para arquivos `.xpi` podem iniciar a instalação com confirmação. O GeckoView verifica o pacote e sua assinatura; a disponibilidade do botão de instalação no site depende da compatibilidade indicada pela Mozilla e do comportamento do próprio site.

A tela também oferece controles para ativar, desativar, atualizar e remover extensões, além de revogar permissões opcionais. Quando a extensão está ativada e fornece uma página de opções válida, suas configurações podem ser abertas pelo gerenciador.

A instalação de uma extensão não garante compatibilidade. A integração com abas e menus de contexto é limitada, e o Snav não oferece um canal genérico de mensagens nativas para extensões de terceiros. O suporte a cada extensão e às suas APIs depende do GeckoView e do que o aplicativo implementa.

Consulte [extensões no GeckoView](docs/EXTENSOES_GECKOVIEW.md) para conhecer os detalhes, limites e orientações de desenvolvimento.

## Navegador padrão

Em **Ferramentas > Navegador padrão**, toque em **Definir navegador padrão** e confirme a escolha no Android. No Android 8 e 9, a opção abre as configurações de aplicativos padrão do sistema. A escolha pode ser alterada a qualquer momento; o estado exibido é atualizado ao voltar ao Snav.

Links web recebidos de outros aplicativos abrem no Snav quando ele for escolhido pelo Android. Uma aba vazia é reutilizada; caso contrário, o link abre em uma nova aba quando houver espaço. Ao atingir o limite de 12 abas, o link é aberto na aba atual. Endereços HTTP continuam bloqueados: o Snav pergunta se deve tentar a versão HTTPS. Ao voltar de um link externo, o Snav percorre o histórico da página e, ao chegar ao início, fecha a Activity para retornar ao aplicativo anterior. O Android pode direcionar links de determinados sites diretamente para seus respectivos aplicativos, de acordo com as configurações de links do dispositivo.

## Privacidade e segurança

O Snav usa as configurações de proteção contra rastreamento do GeckoView e o isolamento dinâmico de cookies de terceiros. A navegação por HTTP é bloqueada; quando possível, o aplicativo tenta acessar a versão HTTPS do endereço. Erros de certificado não são ignorados.

Outros controles:

- Downloads exigem confirmação antes de iniciar.
- Solicitações de localização, câmera e microfone passam pela confirmação no aplicativo e pelas permissões do Android, quando necessárias.
- A limpeza de dados por site usa a API do GeckoView. Ela não garante a remoção de dados pertencentes a origens de terceiros.
- Do Not Track é enviado nas navegações iniciadas pelo Snav que usam esse cabeçalho. Os sites podem ignorar o sinal.

Essas medidas não bloqueiam todo rastreamento nem eliminam todos os riscos. A [política de privacidade e segurança](docs/PRIVACY_SECURITY_POLICY.md) descreve os requisitos e as limitações. Trechos escritos para o antigo WebView devem ser lidos junto à [documentação da migração para GeckoView](docs/GECKOVIEW_MIGRATION.md).

## Ícone do aplicativo

No Android 13 ou posterior, o ícone pode acompanhar as cores do tema do dispositivo quando os ícones temáticos estão ativados e o launcher oferece suporte. Nos demais casos, o Snav usa o ícone colorido.

Veja [detalhes do ícone temático](docs/THEMED_APP_ICON.md).

## Desenvolvimento

| Item | Configuração |
|---|---|
| Versão do aplicativo | v0.1.0 (`versionCode` 2) |
| Plataforma | Android |
| Android mínimo | API 26 (Android 8.0) |
| SDK de compilação | API 37 |
| SDK de destino | API 35 |
| Linguagem principal | Java 17 |
| Interface | Android Views/XML e Compose Material 3 na atualização por arrasto |
| Android Gradle Plugin | 9.1.1 |
| Gradle | 9.3.1 |
| GeckoView | 161.0.20261130185826 |
| Identificador do aplicativo | `io.github.souhelin.snav` |
| ABIs de distribuição | ARM64 e ARMv7 |

A mudança do identificador faz o Android tratar esta versão como um aplicativo separado da versão anterior. Ela não atualiza a instalação antiga nem transfere automaticamente dados, extensões ou permissões. A publicação também exige um cadastro correspondente na loja e uma configuração de assinatura adequada.

### Ambiente

O repositório inclui Gradle Wrapper 9.3.1 com checksum da distribuição. Antes de compilar, instale:

- JDK 17.
- Android SDK 37.
- Android Build Tools 36.0.0.

### Build e testes

Para executar os testes unitários e gerar uma build de depuração:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Para executar os testes instrumentados em um emulador x86_64 conectado:

```bash
./gradlew -PsnavEmulatorTest=true :app:connectedDebugAndroidTest
```

A propriedade seleciona x86_64 para o emulador. As compilações normais continuam usando as ABIs de distribuição. Execute os testes instrumentados em uma instalação isolada: os testes de extensões instalam e removem pacotes de teste.

O workflow [Android PR verification](.github/workflows/android-pr-verify.yml) executa build, testes unitários e testes em emulador. Os testes no emulador não substituem a validação em dispositivos físicos.

### Release

Para gerar um Android App Bundle (AAB) com as ABIs de distribuição:

```bash
./gradlew -PsnavBuildBundle=true :app:bundleRelease
```

Essa propriedade mantém os arquivos intermediários do AAB separados dos APKs por arquitetura.

Para gerar uma release assinada, configure as variáveis de ambiente `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` e `KEY_PASSWORD`, e execute:

```bash
./gradlew :app:assembleRelease
```

Sem todas as variáveis, o projeto pode gerar uma release não assinada para validar o build. Não compartilhe chaves ou senhas. O [workflow de release](.github/workflows/android-release.yml) descreve a configuração de CI, quando disponível.

## Documentação do projeto

Antes de contribuir, leia [AGENTS.md](AGENTS.md). Consulte também o [histórico de alterações](CHANGELOG.md). Resultados registrados no changelog se referem às versões e aos testes indicados em cada entrada.

O código do Snav está sob a [licença MIT](LICENSE). A documentação dos recursos e as dependências podem ter licenças próprias.
