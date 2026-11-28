# Musician Helper (Acordes)

App Android para guardar cifras (acordes e letra), no estilo do SongbookPro, com importação a partir de sites de cifras.

## Funcionalidades

- **Biblioteca**: pesquisa por título, artista ou letra (sem ligar a acentos), edição do texto.
- **Transpor**: sobe ou desce meio-tom, guardado por música. Escolhe sozinho entre sustenidos e bemóis conforme o tom, e mantém os acordes alinhados com a letra.
- **Bandas e setlists**: cada banda é uma pasta com as suas setlists. Podes reordenar as músicas e tocar a setlist em modo palco, com Anterior / Seguinte.
- **Sites**: abres o site dentro da app, vais à página da música e carregas em **Importar**.
  - Leitores próprios para **Cifra Club**, **Ultimate Guitar** e **Cifras.com.br**.
  - Noutros sites procura sozinho o bloco com mais acordes. Se não o encontrar, indicas um seletor CSS (ex.: `pre`, `.letra`) nas definições do site.
  - Se importares de novo a mesma página, a música é atualizada em vez de duplicada.
- **Idiomas**: português (PT-PT), inglês, francês e espanhol. A app segue o idioma do telemóvel; no Android 13 ou mais recente também podes escolher o idioma só desta app em Definições → Sistema → Idiomas → Idiomas das apps.
- O ecrã fica ligado enquanto uma cifra está aberta. O tamanho de letra ajusta-se com A− / A+.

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
