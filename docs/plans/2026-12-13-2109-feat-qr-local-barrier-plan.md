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
- R5. A barreira diz em uma frase o que o código concede (por exemplo, acesso completo e contínuo à conta a partir de outro computador) e onde a vinculação legítima acontece: dentro do próprio app, em Dispositivos conectados.

**Outros tipos de conteúdo**

- R6. O app trata como conhecidos estes tipos: link http(s), Wi-Fi, ligação (`tel:`), SMS pronto (`smsto:`), endereço de cripto, contato, Pix e texto puro.
- R7. Qualquer outro conteúdo que abriria outro app (esquema desconhecido, `intent://` e afins) recebe um aviso genérico de que o código vai abrir outro app e pedir uma ação que o leitor não conhece, e "Abrir" não é a ação principal.
- R8. Cada tipo conhecido que não é link mostra uma frase dizendo o que vai acontecer antes de acontecer (por exemplo, "vai conectar à rede Wi-Fi X", "vai ligar para o número Y", "vai preparar um SMS para Z com o texto W").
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
- AE7. **Covers R16, R17.** **Given** uma leitura de QR de vinculação, **when** a pessoa abre o histórico, **then** vê "QR de vinculação bloqueado" sem o conteúdo, e pode apagar tudo.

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

### Dependencies / Assumptions

- A vinculação legítima de WhatsApp, Signal e Telegram acontece pela câmera do próprio app, nunca por um leitor de terceiros. A decisão da barreira depende disso.
- Os formatos de login do Telegram (`tg://login`) e de vinculação do Signal são conhecidos. O conteúdo do QR de vinculação do WhatsApp não é uma URL, e o formato exato ainda precisa ser confirmado.
- O app será distribuído para o público geral.

### Outstanding Questions

**Deferred to Planning**

- Como reconhecer o QR de vinculação do WhatsApp com segurança, sem falso positivo em texto comum.
- A lista inicial de encurtadores de QR dinâmico (a pesquisa citou `qrco.de`, `me-qr.com`, `qrs.ly`).
- O componente de leitura: um leitor que dispensa a permissão de câmera ou uma câmera própria no app.
- A versão mínima do Android e o canal de distribuição.
- Se o histórico tem limite de tamanho ou de tempo.

### Sources / Research

- `docs/ideation/2026-12-13-mandacaru-qr-scanner-ideation.html`: ideia I4 e as outras seis, com a pesquisa de contexto.
- `docs/ideation/grounding.md`: o resumo de contexto sobre o Mandacaru e o cenário de quishing.
- Unit 42 (Palo Alto Networks), pesquisa sobre QR codes com deep links de apps e o uso de links de login do Telegram.
- Mandacaru, `api/main.py` em `~/WORK/MandacaruScanner/pnakotic`: `POST /scan` só aceita http(s) e devolve 422 para outros esquemas, então a camada local é a única que cobre esses QR.
