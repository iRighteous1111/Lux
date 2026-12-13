# Lux Capture Harness (Minecraft 26.3)

Headless verification harness for `runClient`. It runs in a separate `harness` source set and is never packaged into the release JAR.

## Usage

```powershell
.\gradlew.bat --offline runClient *> lab-run.log
```

To run the motion review script instead:

```powershell
.\gradlew.bat --offline -PmotionReview runClient *> lab-run.log
```

Each run creates a fresh flat test world in `lab/` (seed `42`) and writes PNG frames into `lab/frames-<timestamp>/`, which can be validated with `src/harness/check.py` (Python + Pillow).
