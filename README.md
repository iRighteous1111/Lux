# Lux 0.5.0 • Fabric 26.3

Client-side cosmetic enhancement mod for Minecraft 26.3 (Fabric + Kotlin).

## Features & Controls

Press **Right Shift** or run **`/lux`** in chat to open the Lux ClickGUI (rebindable under **GUI**). Drag the top bar to reposition it.

- **Cosmetics → Held Item Chams**: Screen-space green-screen shader overlay with smooth damped look/movement parallax and instant item-swing reveal across 12 GLSL shaders (`Nebula`, `Shadowy Cloaked`, `Topo`, `Sample`, `Retrowave Grid`, `Plasma`, `Voronoi`, `Aurora`, `Hexgrid`, `Galaxy`, `Circuit`, `Liquid Marble`). Includes `Opacity`, `Texture Blend`, `Effect Strength`, `Anim Speed`, `Motion Amount`, `Outline`, `Animate Shader`, and RGB + swatch pickers for `Primary`, `Background`, and `Outline`.
- **Cosmetics → Jump Circle**: Analytical vector SDF shader shapes (`Circle`, `Ripple`, `Star`, `Pentagram`, `Hexagon`, `Octagon`, `Diamond`, `Flower`, `Spiral`, `Crosshair`, `Pulse Wave`, `Rune`, plus `Random` per jump) with crisp resolution-independent edges, `Radius`, `Duration`, `Glow`, `Match Chams`, and RGB + swatch color picker.
- **GUI**: Menu keybind selector, position reset, and 14 GUI theme presets. Saved atomically to `config/lux.json`.

## Project Structure

- `src/main/kotlin/dev/lux/` — Kotlin core, event bus, config/themes, features, and ClickGUI
- `src/main/java/dev/lux/mixin/` — Fabric mixins delegating to the event bus and `HeldChams`
- `src/main/resources/` — `fabric.mod.json`, `lux.mixins.json`, and `assets/lux/shaders/core/` (`held.fsh`, `jump_circle.vsh`, `jump_circle.fsh`)
- `src/harness/` — Automated headless lab capture harness (never bundled in release JAR)
- `src/test/kotlin/dev/lux/Verify.kt` — Config, validation, math, shape/shader, and event bus verification

## Building & Verification

Requires **JDK 25**.

```powershell
.\gradlew.bat --offline build
```

- Release JAR: `build/libs/Lux-0.5.0+26.3.jar`
- Headless lab capture: `.\gradlew.bat --offline runClient`
