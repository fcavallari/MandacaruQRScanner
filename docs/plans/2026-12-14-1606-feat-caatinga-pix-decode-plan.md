# Visual da caatinga, ícone do mandacaru e Pix decodificado (I1, primeiro passo)

Data: 2026-12-14. Pedido: "melhorar o design, criar um ícone que é o mandacaru, ajustar um pouco a interface e iniciar o parsing de QR Pix", com visual "mais regional, cores da caatinga".

Este plano substitui o R10 e o AE5 de `2026-12-13-2109-feat-qr-local-barrier-plan.md` ("sem decodificar os campos"). O resto daquele plano continua valendo.

## Requisitos

- R1. O app tem ícone próprio: um mandacaru com flor branca e fruto, contra sol de fim de tarde e areia. Ícone adaptativo (API 26+), com camada monocromática, e vetor para as APIs 24 e 25.
- R2. As cores do app vêm da caatinga: barro, galho seco, areia e sol. O verde do mandacaru fica só no ícone e na ilustração da tela inicial, nunca em botão, cartão ou veredito (mantém a regra de KTD7 do plano anterior: nenhum estado usa verde).
- R3. Os avisos mantêm tons próprios, separados dos tons de terra: amarelo-sol para achados e vermelho para a barreira.
- R4. Um QR Pix mostra "O que o código diz": recebedor, cidade, valor (ou "você digita no app do banco"), chave com o tipo e, se houver, a mensagem. Pix dinâmico mostra de onde vêm os dados finais.
- R5. O app confere o CRC16 do Pix. Só o CRC errado gera aviso; CRC certo nunca aparece como checagem aprovada, porque qualquer um calcula um CRC válido.
- R6. A tela do Pix sempre manda conferir o recebedor no app do banco e diz que os dados foram escritos por quem gerou o código.
- R7. CPF, celular e e-mail aparecem parcialmente escondidos. CNPJ e chave aleatória aparecem inteiros.
- R8. Um Pix que não dá para ler continua sendo Pix: a tela diz que não deu para ler e mostra o texto cru.
- R9. O histórico guarda "recebedor · valor" em vez do código inteiro, e volta para o código quando não dá para ler.

## Decisões

- KTD1. **O parser fica em `:core` (`PixCode`) e nunca lança exceção.** Lê os campos EMV id-tamanho-valor e procura o modelo de conta (ids 26 a 51) cujo subcampo 00 é `br.gov.bcb.pix`. Tamanho que não é número ou passa do fim devolve null.
- KTD2. **A detecção não muda.** `KnownTypeRules.isPix` continua frouxa, para que um Pix adulterado ou quebrado não vire texto puro.
- KTD3. **O valor fica como texto, nunca `Double`.** A formatação para "R$ 1.234,50" usa `BigDecimal` e só aceita o formato do BR Code.
- KTD4. **As ações e o `hasWarning` não mudam.** "Copiar" continua sendo a ação principal do Pix. Avisos além do CRC ficam para o próximo passo.

## Fora deste passo (continua em I1)

- Aviso de chave de pessoa física num código que diz ser de empresa, e de valor ou cidade fora do esperado.
- Recebedores salvos ("mesmo recebedor da última vez").
- Leitura de volta ("para quem você acha que está pagando?").
- Mandar a URL do Pix dinâmico para o Mandacaru.
- Tema escuro.

## Exemplos de aceitação

- AE1. **Covers R4, R5.** O exemplo do Banco Central mostra "Recebedor: Fulano de Tal", "Cidade: BRASILIA", "Valor: você digita no app do banco" e a chave aleatória, sem aviso.
- AE2. **Covers R5, R8.** O mesmo código com uma letra trocada continua sendo Pix e mostra o aviso de código de conferência.
- AE3. **Covers R9.** Um Pix de R$ 12,00 entra no histórico como "Fulano de Tal · R$ 12,00".

## Verificação

- `:core`: `PixCodeTest` cobre o CRC `1D3D` do exemplo do Banco Central, adulteração, truncamento, tamanhos inválidos, valor, chaves, Pix dinâmico e histórico.
- `:app`: `ResultTextTest` cobre os textos novos. A tela e o ícone só são compilados no CI, porque o `:app` precisa do Android SDK.
