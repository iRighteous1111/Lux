# Lux 0.5.0 • Fabric 26.3

Client-side cosmetic and visual enhancement mod for Minecraft 26.3 (Fabric + Kotlin).

## Features & Controls

Press **Right Shift** in a world to open the Lux ClickGUI (rebindable under **Keybinds**). Drag the top bar to reposition it. **Escape** closes active popups first, then the panel.

- **Themes**: 14 coordinated presets applying item tint, chams shader, opacity, effect alpha, backdrop, blade size, sword motion, speed, angle, offset, and jump circle shape/glow.
- **Cosmetics → Held Item Chams**: Procedural shaders (`Nebula`, `Shadowy Cloaked`, `Topo`, `Sample`, `Retrowave Grid`), item opacity, effect alpha, outline toggle, shader animation toggle, RGB sliders, and 14 color swatches.
- **Cosmetics → Jump & Sword**:
  - **Jump Circle**: `Circle`, `Ripple`, or `Star` with configurable color/item-match, radius, duration, and glow.
  - **Sword**: `Sweep`, `Twirl`, or `Arc` motion with `Swing` / `Use` / `Both` triggers, `On` / `Off` / `Vanilla` animation mode, angle, offset, speed, and blade size.
- **ClickGUI**: UI scale, corner radius, animated backdrop (`None`, `Raindrops`, `Orbit`, `Cellular Glass`), backdrop opacity, animation speed, font face, style, font size, and text shadow.
- **Configs**: Up to 6 profile slots with clipboard JSON export/import. Saved atomically to `config/lux.json`.

## Project Structure

- `src/main/kotlin/dev/lux/` — Kotlin core, event bus, config/themes, features, and modular ClickGUI
- `src/main/java/dev/lux/mixin/` — Fabric mixins delegating to the event bus and `HeldChams`
- `src/main/resources/` — `fabric.mod.json`, `lux.mixins.json`, and `assets/lux/shaders/core/held.fsh`
- `src/harness/` — Automated headless lab capture harness (never bundled in release JAR)
- `src/test/kotlin/dev/lux/Verify.kt` — Profile, migration, animation, and event bus verification

## Building & Verification

Requires **JDK 25**.

```powershell
.\gradlew.bat --offline build
```

- Release JAR: `build/libs/Lux-0.5.0+26.3.jar`
- Headless lab capture: `.\gradlew.bat --offline runClient`
- Motion review capture: `.\gradlew.bat --offline -PmotionReview runClient`
