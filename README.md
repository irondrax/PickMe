# PickMe – Randomizer für Android

Namen eingeben, auf **Los!** tippen – PickMe wählt zufällig eines aus.

**Download:** [Releases](https://github.com/irondrax/PickMe/releases/latest) (Android 8.0+)

## Funktionen

- **Gruppen** – beliebig viele Gruppen (z. B. „Klasse 3b“, „Mittagessen“), jede mit eigenen Items und eigenem Rundenfortschritt. Übersicht mit Vorschau-Rad und Rundenfortschritt; umbenennen, duplizieren, löschen.
- **Items verwalten** – Namen einzeln oder mehrere auf einmal (mit Komma getrennt) hinzufügen, umbenennen (auf den Namen tippen), löschen, sortieren (Name A→Z / Z→A, Gewicht) oder zufällig anordnen.
- **Wahrscheinlichkeit pro Item** – Gewicht von 1× bis 10× per Schieberegler. Die daraus resultierende Chance wird in Prozent angezeigt.
- **Runden** – jedes Item kommt pro Runde genau einmal dran. Das Gewicht bestimmt, wie wahrscheinlich ein Item *früher* gezogen wird. Waren alle dran, wird beim nächsten Klick automatisch neu gemischt.
- **Neustart** – oben rechts in der Gruppe; setzt die Ergebnisse jederzeit zurück (auch mitten in der Animation), mit „Rückgängig“.
- **Sechs Darstellungen** (Auswahl über die Leiste oben, seitlich scrollbar)
  - **Glücksrad** – Segmente proportional zum Gewicht, Zeiger oben, blinkende Randlichter.
  - **Walze** – Spielautomaten-Walze: die Namen rauschen vertikal vorbei und bremsen auf dem Gewinner ab.
  - **Lauflicht** – ein Licht läuft über die Liste aller Items, wird langsamer und bleibt stehen; bereits gezogene Items sind durchgestrichen.
  - **Lostrommel** – Kugeln mit den Namen wirbeln in einer Trommel, eine rollt unten heraus in die Ablage.
  - **Rennen** – alle noch verfügbaren Items laufen um die Wette, mit Überholen bis zum Schluss; wer zuerst im Ziel ist, ist gezogen.
  - **Karten** – verdeckte Karten werden gemischt, eine hebt sich in die Mitte und dreht sich um.
- **Animationsdauer** einstellbar von 0,5 bis 8 Sekunden (Zahnrad ⚙ → Einstellungen, Standard 3 s).
- Konfetti, Vibration beim „Klicken“, Verlauf der aktuellen Runde, Hell-/Dunkelmodus.
- Items, Runde und Fortschritt bleiben nach dem Schließen der App gespeichert.
- **Updater** – beim Start prüft die App die GitHub-Releases auf eine neuere Version und zeigt einen Hinweis. Ein Tipp lädt die APK, prüft sie und öffnet den Android-Installer. Manuell und Versionsanzeige: Zahnrad ⚙ → Einstellungen. Die automatische Suche lässt sich dort abschalten.

## Installation

1. Die APK aus dem neuesten Release aufs Handy laden.
2. Öffnen und „Installation aus unbekannten Quellen“ für Browser/Dateimanager erlauben.

## Neue Version veröffentlichen

1. In `app/build.gradle.kts` `versionCode` erhöhen und `versionName` setzen (z. B. `1.3`).
2. Release-APK bauen und als `release/PickMe-1.3.apk` einchecken.
3. Auf GitHub unter *Actions → Release → Run workflow* den Tag `v1.3` und optional „Was ist neu?“ eintragen.

Die App findet das neue Release automatisch (Tag-Name = Versionsnummer).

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
