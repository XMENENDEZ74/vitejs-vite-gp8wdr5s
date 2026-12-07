# Lembretes para Android (app + widget)

App nativo de lembretes com **widget para a tela inicial**. Os lembretes aparecem como
cartões sobrepostos, com o título de cada um sempre à mostra.

## O que tem

- **Widget que funciona sozinho na tela inicial**: pilha de cartões com o mais urgente na frente.
  Tocar num cartão traz ele para a frente, e tocar de novo volta ao normal. O cartão aberto tem
  **✓ Feito** e **Adiar**. O **+** abre só uma janelinha por cima da tela inicial para escrever o
  lembrete, porque o Android não deixa digitar dentro de um widget. O número de cartões se ajusta
  ao tamanho do widget.
- **Configurações** (botão ⚙ ao lado de "+ Novo"): tema (sistema, claro ou escuro), cor (roxo,
  azul, verde, rosa, laranja ou grafite), idioma (português, inglês ou espanhol), tempo do adiar
  (10 min, 30 min, 1 h ou 3 h) e fundo do widget (sólido ou translúcido).
- **App**: os mesmos cartões. Arrastar → conclui, arrastar ← adia, tocar abre o cartão,
  segurar e puxar ↓ mostra o cartão de trás. Cada ação tem **Desfazer**.
- **Avisos na hora marcada, mesmo com o app fechado**, com os botões *Feito* e *+tempo de adiar*.
  Depois que o celular reinicia, os alarmes voltam a ser agendados.
- Repetição diária, semanal ou mensal. Os dados ficam salvos no próprio celular.

### Funções para TDAH (versão 1.2)

- **Falar em vez de digitar 🎤**: o microfone fica no campo do título e no widget. Frases como
  "pagar a conta amanhã às 18h" já preenchem o dia e a hora.
- **Despejo mental 🧠**: um lugar para soltar ideias sem data nem organização. Depois, cada uma
  pode **virar lembrete**.
- **Aviso insistente**: o aviso se repete a cada X minutos até você marcar como feito ou adiar.
  Também dá para pedir um **aviso antes** (5, 15, 30 ou 60 min).
- **Passos + "Só 5 minutos" ⏱**: divide uma tarefa em passos pequenos, e o widget mostra só o
  próximo. O cronômetro de 5 minutos fica na notificação e no widget.
- **Modo foco 🎯** (Configurações → Widget): o widget mostra só a próxima coisa.
- **Rotinas da manhã e da noite**: lembretes diários com uma lista de passos que reinicia todo dia.

### Som dos avisos (versão 1.3)

Em ⚙ → **Som dos avisos**: padrão do celular, alarme, um som escolhido ou sem som. Também tem
**Tocar mesmo no modo vibrar** (usa o volume de alarme) e o botão **🔔 Testar aviso**.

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
