# Auditoria de legado e atualização estável do GeckoView — 05/12/2026

## Escopo e evidências

Regras lidas: `AGENTS.md`, inclusive preservação funcional e revisão de segurança.
Base da auditoria: `07d0cfe9f67a62841c6d26dec88e1df741e31476`, branch
`arena/f0baeaea-snav`. Pesquisa em todos os arquivos versionados, fontes Java/Kotlin,
manifestos, XML, scripts, testes, regras ProGuard e configurações Gradle. Foram
verificadas chamadas diretas, imports estáticos, nomes de classe em strings,
reflexão (`Class.forName`, `getDeclaredMethod`, `getMethod`), callbacks XML e assets.

Referências de branches consultadas sem checkout nem alterações nelas:

- Atual: `arena/f0baeaea-snav`, base de auditoria acima.
- Branch de origem `arena/bec642d7-snav`:
  `84068763043766c42de1febc64659654966cc41d`.
- `main`: `c2f4024ca9ef22ba621be129530979c4999d8d75`.

Os dois utilitários abaixo aparecem também nas bases antigas, mas não há consumo
por outras classes de produção nessas revisões. Na branch atual, somente os testes
de Snackbar ainda chamavam SketchwareUtil. Arquivos de branches não são dependências
de runtime entre si. Um merge futuro que reintroduza chamadas precisa ser revisado;
a pesquisa não garante compatibilidade com commits futuros ou branches não publicadas.

## Remoções fundamentadas

| Arquivo/trecho | Evidência e decisão |
|---|---|
| `app/src/main/java/io/github/souhelin/snav/FileUtil.java` | 604 linhas; nenhuma referência fora da própria classe (uma chamada qualificada interna a createNewFile). Nenhum registro no manifesto, reflexão ou uso nos testes. Rotinas de DATA/path e manipulação de bitmap não atendem ao fluxo atual de upload/download, que usa GeckoFilePicker, FileProvider e MediaStore. Arquivo removido, sem substituir serviços existentes. |
| `app/src/main/java/io/github/souhelin/snav/SketchwareUtil.java` | Sem consumidores em produção. Os únicos consumidores externos eram testes de feedback; migrados para SnavSnackbar/showFeedback antes da remoção. As assinaturas de CustomToast eram wrappers descontinuados, não funcionalidades de UI independentes. Arquivo removido. |
| Oito helpers depreciados no final de `MainActivity.java` | showMessage, getLocationX/Y, getRandom, getCheckedItemPositionsToArray, getDip e getDisplayWidth/HeightPixels. Sem chamadas de produção, XML ou reflexão. Apenas showMessage era chamado por um teste, agora dirigido a showFeedback. Removidos somente esses métodos e quatro imports sem uso. |
| `useLibrary org.apache.http.legacy` e `<uses-library>` correspondente | Nenhuma classe do app importa/usa Apache HttpClient; não há JAR local nem dependência Apache declarada. Integração atual usa Gecko e APIs Android. Removidas as duas declarações opcionais obsoletas. |
| `implementation fileTree(dir: 'libs', ...)` | Nenhuma pasta/JAR local ou arquivo versionado correspondente; removido o classpath vazio. |
| Classpath do plugin Google Services no Gradle raiz | Plugin não aplicado em módulo algum, sem dependência Firebase e sem consumidor de sua configuração. Removida somente a declaração inativa. `.gitignore` de credenciais/google-services.json preservado. |

Não foi inferida origem específica de toda configuração antiga: ausência de uso,
e não o nome ou a aparência do código, fundamenta cada remoção.

## Preservado deliberadamente

- `MainActivity`, seu ciclo de vida e initialize/initializeLogic; `_gone`,
  `_open_sans`, `_interfaces`, `_internet` e `_armazenamento`: executam a
  inicialização da tela, fontes da identidade, interface, Gecko e preferências.
  Nomes herdados não implicam dependência de Sketchware; renomeá-los agora seria
  refatoração cosmética. O Timer/TimerTask participa do retorno/saída e foi mantido.
- IDs numéricos/nomes antigos em XML e campos usados pela Activity, fontes,
  drawables, ícones e imagens. Não foram removidos recursos apenas porque antigos.
- Android nativo, integração Compose já existente, GeckoRuntime/GeckoSession,
  extensões, permissões, notificações, seleção/contexto, downloads e armazenamento.
- `ACCESS_NETWORK_STATE`: apesar de usado pelo helper removido, também é declarado
  e utilizado pelo Gecko. Não foi removido por uma análise apenas das classes do app.
- Preferências, dados dos usuários, package/applicationId, cores, ícones, temas,
  assinatura e segredos de CI. Nenhuma migração de dados nem redesign.

Após a remoção, o código de produção não referencia SketchwareUtil/FileUtil nem
wrappers CustomToast. Referências históricas nesta auditoria e no teste preventivo
não são dependências do aplicativo. O teste Python verifica ausência das classes
retiradas e de referências a elas nas fontes de produção.

## GeckoView: fonte oficial e versão

- Anterior: **160.0.20261116130455**.
- Nova: **161.0.20261130185826**, artefato estável `org.mozilla.geckoview:geckoview`.
- [Metadados oficiais do Maven Mozilla](https://maven.mozilla.org/maven2/org/mozilla/geckoview/geckoview/maven-metadata.xml):
  latest/release apontavam para 161.0.20261130185826 na consulta.
- [POM anterior](https://maven.mozilla.org/maven2/org/mozilla/geckoview/geckoview/160.0.20261116130455/geckoview-160.0.20261116130455.pom)
  e [POM novo](https://maven.mozilla.org/maven2/org/mozilla/geckoview/geckoview/161.0.20261130185826/geckoview-161.0.20261130185826.pom).
- [Product Details Mozilla](https://product-details.mozilla.org/1.0/firefox_versions.json)
  informava Firefox estável 161.0.1. A versão de Firefox desktop não é uma coordenada
  Maven: foi usado o release efetivamente publicado para GeckoView, não um número
  inventado 161.0.1. Sem beta, nightly, experimental ou seletor dinâmico `+`.
- [Fontes oficiais na tag FIREFOX_161_0_RELEASE](https://github.com/mozilla-firefox/firefox/tree/FIREFOX_161_0_RELEASE/mobile/android/geckoview),
  comparadas à FIREFOX_160_0_RELEASE. A tag serve para revisão de API; o POM informa
  a revisão exata do binário (7a5e357cc05ed44e67d9b67ab2b68a53af1df835 no repositório
  mozilla-release). Não se afirma equivalência byte-a-byte entre tag e binário.

POMs: mesmas versões transitivas de Kotlin 2.4.21, AndroidX Core 1.19.1,
Annotation 1.11.0, Annotation Experimental 1.6.0, Collection 1.7.0,
Lifecycle 2.11.0, FIDO 21.3.1, SnakeYAML 2.2 e Media3 1.11.1. Atualizadas por
resolução transitiva do novo artefato, sem overrides ou upgrades paralelos.
AGP 9.1.1, Gradle 9.3.1, JDK 17, compileSdk 37, targetSdk 35, minSdk 26,
Build Tools 36.0.0 e ABIs atuais foram preservados.

Revisados GeckoSession, GeckoView, GeckoSessionSettings, BasicSelectionActionDelegate,
WebExtension, StorageController, build.gradle, manifesto e changelog oficiais. Nas
APIs inspecionadas e utilizadas pelo Snav, não se identificou remoção que exigisse
adaptar delegates. A seleção inclui uma correção upstream de conclusão duplicada
de resultado; não foi copiada ou reimplementada no Snav. Compilação e testes devem
confirmar a integração: documentação sozinha não comprova ausência de regressões.

## Build reproduzível

A base não tinha `gradlew`; a primeira tentativa de `./gradlew assembleDebug`
falhou por arquivo inexistente. Adicionados `gradlew`, `gradlew.bat`,
`gradle/wrapper/gradle-wrapper.jar` oficiais da tag Gradle v9.3.1 e properties
fixadas em Gradle 9.3.1 (a mesma versão já usada na CI). Isso permite executar o
comando pedido sem mudar AGP ou a arquitetura. CI verify passou a usar o wrapper.

Checksums conferidos com a publicação oficial Gradle:

- [Distribuição binária](https://downloads.gradle.org/distributions/gradle-9.3.1-bin.zip.sha256):
  `b266d5ff6b90eada6dc3b20cb090e3731302e553a27c5d3e4df1f0d76beaff06`,
  fixado em distributionSha256Sum.
- [Wrapper JAR](https://downloads.gradle.org/distributions/gradle-9.3.1-wrapper.jar.sha256):
  `b3a875ddc1f044746e1b1a55f645584505f4a10438c1afea9f15e92a7c42ec13`.

Neste sandbox não há JDK/Android SDK; a segunda tentativa local do comando
alcançou o wrapper, mas parou com `JAVA_HOME is not set`. Não é uma build aprovada.
A verificação Android efetiva é executada na CI, com resultados registrados no
relatório da PR para o SHA testado, não inferidos da análise sintática.

## Segurança, privacidade e verificação

- Nenhuma permissão Android adicionada pelo app, bypass TLS/HTTPS, ponte JS,
  telemetria, endpoint de app ou alteração das decisões de consentimento.
- GeckoView 161 acrescenta `org.mozilla.gecko.GeckoClipboardContentProvider`,
  autoridade `${applicationId}.clipboard`. Manifesto oficial: exported=false,
  grantUriPermissions=true. Fonte oficial inspecionada: payloads em memória,
  URIs associados ao clipboard, não acesso arbitrário aos arquivos do Snav.
  `ApplicationIdentityTest` verifica o registro e a não exportação desse provider
  e do FileProvider existente no manifesto efetivamente instalado.
- Clipboard continua sendo exportação explícita para Android/outros apps;
  atualização de motor não equivale a anonimato nem garantia universal de limpeza.
- Removidos helpers obsoletos que continham caminhos externos/DATA/URI de arquivo,
  sem mudar os fluxos funcionais de upload/download. Não há nova persistência ou
  transmissão de dados, nem alteração de credenciais/assinatura.
- Testes de feedback preservam Activity, ContextWrapper, Application context,
  worker/main thread, janelas de diálogo/sheet e pausa/retomada. Mantidos os testes
  de navegação, renderização/recovery, extensões, seleção, permissões e uploads.
- Verificações locais: testes Python, análise sintática Java/XML, sintaxe shell,
  checksums e git diff --check. CI: wrapper testDebugUnitTest/assembleDebug e suíte
  de instrumentação/emulador, Material legado e verificações de código existentes.
  Os resultados de execução ficam no relatório da PR.
- Limites: callbacks sintéticos e testes de emulador não substituem aparelho/OEM,
  TalkBack, longo uso, consumo de memória, mídia/DRM ou compatibilidade universal
  de sites/extensões após atualização do motor. Nenhuma dessas garantias é feita.
