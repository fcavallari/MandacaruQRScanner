---
title: Checar link no Mandacaru pelo app - Plan
type: feat
date: 2026-12-14
topic: mandacaru-check
artifact_contract: ce-unified-plan/v1
product_contract_source: ce-brainstorm
execution: code
---

# Checar link no Mandacaru pelo app - Plan

## Goal Capsule

- **Objetivo:** um convidado que lê um link no app consegue saber, com um toque, o que o Mandacaru viu ao abrir aquela página. Nenhum link sai do celular sem esse toque.
- **Means:** o app vira cliente da rota `/qr` que já existe no Mandacaru, com a lógica do cliente no módulo Kotlin puro (KTD1).
- **Autoridade de produto:** o dono do projeto. Esta fatia é o lado do app da ideia I3. A tela de quatro estados (I2) e as ideias I5, I7, I8, I9 e I10 não fazem parte deste escopo.
- **Bloqueios abertos:** nenhum para implementar. O teste de ponta a ponta depende das configurações do dono listadas em Dependencies / Assumptions.
- **Perfil de execução:** dois PRs neste repositório. O primeiro só acrescenta o disparo manual ao workflow de release (U8), porque o GitHub só aceita esse disparo depois que ele está no `main`; o segundo traz o resto. A lógica nova roda e testa localmente com um JDK; o app Android compila e testa no CI.
- **Condições de parada:** pare se o CI não conseguir compilar o app com as dependências novas, ou se o contrato da porta no `main` do Mandacaru (`docs/api-v1.md`) divergir do que este plano descreve.
- **Quem termina:** o agente de implementação constrói, revisa e abre o PR; o merge, a configuração no Google Cloud e no droplet e o teste no aparelho ficam com o dono.
- **Preservação do Product Contract:** changed: R12 e AE9 — os achados do Mandacaru são frases livres em inglês com trechos da página, não códigos, e o dono escolheu mostrar só a quantidade nesta fatia. R16 já está feito fora deste plano, no `main` do Mandacaru (PR #27). AE7 ganhou o caso em que a renovação do login falha (KTD7). changed: R9, R10 e AE9, e novos AE10 e AE11 — na revisão, o dono decidiu que a checagem terminada pode ser reaberta pelo histórico só para leitura e que a contagem de achados só aparece nos veredictos de alerta. As perguntas que estavam em Outstanding Questions foram respondidas pelas KTDs.

---

## Product Contract

### Summary

A tela de um link ganha o botão "Checar no Mandacaru".
Quem entrou com uma conta Google convidada envia o link à porta `/qr` e recebe, numa tela simples, o veredicto, o destino final, os redirecionamentos, o cloaking e, quando o veredicto é de alerta, quantas observações o Mandacaru anotou.
O resultado fica no histórico e pode ser reaberto dali só para leitura.
As checagens locais continuam iguais, sem rede e sem login.

### Problem Frame

As checagens locais só veem o texto do link.
Um link sem encurtador, sem punycode e sem `.apk`, que leva a uma página de phishing, sai como "nada suspeito nas checagens rápidas".
O Mandacaru abre a página em seis perfis de navegador, segue os redirecionamentos e compara o que cada perfil viu, mas até agora o app não falava com ele.
A porta `/qr`, com login Google, lista de contas permitidas, limites por pessoa e Play Integrity, já está pronta no Mandacaru, à espera de um cliente.

### Key Decisions

- **Só convidados nesta fatia.** Quem não está na lista de contas da porta continua só com as checagens locais. Abrir para qualquer pessoa que instalar fica para depois. Governs R3. (session-settled: user-directed — chosen over abrir para qualquer um que instalar, ou só o dono: um droplet com dois workers não aguenta o público, e o dono quer testar com pessoas reais)
- **A entrada é o login Google com a lista de contas que a porta já tem.** Convidar alguém é pôr o e-mail na lista do servidor. Governs R2, R3. (session-settled: user-directed — chosen over QR de convite de uso único, ou os dois: a porta já existe e não precisa mudar)
- **O link só sai do celular quando a pessoa pede.** Governs R5, R6. (session-settled: user-directed — chosen over enviar todo link automaticamente: um link de uso único seria gasto, e todo link iria para o servidor)
- **Uma tela simples agora; a tela de veredicto de quatro estados fica com a I2.** Governs R10, R11, R12. (session-settled: user-directed — chosen over entregar I3 e I2 juntas: a I2 exige mudanças no Mandacaru, como levar a detecção de bloqueio anti-robô para o URL probe)
- **Os achados aparecem só como quantidade.** O servidor manda frases em inglês com hosts, nomes de arquivo e títulos tirados da página, e um atacante controla esses trechos. Governs R12. (session-settled: user-directed — chosen over códigos estáveis no Mandacaru ou traduzir pelo começo da frase: a explicação de cada achado vai junto com as mudanças da I2 no servidor)
- **No beta, a porta não exige Play Integrity.** O app só passa nessa checagem quando estiver no Play Console (I11), e a conta da Play ainda não foi aprovada. A lista de contas continua barrando quem não foi convidado. Governs R7, R16. (session-settled: user-directed — chosen over esperar a conta da Play para testar de ponta a ponta)
- **A contagem de achados só aparece nos veredictos de alerta, como "observações".** O Mandacaru anota achados leves ou neutros mesmo quando o veredicto é `safe` ou `unknown`, e "Nada encontrado" ao lado de "2 sinais" se contradiria. Governs R10. (session-settled: user-directed — chosen over mostrar "N sinais" em todo veredicto: a contagem contradiria o veredicto)
- **Uma checagem terminada pode ser reaberta pelo histórico, só para leitura.** A tela mostra o resultado com "Copiar" como única ação; o histórico continua nunca abrindo um link. Governs R9. (session-settled: user-directed — chosen over guardar só o veredicto: quem sai da tela durante a espera perderia o resto do resultado)
- **Login traz a opção de apagar a conta pelo app.** A Play exige isso de apps com conta, e a porta já tem a rota. Governs R4. (session-settled: user-approved — proposto na síntese de escopo e confirmado)
- **"safe" e "unknown" do servidor não viram verde.** É a regra R12 do plano `docs/plans/2026-12-13-2109-feat-qr-local-barrier-plan.md` aplicada ao resultado remoto. Governs R11. (session-settled: user-approved — proposto na síntese de escopo e confirmado)
- **A espera não prende a pessoa na tela.** Governs R8, R9. (session-settled: user-approved — proposto na síntese de escopo e confirmado)
- **A ação principal segue a regra do plano anterior (KTD7 de `docs/plans/2026-12-13-2109-feat-qr-local-barrier-plan.md`), com o veredicto do Mandacaru contando como sinal.** Governs R13.

### Requirements

**Entrar**

- R1. O botão "Checar no Mandacaru" aparece só na tela de link http(s). Barreira, Pix, Wi-Fi e os demais tipos não o têm.
- R2. Sem login, tocar no botão leva à entrada com a conta Google e, depois dela, de volta à mesma leitura, sem enviar nada ainda.
- R3. Uma conta fora da lista vê a frase "Sua conta ainda não foi convidada para checar links no Mandacaru" e a tela do link continua com as checagens locais.
- R4. A pessoa pode sair da conta e pode apagá-la pelo app. Apagar remove a pessoa e a lista de scans dela da porta, e a próxima checagem pede login de novo.

**Enviar**

- R5. Um link só é enviado à porta quando a pessoa toca no botão daquela leitura. Nenhuma leitura, nova ou do histórico, é enviada sozinha.
- R6. Junto do botão, uma linha avisa que checar um link de uso único (ingresso, pagamento, login) pode gastá-lo.
- R7. O pedido leva um token do Play Integrity quando o aparelho consegue gerar um. Sem token, o pedido segue, e a porta decide.

**Esperar**

- R8. Enquanto o scan roda, a tela mostra "Checando no Mandacaru…" e há quanto tempo, e a pessoa pode sair dela.
- R9. O resultado fica guardado na entrada do histórico daquela leitura e pode ser reaberto dali, só para leitura, com "Copiar" como única ação. Um scan que ainda não terminou volta a ser consultado quando o app é aberto de novo.

**Resultado**

- R10. A tela de resultado mostra o veredicto em uma frase, o destino final, quantos redirecionamentos houve e se a página mudou conforme o aparelho (cloaking). Só nos veredictos `suspicious` e `malicious` ela mostra também quantas observações o Mandacaru anotou.
- R11. O veredicto aparece assim: `malicious` como "Perigoso", `suspicious` como "Suspeito", `safe` como "Nada encontrado pelo Mandacaru" e `unknown` como "Não consegui verificar esta página". Nenhum estado usa verde nem a palavra "seguro".
- R12. Nenhum texto livre do servidor aparece na tela; dos achados, o app mostra só quantos são. O destino final aparece como endereço, sem virar link clicável.
- R13. Na tela de resultado, se houver qualquer sinal de alerta, "Copiar" é a ação principal e "Abrir mesmo assim" é a secundária; sem nenhum sinal, "Abrir" é a principal. Contam como sinal os veredictos `malicious`, `suspicious` e `unknown` e qualquer achado das checagens locais.
- R14. Cada recusa da porta vira uma frase em português, sem código técnico: limite atingido (com o tempo até poder tentar de novo), endereço local ou privado que o Mandacaru não visita, serviço indisponível e sem internet. Em todos os casos as checagens locais continuam na tela.

**Sem rede e sem conta**

- R15. Sem internet ou sem login, tudo o que o plano `docs/plans/2026-12-13-2109-feat-qr-local-barrier-plan.md` entrega funciona igual. O botão explica que a checagem no Mandacaru precisa de internet.

**Mandacaru**

- R16. O compose de produção do Mandacaru lê `PLAY_INTEGRITY_ENFORCE` do `.env`, com `true` como padrão, em vez de fixá-lo em `"true"`.

```mermaid
flowchart TB
  L[Tela do link: checagens locais] --> B{Toca em Checar no Mandacaru?}
  B -->|não| N[Nada sai do celular - R5]
  B -->|sim| S{Logado?}
  S -->|não| G[Login Google - R2] --> A
  S -->|sim| A{Conta convidada?}
  A -->|não| X[Ainda não foi convidada - R3]
  A -->|sim| E[Envia e espera - R7, R8]
  E --> R[Resultado simples - R10 a R13]
  E --> F[Recusa em português - R14]
  R --> H[Guardado no histórico - R9]
```

### Key Flows

- F1. Checar um link
  - **Trigger:** um convidado lê um QR com link e toca em "Checar no Mandacaru".
  - **Steps:** o app envia o link; mostra "Checando no Mandacaru…"; consulta a porta até o resultado chegar; mostra a tela simples; guarda o resultado no histórico.
  - **Covered by:** R1, R5, R7, R8, R10, R11, R12, R13, R9
- F2. Primeira checagem sem login
  - **Trigger:** alguém toca no botão pela primeira vez.
  - **Steps:** o app abre a entrada com a conta Google; volta à leitura; se a conta não estiver na lista, mostra a frase de R3; se estiver, segue como F1 depois de um novo toque.
  - **Covered by:** R2, R3
- F3. Apagar a conta
  - **Trigger:** a pessoa escolhe apagar a conta.
  - **Steps:** o app pede confirmação; apaga a conta na porta; sai da conta no aparelho.
  - **Covered by:** R4

### Acceptance Examples

- AE1. **Covers R5.** **Given** um link lido, **when** a pessoa não toca no botão, **then** nenhum pedido sai para a porta, nem ao abrir o histórico depois.
- AE2. **Covers R3.** **Given** uma conta Google fora da lista, **when** a pessoa toca no botão, **then** aparece "Sua conta ainda não foi convidada…" e as checagens locais continuam na tela.
- AE3. **Covers R11, R13.** **Given** um resultado `safe` e nenhum achado local, **when** a tela de resultado aparece, **then** diz "Nada encontrado pelo Mandacaru", sem verde, e "Abrir" é a ação principal.
- AE4. **Covers R11, R13.** **Given** um resultado `unknown`, **when** a tela aparece, **then** diz "Não consegui verificar esta página", "Copiar" é a ação principal e "Abrir mesmo assim" é a secundária.
- AE5. **Covers R11, R13.** **Given** um resultado `safe` para um link que as checagens locais marcaram como encurtador, **when** a tela aparece, **then** o achado local continua visível e "Copiar" é a ação principal.
- AE6. **Covers R14.** **Given** a porta responde que o limite por hora acabou, **when** a pessoa toca no botão, **then** a frase diz quando poderá tentar de novo, sem código técnico.
- AE7. **Covers R8, R9.** **Given** um scan em andamento, **when** a pessoa sai da tela e fecha o app, **then** ao abrir o app de novo o scan volta a ser consultado e o resultado aparece no histórico daquela leitura; se o app não conseguir renovar o login sem mostrar nada, a entrada pede para entrar de novo (KTD7).
- AE8. **Covers R4.** **Given** uma conta logada, **when** a pessoa apaga a conta, **then** a próxima checagem pede login de novo.
- AE9. **Covers R12.** **Given** um resultado com achados que citam um host e um nome de arquivo, **when** a tela aparece, **then** ela mostra no máximo quantas observações foram anotadas, sem nenhum trecho desse texto.
- AE10. **Covers R10.** **Given** um resultado `safe` com 2 achados, **when** a tela aparece, **then** diz "Nada encontrado pelo Mandacaru" sem nenhuma contagem.
- AE11. **Covers R9.** **Given** uma leitura cuja checagem terminou enquanto a pessoa estava em outra tela, **when** ela toca na linha do histórico, **then** vê o resultado completo com "Copiar" como única ação, sem "Abrir".

<!-- ce-section: work-relationships -->
### How This Work Fits Together

Este plano cobre o lado do app da I3. O lado do servidor já existe no Mandacaru. A divisão abaixo é o entendimento atual, não um roteiro comprometido; a lista completa está em `docs/plans/2026-12-13-2109-feat-qr-local-barrier-plan.md`.

- I2, tela de veredicto de quatro estados: depende deste plano e substitui a tela simples de R10 a R12. Ainda exige mudanças no Mandacaru, incluindo códigos estáveis para os achados.
- I5, reconferir na hora de abrir: depende deste plano e do destino final que ele já mostra.
- I7, não enviar links de uso único: depende deste plano e substitui o aviso de R6 por um filtro.
- I8, I9 e I10: dependem deste plano e de mudanças na porta do Mandacaru.
- I11, Play Store: pode seguir à parte. Quando o app estiver no Play Console, a exigência de Play Integrity pode voltar a valer sem mudança no app (R7, R16).

### Scope Boundaries

- Tela de quatro estados, frase de proibição, explicação de cada achado e screenshot da página: I2. A porta não entrega screenshots ao app.
- Abrir o destino final em vez do link lido, e reconferir na hora de abrir: I5. "Abrir" continua abrindo o link lido, como hoje.
- Filtro automático de links de uso único: I7.
- QR de convite, acesso aberto ao público e mudança nos limites da porta.
- Religar a exigência de Play Integrity: depois da I11.
- Mudanças no Mandacaru: R16 já está no `main` do Mandacaru (PR #27), e nada mais muda no servidor.
- Considerado e não construído: continuar consultando a porta com o app fechado (WorkManager). A pessoa vê o resultado quando abre o app, e R9 já retoma a consulta nesse momento. Mudaria de ideia se a espera passasse a levar mais que alguns minutos.
- Considerado e não construído: guardar o token Google no disco. Ele vale cerca de uma hora e o app consegue outro sem mostrar nada (KTD2).
- Considerado e não construído: renovar o token antes de vencer, lendo a validade dele. A nova tentativa depois de um 401 já cobre o token vencido, ao custo de uma ida e volta a mais por hora.

### Dependencies / Assumptions

- O droplet roda o `main` do Mandacaru com a porta `/qr` (PR #21 e as correções #22 a #26). O repositório não diz se o deploy já foi feito.
- R16 já está no `main` do Mandacaru (PR #27); falta publicá-lo no droplet.
- Ficam com o dono, e nenhum depende da conta da Play: criar o projeto no Google Cloud com um ID de cliente OAuth web e um Android para o pacote `com.mandacaru.qrscanner` com o certificado de release; pôr `QR_GOOGLE_CLIENT_IDS` e `PLAY_INTEGRITY_ENFORCE=false` no `.env` do droplet; convidar os e-mails com o comando `allow` do proxy; pôr o ID do cliente web e o número do projeto no Cloud nas variáveis do repositório (KTD4).
- Sem `QR_GOOGLE_CLIENT_IDS` no droplet, todas as rotas da porta respondem 503, e o app mostra a frase de serviço indisponível (R14). Sem o ID do cliente web no build, o botão e a tela da conta nem aparecem (KTD4).
- Apagar a conta tira do servidor o usuário e a lista de scans dele, mas o e-mail continua na lista de convites até o dono tirá-lo, e os links enviados ficam no Mandacaru por até 30 dias, sem ligação com a conta.
- Os limites da porta valem para cada pessoa: 30 scans por hora, 200 por dia, 2 ao mesmo tempo.
- A porta reaproveita por 30 minutos só resultados `suspicious` e `malicious`; um link já visto como `safe` gera um scan novo a cada pedido.
- O APK do GitHub, instalado fora da loja, provavelmente não consegue gerar um token de Play Integrity válido. R7 cobre isso.

### Sources / Research

- `docs/plans/2026-12-13-2109-feat-qr-local-barrier-plan.md`: regras R2, R12 e R13 e a ação principal (KTD7) que este plano estende.
- `docs/ideation/2026-12-13-mandacaru-qr-scanner-ideation.html`: ideias I2, I3, I5 e I7.
- Mandacaru, em `~/WORK/MandacaruScanner/pnakotic`, no `main`:
  - `docs/api-v1.md`: contrato da porta `/qr` (login, Play Integrity, recusas, `/qr/me`) e do resultado compacto.
  - `src/api/verdict.py` (`compact_result`): `findings` e `decisive` são listas de frases; `decisive` também aparece no começo de `findings`.
  - `src/intelligence/scorer.py`: as frases dos achados interpolam host, nome de arquivo, título e URL da página.
  - `src/proxy/google_auth.py`: o token Google é conferido por assinatura, emissor, validade e audiência, sem nonce.
  - `src/proxy/app.py` (`_check_integrity`): com `play_integrity_enforce` desligado, o scan segue com um aviso no log.
- PR #27 do Mandacaru (commit a3d9914, já no `main`): a mudança de R16.
- `src/proxy/store.py` do Mandacaru: `delete_user` mantém a lista de convites, e `touch_user` recria o usuário em qualquer pedido autenticado de um e-mail convidado.
- Android Developers, Sign in with Google com Credential Manager (`GetSignInWithGoogleOption`, `GetGoogleIdOption`, `GoogleIdTokenCredential`).
- Android Developers, Play Integrity standard request (`prepareIntegrityToken` com o número do projeto no Cloud, `setRequestHash`, `INTEGRITY_TOKEN_PROVIDER_INVALID`).
- Política da Play para apps com conta: a pessoa precisa conseguir apagar a conta pelo próprio app.

---

## Planning Contract

### Key Technical Decisions

- KTD1. **O cliente da porta fica em `:core`.** Montar pedidos, falar HTTP por uma interface de transporte (com uma implementação em `HttpURLConnection`, que existe na JVM e no Android), ler as respostas, transformar recusas em tipos, mapear o veredicto, decidir a ação principal e decidir quando consultar de novo: tudo em Kotlin puro, testado com uma porta falsa. `:app` fornece o token Google e o token de integridade por interfaces e cuida das telas. Rejeitado: o cliente em `:app`, porque esta máquina não tem SDK Android e a lógica que fala com o servidor ficaria testável só no CI. Segue KTD1 do plano anterior.
- KTD2. **Login com Credential Manager, token só na memória.** O primeiro login usa `GetSignInWithGoogleOption` com o ID do cliente web. A renovação usa `GetGoogleIdOption` com contas já autorizadas e seleção automática, sem tela quando dá. O token fica na memória do processo; o e-mail e o fato de haver login ficam nas preferências do app. O app renova o token quando não tem um na memória. Um 401 `sign_in_required` provoca uma renovação e uma nova tentativa; o segundo 401 vira a frase de entrar de novo. Cancelar a entrada volta ao estado anterior sem frase; qualquer outro erro do Credential Manager (sem conta Google no aparelho, certificado não registrado) vira a frase de indisponível. Depois de entrar, a seção mostra "Entrou como <e-mail>. Toque para checar este link." e, por qualquer caminho que a pessoa entre, as consultas pendentes são retomadas (KTD7). Sair limpa o estado do Credential Manager e as preferências. Governs R2, R4.
- KTD3. **Play Integrity pelo pedido padrão, opcional.** Com o número do projeto no Cloud configurado, o app prepara o provedor uma vez por processo e pede um token por envio, com `requestHash` igual ao SHA-256 em hexadecimal minúsculo da mesma string `url` que vai no corpo. `:core` monta o corpo e o hash a partir de um único valor. Provedor inválido é preparado de novo uma vez; qualquer outro erro, ou número não configurado, manda o pedido sem o cabeçalho. Governs R7.
- KTD4. **Configuração do build vem de fora do repositório.** O endereço da porta (padrão `https://mandacaru.wafflemakers.xyz`), o ID do cliente web e o número do projeto no Cloud entram no `BuildConfig` a partir de propriedades do Gradle ou variáveis de ambiente, vazios por padrão. Sem ID do cliente web, a checagem no Mandacaru fica desligada: o botão e a tela de conta não aparecem, e o CI continua compilando. O workflow de release passa os valores das variáveis do repositório. Rejeitado: escrever os valores no código, porque ainda não existem e mudam por projeto.
- KTD5. **O login só funciona em builds assinados com um certificado registrado.** O cliente OAuth Android é preso ao certificado de assinatura, e o APK de debug do CI usa uma chave descartável. Esta máquina não tem SDK Android, então não há build local. O workflow de release ganha um disparo manual (`workflow_dispatch`): roda no branch escolhido, gera o APK de release assinado e configurado e o anexa como artefato do workflow, sem conferir tag e sem criar release pública. O teste de ponta a ponta usa esse artefato, tirado do branch do PR.
- KTD6. **O histórico ganha campos opcionais, sem quebrar o arquivo atual.** Cada entrada nova recebe um `id`, e uma entrada de link pode ter um registro da checagem no Mandacaru: o id do scan, o estado (pendente, pronto ou interrompido) e, quando pronto, veredicto, destino final, redirecionamentos, cloaking, quantidade de sinais e a hora. O repositório de histórico ganha a atualização de uma entrada pelo `id`; entrada que não existe mais é ignorada. Entradas antigas, sem esses campos, continuam sendo lidas. A entrada de barreira nunca recebe o registro, mantendo a regra de nunca guardar conteúdo de barreira (R16 de `docs/plans/2026-12-13-2109-feat-qr-local-barrier-plan.md`). Governs R9.
- KTD7. **A espera é um ciclo de consultas em `:core`, iniciado pelo ViewModel enquanto o app está aberto.** Um coordenador em `:core`, com relógio e espera injetados, guarda o estado de cada leitura, recusa um segundo envio para a mesma leitura e decide quando consultar de novo; o ViewModel só o roda em `viewModelScope` e mostra o estado. Cada scan pendente tem uma consulta que espera o `poll_after_seconds` da porta (5 segundos por padrão) ou o `Retry-After` de um 429 ou 503, e termina quando o scan acaba, falha ou some (404). Uma consulta que a porta recusa de vez (conta não convidada, Play Integrity recusado, resposta inesperada, ou 429/503 sem `Retry-After`) também termina, como "não consegui verificar" (decidido pelo dono na revisão do código, em vez de deixá-la pendente e tentar de novo a cada abertura do app). Cada checagem guarda a conta que a enviou: as de outra conta ficam pendentes até ela voltar, e apagar a conta interrompe só as dela. Um erro de conexão durante a espera não encerra a consulta: ela tenta de novo no mesmo intervalo, e depois de 3 falhas seguidas a entrada mostra a frase de sem internet e só volta a ser consultada quando o app abrir de novo. Ao abrir o app, e depois de qualquer entrada bem-sucedida na conta, os pendentes do histórico voltam a ser consultados; se a renovação silenciosa do token falhar, a entrada mostra "entre de novo na Conta do Mandacaru para ver o resultado". Apagar o histórico encerra as consultas. Apagar a conta primeiro encerra as consultas e espera as que estão em andamento terminarem, porque um pedido autenticado que chega depois do `DELETE /qr/me` recria o usuário na porta; só então apaga, e marca os pendentes como interrompidos. Um scan que falhou ou sumiu vira `unknown`. Governs R8, R9.
- KTD8. **O resultado mostra só campos fixos.** O app lê `verdict`, `final_url`, `redirect_count`, `cloaking` e o tamanho de `findings`; ignora `decisive`, que se repete no começo de `findings`, e nunca exibe o texto dos achados. A contagem vira "observações" e só é mostrada para `suspicious` e `malicious`; como a porta manda no máximo 5 achados, 5 aparece como "5 ou mais". Governs R10, R11, R12.
- KTD9. **Recusas viram um tipo fechado em `:core`.** Não convidado (403 `not_allowed`), entrar de novo (401 depois da renovação), limite (429, com o tempo de espera), endereço não visitável (400 `host_not_allowed`), não é link da web (422 nos dois formatos de `detail`), indisponível (503 de qualquer tipo, 403 `unsupported_client`, 403 `integrity_failed`), sem internet (erro de conexão) e desconhecido (qualquer outra resposta). Cada tipo tem uma frase em `strings.xml`. Governs R3, R14.
- KTD10. **A checagem vive dentro da tela de resultado do link, e a conta tem uma tela própria.** A tela do link ganha uma seção com o aviso de R6, o botão, o progresso e o resultado. A tela inicial ganha a entrada "Conta do Mandacaru", que mostra o e-mail e as ações de sair e apagar a conta. Governs R1, R4, R6.
- KTD11. **Dependências novas, em versões estáveis.** `:core` ganha `kotlinx-coroutines-core` para o coordenador de KTD7 e `kotlinx-coroutines-test` para os testes dele. Em `:app`: Credential Manager (`androidx.credentials` e o módulo do Play services), a biblioteca `googleid`, o Play Integrity (`com.google.android.play:integrity`) e corrotinas com suporte às `Task` do Play services. As versões são as estáveis atuais na hora de implementar, nunca alfa. O manifesto ganha as permissões `INTERNET` e `ACCESS_NETWORK_STATE`; esta última é exigida pelo `ConnectivityManager` para a checagem de conexão de R15, e sem ela a chamada lança `SecurityException`.
- KTD12. **Todo pedido se identifica como o app.** O `User-Agent` começa com `MandacaruQRScanner/` e leva o `versionName`; sem isso a porta recusa tudo com `unsupported_client`.

### High-Level Technical Design

```mermaid
flowchart TB
  UI[app: seção Mandacaru na tela do link] --> VM[app: ViewModel - envia e consulta, KTD7]
  VM --> CL[core: cliente da porta /qr, KTD1]
  AU[app: login Credential Manager, KTD2] -->|token Google| CL
  PI[app: Play Integrity, KTD3] -->|token opcional| CL
  CL --> TR[core: transporte HTTP]
  TR --> QR[Mandacaru /qr]
  CL --> MP[core: veredicto, recusas, ação principal, KTD8, KTD9]
  MP --> UI
  VM --> HS[core: histórico com registro da checagem, KTD6]
```

Estados de uma checagem no histórico (KTD6, KTD7):

```mermaid
stateDiagram-v2
  [*] --> Pendente: envio aceito (202)
  [*] --> Pronto: resultado imediato (200)
  Pendente --> Pronto: consulta devolve completed
  Pendente --> Pronto: consulta devolve failed ou 404, como unknown
  Pendente --> Interrompido: conta apagada
  Pronto --> [*]
  Interrompido --> [*]
```

### Assumptions

- O formato do resultado compacto e das recusas segue `docs/api-v1.md` no `main` do Mandacaru.
- A renovação silenciosa do token funciona com a atividade em primeiro plano; o app só a pede nesse momento.
- Um aparelho sem Google Play services não abre o leitor hoje, então o login com Credential Manager não piora esse caso.

---

## Implementation Units

O trabalho sai em dois PRs:

- **PR 1: U8.** Waits on: nada.
- **PR 2: U1, U2, U3, U9, U4, U5, U6, U7, nesta ordem.** Waits on: PR 1 mesclado, porque o teste no aparelho usa o disparo manual que ele traz. Nenhum deploy precisa estar no ar para mesclar; o teste no aparelho precisa do `main` do Mandacaru publicado no droplet.

### U1. Contrato da porta em `:core`

**Goal:** ler as respostas da porta e transformá-las nos tipos que o app mostra, sem rede.

**Requirements:** R3, R11, R12, R14; KTD8, KTD9, KTD3.

**Dependencies:** nenhuma.

**Files:** `core/src/main/kotlin/com/mandacaru/qrscanner/core/mandacaru/QrApiModels.kt`, `core/src/main/kotlin/com/mandacaru/qrscanner/core/mandacaru/Refusal.kt`, `core/src/main/kotlin/com/mandacaru/qrscanner/core/mandacaru/RemoteVerdict.kt`, `core/src/main/kotlin/com/mandacaru/qrscanner/core/mandacaru/RequestHash.kt`, `core/src/test/kotlin/com/mandacaru/qrscanner/core/mandacaru/QrApiModelsTest.kt`, `core/src/test/kotlin/com/mandacaru/qrscanner/core/mandacaru/RefusalTest.kt`.

**Approach:**
1. Modelos com `kotlinx.serialization` e `ignoreUnknownKeys`, para o envio (`202`/`200`), a consulta, o resultado compacto e `/qr/me`.
2. O veredicto vira um enum com os quatro estados de R11; um valor desconhecido vira `unknown`.
3. A quantidade de observações vem do tamanho de `findings` e só é exposta para `suspicious` e `malicious` (KTD8).
4. As recusas viram o tipo fechado de KTD9, a partir do status HTTP, do `detail` (texto ou lista) e do `Retry-After` ou `retry_after`.
5. O hash do pedido (SHA-256 em hexadecimal minúsculo) fica aqui. O hexadecimal usa a stdlib do Kotlin, nunca `java.util.HexFormat`, que não existe no minSdk 24 do app.

**Patterns to follow:** `core/src/main/kotlin/com/mandacaru/qrscanner/core/History.kt` (uso de `kotlinx.serialization` com `ignoreUnknownKeys`).

**Test scenarios:**
- Um resultado `completed` com `verdict: "malicious"`, `final_url`, `redirect_count: 3`, `cloaking: true` e 2 achados vira Perigoso, com 3 redirecionamentos, cloaking e 2 observações.
- Covers AE10. Um resultado `safe` ou `unknown` com 2 achados não expõe contagem.
- Um resultado com 5 achados marca a quantidade como "5 ou mais".
- `verdict: "safe"` vira "nada encontrado"; `"unknown"` e um valor inesperado viram "não consegui verificar".
- Um resultado de scan que falhou, com campos nulos, vira "não consegui verificar" sem erro de leitura.
- Covers AE9. O modelo exposto não tem nenhum campo com o texto dos achados.
- Um campo novo no JSON da porta é ignorado.
- 403 `not_allowed` vira não convidado; 429 com `limit` e `retry_after: 120` vira limite com 120 segundos.
- 422 com `detail` texto `not_a_web_link` e 422 com `detail` em lista viram os dois "não é link da web".
- 400 `host_not_allowed` vira endereço não visitável; 503 `busy`, 503 `not_configured`, 403 `unsupported_client` e 403 `integrity_failed` viram indisponível.
- Um 500 com corpo que não é JSON vira desconhecido.
- O hash de `https://exemplo.com/a b` é o SHA-256 conhecido dessa string, em hexadecimal minúsculo.

**Verification:** os cenários passam com `:core:test`.

### U2. Cliente da porta em `:core`

**Goal:** enviar, consultar, ler e apagar a conta na porta, com renovação do token e cabeçalhos certos.

**Requirements:** R2, R4, R5, R7, R14; KTD1, KTD2, KTD3, KTD12.

**Dependencies:** U1.

**Files:** `core/src/main/kotlin/com/mandacaru/qrscanner/core/mandacaru/QrClient.kt`, `core/src/main/kotlin/com/mandacaru/qrscanner/core/mandacaru/Transport.kt`, `core/src/test/kotlin/com/mandacaru/qrscanner/core/mandacaru/QrClientTest.kt`, `core/src/test/kotlin/com/mandacaru/qrscanner/core/mandacaru/FakeTransport.kt`.

**Approach:**
1. Uma interface de transporte (método, caminho, cabeçalhos, corpo → status, cabeçalhos, corpo, ou erro de conexão) e uma implementação com `HttpURLConnection`, com tempo limite.
2. O cliente recebe o endereço base, o `User-Agent` (KTD12), uma fonte de token Google (que sabe renovar) e uma fonte opcional de token de integridade, as duas por interface.
3. Envio: monta o corpo e o hash a partir da mesma string (KTD3); manda `X-Play-Integrity` só quando há token.
4. Em qualquer chamada, um 401 `sign_in_required` pede um token renovado e tenta uma vez de novo (KTD2).
5. Erro de conexão vira "sem internet"; o resto segue U1.

**Execution note:** comece pelos testes do envio, com a porta falsa conferindo cabeçalhos e corpo.

**Test scenarios:**
- O envio manda `POST /qr/scans` com `{"url": ...}` igual ao link, `Authorization: Bearer <token>` e `User-Agent` começando com `MandacaruQRScanner/`.
- Com token de integridade, o envio leva `X-Play-Integrity`, e o hash pedido à fonte é o do mesmo `url` do corpo, byte a byte.
- Sem fonte de integridade, ou com fonte que falha, o envio sai sem o cabeçalho.
- Um 202 devolve o id do scan e o intervalo de consulta; um 200 devolve o resultado na hora.
- Um 401 seguido de 202 renova o token uma vez e devolve o scan; dois 401 seguidos viram "entrar de novo", com exatamente uma renovação.
- Erro de conexão no envio vira "sem internet".
- A consulta de um scan `running` devolve pendente; `completed` devolve o resultado; 404 devolve "sumiu".
- `DELETE /qr/me` com 204 devolve sucesso; com 503 devolve indisponível.
- Covers AE1. Criar o cliente e ler o histórico não faz nenhuma chamada ao transporte.

**Verification:** os cenários passam com `:core:test`; nenhum teste usa rede real.

### U3. Ação principal e histórico com a checagem

**Goal:** a regra da ação principal considera o veredicto remoto, e o histórico guarda e atualiza a checagem de cada leitura.

**Requirements:** R9, R13; KTD6, KTD7.

**Dependencies:** U1.

**Files:** `core/src/main/kotlin/com/mandacaru/qrscanner/core/ScanResult.kt`, `core/src/main/kotlin/com/mandacaru/qrscanner/core/History.kt`, `core/src/test/kotlin/com/mandacaru/qrscanner/core/ScanResultTest.kt`, `core/src/test/kotlin/com/mandacaru/qrscanner/core/HistoryTest.kt`.

**Approach:**
1. Uma função em `:core` recebe o `ScanResult` de um link e o veredicto remoto e devolve a ação principal e as secundárias, pela regra de R13.
2. `HistoryEntry` ganha `id` e o registro opcional da checagem (KTD6); `HistoryEntry.from` gera o `id` e nunca cria o registro para barreira.
3. `HistoryStore` ganha a atualização pelo `id` e a lista de pendentes.

**Patterns to follow:** `ScanResult.actionsFor` e os testes de `HistoryTest` com diretório temporário.

**Test scenarios:**
- Covers AE3. Link sem achado local com remoto `safe`: Abrir é principal.
- Covers AE4. Link sem achado local com remoto `unknown`: Copiar é principal, Abrir é secundária.
- Covers AE5. Link com encurtador e remoto `safe`: Copiar é principal.
- Remoto `suspicious` e `malicious`: Copiar é principal.
- Uma entrada nova de link tem `id`; uma entrada de barreira nunca tem registro de checagem, nem depois de uma atualização pelo `id` dela.
- Atualizar uma entrada para pendente e depois para pronto grava o resultado e mantém as outras entradas na ordem.
- Atualizar um `id` que não existe (histórico apagado) não cria entrada nem dá erro.
- Um `history.json` antigo, sem `id` nem registro, é lido inteiro.
- A lista de pendentes devolve só as entradas com checagem pendente.

**Verification:** os cenários passam com `:core:test`.

### U9. Coordenador da espera em `:core`

**Goal:** cada leitura é enviada no máximo uma vez por toque e consultada até terminar, com as regras de espera de KTD7 testadas sem Android.

**Requirements:** R5, R8, R9, R14; KTD7.

**Dependencies:** U2, U3.

**Files:** `core/build.gradle.kts`, `gradle/libs.versions.toml`, `core/src/main/kotlin/com/mandacaru/qrscanner/core/mandacaru/CheckCoordinator.kt`, `core/src/test/kotlin/com/mandacaru/qrscanner/core/mandacaru/CheckCoordinatorTest.kt`.

**Approach:**
1. O coordenador recebe o cliente de U2, o repositório de histórico de U3, um relógio e uma função de espera, e expõe o estado de cada leitura pelo `id` da entrada.
2. Enviar uma leitura que já está pendente não faz nada.
3. Consulta conforme KTD7: `poll_after_seconds`, `Retry-After`, fim em completed, failed ou 404, e parada com "sem internet" depois de 3 falhas de conexão seguidas.
4. Retomar os pendentes do histórico, encerrar tudo (histórico apagado) e encerrar e esperar as chamadas em andamento (antes de apagar a conta).

**Execution note:** teste com `kotlinx-coroutines-test` e tempo virtual, com a porta falsa de U2.

**Test scenarios:**
- Dois envios seguidos da mesma leitura fazem um só `POST /qr/scans`.
- Um 202 com `poll_after_seconds: 5` consulta de novo depois de 5 segundos virtuais; um 429 com `Retry-After: 30` espera 30.
- Uma consulta `completed` grava o resultado na entrada pelo `id` e encerra o ciclo.
- Uma consulta `failed` e um 404 gravam `unknown` e encerram.
- Três erros de conexão seguidos durante a espera deixam a entrada com "sem internet"; dois erros seguidos de `completed` gravam o resultado.
- Retomar com duas entradas pendentes no histórico consulta as duas.
- Encerrar e esperar só termina depois que a chamada em andamento na porta falsa devolve, e nenhuma consulta nova sai depois.

**Verification:** os cenários passam com `:core:test`.

### U4. Configuração, login e Play Integrity no app

**Goal:** o app sabe se a checagem está ligada, consegue um token Google e, quando pode, um token de integridade.

**Requirements:** R2, R4, R7; KTD2, KTD3, KTD4, KTD5, KTD11.

**Dependencies:** U2.

**Files:** `app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/src/main/AndroidManifest.xml`, `app/src/main/kotlin/com/mandacaru/qrscanner/mandacaru/MandacaruConfig.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/mandacaru/GoogleSignIn.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/mandacaru/PlayIntegrity.kt`, `.github/workflows/release.yml`.

**Approach:**
1. Campos de `BuildConfig` para o endereço da porta, o ID do cliente web e o número do projeto no Cloud, lidos de propriedades do Gradle ou do ambiente, vazios por padrão (KTD4).
2. A checagem está ligada só quando o ID do cliente web não está vazio.
3. O login implementa a fonte de token de U2 com Credential Manager (KTD2); o primeiro login e a renovação recebem a atividade em primeiro plano.
4. O Play Integrity implementa a fonte opcional de U2 (KTD3).
5. As permissões `INTERNET` e `ACCESS_NETWORK_STATE` entram no manifesto, e o comentário "No permissions" é atualizado.
6. O workflow de release passa as três configurações das variáveis do repositório, na release por tag e no disparo manual de U8.

**Execution note:** é configuração e integração com bibliotecas do Google; a prova é o build no CI, mais o teste manual do dono com o APK do disparo manual (KTD5).

**Test expectation:** none -- integração com APIs do Google Play services que só rodam num aparelho; a lógica testável está em U1 e U2.

**Verification:** `:app:assembleDebug` e `:app:assembleRelease` compilam no CI sem nenhuma configuração; o disparo manual do workflow de release gera o APK assinado como artefato; com a configuração, o dono consegue entrar com a conta nesse APK.

### U5. Seção Mandacaru na tela do link, espera e histórico

**Goal:** a pessoa checa um link, espera sem ficar presa e vê o resultado na tela e no histórico.

**Requirements:** R1, R3, R5, R6, R8, R9, R10, R11, R12, R13, R14, R15; F1, F2; AE1–AE7, AE9–AE11; KTD7, KTD8, KTD10.

**Dependencies:** U4, U9.

**Files:** `app/src/main/kotlin/com/mandacaru/qrscanner/MainViewModel.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/MainActivity.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/ui/ResultScreen.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/ui/MandacaruSection.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/ui/HistoryScreen.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/ui/ResultText.kt`, `app/src/main/res/values/strings.xml`, `app/src/test/kotlin/com/mandacaru/qrscanner/ResultTextTest.kt`.

**Approach:**
1. `Screen.Result` passa a saber o `id` da entrada do histórico daquela leitura.
2. O ViewModel roda o coordenador de U9 em `viewModelScope`, chama o envio quando a pessoa toca no botão e mostra o estado que o coordenador expõe.
3. Ao abrir, `MainActivity` pede a renovação silenciosa do token e retoma os pendentes.
4. A seção do link só aparece com a checagem ligada (KTD4) e para conteúdo de link. Ela tem quatro estados:
   - **Parada:** o aviso de R6 e o botão; depois de entrar, a linha "Entrou como <e-mail>" de KTD2.
   - **Checando:** o botão some, para um segundo toque não enviar o link de novo, e aparece "Checando no Mandacaru…" com o tempo.
   - **Pronto:** o resultado (R10 a R12) toma o lugar do botão, e os botões de ação são reordenados pela regra de U3.
   - **Recusado:** a frase da recusa (R14) e "Tentar de novo"; não convidado mostra só a frase.
5. Ordem da tela pronta: o veredicto do Mandacaru primeiro, depois o achado local ou a linha "nada suspeito nas checagens rápidas", depois link lido, destino final, redirecionamentos, cloaking e, nos veredictos de alerta, as observações, e por fim os botões. Perigoso usa a cor de erro do tema, Suspeito a terciária, e os outros dois uma superfície neutra; a linha do histórico usa as mesmas cores.
6. Sem internet, o botão mostra a frase de R15 em vez de tentar.
7. A linha do histórico mostra o veredicto em palavras, "checando…", "interrompido", "sem internet, checo de novo quando o app abrir" ou "entre de novo na Conta do Mandacaru para ver o resultado". Tocar numa linha com checagem pronta abre o resultado só para leitura: a mesma seção do estado Pronto, com "Copiar" como única ação e sem "Abrir" (AE11). As outras linhas continuam sem abrir nada, e a de barreira nunca tem checagem.
8. Os textos novos ficam em `strings.xml`, e `ResultText` ganha o mapeamento dos veredictos e das recusas.
9. Nenhum estado novo usa verde.

**Patterns to follow:** `ResultScreen.LinkVerdict` para o cartão de resultado; `ResultText` para os mapeamentos; `MainViewModel.inBackground` para não travar a tela com o histórico.

**Test scenarios:**
- Todo veredicto remoto e toda recusa têm uma frase mapeada (o teste percorre os enums).
- A frase de `safe` é "Nada encontrado pelo Mandacaru." e nenhum texto novo contém "seguro".
- A frase de não convidado contém "ainda não foi convidada".
- A frase de limite tem lugar para o tempo de espera.
- O aviso de link de uso único cita ingresso, pagamento e login.

**Verification:** `:app:testDebugUnitTest` passa no CI. O dono confere no aparelho, com o APK do disparo manual (KTD5) e uma conta convidada, F1, F2, AE2, AE6, AE7 e AE11.

### U6. Tela da conta

**Goal:** a pessoa vê com que conta entrou, pode sair e pode apagar a conta.

**Requirements:** R4; F3; AE8; KTD2, KTD7, KTD10.

**Dependencies:** U4, U5.

**Files:** `app/src/main/kotlin/com/mandacaru/qrscanner/ui/AccountScreen.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/ui/HomeScreen.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/MainViewModel.kt`, `app/src/main/kotlin/com/mandacaru/qrscanner/MainActivity.kt`, `app/src/main/res/values/strings.xml`, `app/src/test/kotlin/com/mandacaru/qrscanner/ResultTextTest.kt`.

**Approach:**
1. A tela inicial ganha "Conta do Mandacaru" quando a checagem está ligada.
2. Sem login, a tela oferece entrar; com login, mostra o e-mail, "Sair" e "Apagar minha conta".
3. Apagar pede confirmação, encerra as consultas e espera as que estão em andamento terminarem, e só então chama `DELETE /qr/me` (KTD7). No sucesso, sai da conta e marca os pendentes como interrompidos. Na falha, retoma as consultas; a pessoa continua logada e vê a frase da recusa.
4. Sair não chama a porta e não mexe nos pendentes; eles mostram "entre de novo na Conta do Mandacaru para ver o resultado", e voltam a ser consultados quando a pessoa entrar de novo.

**Patterns to follow:** o diálogo de confirmação de `HistoryScreen` para apagar.

**Test scenarios:**
- A confirmação de apagar a conta diz que os scans ligados a ela deixam de aparecer para a pessoa, que o histórico do celular continua, que o e-mail fica na lista de convites até o dono tirá-lo e que os links enviados ficam no Mandacaru por até 30 dias.
- Os textos novos não contêm "seguro" (o teste geral de U5 cobre).

**Verification:** `:app:testDebugUnitTest` e `:app:assembleDebug` passam no CI. O dono confere AE8 no aparelho.

### U7. Documentação

**Goal:** quem lê o README sabe o que sai do celular, quando e para quem, e a I11 tem o que precisa para o formulário de dados da Play.

**Requirements:** R5, R15.

**Dependencies:** U4, U5, U6.

**Files:** `README.md`, `docs/plans/2026-12-13-2109-feat-qr-local-barrier-plan.md`.

**Approach:**
1. O README troca "Toda a classificação roda no aparelho" por: a classificação continua no aparelho; um link só vai ao Mandacaru quando a pessoa toca em "Checar no Mandacaru", com login Google e convite.
2. O README explica como configurar o build (KTD4), por que o APK de debug do CI não consegue entrar e como gerar o APK de teste pelo disparo manual (KTD5).
3. O README e a nota da I11 no plano anterior dizem: o app agora usa conta Google (e-mail), envia links a pedido e oferece apagar a conta pelo app; apagar tira o usuário e a lista de scans da porta, o e-mail fica na lista de convites e os links ficam no Mandacaru por até 30 dias, sem ligação com a conta. A nota da I11 também cita as permissões `INTERNET` e `ACCESS_NETWORK_STATE`.

**Test expectation:** none -- documentação.

**Verification:** o README descreve o comportamento entregue por U5 e U6 sem contradizer R5.

### U8. Disparo manual do build assinado

**Goal:** o dono consegue gerar, a partir de qualquer branch, um APK de release assinado para testar no aparelho, sem publicar release.

**Requirements:** KTD5.

**Dependencies:** nenhuma.

**Files:** `.github/workflows/release.yml`.

**Approach:**
1. O workflow ganha o gatilho `workflow_dispatch`, além da tag `v*`.
2. No disparo manual, os passos de conferir a tag e de criar a release no GitHub não rodam; o APK assinado e conferido pelo `apksigner` é anexado como artefato do workflow.
3. O disparo é feito com `gh workflow run release.yml --ref <branch>` ou pelo botão "Run workflow", que só aparece depois deste PR mesclado no `main`.

**Execution note:** a tag `v*` precisa continuar gerando a mesma release de hoje; confira lendo o workflow, porque o disparo por tag não roda no PR.

**Test expectation:** none -- configuração de CI; a prova é rodar o disparo manual depois do merge.

**Verification:** depois do merge, um disparo manual no `main` termina verde com o APK como artefato e sem release nova na página de releases.

---

## Verification Contract

| Gate | Onde | Prova |
|---|---|---|
| `./gradlew :core:test` | local (JDK 17) e CI | contrato da porta, cliente com porta falsa, ação principal, histórico e espera (U1–U3, U9) |
| `./gradlew :app:testDebugUnitTest` | CI | todo veredicto e recusa tem texto em pt-BR, sem "seguro" (U5, U6) |
| `./gradlew :app:assembleDebug` | CI | o app compila sem nenhuma configuração da checagem (U4–U6) |
| `./gradlew :app:assembleRelease` | CI | o build de release compila com as dependências novas (U4) |

O teste de ponta a ponta no aparelho fica com o dono, com o APK gerado pelo disparo manual do workflow de release no branch do PR (KTD5) e as configurações de Dependencies / Assumptions, e é anotado no PR antes do merge.

---

## Definition of Done

- Todos os gates do Verification Contract passam, e o CI do PR está verde.
- Nenhum pedido sai para a porta sem o toque no botão (U2, AE1).
- Nenhum texto do app contém "seguro", e nenhum estado novo usa verde.
- Nenhum texto livre do servidor aparece na tela (U1, AE9).
- O histórico continua lendo o arquivo antigo e nunca guarda conteúdo nem checagem de barreira (U3).
- O app compila e funciona como antes quando a checagem não está configurada (KTD4).
- Nenhuma função, classe ou ramo criado durante o trabalho fica sem uso nas telas e testes finais.
