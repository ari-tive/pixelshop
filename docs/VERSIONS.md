# Choosing a pixelshop build

Use **one** Gamma 1.0.0 JAR for your exact Minecraft Java release. The version in the filename is the first compatible release in its group. Do not install multiple pixelshop JARs together. The mod is client-side. Each group uses the same settings file, presets and workspace modes.

| Minecraft releases | File in `build/libs` | Java |
| --- | --- | --- |
| 1.19, 1.19.1, 1.19.2 | `pixelshop-1.19-1.0.0-gamma.jar` | 17 |
| 1.19.3, 1.19.4 | `pixelshop-1.19.3-1.0.0-gamma.jar` | 17 |
| 1.20, 1.20.1 | `pixelshop-1.20-1.0.0-gamma.jar` | 17 |
| 1.20.2 through 1.20.6 and 1.21 through 1.21.4 | `pixelshop-1.20.2-1.0.0-gamma.jar` | 17 through 1.20.4, then 21 |
| 1.21.5 through 1.21.8 | `pixelshop-1.21.5-1.0.0-gamma.jar` | 21 |
| 1.21.9 through 1.21.11 | `pixelshop-1.21.9-1.0.0-gamma.jar` | 21 |
| 26.1 | `pixelshop-26.1-1.0.0-gamma.jar` | 25 |
| 26.1.1 | `pixelshop-26.1.1-1.0.0-gamma.jar` | 25 |
| 26.1.2 | `pixelshop-26.1.2-1.0.0-gamma.jar` | 25 |
| 26.2 | `pixelshop-26.2-1.0.0-gamma.jar` | 25 |
| 26.3 | `pixelshop-26.3-1.0.0-gamma.jar` | 25 |
| 26.4 | `pixelshop-26.4-1.0.0-gamma.jar` | 25 |
| 26.4.1 | `pixelshop-26.4.1-1.0.0-gamma.jar` | 25 |

## Install

1. Choose your Minecraft version in [Fabric Installer](https://fabricmc.net/use/installer/). Use Fabric Loader 0.20.1 or newer.
2. Get [Fabric API](https://modrinth.com/mod/fabric-api/versions) for the same Minecraft version. For 26.1, 26.1.1 and 26.1.2 the builds target 0.145.1, 0.145.4 and 0.155.5 respectively. For 26.2, 26.3, 26.4 and 26.4.1 use 0.161.2, 0.170.0, 0.169.4 and 0.170.1 respectively or a newer compatible release.
3. Put both JARs into the instance's `mods` folder. Use **Right Shift** in a world to [open the editor](GUIDE.md#using-the-editor).

## Port status

26.2 is the original development target. The other builds are experimental. The 1.x builds use OpenGL 3.3 and Fabric's intermediary names, including a separate screen and input adapter. Open them with Right Shift. Mod Menu integration is only included on 26.x. The 26.3 and 26.4 builds use RenderPearl and desktop file dialogs. File selection needs a graphical desktop.

The 1.x groups were compiled against the first release in each row. The verification script checked intermediary names and descriptors across all 24 releases in those groups.

During porting, offline launch tests on 1.19, 1.21.11, 26.1.2, 26.3 and 26.4 enabled grading on the title screen, opened the editor and checked for the Lightweight control in Settings. These tests used Java 25. The other ports have build checks only. In-world capture, multiplayer and third-party renderers still need testing on the ports. Try a 4K shot and verify it in the gallery before relying on a port for important photos.

## Build all targets

Use JDK 25 for compilation, Python 3.10 or later and the Gradle wrapper. Run these commands from the repository root. On Windows use `.\gradlew.bat` in place of `./gradlew`.

```sh
./gradlew build portClasspath
python ports/build.py
python ports/build.py 1.19 1.19.3 1.20 1.20.2 1.21.5 1.21.9
python ports/verify.py
```

The Gradle build produces 26.2. The first Python command builds the other 26.x targets. Pass a single version from the filenames above to build just one port. Downloads go to `build/ports/cache` by default. Set `PIXELSHOP_CACHE` to use another directory. Only distribute the pixelshop JARs in `build/libs`. Minecraft game files and build dependencies are local inputs.
