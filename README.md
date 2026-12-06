# Slint Display

Minecraft 1.21.1 / NeoForge 21.1.268 / Java 21.

## Display groups MVP
- Place panels in a rectangle, all facing the same direction.
- Right-click the top-left panel with an empty main hand. Select a PNG and dimensions (1–16 panels per side), then Done.
- Click any configured panel to edit its existing group. Set 1 × 1 to dismantle a group; breaking a panel clears loaded group members.
- All tiles render their own UV region of the shared texture, using full-bright text rendering. No custom shader yet; fog and filtering can still affect appearance.
- Group settings are persisted and synced from the server. Images must exist on each client, e.g. via a shared resource pack. PNG network transfer is not implemented.
- Old prototype blocks may need to be broken and replaced if they lack block entities.

## Export Slint
```powershell
.\tools\export-display.ps1
.\tools\export-display.ps1 -Source .\displays\navigation.slint
.\gradlew.bat clean build
.\gradlew.bat runClient
```

The selection list discovers PNG files in `assets/slint_display/textures/displays/` in mod resources or enabled resource packs. Reload resource packs with F3+T and reopen settings. Match the image aspect ratio to the panel rectangle. The current version stretches to fit. Automatic Slint compilation inside the game and cross-client image transfer are not implemented. Use /give @s slint_display:display to get a panel.
