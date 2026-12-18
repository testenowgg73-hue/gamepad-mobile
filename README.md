# Gamepad PC — tablet vira controle de Xbox 360

App Android (compatível com **Android 4.2.2**) + programa para o PC (Windows).
O tablet mostra um controle na tela (2 analógicos, D-pad, A/B/X/Y, LB/RB, LT/RT, Start, Back, L3/R3, multitouch).
No PC ele aparece como um **controle de Xbox 360**, então qualquer jogo reconhece.

## 1) Gerar o APK pelo GitHub

1. Crie um repositório novo no GitHub (pode ser privado).
2. Envie **todos os arquivos desta pasta**, incluindo a pasta oculta `.github`
   (no site: *Add file → Upload files* e arraste a pasta inteira).
   - Se a pasta `.github` não subir, clique em *Add file → Create new file*, digite o nome
     `.github/workflows/build.yml` e cole o conteúdo do arquivo `build.yml` deste projeto.
3. Abra a aba **Actions**. O build começa sozinho (leva ~3 a 5 min). Se não começar, clique em
   *Build APK → Run workflow*.
4. Quando ficar verde, abra a execução e baixe **GamepadPC-apk** (em *Artifacts*). Dentro do zip está o `app-debug.apk`.
5. Passe o APK para o tablet e instale. No Android 4.2.2: *Configurações → Segurança → Fontes desconhecidas* (ligar).

Se o build der erro vermelho, abra a execução, copie a mensagem de erro e me mande que eu corrijo.

## 2) Preparar o PC (uma vez só)

1. Instale o **Python 3** (python.org). Marque *Add Python to PATH*.
2. Dê dois cliques em `pc/instalar.bat`. Ele instala o módulo `vgamepad` e o driver **ViGEmBus**
   (confirme o pedido de administrador se aparecer). Se o Windows pedir, reinicie o PC.

## 3) Conectar

Abra o app **Gamepad PC** no tablet. Ele mostra o IP do tablet na parte de cima.

**Wi-Fi** (tablet e PC na mesma rede): dê dois cliques em `pc/conectar_wifi.bat` e digite o IP que aparece no tablet.

**USB**:
1. No tablet: *Configurações → Opções do desenvolvedor → Depuração USB* (ligar).
   (Se a opção não aparecer: *Sobre o tablet* → toque 7 vezes em *Número da versão*.)
2. No PC, baixe o *SDK Platform-Tools* do Android e coloque o `adb.exe` na pasta `pc/` (ou no PATH).
3. Conecte o cabo, aceite a chave RSA que aparece no tablet e dê dois cliques em `pc/conectar_usb.bat`.

Quando aparecer "Conectado ao PC" no tablet, abra `joy.cpl` no Windows (ou um site de teste de gamepad) para ver o controle funcionando.

## Observações

- Gatilhos LT/RT são digitais (liga/desliga, 0 ou 255).
- Android 4.2.2 é bem antigo: se o USB não funcionar com o adb novo, use o Wi-Fi.
- Porta usada: 7878 (é o PC que conecta no tablet, então não precisa mexer no firewall do Windows).
- Alguns roteadores bloqueiam comunicação entre aparelhos ("isolamento de AP"/rede de convidados); nesse caso use outra rede ou o USB.
- O app só aceita um PC por vez e para o servidor quando você sai do app.
