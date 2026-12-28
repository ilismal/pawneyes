<p align="right">
  <a href="README.md"><img src="docs/bandera-es.svg" alt="" width="18" height="13"> Español</a> ·
  <img src="docs/bandera-en.svg" alt="" width="18" height="13"> <strong>English</strong>
</p>

<p align="center">
  <img src="docs/icon.png" alt="Pawneyes" width="128">
</p>

<h1 align="center">Pawneyes</h1>

<p align="center">
  Scan a chess diagram from a book with your phone, turn it into an editable position and analyse it with Stockfish.
</p>

<p align="center">
  <a href="https://ilismal.github.io/pawneyes/en/">Project page</a>
</p>

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/ilismal/pawneyes">
    <img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="60">
  </a>
</p>

> [!NOTE]
> **This is a hobby project, made to learn**: computer vision, training a classifier with
> synthetic data, Android with Compose, CameraX and a chess engine. It works reasonably well
> with the books I have tried it on, but it isn't meant to compete with anything. If what you
> want is to scan diagrams in earnest, you are better off with
> [chessvision.ai](https://chessvision.ai) or similar apps, which are far more complete and
> reliable.

<p align="center">
  <img src="docs/en/screenshots/01-escaneo-y-analisis.png" alt="Scanned and analysed diagram, with the evaluation bar" width="260">
  &nbsp;
  <img src="docs/en/screenshots/02-explorar-linea.png" alt="Stepping through a Stockfish line" width="260">
  &nbsp;
  <img src="docs/en/screenshots/03-casilla-dudosa.png" alt="Correcting a doubtful square with the scanner's options" width="260">
</p>
<p align="center">
  <img src="docs/en/screenshots/04-ejercicio.png" alt="Exercise mode: correct move" width="260">
  &nbsp;
  <img src="docs/en/screenshots/05-jugar-eleccion.png" alt="Choosing side, opponent and clock to play" width="260">
  &nbsp;
  <img src="docs/en/screenshots/06-partida.png" alt="Game against Maia with a clock" width="260">
</p>
<p align="center">
  <img src="docs/en/screenshots/07-varios-diagramas.png" alt="Choosing between the diagrams on a page" width="260">
  &nbsp;
  <img src="docs/en/screenshots/08-jugadas-del-libro.png" alt="Typing the moves from the book" width="260">
  &nbsp;
  <img src="docs/en/screenshots/09-ajustes.png" alt="Settings: colours, pieces and language" width="260">
</p>
<p align="center">
  <img src="docs/en/screenshots/10-historial.png" alt="History with labelled scans and a saved game" width="260">
</p>

## What it does

- **Scans a diagram** with the camera (it takes the photo by itself when the board stays still,
  and has zoom and torch), from the gallery or by sharing a photo with the app. It finds the
  board even if the photo is rotated or in perspective, and marks in red the squares it isn't
  sure about: tap them to see its other options and correct them with one tap (or “Other…”, if
  none is right, to choose any piece). If there are several diagrams on the page, you choose
  which one to load.
- **Reads the text on the page** (with Tesseract, on the phone): the side to move, if the caption
  says so (“White to move”, «Juegan las negras») or it follows from the move printed next to the
  diagram (“5.Nf3”, «19. ..., T1A»), and whether the diagram is printed from Black's side (from
  the coordinates or, if there are none, from the pawns). If it gets it wrong, one tap corrects it.
- **Position editor**: place pieces, move them (with two taps or by dragging), change or remove
  what is on a square with a long press, side to move, castling, FEN, undo, and warnings about
  impossible positions (missing kings, pawns on the first rank, the side that isn't moving in
  check…).
- **Analysis with Stockfish 16** inside the app: evaluation (also in a bar next to the board), the
  three best lines in algebraic notation (with English letters, K Q R B N, or Spanish ones) and an
  arrow with the best move.
- **Step through the lines** move by move; the engine keeps analysing the position you are looking at.
- **Moves from the book**: type or paste a line and step through it from the position of the
  diagram, in algebraic notation (with English or Spanish letters) or in descriptive notation,
  English (“1 P-K4 P-K4 2 N-KB3 N-QB3”, “N(B3)×Q”) or Spanish («1. P4R, P4R 2. C3AR, C3AD»).
- **Exercise mode**: look for the best move without seeing the evaluation; the app compares it with
  Stockfish's and tells you whether it is correct, an inaccuracy or a mistake (and how much you
  lose). If you get stuck, a hint shows which piece to move. It isn't offered if you have already
  seen the analysis of that position.
- **Review**: the exercises you solve from a scan are noted in the history (whether you got it, in
  how many attempts and whether you used a hint), and “Review” sets them again, starting with the
  ones you failed. The ones you solve at the first attempt take longer and longer to come back (3,
  7, 16, 35 and 90 days); the rest, the next day.
- **Play from any position** against Stockfish (from 1350 Elo to full strength) or against
  [Maia](https://maiachess.com) (1100–1900), a network trained on Lichess games to play like a
  person of that level, mistakes included. With an optional clock (5+3, 10+5 or 15+10), undo
  (without a clock) and the game as PGN; it can also be saved to the history and replayed later
  move by move.
- Copy the FEN, open the position in Lichess, or share it as PGN or as an image.
- **Settings**: board colours (wood, green, blue or dark), four piece sets, coordinates, language,
  English or Spanish letters for the moves, and lines and depth of the analysis.
- **Scan history**: every scan is saved (thumbnail, position with your corrections and date) and can
  be labelled with the book and page, searched and opened again in the editor. If the caption says
  “Diagram 49” or “No. 49”, it suggests the label by itself with the book of the last one
  (“Kubbel, diagram 49”). As it isn't included in Google's backups, it can be exported to a ZIP
  (⋮ menu) and imported on another phone; importing adds to what is already there, without duplicates.
- **Save corrected scans** to improve the model with your own books (see below).

In landscape and on tablets, the board goes on one side and the panel on the other.

It requires Android 8.0 or later on an ARM64 phone (almost all current ones). The APK takes up
about 65 MB, more than half of it because of Stockfish's neural network.

## Language

The app is available in English and Spanish. It uses whichever of the two your phone prefers, and
English if it prefers neither. From Android 13 you can choose another one just for the app, in
**Settings → Language** or in the system settings.

- The language also decides the format of numbers and dates and, until you choose otherwise, the
  letters of the pieces.
- **It works with books in English and in Spanish**. Reading the diagram doesn't depend on the
  language. In the text around it, it understands the usual captions (“White to play and win”,
  “Position after Black's 20th move”, “Diagram 49”) and the printed moves (“17 Nd5”, “17.Nd5”,
  “17 N-Q5”). With real photos it has only been tested on Spanish books; with English text, on
  300 synthetic pages.
- The code, its comments and the issues are in Spanish.

## Installation

- With **[Obtainium](https://github.com/ImranR98/Obtainium)**: tap the button above from your
  phone. Obtainium notifies you of new versions.
- By hand: download the APK of the latest [release](https://github.com/ilismal/pawneyes/releases).

## How it works

```
photo ─► board detector (OpenCV) ─► rectified 512×512 board
      ─► 64 squares ─► small CNN (LiteRT, int8 weights)
      ─► choose rotation + legality rules ─► position
      ─► surrounding text (Tesseract): Black at the bottom? side to move? ─► editor / Stockfish
```

1. **Detector** (`ml/detect`, ported to `android/vision`): adaptive binarisation, dark squares
   grouped by diagonal adjacency, homography and a fine adjustment that maximises the chessboard
   contrast. The diagram doesn't need a frame. If it finds nothing, it tries again without the thin
   lines some books draw between squares, which join the dark ones at the corners.
2. **Square classifier** (`ml/train`): a CNN with ~300,000 parameters and 13 classes (empty + 6
   pieces × 2 colours). It is trained **mostly on synthetic diagrams**: the generator (`ml/synth`)
   draws boards with 25 piece sets (and keeps another 3 for validation) and different square styles
   (hatched, dotted, plain grey…) and simulates the photo (perspective, page curvature, shadows,
   blur, noise, JPEG). It is then fine-tuned with a few real photos. In the app its weights are
   quantised to int8: it takes up 312 KB and reads the same as the original.
3. **Rotation and legality**: it picks the orientation with the highest confidence on the occupied
   squares. Empty ones look the same whichever way you turn them, so it is enough to classify the
   board once and then rotate only the pieces (21 at most, in a single pass of the model);
   impossible errors are then corrected (one king of each colour, maximum number of pawns…) using
   the model's second option.
4. **Text on the page** (`ml/caption`): the homography of the board also straightens the page around
   it, which goes through Tesseract (fast Spanish model, which reads English just as well as the
   English one: it was measured). The side to move comes from the nearest
   text, with rules that rely on the structure (number + moves) and not on reading every move
   correctly, and the orientation comes from the printed coordinates. If there are none, it looks at
   the position of the pawns: in 2,200 positions from games of Maia against itself it didn't give a
   single false positive, and it recognises a flipped board in 96–100% of openings and middlegames
   (in endgames, with few pawns, only one time in four).

The Android implementation reproduces the Python one exactly: there are tests that compare every
step (detector corners, cropping, model outputs, rotation, rules, orientation and side to move)
with fixtures generated in Python. The ones in the repository (`fixtures-publicos/`) come from
synthetic diagrams, so CI runs them on every change.

**Accuracy**: in my 11 test photos (which aren't published, see below) it finds the board in all of
them, gets 99.3% of the squares right and reads 9 of the 11 boards without a single error. It works
better with the books it saw during fine-tuning; with very different piece styles it makes more
mistakes.

## Structure

```
android/            App (Kotlin, Jetpack Compose)
  core/chess/       Position, FEN, move generator (verified with perft), notation
  vision/           Detector, cropping and classifier (OpenCV 5 + LiteRT)
  engine/           Stockfish 16 over UCI (compiled with the NDK when building the app)
  maia/             Maia 1 in LiteRT: lc0 encoding and move selection
  feature/board/    Board and editor
  feature/camera/   Camera with live detection and automatic capture
  app/              Screens, analysis and line explorer
ml/                 Python: synthetic generator, detector, training, page text and export
fixtures-publicos/  Synthetic fixtures for the Python/Android parity tests (and Maia's)
```

The texts of the app are in the `res/values` folders (English, the default language) and
`res/values-es` (Spanish).

## Building

### App

You need JDK 21, the Android SDK (the easiest way: Android Studio) and the NDK version given in
`android/gradle/libs.versions.toml` (in Android Studio: SDK Manager → SDK Tools → NDK).

```sh
cd android
./gradlew :app:assembleDebug          # debug APK in app/build/outputs/apk/debug/
./gradlew :core:chess:test            # JVM tests
./gradlew :vision:connectedDebugAndroidTest   # parity with Python, on a phone or emulator
```

Stockfish 16 is compiled from its official source code the first time (a few seconds): the sources
and the neural network are downloaded and their SHA-256 is checked. It is version 16 and not a
later one because from 16.1 on the networks exceed 100 MB, and they made up almost the whole APK;
it is more than enough to analyse positions from a book. The trained model is in
`ml/models/square_net.tflite`.

For a signed release APK, create `android/release.jks` and `android/keystore.properties`
(`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). The workflow
`.github/workflows/release.yml` does the same on GitHub Actions when a `vX.Y.Z` tag is published
(there, Gradle builds without the key and the APK is signed in a separate step).

Everything Gradle downloads (plugins and libraries, including Tesseract4Android, which comes from
JitPack) is checked against the SHA-256 sums in `android/gradle/verification-metadata.xml`, and the
Gradle distribution against `distributionSha256Sum`: if something changes without changing its
version, the build fails. When you upgrade or add a dependency, regenerate the sums with the same
tasks CI and the release use, and review the diff:

```sh
./gradlew --write-verification-metadata sha256 --no-configuration-cache \
  :core:chess:test :vision:testDebugUnitTest :engine:testDebugUnitTest :feature:camera:testDebugUnitTest \
  :feature:board:testDebugUnitTest :maia:testDebugUnitTest :app:testDebugUnitTest \
  lintDebug :app:assembleDebug :app:assembleRelease :vision:connectedDebugAndroidTest
```

`aapt2` is different on each system: if the version of the Android plugin changes, add by hand the
sum of the `-linux.jar` (the one CI uses) as well as the one for your system.

### Improving the model with your scans

The model does better with books it has seen. To teach it yours:

1. In the app, after scanning a diagram, correct any squares that need it and tap **“Save for
   training”**. The photo is saved (reduced, already upright and without EXIF or GPS metadata) with
   the position on the board; it doesn't leave the phone until you export it.
2. When you have a few, in the ⋮ menu, **“Export for training”**, and send the ZIP to your computer.
   The app doesn't keep a copy: the ZIP is deleted when you export again, when you delete the saved
   scans or, after an hour, the next time the app is opened.
3. Import it and fine-tune the model:

   ```sh
   cd ml
   uv run python -m train.import_scans ~/Downloads/pawneyes-training-YYYYMMDD.zip
   uv run python -m train.train --init models/square_net.pt --real-frac 0.3 \
       --epochs 4 --lr 5e-4 --out models/ft
   uv run python -m train.evaluate models/ft/square_net.pt   # compare it with the current one
   cp models/ft/square_net.pt models/square_net.pt
   uv run python -m export.export_tflite                    # the model the app uses
   uv run python -m export.public_fixtures                  # fixtures for the tests
   ```

With just 7 photos of one book, its diagrams went from 10 wrong squares to none. With another 16
scans from other books, exported from the app, the test photos went from 8 to 9 perfect boards.

### Model (optional)

With [uv](https://docs.astral.sh/uv/):

```sh
cd ml
uv run python -m synth.download_pieces       # Lichess piece sets
uv run python synth/pieces.py                # rasterise them
uv run python -m train.train --epochs 12     # train (synthetic data only)
uv run python -m export.export_tflite        # export to TFLite and check that it matches
```

The converted Maia networks are in `ml/models/maia/`. To regenerate them from the original lc0
weights:

```sh
for e in 1100 1300 1500 1700 1900; do
  curl -LO https://github.com/CSSLab/maia-chess/raw/master/maia_weights/maia-$e.pb.gz
done
uv run python maia/export.py .              # LiteRT + fixtures-publicos/maia.json
```

The evaluation photos (`ejemplos/`), the fine-tuning ones (`entrenamiento/`) and the fixtures that
come from them (`fixtures/`) **aren't published**: they are pages from copyrighted books. To use
your own, put photos with their `.fen` (only the piece placement) in `ejemplos/` and generate the
fixtures with `uv run python -m export.fixtures`; the tests will use them as well as the public ones.

The public fixtures are regenerated (deterministically) with
`uv run python -m export.public_fixtures`, after downloading and rasterising the pieces. They only
use piece sets with free licences (Apache 2.0, MIT, CC0). The cases for the side-to-move and
orientation rules (`fixtures-publicos/caption.json`) come from `uv run python -m caption.cases`.
Reading the text in Python requires Tesseract to be installed (`brew install tesseract`); the
Spanish model is in `ml/models/tessdata/`.

## Security

To report a security problem in private, see [SECURITY.en.md](SECURITY.en.md).

## Licence

[GPLv3](LICENSE). The app includes [Stockfish](https://stockfishchess.org) (GPLv3), the
[chessnut](https://github.com/LexLuengas/chessnut-pieces) pieces by Alexis Luengas (Apache 2.0),
cburnett and merida (GPLv2+) and fantasy (MIT), OpenCV, LiteRT and Tesseract (Apache 2.0) and the
[Maia](https://github.com/CSSLab/maia-chess) networks (GPLv3), converted to LiteRT with
`ml/maia/export.py`: see [android/LICENSES.en.md](android/LICENSES.en.md).
