# Mandacaru QR

Leitor de QR code para Android que mostra o que o código faz antes de qualquer coisa acontecer.

- **Barreira para QR de login e vinculação.** Códigos que entregam a conta do Telegram, Signal, WhatsApp ou Discord a outro computador não são abertos nem copiados. O app explica o risco e diz onde a vinculação de verdade acontece.
- **Checagens rápidas de link, sem internet.** Encurtadores, domínios que imitam outros, endereços numéricos e links que baixam instaladores recebem um aviso. Nenhum link é chamado de seguro.
- **Uma frase para cada tipo de código.** Wi-Fi, ligação, SMS, contato, Pix, criptomoeda e códigos que abririam outro app.
- **Histórico só no celular.** Nunca guarda o conteúdo de QR de login ou vinculação, nem senhas de Wi-Fi.

Toda a classificação roda no aparelho. A consulta ao Mandacaru Scanner fica para uma próxima etapa.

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

O CI roda os três comandos e guarda o APK de debug como artefato.

## Releases

Enviar uma tag anotada `v*` publica uma release no GitHub com o APK. A mensagem da tag vira a nota da release:

```bash
git tag -a v0.1.0 -m "Notas da versão"
git push origin v0.1.0
```

Ainda não há chave de assinatura de release, então o APK publicado é o build de debug e a release sai marcada como pré-lançamento.
