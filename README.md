# Controle TV

App Android em Kotlin (Jetpack Compose) para controlar TVs LG com webOS e TVs com Google TV / Android TV pela rede Wi-Fi.

## O que ele faz

- Acha a TV sozinho na rede, ou conecta pelo IP
- Pareia uma vez só (a TV pede para aceitar na primeira conexão)
- Liga a TV pela rede (Wake-on-LAN) e desliga
- Setas, OK, Voltar, Sair, Início e Configurações
- Volume e canal, com repetição ao segurar o botão
- Os botões de volume do próprio celular controlam a TV
- Mudo, play, pausa, parar, avançar e voltar
- Touchpad para mexer o cursor da TV, com faixa de rolagem
- Lista de apps da TV (YouTube, Netflix...) e das entradas (HDMI etc.)
- Teclado numérico, botões coloridos, Info, Guia e menu rápido
- Digitar texto na TV pelo teclado do celular

## LG ou Google TV

Na tela "Encontrar a TV" tem duas opções no topo: **LG webOS** e **Google TV**. O app lembra a última TV de cada tipo, então dá para alternar entre as duas.

Na Google TV o pareamento é por código: na primeira conexão aparece um código de 6 letras e números na tela da TV, que se digita no app. Não tem touchpad (a Google TV não aceita cursor), os apps são atalhos fixos e a troca de entrada usa as teclas de HDMI.

## Como gerar o APK

### Opção 1: GitHub (sem instalar nada)

1. Crie um repositório no GitHub e envie esta pasta inteira para ele.
2. Abra a aba **Actions** do repositório. O workflow "Gerar APK" roda sozinho a cada push.
3. Quando terminar (uns 5 minutos), clique na execução e baixe o artefato **ControleTV-apk**.
4. Descompacte, mande o `.apk` para o celular e instale (o Android vai pedir para permitir instalar apps de fontes desconhecidas).

### Opção 2: Android Studio

1. Abra a pasta `ControleTV` no Android Studio e espere o Gradle sincronizar.
2. Ative a depuração USB no celular, conecte no PC e clique em **Run**.

## Primeiro uso

1. Deixe a TV ligada e o celular no mesmo Wi-Fi.
2. Abra o app, escolha a TV na lista (ou digite o IP).
3. Aceite o pedido que aparece na tela da TV usando o controle normal.

Pronto. Nas próximas vezes ele conecta direto.

## Para ligar a TV pelo app

O app aprende o endereço da TV na primeira conexão. Para ela aceitar ser ligada pela rede, ative na TV:

- **Configurações > Geral > Dispositivos > Ligar via Wi-Fi** (em alguns modelos fica em **Geral > Rede > Ligar a TV via Wi-Fi**, ou **Conexão > Configurações de conexão de dispositivo móvel > Ligar via Wi-Fi**).

Se a TV estiver conectada por cabo de rede, procure a opção equivalente para LAN.

## Problemas comuns

- **Não acha a TV:** alguns roteadores bloqueiam a busca automática. Use o IP manual (na TV: Configurações > Geral > Rede > Wi-Fi > Configurações avançadas). Vale fixar o IP da TV no roteador para ele não mudar.
- **Pede para aceitar toda vez:** apague os dados do app e pareie de novo, aceitando na TV.
- **Digitar não funciona:** abra antes um campo de texto na TV, como a busca do YouTube.
