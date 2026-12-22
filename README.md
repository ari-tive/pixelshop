# pixelshop

Color grading and high-resolution screenshots for Minecraft Java Edition **26.2** on **Fabric**.

**Version 1 · Beta 2 development** includes 12 [presets](src/main/resources/assets/pixelshop/presets.json), live color grading and 160 adjustable values. The HUD hides while editing and returns when you close the editor.

Builds include two alternatives with the same mod ID. Install only one. **pixelshop Lite** exposes Light, Color, Photo filter and Effects, built-in looks and the gallery. It skips editor blur and histogram sampling and uses `pixelshop-lite.json`. Full starts in Normal mode. Open **Settings → Professional mode** to reveal advanced controls. Use Back and Done to save.

**Screenshot flicker** and **Screenshot details** start enabled in both editions. F2 and F8 show a brief white edge flash and a themed receipt after saving. Under **Settings → Details and position**, choose a corner, display time and individual fields. Coordinates are visible by default. Disable them before streaming. Optional F8 metadata uses the same field selection and saves a separate JSON next to the image.

## Install

Use Minecraft Java 26.2 with Java 25, Fabric Loader 0.20.1 and Fabric API 0.161.2+26.2. Place the [pixelshop JAR](https://github.com/ari-tive/pixelshop/releases/tag/v1.0.0-beta.1) and Fabric API in the instance's `mods` folder. Replace any older pixelshop JAR. Mod Menu 20.0.5 is optional. Install on the client only.

To build from source, run `./gradlew build` or `.\gradlew.bat build` on Windows with JDK 25. Find the mod in `build/libs`. To use a local Mod Menu JAR, add `-PmenuJar=/path/to/modmenu.jar`.

## Using the editor

1. Join a world and press **Right Shift** to open the editor. Mod Menu opens the same screen from **pixelshop → Configure**.
2. Click the current look at the top left to pick a preset. Start with **Neutral** to build a look from scratch.
3. Pick a tool on the left and adjust its settings on the right. Changing a grading value switches the preset name to **Custom**.
4. Hold **Compare** to see the original scene. Choose **Done** to save your settings or **Cancel** to restore the look you opened with.

For a cool, muted look, choose **Cold**. Its starting values are Temperature −24, Tint +3, Saturation 92% and Contrast +6. Raise Saturation to 100% to keep the cooler colors at their original intensity.

Scroll to reveal more controls. Drag a slider or a grading wheel, double-click a slider to reset it, or click its label and use the left and right arrow keys for fine adjustments. The curved arrow beside a tool's heading resets that section. **Reset** in the top bar restores the entire grade to Neutral.

### Include GUI

Check **Include GUI** in the top bar and choose **Done** to apply the grade to the entire game frame, including the hotbar, boss bars, chat, custom screens and the editor. Uncheck it to grade only the world. The default is off, including when upgrading from alpha. Switching presets keeps your choice.

HUDs drawn into Minecraft's main frame before presentation are included. Overlays drawn later or in a separate window are outside the filter. Lunar Client and Feather Client have not been verified. High-resolution F8 photos still exclude the HUD.

### Appearance

Open **Appearance** in the upper right to preview a theme. Choose **Glass** for cool translucent panels, **Iris** for violet, **Pearl** for a light workspace or **Graphite** for opaque charcoal panels without the blur pass. The center stays sharp. Changing the theme, histogram visibility or photo size keeps your grade and preset name intact. **Done** saves the changes in `config/pixelshop.json`. **Cancel** restores the previous settings.

The editor is built into pixelshop. No extra UI library is required.

### Editing tips

| Goal | Controls |
| --- | --- |
| Check brightness and clipping | Click **Histogram** to collapse or expand the RGB graph. The left edge represents shadows and the right edge represents highlights. Collapse it to avoid extra GPU readbacks. |
| Tint shadows and highlights separately | Open **Color grading**. Drag around a wheel for hue and outward for saturation. Scroll down for luminance, blending and balance. |
| Adjust contrast | In **Tone curve**, select RGB or an individual channel. Drag one of the three points vertically or scroll down to use sliders. |
| Change one color | Open **Color mixer**. Use the eight color bands or adjust Point Hue and Point Range, then change Point Shift or Point Chroma. |
| Make a custom monochrome look | Set **Gradient map → Mono Mix** to 100 and adjust each color's gray value. |
| Map brightness to two colors | Under **Gradient map**, choose Start and End RGB values and raise Gradient Mix. |
| Add a film finish | Try **Effects → Grain**, Grain Size and a negative Vignette. Adjust Midpoint and Feather to change the edge falloff. |

## Presets

Each preset starts from neutral and changes only the listed settings in its recipe. Switching from Sepia to Grayscale clears the tint and sets Saturation to 0%.

| Look | Presets |
| --- | --- |
| Original | Neutral |
| Monochrome | Grayscale, Silver Print, Sepia |
| Light and weather | Cold, Golden Hour, Dusk, Clear Day |
| Stylized color | Teal & Orange, Faded Film, Forest, Soft Pastel |

## High-resolution screenshots

In singleplayer or multiplayer, choose a resolution along the bottom of the editor, click **Done**, then press **F8**. The photo is saved as a graded PNG in the game's `screenshots` folder without the HUD or held item. Use **Open file** or **Open folder** in the local chat message after saving. **F2** keeps its usual Minecraft behavior. Both pixelshop shortcuts can be changed in Controls.

| Mode | Image size |
| --- | ---: |
| 4K | 3,840 × 2,160 |
| 8K | 7,680 × 4,320 |
| 32K | 30,720 × 17,280 |

8K and 32K start with a five-second warning and an estimated duration. Press the photo key again during the countdown to cancel. 4K starts immediately. Movement controls lock while pixelshop renders overlapping tiles. A slightly blurred still of the scene stays visible. **Esc** cancels the capture. Keep the window size fixed. The camera crops to a centered 16∶9 frame if the game window has a different shape.

32K requires at least 1.66 GB of available disk space and can take several minutes. Time depends on the window size and GPU. Animated textures and screen-space effects can create seams.

**On servers and LAN worlds**, choose a safe place and stand still. Only your input is locked. The server keeps running, so you can take damage and moving subjects can appear in multiple tiles. The capture cancels if you take damage or your character moves more than 0.1 blocks. Private singleplayer pauses during capture.

## Screenshot gallery

Press **Right Shift → Screenshots** to browse PNGs from the current instance's `screenshots` folder, including regular F2 screenshots. You can also reach the gallery through **Mod Menu → pixelshop → Configure → Screenshots**.

- Select a file or use the left and right arrows. **View** opens a larger preview. Click it or press **Esc** to return.
- **Rename** changes the file name. Enter a name and press **Save**. Existing files cannot be overwritten.
- **Delete** asks for confirmation and permanently removes the selected PNG. Choose **Cancel** or press **Esc** to keep it.
- **Refresh** picks up changes from outside the game. **Back** returns to the editor with your draft settings intact.

Previews load in the background at up to 1920 × 1080. The original photo retains its full resolution.

## Development

Run `./gradlew runClient` for a development instance. Use `./gradlew runClient -Pplaytest` only in a disposable development instance. This creates a world, writes test screenshots and changes the development instance's settings. The default test covers the 8K countdown, cancelling 32K, an unpaused 4K shot and gallery navigation. Add `-PlargePhotos` to finish the 32K shot instead of cancelling. The playtest entrypoint is excluded from normal builds.

Add `-Pstudio` to exercise theme switching, color controls and preset selection. Add `-Pstudio -Pfull` to follow that with the default playtest.

Use `-Pplaytest -PguiChecks` to compare HUD and custom screen captures with Include GUI off and on.
