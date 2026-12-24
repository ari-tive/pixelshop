# <img src="src/main/resources/assets/pixelshop/icon.png" width="36" alt=""> pixelshop

Live color grading and high-resolution photography for Minecraft Java on Fabric. Choose a look, fine-tune the colors while you play, and save a HUD-free photo without leaving the game.

![Custom presets open in the pixelshop editor](docs/images/presets.png)

[User guide](docs/GUIDE.md) · [Capture sizes and limits](docs/GUIDE.md#high-resolution-screenshots) · [Preset recipes](src/main/resources/assets/pixelshop/presets.json) · [Modrinth description](MODRINTH.md)

## Get started

**Gamma 1.0.0 · Fabric · Client only**

1. [Choose your Minecraft build](docs/VERSIONS.md). The original target is 26.2. Experimental ports cover stable releases from 1.19 through 26.4.1. Install [Fabric Loader](https://fabricmc.net/use/installer/) 0.20.1 or later and [Fabric API](https://modrinth.com/mod/fabric-api) for your release.
2. Put one matching pixelshop JAR and Fabric API in the instance's `mods` folder. Remove older pixelshop and Lite JARs. [Mod Menu](https://modrinth.com/mod/modmenu) integration is optional on 26.x.
3. Join a world and press **Right Shift**. Open the preset menu and choose **Cold**. In **Color**, raise Saturation from 92% to 100%. The preset becomes **Custom**.
4. Hold **Compare** to see the original. Choose **Done** to keep your changes or **Cancel** to revert.

## Pick a workspace

Open **Right Shift → Settings**. One installation includes all three modes.

| Mode | Good for |
| --- | --- |
| Lightweight | Four adjustment sections, reduced editor effects and slower histogram updates |
| Normal | All 12 standard sections, including tone curves, color wheels and a color mixer |
| Professional | Masks, LUTs, saved looks, automatic profiles, photography tools and editing saved PNGs |

![The three modes in Settings, with Lightweight selected](docs/images/modes.png)

## Take a photo

| Control | Action |
| --- | --- |
| **F2** | Take a standard Minecraft screenshot |
| **F8** | Capture the selected photo size without the HUD or held item |
| **Esc** | Cancel a capture in progress |
| **Right Shift → Screenshots** | Review, rename, export or delete photos |

Start with **4K**. Choose **8K** or **32K** for more detail. Professional mode also offers experimental **64K** and **128K** captures. Large photos can take minutes, and some viewers cannot open them. On multiplayer servers, the world keeps moving during capture.

![A snowy forest seen through the gallery preview of a 64K capture](docs/images/snow.png)

*Gallery preview from a 61,440 × 34,560 singleplayer capture.*

**Sharing photos** — Coordinates are enabled by default. Share the clean PNG to keep the details private. To exclude coordinates from future metadata, turn them off under **Settings → Details and position**.

## Build from source

Use JDK 25 and run `./gradlew build` (Windows: `.\gradlew.bat build`) for 26.2. The JAR appears in `build/libs/`. See [building the ports](docs/VERSIONS.md#build-all-targets) and the [development checks](docs/GUIDE.md#development-checks).

## License

Copyright © 2026 aritive. pixelshop is licensed under the [GNU Lesser General Public License version 3 only](LICENSE) (`LGPL-3.0-only`), which incorporates the [GNU GPL version 3](COPYING).
