# Mandacaru QR

Leitor de QR code para Android que explica o que o código faz antes de abrir.

- **Barreira para QR de login e vinculação.** Alguns códigos dão a outro computador acesso à conta do Telegram, Signal, WhatsApp ou Discord. O app não abre nem copia esses códigos, explica o risco e diz em que menu do próprio serviço se conecta um aparelho.
- **Checagens rápidas de link, sem internet.** O app destaca o domínio e avisa sobre nomes parecidos com os de serviços brasileiros, caracteres internacionais ou codificados, texto antes do `@`, HTTP, encurtadores, endereços numéricos e links de instaladores. Quando há um aviso, o botão principal passa a ser "Copiar", e o de abrir vira "Abrir mesmo assim". [Veja a pesquisa e a cobertura](docs/security/qr-phishing-br.md).
- **Explicação para os outros tipos de código.** O app diz o que fazem os códigos de Wi-Fi, ligação, SMS, contato, Pix e criptomoeda, e avisa quando um código abriria outro app.
- **Pix lido no celular.** O app mostra o que o código diz (recebedor, cidade, valor e chave), confere o CRC e aplica as checagens locais ao endereço informado em cobranças dinâmicas. Antes de pagar, confira o recebedor e o valor no app do banco.
- **Histórico só no celular.** Nunca guarda o conteúdo de QR de login ou vinculação, nem senhas de Wi-Fi. De um código que abriria outro app, guarda só o tipo (como `otpauth:`).
- **Checar no Mandacaru, para convidados.** Na tela de um link, quem entrou com uma conta Google convidada pode pedir que o Mandacaru Scanner, um serviço à parte, abra a página e mostre o que encontrou.

Identificar o tipo do código e fazer as checagens rápidas não depende de internet nem de conta: tudo acontece no celular.

## O que sai do celular

Um link só sai do celular quando a pessoa toca em "Checar no Mandacaru" na tela dele. Nada é enviado sozinho, nem as leituras do histórico. Para checar, é preciso entrar com uma conta Google que o dono do Mandacaru convidou. O app guarda o e-mail no celular e o token de login só na memória.

O pedido leva o link, o token de login e, quando o celular consegue gerar um, um token do Play Integrity. O Mandacaru guarda o link por até 30 dias. Um link que só funciona uma vez (ingresso, pagamento, login) pode deixar de funcionar depois da checagem.

A pessoa pode apagar a conta na tela "Conta do Mandacaru". Isso apaga do Mandacaru a conta e a lista de checagens dela. O e-mail continua na lista de convites até o dono tirá-lo, e os links enviados ficam no Mandacaru por até 30 dias, sem ligação com a conta. O histórico do celular não muda.

O app pede duas permissões, internet e estado da rede, e as duas servem só para essa checagem. Ele não pede acesso à câmera.

## Instalar

Baixe a versão mais nova no celular: [mandacaru-qr-scanner.apk](https://github.com/fcavallari/MandacaruQRScanner/releases/latest/download/mandacaru-qr-scanner.apk). Ao abrir o arquivo, o Android pede permissão para o navegador instalar apps, porque o app não vem da Play Store.

Requer Android 7.0 ou mais novo e o Google Play Services. As versões anteriores ficam em [Releases](https://github.com/fcavallari/MandacaruQRScanner/releases).

## Estrutura

- `core/`: regras de classificação, checagens de link, ação principal e histórico, em Kotlin puro.
- `app/`: o app Android (Jetpack Compose e Google Code Scanner, sem permissão de câmera).

## Testes

As regras de segurança rodam só com um JDK 17:

```bash
./gradlew :core:test
```

O módulo do app entra no build quando há um SDK Android (`ANDROID_HOME` ou `sdk.dir` em `local.properties`):

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

O CI roda os três comandos, monta o APK de release e o pacote da Play sem assinatura, e guarda o APK de debug como artefato.

Para testar no celular, abra `docs/manual-tests/qr-codes.html` no navegador do computador e leia os códigos com o app. A página mostra um código por vez e o que o app deve exibir. Os casos ficam em `docs/manual-tests/cases.json`. Depois de mudar um deles, gere a página de novo num Mac com as ferramentas do Xcode:

```bash
swift docs/manual-tests/generate.swift
```

## Releases

Enviar uma tag anotada `v*` publica uma release no GitHub com o APK assinado. A mensagem da tag vira a nota da release, e a tag precisa bater com o `versionName` em `app/build.gradle.kts`:

```bash
git tag -a v0.2.0 -m "Notas da versão"
git push origin v0.2.0
```

O workflow assina o APK com a chave de release guardada nos secrets do repositório (`RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD` e `RELEASE_KEY_ALIAS`). Sem esses secrets, ele falha em vez de publicar um APK sem assinatura. A chave nunca entra no repositório. Guarde uma cópia do keystore e da senha fora do GitHub: sem eles, não dá para publicar atualizações que instalem por cima das versões anteriores.

A v0.1.0 saiu com o APK de debug. Quem a instalou precisa desinstalá-la antes de instalar a v0.2.0.

## Configurar a checagem no Mandacaru

A checagem só aparece no app quando o build recebe o ID do cliente OAuth web do Google. Os três valores vêm de propriedades do Gradle ou de variáveis de ambiente, e nenhum fica no repositório:

| Variável de ambiente | Propriedade do Gradle | Para quê |
|---|---|---|
| `MANDACARU_WEB_CLIENT_ID` | `mandacaruWebClientId` | ID do cliente OAuth web que o servidor do Mandacaru aceita. Sem ele, a checagem fica escondida. |
| `MANDACARU_CLOUD_PROJECT_NUMBER` | `mandacaruCloudProjectNumber` | Número do projeto no Google Cloud, para o Play Integrity. Opcional. |
| `MANDACARU_GATE_URL` | `mandacaruGateUrl` | Endereço do servidor. Padrão: `https://mandacaru.wafflemakers.xyz`. |

O workflow de release lê os três das variáveis do repositório (Settings > Variables).

O login Google só funciona num APK assinado com um certificado registrado no cliente OAuth Android do projeto. O APK de debug do CI usa uma chave descartável e não consegue entrar. Para testar um branch no celular antes do merge, rode o workflow de release à mão. Ele gera o APK de release assinado, com as variáveis do repositório, e o anexa à execução, sem publicar release:

```bash
gh workflow run release.yml --ref <branch>
```

## Pacote para a Play Store

O pacote da Play é um Android App Bundle só com as checagens locais. O build ignora o ID do cliente OAuth, então a checagem no Mandacaru e a tela de conta não aparecem, e a tela inicial ganha um link para a política de privacidade.

| Propriedade do Gradle | Para quê |
|---|---|
| `mandacaruLocalOnly=true` | Deixa a checagem no Mandacaru de fora, mesmo com `MANDACARU_WEB_CLIENT_ID` definido. |
| `mandacaruPrivacyPolicyUrl` | Endereço público da política de privacidade. Só vale junto com `mandacaruLocalOnly`. |

Para gerar o pacote assinado, rode o workflow de release à mão com `play_bundle` marcado. Ele lê o endereço da política na variável `PLAY_PRIVACY_POLICY_URL` do repositório (Settings > Variables), assina com a mesma chave do APK e anexa o `.aab` à execução, sem publicar nada:

```bash
gh workflow run release.yml --ref main -f play_bundle=true
```

A política fica em [docs/politica-de-privacidade.md](docs/politica-de-privacidade.md). O valor da variável é o endereço dessa página no GitHub: `https://github.com/fcavallari/MandacaruQRScanner/blob/main/docs/politica-de-privacidade.md`.

O envio ao Play Console é manual. O pacote ainda declara as permissões de internet e de estado da rede, que só a checagem no Mandacaru usa.

## Licença

O código deste projeto é distribuído sob a [Apache License, versão 2.0](LICENSE). As dependências mantêm suas próprias licenças.
