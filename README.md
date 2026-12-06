# Slint Display

Minecraft 1.21.1 / NeoForge 21.1.268 / Java 21.

## First rendering prototype

A placeable directional display block with a resource texture and maximum model-face light values. This is a preliminary model-based rendering test, not yet a custom unlit shader. It does not execute Slint in the game.

Export the sample with a locally installed slint-viewer:

```powershell
.\tools\export-display.ps1
.\gradlew.bat build
```

The generated PNG becomes the display texture. Place the block from the Slint Display creative tab or use /give @s slint_display:display. Compare colors in daylight and darkness. The display is currently fixed at one block and uses a shared texture; per-block selection, dynamic reload, GUI and multiplayer texture synchronization are not implemented yet.
