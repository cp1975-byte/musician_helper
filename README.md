# Musician Helper

App Android para guardar e tocar cifras (acordes e letra), no estilo do SongbookPro e do OnSong, com importação a partir de sites de cifras.

## Funcionalidades

- **Biblioteca**: pesquisa por título, artista ou letra (sem ligar a acentos), edição do texto.
- **Transpor**: sobe ou desce meio-tom, guardado por música. Escolhe sozinho entre sustenidos e bemóis conforme o tom, e mantém os acordes alinhados com a letra.
- **Bandas e setlists**: cada banda é uma pasta com as suas setlists. Podes reordenar as músicas e tocar a setlist em modo palco, com Anterior / Seguinte.
- **Sites**: abres o site dentro da app, vais à página da música e carregas em **Importar**.
  - Leitores próprios para **Cifra Club**, **Ultimate Guitar** e **Cifras.com.br**.
  - Noutros sites procura sozinho o bloco com mais acordes. Se não o encontrar, indicas um seletor CSS (ex.: `pre`, `.letra`) nas definições do site.
  - Se importares de novo a mesma página, a música é atualizada em vez de duplicada.
- **Idiomas**: português (PT-PT), inglês, francês e espanhol. A app segue o idioma do telemóvel; no Android 13 ou mais recente também podes escolher o idioma só desta app em Definições → Sistema → Idiomas → Idiomas das apps.
- **Em palco**:
  - autoscroll com duração definida por música (mais lento / mais rápido durante a música);
  - pedais e teclados Bluetooth (Page Down/Up, Espaço, Enter, setas) para mudar de página e, no fim da música, passar à seguinte da setlist;
  - zonas de toque: em cima sobe uma página, em baixo desce;
  - metrónomo com som e luz, BPM e compasso por música, e *tap tempo*;
  - capo: mostra as formas a tocar com o capo, mantendo o tom real;
  - nota de referência do tom, para o cantor;
  - modo palco (fundo preto, acordes em âmbar), notas no topo de cada música;
  - diagramas de acordes para guitarra, gerados para qualquer acorde (C7M, Am7(9), D/F#...);
  - faixa de acompanhamento por música: o botão de tocar inicia a faixa e o autoscroll juntos;
  - afinador cromático pelo microfone;
  - o ecrã fica sempre ligado e o tamanho de letra ajusta-se com A− / A+.
- **MIDI**: cada música pode enviar Program Change + Bank Select ao abrir, para mudar o patch de uma pedaleira ou teclado ligado por USB (ex.: BOSS GT-1000 com cabo OTG).
- **Ficheiros**: importa ChordPro (.cho, .chopro, .pro), OnSong (.onsong) e texto; partilha músicas em ChordPro e setlists como texto.
- **Cópia de segurança**: exporta e restaura a biblioteca inteira num ficheiro JSON (Definições).

## Instalar

Descarrega a versão mais recente diretamente no telemóvel:
**https://github.com/cp1975-byte/musician_helper/releases/latest/download/Acordes.apk**

Cada push para `main` compila o APK no GitHub Actions e atualiza essa release.

O APK é assinado com uma chave fixa (`app/debug.keystore`). Por isso, cada versão nova instala por cima da anterior sem perder as músicas.

## Compilar localmente

Precisas do Android SDK (ou do Android Studio) e de Java 17:

```
./gradlew testDebugUnitTest assembleDebug
```

O APK fica em `app/build/outputs/apk/debug/`.

## Estrutura

- `music/Chords.kt`: reconhecimento de acordes e transposição.
- `importer/Importer.kt`: conversão do HTML das páginas em músicas.
- `data/`: base de dados Room (músicas, bandas, setlists, sites).
- `ui/`: ecrãs em Jetpack Compose.
