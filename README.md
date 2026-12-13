# Lux 0.5.0 • Fabric 26.3

Client-side cosmetic enhancement mod for Minecraft 26.3 (Fabric + Kotlin).

## Features & Controls

Press **Right Shift** in a world to open the Lux ClickGUI (rebindable under **GUI**). Drag the top bar to reposition it.

- **Cosmetics → Held Item Chams**: World-locked green-screen shader overlay (`Nebula`, `Shadowy Cloaked`, `Topo`, `Sample`, `Retrowave Grid`) that stays anchored in 360° world space as you look around. Includes `Opacity`, `Texture Blend`, `Effect Strength`, `Outline`, `Animate Shader`, and independent RGB + swatch pickers for `Primary`, `Background`, and `Outline` colors.
- **Cosmetics → Jump Circle**: Analytical vector SDF shader rings (`Circle`, `Ripple`, `Star`) with crisp resolution-independent edges, configurable `Radius`, `Duration`, `Glow`, `Match Chams` toggle, and RGB + swatch color picker.
- **GUI**: Menu keybind selector, position reset, and 14 GUI theme presets. Saved atomically to `config/lux.json`.

## Project Structure

- `src/main/kotlin/dev/lux/` — Kotlin core, event bus, config/themes, features, and ClickGUI
- `src/main/java/dev/lux/mixin/` — Fabric mixins delegating to the event bus and `HeldChams`
- `src/main/resources/` — `fabric.mod.json`, `lux.mixins.json`, and `assets/lux/shaders/core/` (`held.fsh`, `jump_circle.vsh`, `jump_circle.fsh`)
- `src/harness/` — Automated headless lab capture harness (never bundled in release JAR)
- `src/test/kotlin/dev/lux/Verify.kt` — Config, validation, math, and event bus verification

## Building & Verification

Requires **JDK 25**.

```powershell
.\gradlew.bat --offline build
```

- Release JAR: `build/libs/Lux-0.5.0+26.3.jar`
- Headless lab capture: `.\gradlew.bat --offline runClient`
