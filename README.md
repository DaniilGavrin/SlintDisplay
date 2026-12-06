# Slint Display

Minecraft 1.21.1 / NeoForge 21.1.268 / Java 21.

Place panels in a rectangle, all facing the same direction. Right-click the top-left panel with an empty hand, select an image and dimensions (1–16), then Done. Use images with matching aspect ratio; the panel stretches to fit.

## Automatic server-side export

Install slint-viewer on the server (for singleplayer, on your own computer). The executable must be on PATH or set the JVM property -Dslint.display.viewer=/absolute/path/to/slint-viewer.

Put trusted administrator-authored Slint files in the server game directory:
```
slint-displays/source/agriculture/navigation.slint
slint-displays/cache/
```
In Gradle runClient the game directory is normally run/. Sources are scanned on a separate worker every two seconds after the previous scan completes, independently of server ticks; changes to local dependencies invalidate the cache. Export is performed on a worker thread. Logs and cached PNGs are in cache/. Failed exports retain the previous image when available. Up to 64 sources, 2048 pixels per side, 900000 bytes per PNG. No arbitrary client source uploads or remote code execution. The viewer must be able to run on the host (a headless host may need Xvfb or other backend configuration).

Clients receive a catalog and request PNGs as needed. Textures are shared by ID and hash and released on disconnect. The custom shader samples the image without lighting or fog; transparent pixels are discarded or composited against black. Shader packs and final framebuffer processing may still alter colors.

## Display browser
The settings screen has a searchable, expandable folder tree, live Slint and static PNG groups, a proportional preview, panel dimensions and quick size presets. Source subdirectories are discovered recursively and mirrored in cache/. Names may use uppercase or lowercase ASCII letters, digits, underscores or hyphens, with slash-separated folders. Resource IDs and cache names are normalized to lowercase; source files are never renamed. Case-only collisions are rejected rather than overwritten. New or changed source errors are reported in chat to operators (permission level 2+) and the singleplayer owner, with file and reason; unchanged errors are not repeated. Active errors are also shown on login. Full details are logged; at most eight errors per notification are shown in chat. Existing flat source paths are unchanged. Static PNGs with a matching live source are hidden in the browser because existing displays already prefer the live asset. Refresh requests an immediate server scan (rate-limited), and the server logs discovered and rejected source paths. The Open source folder action is available only in singleplayer; on multiplayer place sources on the server.

## Development
```powershell
.\tools\export-display.ps1
.\tools\export-display.ps1 -Source .\displays\navigation.slint
.\gradlew.bat clean build
.\gradlew.bat runClient
```
The legacy resource-pack PNG selection is retained. The generated source directory is separate from the sample displays/ directory. This implementation requires client and server to run the same network protocol version.
