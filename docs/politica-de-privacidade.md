# Política de privacidade do Mandacaru QR

Última atualização: 23 de dezembro de 2026.

Esta política vale para o Mandacaru QR instalado pela Google Play. O app é um leitor de QR code que mostra o que o código faz antes de qualquer coisa acontecer.

## Resumo

- O app não tem conta, anúncios, análise de uso nem relatório de falhas.
- O app não envia nada do que você lê para a internet.
- O histórico das leituras fica só no seu celular, e você pode apagá-lo quando quiser.

## Quem responde por esta política

O Mandacaru QR é um projeto de código aberto, mantido por `fcavallari` no GitHub. Para dúvidas ou pedidos sobre privacidade, abra uma issue em <https://github.com/fcavallari/MandacaruQRScanner/issues>. As issues são públicas, então não escreva nelas dados pessoais nem o conteúdo de um código que você leu.

## O que o app lê

O app lê o conteúdo do QR code que você aponta: um link, um texto, uma rede Wi-Fi, um contato, um código Pix e outros tipos. Ele classifica esse conteúdo e faz as checagens de link no próprio celular, sem internet.

O app não pede permissão de câmera. A leitura é feita pelo leitor de códigos do Google Play services, que devolve ao app só o conteúdo do código (veja "O leitor de códigos do Google").

## O que fica guardado no celular

O app guarda um histórico das últimas 200 leituras, na área privada do app. Cada item tem a data, o tipo do código, o conteúdo lido e os avisos que o app mostrou. Há três exceções:

- De um QR de login ou de vinculação de aparelho, o app não guarda o conteúdo.
- De uma rede Wi-Fi, o app guarda só o nome da rede, nunca a senha.
- De um código que abriria outro app, o app guarda só o tipo (como `otpauth:`).

O histórico não entra no backup em nuvem do Android.

## O que sai do celular

O app não envia o conteúdo lido, o histórico nem qualquer outro dado seu para o desenvolvedor ou para terceiros.

O conteúdo de um código só vai para outro app do seu celular quando você toca numa ação:

- "Abrir" entrega o link ao navegador.
- As ações de ligar, enviar SMS, adicionar contato e abrir as configurações de Wi-Fi entregam os dados ao app correspondente.
- "Copiar" põe o texto na área de transferência.

A partir daí vale a política de privacidade desse outro app.

## O leitor de códigos do Google

A câmera é aberta pelo leitor de códigos do Google Play services, um componente do Google. Segundo o Google, todo o processamento da imagem acontece no celular, e o Google não guarda a imagem nem o resultado da leitura.

Esse componente envia ao Google dados de diagnóstico e de uso do próprio componente:

- informações do aparelho (fabricante, modelo e versão do sistema);
- informações do app (nome do pacote e versão);
- um identificador do aparelho e identificadores por instalação, que segundo o Google não se destinam a identificar uma pessoa ou um aparelho;
- medidas de desempenho, configuração da leitura, tamanho da entrada e da saída, versão do componente, tipos de evento e códigos de erro.

O Google informa que esses dados trafegam por HTTPS e não são repassados a terceiros. A descrição completa está em <https://developers.google.com/ml-kit/android-data-disclosure>. O Google Play services também baixa o módulo do leitor, na instalação ou no primeiro uso.

## Permissões

O app declara as permissões de internet e de estado da rede. Na versão da Google Play, o app não usa nenhuma das duas.

## Como os dados são protegidos

O histórico fica na área privada do app, que outros apps não leem. Como o app não envia seus dados, não há cópia deles em servidores do desenvolvedor.

## Por quanto tempo os dados ficam e como apagar

O histórico guarda até 200 leituras; as mais antigas saem quando entram novas. Para apagar tudo, toque em "Apagar histórico" na tela do histórico. Desinstalar o app ou limpar os dados dele nas configurações do Android também apaga o histórico.

## A versão fora da Google Play

O APK distribuído no GitHub tem um recurso a mais, a checagem de links no Mandacaru, que usa uma conta Google e envia o link quando a pessoa pede. Ele não existe na versão da Google Play. O que essa outra versão envia está descrito em <https://github.com/fcavallari/MandacaruQRScanner#o-que-sai-do-celular>.

## Mudanças nesta política

As mudanças ficam registradas no histórico deste arquivo: <https://github.com/fcavallari/MandacaruQRScanner/commits/main/docs/politica-de-privacidade.md>.
