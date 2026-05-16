# J.A.R.V.I.S. — Setup & Run Guide

## Project Structure

```
jarvis-project/
├── src/com/jarvis/
│   ├── Jarvis.java          ← Main app (fixed)
│   ├── AlarmModule.java     ← Alarms
│   ├── ReminderModule.java  ← Reminders
│   ├── TimerModule.java     ← Countdown timers & stopwatch
│   ├── NotesModule.java     ← Persistent notes
│   ├── LauncherModule.java  ← Open websites & search
│   ├── VoiceModule.java     ← Mic input (stub — see below)
│   ├── SpeechModule.java    ← Text-to-speech (stub — see below)
│   └── ClockModule.java     ← Live clock & world time
├── resources/
│   └── jarvis.css           ← Dark sci-fi stylesheet
├── build.sh                 ← Linux / macOS build + run
├── build.bat                ← Windows build + run
└── README.md
```

---

## Prerequisites

### 1. Java 17+ (with JDK)
Check: `java --version`
Download: https://adoptium.net

### 2. JavaFX SDK 21+
JavaFX is NOT bundled with modern JDKs — you must download it separately.

1. Go to https://gluonhq.com/products/javafx/
2. Download the **SDK** (not jmods) for your OS
3. Unzip it so the folder structure looks like:

```
jarvis-project/
└── javafx-sdk/
    └── lib/
        ├── javafx.controls.jar
        ├── javafx.graphics.jar
        └── ...
```

---

## Build & Run

### Linux / macOS
```bash
chmod +x build.sh
./build.sh
```

### Windows
```
Double-click build.bat
or run in CMD:  build.bat
```

### Manual (any OS)
```bash
# Compile
javac \
  --module-path javafx-sdk/lib \
  --add-modules javafx.controls,javafx.graphics \
  -d out \
  src/com/jarvis/*.java

# Copy CSS
cp resources/jarvis.css out/

# Run
java \
  --module-path javafx-sdk/lib \
  --add-modules javafx.controls,javafx.graphics \
  -cp out \
  com.jarvis.Jarvis
```

---

## Features

| Command | Example |
|---|---|
| Set alarm | `set alarm for 7:30 AM` / `set alarm in 2 hours` |
| Cancel alarm | `cancel alarm` / `cancel alarm 7:30` |
| Reminder | `remind me to call John at 3 PM` |
| Timer | `start timer 25 minutes` / `start focus timer 45 minutes` |
| Stopwatch | `start stopwatch` / `stop stopwatch` |
| Notes | `take a note Buy milk` / `read my notes` |
| Open site | `open YouTube` / `open github` |
| Search | `search for JavaFX tutorials` |
| World clock | `time in Tokyo` / `time in London` |
| Settings | `settings` (or ⚙ button) |
| Help | `help` / `?` button |

---

## Optional: Enable Voice Input

`VoiceModule.java` is a stub. To enable real microphone input:

1. Add CMU Sphinx to your classpath:
   - Download: https://sourceforge.net/projects/cmusphinx/
2. Uncomment the recognizer code in `VoiceModule.java`

## Optional: Enable Text-to-Speech

`SpeechModule.java` uses JSAPI (FreeTTS). To enable:

1. Download FreeTTS: https://freetts.sourceforge.net/
2. Add `freetts.jar` and `jsapi.jar` to your classpath during compile and run:
   ```
   --add-modules ... -cp "out:freetts.jar:jsapi.jar" com.jarvis.Jarvis
   ```
   Without these jars the app still works — speech simply prints to the console.
