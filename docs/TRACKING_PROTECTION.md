# Proteção aprimorada contra rastreamento — integração GeckoView

## Estado de entrega e evidência

**Os testes instrumentados API 35 e API 29 passaram após as correções do CI.**
A [execução 47595530016](https://github.com/souhelin/snav/actions/runs/47595530016)
validou os jobs `emulator` e `material-legacy` no commit `0313032`, incluindo
bloqueio real, exceções nativas, consultas por origem, cookies particionados,
GPC e ausência de persistência de eventos privados nas estatísticas.

O job `verify` dessa mesma execução encontrou HTTP 429 no Maven Central ao
procurar o GeckoView, apesar de essa dependência ser publicada pela Mozilla.
A resolução do grupo `org.mozilla.geckoview` agora é exclusiva do repositório
oficial já utilizado, evitando probes em Google/Maven Central. Nenhuma versão,
artefato ou validação TLS foi alterada. Nova rodada completa pendente.

Correções anteriores nesta sequência:
- `tracking.example.com`, do mesmo site que `example.com` e fora da tabela
  embutida, foi substituído no fixture por `https://itisatracker.org/tracker.js`,
  presente em `moztest-track-simple` do `LookupCache.cpp` do Gecko 161.
- O teste de ícones passou a navegar à seção de proteção e conferir os símbolos
  shield/cookie nos destinos reais, sem alterar a interface.
- `StorageController` passou a ser obtido na inicialização/main thread e
  reutilizado nas operações de worker; `getStorageController` exige UI thread.
  As asserções nativas não foram removidas nem transformadas em skips.

Dependência mantida sem atualização: `org.mozilla.geckoview:geckoview:161.0.20261130185826`.
APIs conferidas nas fontes oficiais e no `api.txt` da tag `FIREFOX_161_0_RELEASE`.
Essa conferência não substitui compilar contra o AAR integrado nem demonstra que
o binário Maven seja idêntico à tag. Nenhuma API interna/pref arbitrária do
Gecko foi utilizada; as chaves `etp_*` são preferências locais do **Snav**.

### Verificações executadas neste ambiente

- 28 testes Python de políticas/infraestrutura: **passaram**, incluindo oito
  verificações de contratos de fonte para esta integração. Não executam o Gecko.
- 62 fontes Java analisados sintaticamente; 84 XML e manifests JSON dos fixtures
  analisados: **passaram**. Não equivalem a compilação Android.
- `node --check` do novo fixture e `git diff --check`: **passaram**.
- `./gradlew :app:testDebugUnitTest :app:assembleDebug`: inicialmente parou por
  ausência de Java/JAVA_HOME. Foi obtido um runtime Java 17 isolado em `/tmp`,
  sem dependência nova no app, e a execução foi tentada novamente. O wrapper
  falhou no download de Gradle 9.3.1 em `services.gradle.org`, com
  `SSLHandshakeException`/EOF de rede. **A compilação não começou.** A verificação
  TLS não foi desativada para contornar a restrição.
- Instrumentação `connectedDebugAndroidTest`: também tentada novamente com
  Java 17 e bloqueada pelo mesmo download de Gradle. SDK/emulador não estão
  configurados localmente. **A execução local permaneceu bloqueada; os resultados Android acima são do CI.**
- Build release/assinatura não executadas. Nenhum APK desta revisão foi validado.

## Arquitetura e alterações

A implementação anterior já possuía runtime único, sessões independentes por aba,
um booleano `tracker_blocking`, categorias padrão e isolamento nativo de cookies.
O novo código reutiliza essa arquitetura:

- `TrackingProtectionPolicy`: traduz preferências locais para as APIs públicas
  de `ContentBlocking.Settings`, seu `Builder` e `GeckoRuntimeSettings`.
- `GeckoEngineController`: aplica a política antes de abrir a primeira sessão e
  reaplica as mudanças ao runtime compartilhado. O gate nativo
  `GeckoSessionSettings.setUseTrackingProtection(true)` permanece ativo em
  todas as sessões; o modo personalizado escolhe categorias, não um segundo
  interruptor global oculto. Abas futuras recebem o mesmo gate.
- `MainActivity`: substitui o antigo interruptor por uma subpágina da categoria
  Privacidade, usando o `BrowserPanel`, toolbar pequena, linhas planas,
  `MaterialSwitch`, diálogos e cores/ícones já existentes.
- `main.xml`: rótulo inicial da pílula neutro; o texto efetivo é preenchido pela
  política persistida, sem afirmar proteção ativa antes de lê-la.
- Testes instrumentados novos, atualização do teste da pílula e inclusão do
  teste de configurações no job legado API 29. A suíte completa API 35 já
  descobre automaticamente as novas classes.

O workspace continha mudanças anteriores em diversos arquivos. Elas não foram
revertidas. Alterações locais não relacionadas em `AGENTS.md` e a exclusão de
`docs/UI_GUIDELINES.md` foram mantidas fora do commit desta integração. `UI_GUIDELINES.md` não
estava disponível na árvore; foram seguidos `AGENTS.md`, a política de privacidade,
os componentes reais e os documentos MD3 existentes. Não foi recriado esse arquivo.

## Níveis e recursos nativos

| Recurso | Normal (padrão novo) | Rigoroso | Personalizado |
|---|---|---|---|
| AntiTracking | `DEFAULT`, `CRYPTOMINING`, `FINGERPRINTING`, `STP` | `STRICT`, `STP` | AD, ANALYTIC, SOCIAL/STP, CONTENT, CRYPTOMINING, FINGERPRINTING e EMAIL individuais |
| EtpLevel | `DEFAULT` | `STRICT` | `DEFAULT` |
| EtpCategory | `STANDARD` | `STRICT` | `CUSTOM` |
| Cookies normais/privados | `ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS` | igual | isolamento ou `ACCEPT_NON_TRACKERS` |
| Fingerprinting | lista conhecida + mitigação básica nativa; mitigação adicional no privado | também `setFingerprintingProtection(true)` | switch controla listas e mitigações nativas |
| Bounce Tracking Protection | desativada | `BOUNCE_TRACKING_PROTECTION_MODE_ENABLED` | switch próprio |
| Query Parameter Stripping | ativado normal/privado | igual | switch próprio |
| Lista de compatibilidade principal | ativada por padrão | igual | preferência independente do nível |
| Lista de compatibilidade adicional | ativada por padrão | desativada por padrão | preferência independente do nível |

`DEFAULT` não inclui mineração/fingerprinting; esses bits são explicitamente
adicionados ao Normal para atender ao escopo solicitado. `STRICT` também contém
CONTENT e EMAIL. O teste nativo TEST permanece nos presets da Mozilla, mas não
é apresentado como categoria de proteção ao usuário. Não se promete que estes
presets sejam uma reprodução integral de todas as preferências internas do Firefox.

No personalizado, desligar isolamento **não permite todos os cookies**: mantém
`ACCEPT_NON_TRACKERS`. A interface descreve isso. Cookies próprios continuam
permitidos. As escolhas são aplicadas também ao cookieBehaviorPrivateMode sem
remover `usePrivateMode` ou o contexto privado de cada sessão.

Não há filtros Java próprios, listas ad hoc, remoção manual de `utm_*`, proxy de
requisições nem engine substituta. As listas são as do Gecko. Bloquear rastreadores
de anúncios não significa bloquear todos os anúncios. Fingerprinting não é
eliminado universalmente. Bounce Protection observa intermediários e remove seus
dados segundo elegibilidade/prazos nativos; não impede todo redirecionamento nem
purga imediatamente ao trocar o switch. Query Stripping depende das listas e das
condições de navegação nativas, não de uma regex do Snav.

## Persistência e ciclo de vida

`Dados/etp_mode`, `etp_custom_*`, `etp_gpc`, `etp_statistics` e as duas preferências
de compatibilidade são persistidas via SharedPreferences. Ao construir outro
controller/runtime, a política é lida novamente antes de abrir suas sessões.
A decisão legada explícita `tracker_blocking=false` é migrada uma única vez para
Personalizado sem as categorias de rastreadores, preservando isolamento e stripping
existentes. Não há redefinição silenciosa para Normal a cada inicialização.

Mudanças atualizam o runtime compartilhado e o gate de todas as abas existentes;
não recarregam formulários silenciosamente. A UI pede recarregar o conteúdo já
aberto. Isso não desfaz scripts já executados, requisições já feitas ou dados
previamente coletados por sites.

## Exceções e correção de sites

Há dois mecanismos diferentes, descritos separadamente na UI:

1. **Corrigir problemas principais/adicionais** usa
   `allowListBaselineTrackingProtection`/`allowListConvenienceTrackingProtection`.
   São listas de compatibilidade mantidas pelo Gecko, com alcance no navegador,
   que permitem apenas as exceções previstas nessas listas. Não são uma API de
   correção granular para qualquer domínio arbitrário.
2. **Desativar proteção para o site aberto** usa o `ContentPermission` original
   `PERMISSION_TRACKING`, recebido em `NavigationDelegate.onLocationChange`, com
   `StorageController.setPermission(... VALUE_ALLOW)`. Reativar usa `VALUE_DENY`,
   nunca `VALUE_PROMPT` (não aceito para tracking). Não se fabrica principal,
   permissão via JSON ou exceção por comparar strings em um filtro próprio.

A ação manual requer confirmação com aviso de privacidade e perda de alterações
não enviadas por recarregar. Somente sites HTTPS são oferecidos. O controller
confere que é o objeto nativo do documento/sessão ainda válido. Navegação e perda
do processo invalidam o objeto. Não desliga o gate global ou categorias do runtime
para corrigir um site. O escopo por origem/domínio/subdomínios é decidido pelo
permission manager do Gecko, não ampliado pelo Snav. Outras abas do mesmo site
precisam ser recarregadas.

Exceções normais persistem no Gecko. O gerenciador consulta `getAllPermissions`,
filtra tracking permitido e exclui permissões privadas. Não persiste uma segunda
lista de domínios nas preferências do app. A exceção privada usa o contexto privado
original e expira com a sessão; nunca se chama `setPrivateBrowsingPermanentPermission`.
Não há API pública verificada para uma segunda exceção manual mais granular;
as duas listas de compatibilidade não são apresentadas como tal.

## Privacidade adicional e estatísticas

GPC usa `GeckoRuntimeSettings.setGlobalPrivacyControl`. O setter documenta GPC
sempre ativo no privado, mesmo se desligado no normal. Não é bloqueio técnico de
venda/compartilhamento nem garantia de cumprimento pelo site. DNT existente
permanece separado, explicitamente descrito como solicitação que pode ser ignorada.

Não existe uma classe pública Java `ContentBlockingDatabase` no `api.txt`
consultado. O banco nativo é habilitado por `contentBlockingDatabase` e consultado
pelo `ContentBlockingController.sumAllTrackingDbEvents`; limpar usa `clearTrackingDb`.
O controller também oferece consultas por data/tipo, mas a UI atual apresenta
somente o total agregado real. Não mostra URLs, não produz contagens sintéticas e
não chama uma lista de anúncios bloqueados de “pessoas impedidas de rastrear”.

As operações de banco reutilizam o worker de armazenamento existente; o
`ContentBlockingController` é obtido na UI thread, e as consultas `@HandlerThread`
rodam no worker. Resultados voltam à main thread e não abrem uma tela se a Activity
ou destino original já foi abandonado. Falha aparece como indisponibilidade, não
como zero fictício. Desligar estatísticas interrompe registros futuros; apagar
é uma confirmação separada e remove somente esse banco.

A fonte oficial `WindowGlobalParent::MaybeReportContentBlockingLog` verifica
`UsePrivateBrowsing()` e não chama `ContentBlockingLog::ReportLog` no privado.
A persistência é agregada por tipo/dia no banco nativo. O teste nativo `nativeDatabaseDoesNotPersistPrivateTrackingEvents` passou na
execução API 35 indicada acima; isso cobre o cenário exercitado, não uma auditoria
universal de todos os mecanismos internos do Gecko.

## Cobertura dos testes nativos

- `TrackingProtectionTest`: migração do booleano antigo; valores reais dos
  getters do runtime para cada nível e cada controle personalizado; preservação
  de Safe Browsing, gate das abas normais/de fundo/privadas e identidade privada;
  switches ligados ao backend; persistência entre Activities/recriação.
- `TrackingProtectionGeckoTest`: extensão de teste HTTPS, script classificado
  pelo Gecko e callback `onContentBlocked` real; exceção nativa de example.com,
  outro domínio ainda protegido, retorno após recriação e remoção da exceção;
  cookies de iframe de example.org particionados entre example.com/example.net,
  cookie first-party funcional e GPC no DOM; crescimento real do banco após
  bloqueios normais e ausência de crescimento após um bloqueio privado.
- O fixture não é carregado pelo app normal: fica no sourceSet debug somente
  com `-PsnavEmulatorTest`, usa origens de teste fixas e é desinstalado no finally.
  Sem bypass TLS, HTTP global, permissão ampla de hosts, eventos falsos ou seed
  de estatísticas. Falha de rede/classificador causa falha do teste, não skip.
- Compatibilidade ampla de sites, purga após o prazo de bounce tracking,
  stripping com listas reais, eficácia das mitigações de fingerprinting,
  persistência após **morte real do processo**
  ainda não foram demonstradas. Recriar Activity não equivale a matar o processo.

Comandos para validar em ambiente Android/Java 17 configurado:

```sh
python3 -m unittest discover -s .github/scripts/tests -v
./gradlew :app:testDebugUnitTest :app:assembleDebug
./gradlew -PsnavEmulatorTest=true :app:connectedDebugAndroidTest
```

## Revisão de segurança, privacidade e desempenho (AGENTS §18)

- Sem novas permissões Android, dependências, engine, credenciais, endpoint de
  produção ou ponte JS na produção. Manifesto e validação HTTPS/TLS preservados.
- Preferências são locais; exceções ficam no permission manager; estatísticas
  ficam no banco nativo local e podem ser desativadas/apagadas. Sem logs novos
  de URL, termos, conteúdo, tokens ou nomes de arquivos.
- Sem worker por aba, polling, interceptação/refetch de sub-recursos ou cálculo
  Java por evento de rastreamento na produção. A captura de permissões é feita
  no callback de navegação existente. Listas e banco têm os custos nativos.
- Rigoroso pode quebrar sites; exceções reduzem privacidade intencionalmente e
  só são criadas após confirmação. Não se promete anonimato, bloqueio absoluto,
  eliminação de fingerprinting ou auditoria completa de segurança.
- Pendente: rodada completa após o ajuste de repositório, inspeção visual/TalkBack/fontes grandes,
  sites reais dependentes de recursos bloqueados, OEMs e sessões longas.

## Referências oficiais consultadas

Base: `https://github.com/mozilla-firefox/firefox/blob/FIREFOX_161_0_RELEASE/`

- `mobile/android/geckoview/api.txt`
- `mobile/android/geckoview/src/main/java/org/mozilla/geckoview/ContentBlocking.java`
- `mobile/android/geckoview/src/main/java/org/mozilla/geckoview/ContentBlockingController.java`
- `mobile/android/geckoview/src/main/java/org/mozilla/geckoview/GeckoRuntimeSettings.java`
- `mobile/android/geckoview/src/main/java/org/mozilla/geckoview/GeckoSessionSettings.java`
- `mobile/android/geckoview/src/main/java/org/mozilla/geckoview/GeckoSession.java`
- `mobile/android/geckoview/src/main/java/org/mozilla/geckoview/StorageController.java`
- `mobile/shared/modules/geckoview/GeckoViewStorageController.sys.mjs`
- `mobile/shared/modules/geckoview/GeckoViewTrackingDB.sys.mjs`
- `dom/ipc/WindowGlobalParent.cpp`, `toolkit/components/antitracking/ContentBlockingLog.cpp`
- Testes oficiais `TrackingPermissionService.java`, `ContentBlockingControllerTest.kt`
  e `mobile/android/geckoview/src/androidTest/assets/www/trackers.html`.
