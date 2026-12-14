---
title: Leitor de QR com barreira local - Plan
type: feat
date: 2026-12-13
topic: qr-local-barrier
artifact_contract: ce-unified-plan/v1
product_contract_source: ce-brainstorm
execution: code
---

# Leitor de QR com barreira local - Plan

## Goal Capsule

- **Objetivo:** quem lê um QR com o app sabe o que o código vai fazer antes de fazer, e nunca entrega a conta do WhatsApp, Telegram ou Signal por um QR de login ou vinculação. Tudo funciona sem rede.
- **Autoridade de produto:** o dono do projeto. Esta fatia é a ideia I4 do documento de ideação, mais o leitor básico que ela precisa. As outras seis ideias não fazem parte deste escopo.
- **Bloqueios abertos:** nenhum.
- **Means:** toda a lógica de segurança fica num módulo Kotlin puro, testável sem Android; o app é uma casca fina por cima (KTD1).
- **Perfil de execução:** um PR. Os testes da lógica rodam localmente com um JDK; o app Android compila e testa no CI do GitHub (KTD10).
- **Condições de parada:** pare se o CI não conseguir compilar o app. Um formato de barreira sem fonte pública segue a regra de KTD5 (fica de fora e é anotado no PR), não para o trabalho.
- **Quem termina:** o agente de implementação constrói, revisa e abre o PR; o merge fica com o dono.
- **Preservação do Product Contract:** sem mudança de escopo. As perguntas "Deferred to Planning" foram respondidas pelas KTDs e saíram de Outstanding Questions. Esclarecimentos sem mudança de escopo: R5 aponta o menu de cada app; R6 inclui `sms:`; os exemplos de R8 descrevem o que as ações fazem de fato; AE7 usa o rótulo de login ou vinculação.

---

## Product Contract

### Summary

Um app Android, para o público geral, que lê QR pela câmera e classifica o conteúdo no próprio celular antes de qualquer ação.
QR de login e de vinculação de aparelho recebem uma barreira que nunca abre o código.
Qualquer outro conteúdo que abriria um app desconhecido recebe um aviso.
Links passam por checagens rápidas locais, e um histórico fica só no celular.

### Problem Frame

A câmera comum abre o que o QR manda abrir, e quem está na frente de um cartaz, adesivo ou e-mail não tem como saber o que vem antes de acontecer.
Os golpes mais caros por QR nem passam por um site.
Um QR de login do Telegram ou de vinculação do WhatsApp ou do Signal entrega a conta inteira a um computador que a vítima não vê.
Segundo a Unit 42, cerca de 3% dos QR codes são deep links de apps. Desses, 44,7% são do Telegram, e 97% dos QR do Telegram são links de login.
Os apps de "QR seguro" que existem só consultam reputação de URL e não dizem nada sobre esses códigos.
As vítimas são justamente quem não sabe reconhecer um formato estranho, então o app precisa explicar em palavras comuns, não em termos técnicos.

### Key Decisions

- **A v1 roda só no celular, sem o Mandacaru.** O Mandacaru não tem autenticação nem limite de uso. Um app público chamando-o direto exporia o servidor, então ele entra junto com a porta do app (ideia I3). Governs R2, R11. (session-settled: user-directed — chosen over chamar o Mandacaru só para teste, ou publicar chamando o Mandacaru direto: um app público não pode expor um servidor sem autenticação)
- **A barreira de login e vinculação nunca abre o código.** A vinculação legítima sempre acontece com a câmera de dentro do próprio app de mensagens, nunca por um leitor de terceiros. Por isso bloquear não atrapalha ninguém que esteja vinculando o próprio aparelho. Governs R4, R5. (session-settled: user-directed — chosen over abrir após um "Fui eu, continuar": esse é exatamente o clique que o golpista pede à vítima)
- **Cautela por padrão para o que o app não conhece.** Uma lista curta de tipos é tratada como conhecida; qualquer outro conteúdo que abriria um app recebe aviso. Um golpe com formato novo cai no aviso já no primeiro dia. As regras vêm dentro do app e se atualizam com novas versões. Governs R6, R7. (session-settled: user-directed — chosen over avisar só formatos conhecidos como perigosos, e sobre regras baixadas de um servidor: o público não reconhece formatos novos, e regras remotas exigiriam servidor e rede na v1)
- **A v1 inclui checagens de link, frases para outros tipos e histórico.** Governs R8–R16. (session-settled: user-directed — chosen over uma v1 só com a barreira: o dono escolheu as três adições num menu de escopo)
- **Link nunca aparece como "seguro".** Sem o Mandacaru, a v1 não sabe se um site é seguro, e um sinal verde num link não verificado é a pior falha possível do app. Governs R12. (session-settled: user-approved — proposto no resumo de escopo e confirmado: antecipa a regra da ideia I2)
- **Pix é um tipo conhecido, com uma linha neutra.** Com cautela por padrão, Pix receberia aviso em todo pagamento, e isso ensinaria a pessoa a ignorar avisos. Governs R10. (session-settled: user-approved — proposto no resumo de escopo e confirmado; a decodificação completa fica com a ideia I1)
- **Link com sinal de alerta ainda pode ser aberto, mas não como ação principal.** Governs R13. (session-settled: user-approved — proposto no resumo de escopo e confirmado, em vez de bloquear)
- **O histórico não guarda o conteúdo de QR de login ou vinculação.** O conteúdo é um token da conta. Governs R16. (session-settled: user-approved — proposto no resumo de escopo e confirmado)

### Requirements

**Leitura**

- R1. O app lê QR pela câmera e mostra o resultado da classificação antes de qualquer ação; nenhum conteúdo é aberto automaticamente.
- R2. Toda a classificação acontece no celular, e o app funciona por completo sem conexão.
- R3. Todos os textos do app estão em português do Brasil, em linguagem que uma pessoa sem conhecimento técnico entende.

**Barreira de login e vinculação**

- R4. Quando o QR é de login ou vinculação de conta (login do Telegram, vinculação de aparelho do Signal e do WhatsApp, e outros formatos conhecidos do mesmo tipo), o app mostra uma tela de barreira que não oferece abrir nem copiar o conteúdo.
- R5. A barreira diz em uma frase o que o código concede (por exemplo, acesso completo e contínuo à conta a partir de outro computador) e onde a vinculação legítima acontece: dentro do próprio app, no menu de aparelhos conectados daquele app.

**Outros tipos de conteúdo**

- R6. O app trata como conhecidos estes tipos: link http(s), Wi-Fi, ligação (`tel:`), SMS pronto (`smsto:` e `sms:`), endereço de cripto, contato, Pix e texto puro.
- R7. Qualquer outro conteúdo que abriria outro app (esquema desconhecido, `intent://` e afins) recebe um aviso genérico de que o código vai abrir outro app e pedir uma ação que o leitor não conhece, e "Abrir" não é a ação principal.
- R8. Cada tipo conhecido que não é link mostra uma frase dizendo o que vai acontecer antes de acontecer (por exemplo, "vai mostrar a rede Wi-Fi X e a senha para você copiar", "vai abrir o discador com o número Y; a ligação só acontece se você tocar em ligar", "vai preparar um SMS para Z com o texto W").
- R9. Endereço de cripto é apresentado como destino de pagamento, com o alerta de que não há como desfazer uma transferência.
- R10. Um QR Pix mostra a linha "Pagamento Pix: confira o recebedor no app do banco antes de pagar", sem decodificar os campos.

**Links http(s)**

- R11. Todo link passa por checagens instantâneas locais: encurtador conhecido de QR dinâmico, domínio com punycode, host que é um endereço IP e link que baixa um APK.
- R12. Nenhum resultado de link usa a palavra "seguro" nem a cor verde. Sem achados, a tela diz "nada suspeito nas checagens rápidas".
- R13. Com qualquer sinal de alerta das checagens, o app explica o sinal em uma frase, e "Abrir" continua disponível, mas deixa de ser a ação principal.
- R14. Para um link, as ações são abrir no navegador e copiar.

**Histórico**

- R15. O app guarda no celular um histórico das leituras, com o tipo e o que o app disse; nada sai do aparelho.
- R16. Para QR de login ou vinculação, o histórico guarda só o tipo, nunca o conteúdo.
- R17. A pessoa pode apagar o histórico inteiro.

```mermaid
flowchart TB
  S[QR lido] --> L{Login ou vinculação?}
  L -->|sim| B[Barreira: explica, nunca abre - R4, R5]
  L -->|não| K{Tipo conhecido?}
  K -->|link http/s| U[Checagens rápidas - R11 a R14]
  K -->|Pix| P[Linha neutra - R10]
  K -->|Wi-Fi, tel, SMS, cripto, contato, texto| O[Frase do que vai acontecer - R8, R9]
  K -->|não, abriria outro app| G[Aviso genérico - R7]
```

### Key Flows

- F1. Leitura de um QR comum
  - **Trigger:** a pessoa abre o app e aponta a câmera para um QR.
  - **Steps:** o app decodifica; classifica no celular; mostra a tela do tipo, com a frase e as ações; a pessoa escolhe; a leitura entra no histórico.
  - **Covered by:** R1, R2, R6, R8, R15
- F2. Golpe de vinculação
  - **Trigger:** alguém pede à vítima que leia um QR "para confirmar a conta".
  - **Steps:** o app reconhece o formato de vinculação; mostra a barreira, sem abrir nem copiar; a pessoa só pode fechar; o histórico registra só o tipo.
  - **Covered by:** R4, R5, R16

### Acceptance Examples

- AE1. **Covers R4, R5.** **Given** um QR `tg://login?token=...`, **when** a pessoa lê, **then** aparece a barreira com a explicação e nenhum botão de abrir ou copiar.
- AE2. **Covers R7.** **Given** um QR com um esquema que o app não conhece, **when** a pessoa lê, **then** aparece o aviso genérico, e "Abrir" existe mas não é o botão principal.
- AE3. **Covers R11, R13.** **Given** um link que termina em `.apk`, **when** a pessoa lê, **then** a tela explica que o link baixa um instalador, e "Abrir" não é o botão principal.
- AE4. **Covers R12.** **Given** um link `https` sem nenhum achado, **when** a pessoa lê, **then** a tela diz "nada suspeito nas checagens rápidas", sem "seguro" e sem verde.
- AE5. **Covers R10.** **Given** um QR Pix estático, **when** a pessoa lê, **then** aparece a linha neutra de Pix, sem aviso genérico.
- AE6. **Covers R2.** **Given** o celular em modo avião, **when** a pessoa lê qualquer um dos QR acima, **then** o resultado é o mesmo.
- AE7. **Covers R16, R17.** **Given** uma leitura de QR de vinculação, **when** a pessoa abre o histórico, **then** vê "QR de login ou vinculação bloqueado" sem o conteúdo, e pode apagar tudo.

### Success Criteria

- Uma pessoa sem conhecimento técnico entende o que o código faz lendo só a primeira frase da tela.

### Scope Boundaries

- Consulta ao Mandacaru: fica para depois da porta do app (I3).
- Tela de veredicto com quatro estados: fica com a I2. Só a regra de nunca mostrar verde (R12) entra agora.
- Decodificação do Pix e lembrança de recebedores: ideia I1.
- Receber links e imagens pelo "Compartilhar" ou pela galeria: ideia I6.
- Reconferir o link na hora de abrir: ideia I5.
- Filtro de links de uso único ou pessoais: ideia I7.
- Regras de classificação baixadas de um servidor.
- Outros idiomas além do português do Brasil.

<!-- ce-section: work-relationships -->
### How This Work Fits Together

Este plano cobre o leitor básico e a camada de classificação local (ideia I4). A divisão abaixo é o entendimento atual, não um roteiro comprometido; a lista completa está em `docs/ideation/2026-12-13-mandacaru-qr-scanner-ideation.html`.

- I3, porta do app na frente do Mandacaru: depende da existência deste app, e permite que links http(s) sejam enviados ao Mandacaru.
  - I2, tela de veredicto com quatro estados: depende de I3 para ter um veredicto, e herda a regra R12.
  - I5, reconferir na hora de abrir: depende de I3 e do `final_url` que o Mandacaru devolve.
  - I7, não enviar links de uso único: depende de I3 e usa a mesma camada de classificação local.
- I1, Pix decodificado no celular: depende da camada de classificação local e substitui a linha neutra de R10. Pode seguir sem I3.
- I6, entrada pelo "Compartilhar": usa a mesma classificação, e pode seguir sem I3.
- I11, Play Store e outras plataformas: vem antes de I8, I9 e I10, começando pela Play Store, e pode seguir sem I3.
- I8, reputação do link em serviços externos: depende de I3, que guarda a chave e a cota das APIs no servidor.
- I9, idade do domínio: depende de I3.
- I10, leituras em sequência: depende de I3, porque só faz falta quando a resposta demora.

### Lacunas frente ao Is This QR Safe (2026-12-14)

Comparação com o isthisqrsafe.com, feita a partir das páginas inicial, Sobre e de privacidade do site. Cada recurso que eles têm e nós não temos entrou no plano, como ideia nova ou dentro de uma ideia que já existia.

| Recurso deles | Onde entra no nosso plano |
|---|---|
| Seguem todos os redirecionamentos e mostram o destino final, inclusive depois de encurtadores | Já coberto por I3 e I2: o Mandacaru devolve cada salto e o `final_url`. A tela de I2 precisa mostrar o destino final em destaque, porque hoje o encurtador só gera o aviso de R11. |
| Reputação do link em mais de 70 motores (VirusTotal, urlscan) | **I8, nova.** Ver abaixo. |
| Aviso de domínio registrado há pouco tempo | **I9, nova.** Ver abaixo. |
| Aviso de link que baixa arquivo ou dispara pagamento | Já coberto: R11 acusa `.apk` no celular, o Mandacaru acusa download forçado, e Pix e cripto já têm tela própria (R9, R10). |
| Ler QR de uma imagem enviada ou da galeria | Já coberto por I6. |
| Fila de até cinco leituras ao mesmo tempo | **I10, nova.** Ver abaixo. |
| Versão web, app para iOS e app nas lojas oficiais | **I11, nova.** Ver abaixo. |
| Base pública de QR maliciosos detectados, com cidade de cada leitura | Não entra. Publicar o que a pessoa leu e onde contraria a promessa de que nada sai do celular sem ela pedir. Pode voltar como coleta opcional e anônima, se o dono quiser. |

Ordem: I11 vem primeiro, porque não depende de I3. Em seguida vêm I8, I9 e I10, depois de I3.

- **I11. Play Store e outras plataformas.** Primeiro a Play Store: tira o passo de instalar o APK fora da loja e traz o módulo do leitor já na instalação (KTD2). Depois, se fizer sentido, iOS: o `:core` em Kotlin puro pode virar Kotlin Multiplatform e ser reaproveitado, com uma interface nova por cima. Uma versão web fica para depois de iOS.
  - **Decidido em 2026-12-14 (pausado à espera da conta e dos testadores):** a conta é pessoal e nova, então o primeiro lançamento passa por um teste fechado com 12 testadores durante 14 dias antes da produção. A Play usa a nossa chave de release atual pelo Play App Signing, para o APK do GitHub e o da loja se atualizarem entre si; a mesma chave serve para enviar à Play. A tag `v*` também gera o AAB e o envia sozinha para a faixa de teste fechado, com uma conta de serviço nos secrets; o primeiro envio é manual. O ícone é um vetor simples desenhado por nós (mandacaru sobre um quadro de QR). Hipóteses ainda não confirmadas: publicar só no Brasil, política de privacidade publicada a partir do repositório, e o formulário de segurança de dados precisa considerar o que o leitor do Google Play services envia. Antes de implementar, conferir se a chave é RSA de 2048 bits ou mais. Ficam com o dono: criar a conta, pagar a taxa, verificar a identidade, aceitar os termos, recrutar os testadores, preencher o Console e tirar as capturas de tela.
  - **Muda com a checagem no Mandacaru (I3), para a política de privacidade e o formulário de segurança de dados:** o app passa a usar conta Google (guarda o e-mail no celular) e envia ao Mandacaru, só quando a pessoa toca no botão, o link lido e um token do Play Integrity. Apagar a conta pelo app tira do Mandacaru a pessoa e a lista de scans dela; o e-mail continua na lista de convites até o dono tirá-lo, e os links ficam no Mandacaru por até 30 dias, sem ligação com a conta. O app passa a pedir as permissões de internet e de estado da rede.
- **I8. Reputação do link em serviços externos.** A porta do app (I3) consulta VirusTotal ou outro serviço de reputação junto com o scan do Mandacaru, e a tela de I2 mostra quantos motores acusaram o link. As duas fontes se completam: a reputação pega golpes já denunciados, e o Mandacaru pega o que ainda não foi denunciado pelo comportamento da página. A consulta é feita no servidor, para a chave e a cota não ficarem no celular. Nenhum motor acusar não vira "seguro" (R12). Antes de implementar, conferir a cota e os termos de uso da API escolhida para um app público.
- **I9. Idade do domínio.** A porta do app (I3) consulta a data de registro do domínio (RDAP) e devolve um achado quando ele foi registrado há poucos dias. O limite de dias fica para o plano de I9. A consulta fica no servidor para manter R2: a camada local continua funcionando sem rede.
- **I10. Leituras em sequência.** Com o Mandacaru, cada resultado leva dezenas de segundos. A pessoa pode ler o próximo QR enquanto o anterior é checado, e o app avisa quando cada resultado fica pronto. O tamanho da fila depende da capacidade do droplet e do limite de uso de I3.

### Dependencies / Assumptions

- A vinculação legítima de WhatsApp, Signal e Telegram acontece pela câmera do próprio app, nunca por um leitor de terceiros. A decisão da barreira depende disso.
- Os formatos de login do Telegram (`tg://login`) e de vinculação do Signal são conhecidos. O conteúdo do QR de vinculação do WhatsApp não é uma URL, e o formato exato ainda precisa ser confirmado.
- O app será distribuído para o público geral.

### Sources / Research

- `docs/ideation/2026-12-13-mandacaru-qr-scanner-ideation.html`: ideia I4 e as outras seis, com a pesquisa de contexto.
- `docs/ideation/grounding.md`: o resumo de contexto sobre o Mandacaru e o cenário de quishing.
- isthisqrsafe.com (páginas inicial, `/about` e `/privacy`, lidas em 2026-12-14): base da seção de lacunas. O site se contradiz em dois pontos: a página inicial diz que é grátis e não fala em conta, e a política de privacidade exige login e cita pacotes pagos.
- Unit 42 (Palo Alto Networks), pesquisa sobre QR codes com deep links de apps e o uso de links de login do Telegram.
- Mandacaru, `api/main.py` em `~/WORK/MandacaruScanner/pnakotic`: `POST /scan` só aceita http(s) e devolve 422 para outros esquemas, então a camada local é a única que cobre esses QR.
- Google ML Kit, Code Scanner (`developers.google.com/ml-kit/vision/barcode-scanning/code-scanner`): sem permissão de câmera; o módulo de leitura é baixado pelo Google Play services na instalação via Play Store (com o meta-data `barcode_ui`) ou no primeiro uso.

---

## Planning Contract

### Key Technical Decisions

- KTD1. **Dois módulos Gradle: `:core` em Kotlin/JVM puro e `:app` Android.** Toda decisão de segurança (classificação, checagens de link, ação principal, redação do histórico) vive em `:core` e é testada sem emulador nem SDK Android. `:app` só lê o QR, mostra o resultado e dispara intents. Rejeitado: um módulo único, porque a lógica que protege a pessoa ficaria testável só com Android.
- KTD2. **Leitura com o Google Code Scanner (`play-services-code-scanner`).** Ele dispensa a permissão de câmera e traz a interface de leitura pronta. O manifesto declara `barcode_ui` para o módulo vir na instalação, e na primeira abertura o app pede o módulo ao Google Play services (`ModuleInstallClient`), para que uma instalação fora da Play Store também fique pronta para uso offline enquanto ainda há rede. Rejeitado: câmera própria com CameraX + ML Kit, porque traz um pedido de permissão e mais código para o mesmo resultado. Custo aceito: exige Google Play services, e uma instalação fora da Play Store baixa o módulo no primeiro uso. Governs R1.
- KTD3. **Regras de classificação como tabelas de código em `:core`, sem arquivo remoto.** Herda a Key Decision de cautela por padrão. Governs R6, R7. (session-settled: user-directed — chosen over regras baixadas de um servidor: regras remotas exigiriam servidor e rede na v1)
- KTD4. **Ordem fixa de classificação.** Primeiro login e vinculação; depois os tipos conhecidos de R6; depois qualquer conteúdo com formato de URI vira "abre outro app" (R7); o resto é texto puro. Formato de URI = conteúdo sem espaço em branco que começa com um esquema (`letra` seguida de letras, dígitos, `+`, `.` ou `-`) e `:`, seguido de algum caractere; assim "Senha: 1234" é texto puro. A ordem garante que um QR de vinculação nunca caia num tipo tranquilo. Governs R4, R6, R7.
- KTD5. **Formatos de login e vinculação reconhecidos na v1:** `tg://login` (qualquer query), `sgnl://linkdevice` e o legado `tsdevice:`, o QR multi-dispositivo do WhatsApp (texto com prefixo `N@` seguido de campos base64 separados por vírgula) e o login remoto do Discord (`discord.com/ra/`). Cada padrão precisa de um exemplo de fonte pública nos testes; um formato sem fonte fica de fora e é anotado no PR. A comparação usa o esquema e o primeiro segmento depois dele, com ou sem `//` (então `tg:login` e `tg://login` casam), sem diferenciar maiúsculas. Um `intent://` cujo `scheme=` e host casem com uma regra também vira barreira. Governs R4.
- KTD6. **O núcleo devolve um resultado estruturado, e o app transforma em texto.** O resultado traz o tipo, os achados e a ação principal como enums. As frases em português ficam nos recursos de string do Android, então trocar uma frase não mexe na lógica. Governs R3, R5, R8.
- KTD7. **A ação principal é decidida em `:core`.** Barreira: só "Fechar". Abre outro app: "Fechar" é principal, "Abrir" é secundária. Link com achado: "Copiar" é principal, "Abrir" é secundária. Link sem achado: "Abrir" é principal, e nenhum estado usa verde nem a palavra "seguro". Demais tipos: Wi-Fi, "Abrir configurações de Wi-Fi" (copiar senha é secundária); ligação, "Abrir discador"; SMS, "Abrir mensagens"; contato, "Adicionar contato"; cripto, Pix e texto puro, "Copiar". "Fechar" existe em todos. A ação principal é um botão preenchido e as secundárias são botões de texto, para a diferença não depender só de cor; com alerta, a secundária diz "Abrir mesmo assim". Governs R7, R12, R13, R14.
- KTD8. **Ações por tipo usam intents do sistema, sem permissões novas.** Link abre no navegador (`ACTION_VIEW`). Ligação abre o discador (`ACTION_DIAL`, nunca `ACTION_CALL`). SMS abre o app de mensagens preenchido (`ACTION_SENDTO`). Contato abre a tela de novo contato. Wi-Fi mostra a rede e permite copiar a senha e abrir as configurações de Wi-Fi. Cripto, Pix e texto puro só permitem copiar. Toda abertura trata a ausência de app capaz (`ActivityNotFoundException`) com uma frase em português, sem travar. Rejeitado: conectar ao Wi-Fi pelo app, porque exige permissões de rede e a pessoa perde a chance de ver para onde está indo. Governs R8, R9, R10, R14.
- KTD9. **Checagens de link em `:core`, sem rede.** Encurtador: o host está numa lista embutida (pelo menos `qrco.de`, `me-qr.com`, `qrs.ly`, `bit.ly`, `tinyurl.com`, `cutt.ly`, `is.gd`, `t.ly`, `rebrand.ly`) ou é subdomínio dela. Punycode: o host, convertido para ASCII (`IDN.toASCII`) antes de todas as checagens, tem algum rótulo começando com `xn--`; assim um domínio em Unicode que imita outro também acusa. Endereço não verificado: um link http(s) cujo host não dá para extrair ou converter vira achado próprio, nunca "sem achado". Host IP: IPv4 em notação de pontos ou IPv6 entre colchetes. APK: o caminho termina em `.apk`, ignorando query e fragmento. Governs R11.
- KTD10. **Build: wrapper do Gradle, catálogo de versões e inclusão condicional do `:app`.** `settings.gradle.kts` só inclui `:app` quando encontra o SDK Android (`local.properties` com `sdk.dir` ou `ANDROID_HOME`), então `:core` testa numa máquina que só tem JDK. O GitHub Actions roda num runner Ubuntu, que já traz o SDK, e executa os testes de `:core`, os testes unitários de `:app` e o build de debug. minSdk 24; demais versões ficam no catálogo e usam as estáveis atuais na hora de implementar.
- KTD11. **Histórico como um arquivo JSON no armazenamento privado do app, com no máximo 200 entradas, as mais novas primeiro.** Rejeitado: Room, porque esquema e migrações não se pagam para uma lista plana. A entrada é montada em `:core` a partir do resultado da classificação, e o tipo de entrada para barreira não tem campo de conteúdo. Governs R15, R16, R17.

### High-Level Technical Design

```mermaid
flowchart TB
  CS[Google Code Scanner] -->|texto bruto| CL[core: classificador KTD4/KTD5]
  CL --> LC[core: checagens de link KTD9]
  CL --> PR[core: resultado e ação principal KTD7]
  LC --> PR
  PR --> UI[app: telas Compose + strings pt-BR KTD6]
  PR --> HI[core: entrada de histórico redigida KTD11]
  HI --> ST[app: arquivo JSON privado]
  UI -->|ação escolhida| IN[app: intents do sistema KTD8]
```

### Assumptions

- Os padrões de KTD5 cobrem os formatos atuais. Os apps mudam os formatos, e um formato novo cai no aviso genérico de R7 até uma atualização.
- AE6 vale depois que o módulo do leitor está no aparelho: na instalação pela Play Store, ou na primeira abertura com rede numa instalação avulsa (KTD2).
- Se o formato do QR do WhatsApp não for confirmado (KTD5), ele cai em texto puro, que só oferece copiar; nada abre, mas a explicação da barreira não aparece.
- A pessoa tem Google Play services; sem ele o leitor não abre. Distribuição pela Play Store fica fora desta fatia.
- O limite de 200 entradas no histórico basta para a v1.
- O SDK Android não é instalado nesta máquina: aceitar as licenças dele cabe ao dono. A validação do `:app` acontece no CI.

### Output Structure

```text
settings.gradle.kts
build.gradle.kts
gradle/libs.versions.toml
gradlew, gradlew.bat, gradle/wrapper/
.github/workflows/ci.yml
core/build.gradle.kts
core/src/main/kotlin/com/mandacaru/qrscanner/core/
core/src/test/kotlin/com/mandacaru/qrscanner/core/
app/build.gradle.kts
app/src/main/AndroidManifest.xml
app/src/main/kotlin/com/mandacaru/qrscanner/
app/src/main/res/values/strings.xml
app/src/test/kotlin/com/mandacaru/qrscanner/
```

---

## Implementation Units

### U1. Esqueleto do projeto e CI

**Goal:** um projeto Gradle com `:core` e `:app` que compila, mais um workflow de CI que prova isso.

**Requirements:** suporte a todos; KTD1, KTD10.

**Dependencies:** nenhuma.

**Files:** `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`, `.gitignore`, `core/build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `.github/workflows/ci.yml`, `README.md`.

**Approach:**
1. Instalar localmente um JDK 17 e o Gradle (Homebrew) só para gerar o wrapper e rodar `:core`.
2. `:core` usa o plugin Kotlin JVM e JUnit; `:app` usa o Android Gradle Plugin, Kotlin e Compose.
3. Aplicar a inclusão condicional de KTD10.
4. Workflow: JDK 17, cache do Gradle, testes de `:core`, testes unitários de `:app`, `assembleDebug`.
5. README curto, em português: o que o app faz e como rodar os testes.

**Test expectation:** none -- esqueleto; a prova é `:core` compilar localmente e o CI passar.

**Verification:** a tarefa de teste de `:core` roda localmente sem SDK Android; o CI compila o APK de debug.

### U2. Classificação do conteúdo

**Goal:** transformar o texto bruto do QR num tipo de conteúdo, com login e vinculação detectados primeiro.

**Requirements:** R4, R6, R7, R9, R10, AE1, AE2, AE5; KTD3, KTD4, KTD5.

**Dependencies:** U1.

**Files:** `core/src/main/kotlin/com/mandacaru/qrscanner/core/QrContent.kt`, `core/src/main/kotlin/com/mandacaru/qrscanner/core/Classifier.kt`, `core/src/main/kotlin/com/mandacaru/qrscanner/core/rules/AccountLinkRules.kt`, `core/src/main/kotlin/com/mandacaru/qrscanner/core/rules/KnownTypeRules.kt`, `core/src/test/kotlin/com/mandacaru/qrscanner/core/ClassifierTest.kt`.

**Approach:**
- Tipos: barreira de conta (com qual app), link, Wi-Fi (rede, segurança, senha), ligação, SMS (número, texto), cripto (moeda, endereço), contato, Pix, abre outro app (esquema), texto puro.
- Wi-Fi no formato `WIFI:`; ligação `tel:`; SMS `smsto:` e `sms:`; contato `BEGIN:VCARD` e `MECARD:`; cripto pelos esquemas `bitcoin:`, `ethereum:`, `litecoin:`; Pix por payload EMV iniciando em `000201` e contendo `br.gov.bcb.pix` sem diferenciar maiúsculas (sem decodificar campos).
- Espaços nas pontas são removidos antes de classificar.

**Execution note:** escreva os testes de barreira antes do classificador; são a garantia central do app.

**Test scenarios:**
- Covers AE1. `tg://login?token=abc` vira barreira do Telegram.
- `TG://LOGIN?token=abc` também vira barreira (esquema sem diferenciar maiúsculas).
- `tg:login?token=abc` (sem `//`) vira barreira do Telegram.
- `intent://login?token=abc#Intent;scheme=tg;end` vira barreira do Telegram, não "abre outro app".
- `sgnl://linkdevice?uuid=x&pub_key=y` e `tsdevice:/?uuid=x&pub_key=y` viram barreira do Signal.
- Um exemplo público do QR multi-dispositivo do WhatsApp vira barreira do WhatsApp.
- Texto comum com vírgulas e `@` (ex.: `fulano@email.com, beltrano@email.com`) não vira barreira do WhatsApp.
- `https://discord.com/ra/abc` vira barreira do Discord.
- `https://exemplo.com` vira link.
- `WIFI:T:WPA;S:Casa;P:senha;;` vira Wi-Fi com rede `Casa`.
- `tel:+5511999999999` vira ligação; `smsto:+5511999999999:oi` vira SMS com texto `oi`.
- `bitcoin:bc1q...` vira cripto.
- Covers AE5. Um payload Pix estático válido vira Pix; o mesmo payload com `BR.GOV.BCB.PIX` em maiúsculas também.
- `Senha: 1234` e `Obs: sala 3` viram texto puro, não "abre outro app".
- Covers AE2. `intent://abrir#Intent;scheme=x;end` e `meuapp://qualquer` viram "abre outro app".
- `apenas um texto` vira texto puro; string vazia vira texto puro.

**Verification:** todos os cenários passam; nenhum formato de barreira é classificado como outro tipo.

### U3. Checagens rápidas de link

**Goal:** apontar, sem rede, os quatro sinais de R11 num link, e marcar como "endereço não verificado" o link que não dá para checar.

**Requirements:** R11, AE3; KTD9.

**Dependencies:** U2.

**Files:** `core/src/main/kotlin/com/mandacaru/qrscanner/core/LinkChecks.kt`, `core/src/test/kotlin/com/mandacaru/qrscanner/core/LinkChecksTest.kt`.

**Approach:** devolve a lista de achados (encurtador, punycode, IP, APK, endereço não verificado); um link pode ter vários. O host passa por `IDN.toASCII` antes das checagens, e um host que não dá para extrair ou converter gera o achado "endereço não verificado" (KTD9).

**Test scenarios:**
- `https://qrco.de/abc` acusa encurtador; `https://sub.bit.ly/x` também.
- `https://xn--pypal-4ve.com` acusa punycode.
- `https://аpple.com` (com "а" cirílico, em Unicode) acusa punycode.
- `https://exa mple.com/` e `http://` sem host acusam "endereço não verificado".
- `http://192.168.0.10/login` e `http://[2001:db8::1]/` acusam host IP.
- Covers AE3. `https://exemplo.com/app.apk?v=2` acusa APK; `https://exemplo.com/APK.APK` também.
- `https://exemplo.com/apk-guia` não acusa APK.
- `https://bit.ly.exemplo.com` não acusa encurtador.
- Um link com encurtador e APK acusa os dois.

**Verification:** cenários passam; nenhuma checagem faz acesso à rede.

### U4. Resultado e ação principal

**Goal:** dado o conteúdo classificado, decidir as ações disponíveis e qual é a principal.

**Requirements:** R5, R7, R8, R12, R13, R14, AE2, AE3, AE4; KTD6, KTD7, KTD8.

**Dependencies:** U2, U3.

**Files:** `core/src/main/kotlin/com/mandacaru/qrscanner/core/ScanResult.kt`, `core/src/test/kotlin/com/mandacaru/qrscanner/core/ScanResultTest.kt`.

**Approach:** um resultado tem tipo, achados, ações disponíveis e a ação principal. Barreira não tem ação de abrir nem de copiar (R4).

**Test scenarios:**
- Covers AE1. Barreira: ações = só Fechar.
- Covers AE2. Abre outro app: Fechar é principal, Abrir existe como secundária.
- Covers AE3. Link com APK: Copiar é principal, Abrir é secundária.
- Covers AE4. Link sem achado: Abrir é principal, Copiar existe; o resultado marca "nada suspeito nas checagens rápidas".
- Link com "endereço não verificado": Copiar é principal, Abrir é secundária, e o resultado não diz "nada suspeito".
- Wi-Fi: Abrir configurações é principal, Copiar senha é secundária; ligação: Abrir discador é principal; SMS: Abrir mensagens; contato: Adicionar contato.
- Cripto, Pix e texto puro: Copiar é principal, e Fechar é a única outra ação.

**Verification:** cenários passam; nenhum estado de resultado tem rótulo "seguro".

### U5. Histórico no núcleo

**Goal:** montar, guardar e limpar o histórico sem nunca guardar conteúdo de barreira.

**Requirements:** R15, R16, R17, AE7; KTD11.

**Dependencies:** U4.

**Files:** `core/src/main/kotlin/com/mandacaru/qrscanner/core/History.kt`, `core/src/test/kotlin/com/mandacaru/qrscanner/core/HistoryTest.kt`.

**Approach:** entrada = data, tipo, achados e, só para tipos que não são barreira, o conteúdo. Repositório lê e grava um arquivo JSON num diretório recebido; arquivo ausente ou corrompido vira histórico vazio.

**Test scenarios:**
- Covers AE7. Uma barreira do WhatsApp entra no histórico sem nenhum trecho do conteúdo original no JSON gravado.
- Um link entra com a URL.
- Ao passar de 200 entradas, a mais antiga sai.
- Limpar apaga todas as entradas e o arquivo fica vazio.
- Arquivo corrompido é lido como histórico vazio, sem erro.

**Verification:** cenários passam em JVM com diretório temporário.

### U6. Leitura, telas de resultado e barreira

**Goal:** o app abre o leitor, mostra a tela certa para cada resultado em português e executa as ações.

**Requirements:** R1, R2, R3, R4, R5, R7, R8, R9, R10, R12, R13, R14, F1, F2, AE1–AE6; KTD2, KTD6, KTD7, KTD8.

**Dependencies:** U4.

**Files:** `app/src/main/AndroidManifest.xml`, `app/src/main/kotlin/com/mandacaru/qrscanner/MainActivity.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/ui/HomeScreen.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/ui/ResultScreen.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/ui/BarrierScreen.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/ui/ResultText.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/Actions.kt`, `app/src/main/res/values/strings.xml`, `app/src/test/kotlin/com/mandacaru/qrscanner/ResultTextTest.kt`.

**Approach:**
1. Tela inicial com o botão "Ler QR" e o acesso ao histórico.
2. Resultado do leitor vai para `:core`; a tela mostra a primeira frase do tipo, os achados e os botões na ordem de KTD7, com estilo de destaque só na ação principal.
3. A barreira usa tom de alerta, explica o que o código concede e aponta o menu de aparelhos conectados do app em questão (R5). Use o nome do menu confirmado na mesma fonte pública exigida por KTD5; sem confirmação, use "no menu de aparelhos conectados do próprio app".
4. Leitura cancelada volta à tela inicial sem mensagem de erro; falha do leitor, inclusive módulo ainda não baixado, mostra uma frase simples. Na primeira abertura, pedir o módulo do leitor (KTD2).
5. Toda abertura de intent passa pelo tratamento de KTD8 para quando nenhum app abre o código.
5. Nenhuma tela usa verde.

**Test scenarios:**
- Todo tipo e todo achado do `:core` tem uma frase mapeada (teste percorre os enums).
- Covers AE1. O texto da barreira de cada app (Telegram, Signal, WhatsApp, Discord) menciona acesso à conta e o menu onde a vinculação legítima acontece.
- Covers AE4. O texto de link sem achado é "nada suspeito nas checagens rápidas" e não contém "seguro".

**Verification:** o teste unitário de `:app` passa no CI e o APK de debug compila. Testar num aparelho com os QR de exemplo fica para o dono, porque esta máquina não tem SDK nem emulador.

### U7. Tela de histórico

**Goal:** a pessoa vê as leituras anteriores e pode apagar todas.

**Requirements:** R15, R16, R17, AE7; KTD11.

**Dependencies:** U5, U6.

**Files:** `app/src/main/kotlin/com/mandacaru/qrscanner/ui/HistoryScreen.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/MainActivity.kt`, `app/src/main/res/values/strings.xml`.

**Approach:** cada leitura entra no histórico por `:core` (U5) ao mostrar o resultado. A tela lista data, tipo e frase curta; barreira aparece como "QR de login ou vinculação bloqueado". Lista vazia mostra "Nenhuma leitura ainda". As entradas só exibem informação: tocar numa delas não abre nada, para o histórico nunca contornar a tela de resultado. "Apagar histórico" pede confirmação antes de apagar.

**Test expectation:** a regra de redação e limpeza já é coberta em U5; aqui só a fiação de UI, provada pelo build.

**Verification:** o APK compila no CI com a tela ligada à navegação.

---

## Verification Contract

| Gate | Onde | Prova |
|---|---|---|
| `./gradlew :core:test` | local (JDK 17) e CI | classificação, checagens, ação principal e histórico (U2–U5) |
| `./gradlew :app:testDebugUnitTest` | CI | todo tipo e achado tem texto em pt-BR (U6) |
| `./gradlew :app:assembleDebug` | CI | o app compila com Code Scanner, telas e histórico (U6, U7) |

Teste em aparelho real fica de fora desta entrega e é anotado no PR.

---

## Definition of Done

- Todos os gates do Verification Contract passam, e o CI do PR está verde.
- Nenhum formato de barreira de KTD5 entra no PR sem teste com exemplo de fonte pública.
- Nenhum texto do app contém "seguro" para link, e nenhum estado usa verde.
- O histórico gravado nunca contém conteúdo de QR de barreira (U5).
- Código de tentativas abandonadas foi removido do diff.
