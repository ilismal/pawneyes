<p align="right">
  <a href="LICENSES.md"><img src="../docs/bandera-es.svg" alt="" width="18" height="13"> Español</a> ·
  <img src="../docs/bandera-en.svg" alt="" width="18" height="13"> <strong>English</strong>
</p>

# Third-party licences included in the app

| Component | Author | Licence |
|---|---|---|
| Stockfish 16 and its network `nn-5af11540bbfe.nnue` (compiled and downloaded when building the app) | The Stockfish authors | GPLv3 — see `engine/STOCKFISH-LICENSE.txt` and `engine/STOCKFISH-NOTICE.txt` |
| *chessnut* pieces (`feature/board/src/main/res/drawable-nodpi/piece_w?.png`, `piece_b?.png`) | Alexis Luengas | Apache 2.0 — https://github.com/LexLuengas/chessnut-pieces |
| *cburnett* pieces (“Classic”, `piece_cburnett_*.png`) | Colin M.L. Burnett | GPLv2+ — via https://github.com/lichess-org/lila/blob/master/COPYING.md |
| *merida* pieces (`piece_merida_*.png`) | Armando Hernandez Marroquin | GPLv2+ — via https://github.com/lichess-org/lila/blob/master/COPYING.md |
| *fantasy* pieces (“Fantasy”, `piece_fantasy_*.png`) | Maurizio Monge | MIT — https://github.com/maurimo/chess-art |
| Maia 1 (networks 1100–1900, converted to LiteRT: `ml/models/maia/*.tflite`) | CSSLab, University of Toronto | GPLv3 — https://github.com/CSSLab/maia-chess |
| Tesseract4Android 4.9.0 (Tesseract 5) | Adaptech, Google and the Tesseract authors | Apache 2.0 — https://github.com/adaptech-cz/Tesseract4Android |
| Leptonica, libjpeg-turbo and libpng (inside Tesseract4Android) | Dan Bloomberg; libjpeg-turbo; PNG Development Group | BSD 2-clause; IJG/BSD; libpng licence |
| Fast Spanish model for Tesseract (`ml/models/tessdata/spa.traineddata`, from tessdata_fast) | Google | Apache 2.0 — https://github.com/tesseract-ocr/tessdata_fast |
| OpenCV 5.0.0.1 | OpenCV | Apache 2.0 |
| LiteRT 2.3 | Google | Apache 2.0 |

As it includes Stockfish, if the app is distributed it must be under GPLv3 (offering the source
code). The other components have licences compatible with it.
