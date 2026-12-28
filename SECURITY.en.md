<p align="right">
  <a href="SECURITY.md"><img src="docs/bandera-es.svg" alt="" width="18" height="13"> Español</a> ·
  <img src="docs/bandera-en.svg" alt="" width="18" height="13"> <strong>English</strong>
</p>

# Security

## How to report a problem

If you think you have found a security problem in Pawneyes, please don't open an issue: they are
public. Use the
[private form](https://github.com/ilismal/pawneyes/security/advisories/new) (“Security” tab →
“Report a vulnerability”; you need a GitHub account). You can write in English or Spanish.

It helps a lot to include:

- the version of the app, the version of Android and the phone model;
- the steps to reproduce it and what someone exploiting it would gain;
- if a file or a photo is needed, attach it right there.

Problems that aren't about security go in the
[issues](https://github.com/ilismal/pawneyes/issues), as usual.

This is a one-person hobby project: reports are looked at as soon as possible, but there are no
guaranteed deadlines or rewards.

## Supported versions

Only the [latest one published](https://github.com/ilismal/pawneyes/releases/latest). Fixes come
out in a new version, not in the previous ones.

## What is of most interest

The app doesn't have Internet permission and the only one it asks for is the camera, so what matters
most is what reaches it from outside and how it is published:

- photos shared with the app or picked from the gallery;
- imported histories (ZIP) and pasted text;
- another app being able to read or modify Pawneyes' data;
- the build, signing and publication of the APK on GitHub Actions.

If the problem is in a dependency (Stockfish, OpenCV, Tesseract…), report it to that project too;
here it is of interest if it can be exploited from Pawneyes.

## Verifying the APK

Every version is signed with the same certificate. Its SHA-256 fingerprint is:

```
87938e8fb8ac8d24e287cd131a45609f9711a8a3f77bd786acffd44dfc4315d9
```

You can see it with `apksigner verify --print-certs pawneyes-X.Y.Z.apk`, included in the
build-tools of the Android SDK.
