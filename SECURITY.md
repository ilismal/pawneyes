<p align="right">
  <img src="docs/bandera-es.svg" alt="" width="18" height="13"> <strong>Español</strong> ·
  <a href="SECURITY.en.md"><img src="docs/bandera-en.svg" alt="" width="18" height="13"> English</a>
</p>

# Seguridad

## Cómo avisar de un fallo

Si crees que has encontrado un fallo de seguridad en Pawneyes, por favor no abras un issue:
es público. Usa el
[formulario privado](https://github.com/ilismal/pawneyes/security/advisories/new) (pestaña
«Security» → «Report a vulnerability»; hace falta una cuenta de GitHub).

Ayuda mucho incluir:

- la versión de la app, la de Android y el modelo de móvil;
- los pasos para reproducirlo y qué consigue quien lo aproveche;
- si hace falta un archivo o una foto, adjúntalo ahí mismo.

Los fallos que no son de seguridad van en los
[issues](https://github.com/ilismal/pawneyes/issues), como siempre.

Esto es un proyecto hobby de una sola persona: los avisos se miran en cuanto se puede, pero no
hay plazos garantizados ni recompensas.

## Versiones con soporte

Solo la [última publicada](https://github.com/ilismal/pawneyes/releases/latest). Los arreglos
salen en una versión nueva, no en las anteriores.

## Qué interesa especialmente

La app no tiene permiso de Internet y el único que pide es el de la cámara, así que lo que más
importa es lo que le llega de fuera y cómo se publica:

- fotos compartidas con la app o elegidas de la galería;
- historiales importados (ZIP) y texto pegado;
- que otra app pueda leer o modificar los datos de Pawneyes;
- la compilación, la firma y la publicación de la APK en GitHub Actions.

Si el fallo está en una dependencia (Stockfish, OpenCV, Tesseract…), avisa también a ese
proyecto; aquí interesa si se puede aprovechar desde Pawneyes.

## Comprobar la APK

Todas las versiones van firmadas con el mismo certificado. Su huella SHA-256 es:

```
87938e8fb8ac8d24e287cd131a45609f9711a8a3f77bd786acffd44dfc4315d9
```

Se ve con `apksigner verify --print-certs pawneyes-X.Y.Z.apk`, incluido en las build-tools del
SDK de Android.
