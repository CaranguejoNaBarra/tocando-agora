# Assistente de voz num tablet antigo

O que a Ilha ensinou, para quando for a hora de fazer um aparelho que só escuta e responde. Os números são do celular virtual e de vozes sintéticas: falta medir com gente de verdade, de longe e com barulho.

## O caminho que funcionou

1. **Esperar o nome, dentro do aparelho.** Vosk (`com.alphacephei:vosk-android:0.3.75`) com o modelo `vosk-model-small-pt-0.3` (31 MB). Só reconhece uma lista curta de palavras: "claude" e as parecidas ("cláudia", "cláudio", "claro", "clube"), para elas não virarem o nome.
2. **Mandar a frase desde o começo para o reconhecedor do Google**, por um cano (`RecognizerIntent.EXTRA_AUDIO_SOURCE`, Android 13 ou mais novo). Assim dá para dizer o nome e a pergunta de uma vez.
3. **Perguntar ao Claude** (`claude-haiku-5-5`, o mais barato quando isto foi escrito), pedindo de uma a três frases, sem lista nem markdown, porque a resposta é falada.
4. **Falar a resposta** com o `TextToSpeech` do Android em pt-BR, abaixando a música enquanto fala.

O código está em `ilha/app/src/main/java/io/github/caranguejonabarra/ilha/`: `Escuta.java` (1), `Voz.java` (2), `Chat.java` (3 e 4).

## O que custou a descobrir

- O modelo pequeno do Vosk é bom para o nome e ruim para a pergunta ("que horas são" virava outra coisa). Por isso são dois reconhecedores.
- O nome só vale **logo depois de uma pausa**. Com essa regra: 30 de 30 com som limpo, 26 de 30 com som baixo, 27 de 30 com barulho. Sem ela, "o Cláudio vai jogar bola" chamava também.
- Decodificar só os primeiros 2,5 s de cada fala, e só quando o som passa do barulho do lugar, poupa muito processador.
- O reconhecedor do Google só dá o resultado quando o cano fecha: feche em `onEndOfSpeech`, senão a resposta demora uns 14 s.
- Com som gravado, o resultado final pode vir vazio: guarde o último parcial.
- Ele escreve o nome de vários jeitos (Cloud, iCloud, Clode). Aceite os parecidos.
- Solte o microfone enquanto a resposta é falada, senão ele ouve a si mesmo.
- O modelo de voz pesa: o app ficou em uns 130 MB de memória.

## O que muda no tablet

- **Trocar o sistema inteiro talvez não compense.** Manter o Android e fazer um app que toma a tela toda, abre sozinho ao ligar e não deixa sair (tela inicial própria e modo quiosque, com o app como dono do aparelho) dá o mesmo resultado, e o microfone, o som e o Wi-Fi continuam funcionando.
- Um sistema alternativo só se existir um pronto para aquele modelo exato, e sem os serviços do Google somem o reconhecedor do passo 2 e a voz do passo 4.
- Android mais velho que o 13 não tem o cano do passo 2. Opções: o aparelho avisa e a pessoa fala depois do sinal, ou outro reconhecedor para a pergunta.
- Ligado na tomada, a escuta pode ficar sempre acesa. Vale ver a bateria velha: tablet carregando o tempo todo pode estufar.
- Microfone de tablet é feito para perto. De longe pode precisar de um microfone USB.
- Barato de somar depois: timer, música, hora na tela, e pesquisa na internet para clima e notícias (hoje o Claude responde só o que sabe).

## Antes de começar, descobrir

- Marca, modelo e versão do Android do tablet.
- Quanto de memória ele tem (2 GB já aperta).
- Se o microfone, o alto-falante e o Wi-Fi ainda prestam.
