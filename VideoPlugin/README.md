# VideoPlugin (Paper 1.21.x)

Spielt Videos aus einem Ordner auf Karten-Bildschirmen (Item-Frames) ab.

## Bauen
1. Java 21 und Maven installieren
2. In diesem Ordner: `mvn package`
3. `target/VideoPlugin.jar` in den `plugins`-Ordner des Servers kopieren

## Voraussetzung
`ffmpeg` muss auf dem Server installiert sein (Windows: `winget install ffmpeg`, Linux: `apt install ffmpeg`).
Liegt es nicht im PATH, den Pfad in `plugins/VideoPlugin/config.yml` bei `ffmpeg:` eintragen.

## Benutzung
Beim ersten Start wird `plugins/VideoPlugin/videos/` automatisch erstellt. Dort Videos (mp4, mkv, webm, avi, mov, gif) ablegen.

- `/video create <Name> <Breite> <Hoehe>` - auf die Wand schauen, der angeschaute Block ist die untere linke Ecke
- `/video play <Name> <Datei> [loop]`
- `/video stop <Name>`
- `/video delete <Name>`
- `/video list`

Permission: `videoplugin.admin` (Standard: OP)
