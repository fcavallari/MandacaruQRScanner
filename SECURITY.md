# Política de segurança

## Como relatar uma vulnerabilidade

Use o relato privado do GitHub: na aba **Security** deste repositório, clique em **Report a vulnerability**. O relato fica visível só para quem mantém o projeto.

Não abra uma issue pública para uma vulnerabilidade, nem cole nela o conteúdo de um código que explora a falha.

*In English: please report vulnerabilities privately through the "Report a vulnerability" button on this repository's Security tab, not in a public issue.*

## O que conta como vulnerabilidade

O app existe para mostrar o que um QR code faz antes de qualquer coisa acontecer. Interessa, por exemplo:

- um QR de login ou de vinculação de aparelho que passa pela barreira;
- um endereço que o app mostra com um domínio diferente do que o navegador abre;
- um link que escapa de uma checagem local que deveria pegá-lo;
- um dado que o histórico guarda e não deveria, como uma senha de Wi-Fi ou o segredo de um código;
- um texto do código que aparece como se fosse uma frase do app;
- um jeito de fazer o app abrir, copiar ou enviar algo sem a pessoa tocar.

Um golpe que o app não reconhece, mas que não contorna nenhuma dessas proteções, é uma sugestão de melhoria: pode virar uma issue comum.

## O que incluir no relato

- A versão do app e do Android.
- O conteúdo do código, em texto, ou os passos para reproduzir.
- O que o app mostrou e o que você esperava.

## Versões cobertas

Só a versão mais recente recebe correções. Ela está em [Releases](https://github.com/fcavallari/MandacaruQRScanner/releases/latest).

Esta política vale para o app deste repositório. O servidor do Mandacaru é um projeto separado.
