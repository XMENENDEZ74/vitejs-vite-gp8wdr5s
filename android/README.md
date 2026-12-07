# Lembretes para Android (app + widget)

App nativo de lembretes com **widget para a tela inicial**. Os lembretes aparecem como
cartões sobrepostos, com o título de cada um sempre à mostra.

## O que tem

- **Widget**: pilha de cartões com o mais urgente na frente. O cartão da frente tem os botões
  **✓ Feito** e **Adiar 1h**. Tocar num cartão abre o app nele, e o **+** cria um lembrete novo.
  O número de cartões se ajusta ao tamanho do widget.
- **App**: os mesmos cartões. Arrastar → conclui, arrastar ← adia 1h, tocar abre o cartão,
  segurar e puxar ↓ mostra o cartão de trás. Cada ação tem **Desfazer**.
- **Avisos na hora marcada, mesmo com o app fechado**, com os botões *Feito* e *+10 min*.
  Depois que o celular reinicia, os alarmes voltam a ser agendados.
- Repetição diária, semanal ou mensal. Os dados ficam salvos no próprio celular.

## Instalar no celular (sem computador)

1. Abra o arquivo `Lembretes.apk` no celular.
2. Se o Android pedir, permita **instalar apps desta fonte** (Chrome, Arquivos ou o app
   onde o APK foi aberto).
3. Abra o app e permita as **notificações**.
4. Para colocar o widget, segure numa área vazia da tela inicial, toque em **Widgets**,
   procure **Lembretes**, arraste para a tela e ajuste o tamanho.

## Gerar o APK no Windows

É preciso o [Android Studio](https://developer.android.com/studio) instalado. Ele já traz o
Java e o Android SDK. No terminal, dentro desta pasta:

```
gradlew.bat assembleRelease
```

O APK fica em `app\build\outputs\apk\release\app-release.apk`. Também dá para abrir a pasta
`android` no Android Studio e usar **Build → Build APK(s)**.

A assinatura usa a chave `app/debug.keystore`, guardada no repositório, com a senha padrão de
depuração do Android, `android`. Assim, um APK gerado em qualquer computador atualiza o que já
está instalado, sem perder os lembretes. Essa chave serve para uso pessoal. Para publicar na
Play Store, é preciso criar uma chave própria e secreta.

## Testes

```
gradlew.bat testDebugUnitTest
```
