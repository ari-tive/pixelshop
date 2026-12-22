# pixelshop

Color grading and high-resolution screenshots for Minecraft Java Edition **26.2** on **Fabric**.

**Alpha.** The editor includes 12 [presets](src/main/resources/assets/pixelshop/presets.json), live world grading and 136 adjustable values. The HUD and editor keep their original colors.

## Install

Use Minecraft Java 26.2 with Java 25, Fabric Loader 0.20.1 and Fabric API 0.161.2+26.2. Place the pixelshop JAR and Fabric API in the instance's `mods` folder. Mod Menu 20.0.5 is optional. Install on the client only.

To build from source, run `./gradlew build` or `.\gradlew.bat build` on Windows with JDK 25. Find the mod in `build/libs`. To use a local Mod Menu JAR, add `-PmenuJar=/path/to/modmenu.jar`.

## Using the editor

1. Join a world and press **Right Shift** to open the editor. Mod Menu opens the same screen from **pixelshop → Configure**.
2. Click the current look at the top left to pick a preset. Start with **Neutral** to build a look from scratch.
3. Adjust light, color, curves or grading wheels while watching the world preview. Changing a value switches the preset name to **Custom**.
4. Hold **Compare** to see the original scene. Choose **Done** to save your settings or **Cancel** to restore the look you opened with.

For a cool, muted look, choose **Cold**. Its starting values are Temperature −24, Tint +3, Saturation 92% and Contrast +6. Raise Saturation to 100% to keep the cooler colors at their original intensity.

Scroll to reveal more controls. Drag a slider or a grading wheel, double-click a slider to reset it, or click its label and use the left and right arrow keys for fine adjustments. Curves use three adjustable points per channel. The Balance controls adjust red, green and blue separately in dark, middle and light tones. The configuration lives in `config/pixelshop.json`.

## Presets

Each preset starts from neutral and changes only the listed settings in its recipe. Switching from Sepia to Grayscale clears the tint and sets Saturation to 0%.

| Look | Presets |
| --- | --- |
| Original | Neutral |
| Monochrome | Grayscale, Silver Print, Sepia |
| Light and weather | Cold, Golden Hour, Dusk, Clear Day |
| Stylized color | Teal & Orange, Faded Film, Forest, Soft Pastel |

## High-resolution screenshots

In a private singleplayer world, choose a resolution along the bottom of the editor, click **Done**, then press **F8**. The photo is saved as a graded PNG in the game's `screenshots` folder without the HUD or held item. **F2** keeps its usual Minecraft behavior. Both pixelshop shortcuts can be changed in Controls.

| Mode | Image size |
| --- | ---: |
| 4K | 3,840 × 2,160 |
| 8K | 7,680 × 4,320 |
| 32K | 30,720 × 17,280 |

The game pauses while pixelshop renders overlapping tiles. Stay still until the progress screen closes. **Esc** cancels the capture. Keep the window size fixed. The camera crops to a centered 16∶9 frame if the game window has a different shape.

32K requires at least 1.66 GB of available disk space and can take several minutes. Time depends on the window size and GPU. Animated textures and screen-space effects can create seams. High-resolution capture is disabled on servers and LAN worlds because they cannot be paused by the client. Live grading still works there.

## Development

Run `./gradlew runClient` for a development instance. Use `./gradlew runClient -Pplaytest` only in a disposable development instance. This creates a world, writes test screenshots and changes the development instance's settings. The playtest entrypoint is excluded from normal builds.
