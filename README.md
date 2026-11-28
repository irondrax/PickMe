# PickMe – Randomizer für Android

Namen eingeben, auf **Los!** tippen – PickMe wählt zufällig eines aus.

**APK:** [`release/PickMe-1.0.apk`](release/PickMe-1.0.apk) (Android 8.0+)

## Funktionen

- **Items verwalten** – Namen einzeln oder mehrere auf einmal (mit Komma getrennt) hinzufügen, umbenennen (auf den Namen tippen), löschen.
- **Wahrscheinlichkeit pro Item** – Gewicht von 1× bis 10× per Schieberegler. Die daraus resultierende Chance wird in Prozent angezeigt.
- **Runden** – jedes Item kommt pro Runde genau einmal dran. Das Gewicht bestimmt, wie wahrscheinlich ein Item *früher* gezogen wird. Waren alle dran, wird beim nächsten Klick automatisch neu gemischt (oder manuell über ↻).
- **Drei Darstellungen**
  - **Glücksrad** – Segmente proportional zum Gewicht, Zeiger oben, blinkende Randlichter.
  - **Walze** – Spielautomaten-Walze: die Namen rauschen vertikal vorbei und bremsen auf dem Gewinner ab.
  - **Lauflicht** – ein Licht läuft über die Liste aller Items, wird langsamer und bleibt stehen; bereits gezogene Items sind durchgestrichen.
- Konfetti, Vibration beim „Klicken“, Verlauf der aktuellen Runde, Hell-/Dunkelmodus.
- Items, Runde und Fortschritt bleiben nach dem Schließen der App gespeichert.

## Installation

1. `PickMe-1.0.apk` aufs Handy laden.
2. Öffnen und „Installation aus unbekannten Quellen“ für Browser/Dateimanager erlauben.

## Selbst bauen

```bash
./gradlew assembleRelease   # → app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest # Robolectric-Tests + Screenshots in app/build/screenshots
```

Benötigt JDK 17+ und ein Android SDK (Platform 35).

### Signatur

Der Release-Build liest seinen Signaturschlüssel aus `keystore.properties` im Projektordner
(nicht im Repo):

```properties
storeFile=keystore/pickme-release.jks
storePassword=…
keyAlias=pickme
keyPassword=…
```

Fehlt die Datei, wird mit dem Debug-Schlüssel signiert. Updates lassen sich nur über eine
installierte App einspielen, wenn beide mit demselben Schlüssel signiert sind.
