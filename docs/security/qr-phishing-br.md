# Golpes com QR Code no Brasil

Os avisos públicos descrevem cenários recorrentes, sem uma comparação da frequência entre eles.

| Cenário | O que o Mandacaru QR verifica |
| --- | --- |
| Adesivo sobre o QR original em restaurante, estacionamento ou comércio. QR também pode ser adulterado em boletos ou no checkout de uma loja. [Febraban](https://portal.febraban.org.br/noticia/4508/pt-br) · [CERT.br](https://cartilha.cert.br/fasciculos/golpes-evite-fraudes/fasciculo-golpes-evite-fraudes-alta.pdf#page=12) | Se o QR for Pix, o app mostra os dados escritos no código e pede para conferir o recebedor e o valor no app do banco. Um QR trocado pode ter CRC válido. |
| Cobrança falsa por encomenda retida ou multa. A página pode imitar os Correios ou um órgão público e pedir pagamento ou dados. [CTIR Gov](https://www.gov.br/gsi/pt-br/assuntos/ctir/recomendacoes/2025/recomendacao-07-2025/) · [Detran/SC](https://www.detran.sc.gov.br/detran-sc-alerta-populacao-sobre-golpe-da-multa-no-para-brisa-do-carro/) | O app destaca o domínio do link e sinaliza nomes semelhantes a Correios, Receita Federal, Detran e Gov.br, inclusive em subdomínios de endereços sem relação com esses serviços. |
| Página ou instalador que imita um banco ou serviço de pagamentos. [CAIXA](https://www.caixa.gov.br/seguranca/Paginas/default.aspx?pp=1) · [Mercado Pago](https://www.mercadopago.com.br/blog/como-reconhecer-link-phishing-cobranca) | O app sinaliza nomes parecidos com serviços da lista abaixo e mantém as checagens de encurtadores, IPs e APKs. Também sinaliza domínio codificado, texto antes do `@`, HTTP e caracteres internacionais no domínio. |

A lista inicial inclui Correios, Gov.br, Receita Federal, Detran, Banco do Brasil, CAIXA, Itaú, Bradesco, Nubank, Santander, Mercado Pago, Mercado Livre, PagBank/PagSeguro e PicPay. A comparação usa o nome inteiro ou trechos separados por hífens, incluindo alguns termos como `taxa`, `rastreio`, `suporte`, `br`, `meu` e `oficial`, e também lê `rn` como `m`. Termos como `online` e `digital` ficam fora, porque junto de `correio` formam nomes de jornais. Para nomes mais específicos, também considera uma inserção, remoção, substituição ou troca de letras vizinhas. Nomes genéricos isolados como `pix` e `caixa` ficam fora da comparação. As referências ficam em `BrazilianDomainRules.kt`. Antes de acrescentar domínios alternativos, confirme o endereço em uma fonte oficial e teste um subdomínio legítimo e um nome parecido em `.test`.

O domínio internacional aparece na forma ASCII para separar seus caracteres do texto do QR. Caracteres internacionais também são usados por sites legítimos, inclusive em português. O aviso indica um motivo para conferir o endereço. [Unicode Consortium](https://unicode.org/faq/idn.html)

As checagens locais não visitam a página, seguem o destino de um redirecionamento, verificam a identidade de quem recebe um Pix nem detectam se um adesivo foi trocado. Uma página fraudulenta pode usar um nome completamente diferente ou estar em um site legítimo comprometido.

Os testes do módulo `core` cobrem endereços oficiais, palavras genéricas, nomes parecidos, endereços com sintaxe ambígua, Unicode, endereço de Pix dinâmico e a decisão de deixar “Abrir mesmo assim” como ação secundária. Os exemplos de imitação usam domínios reservados `.test`.
