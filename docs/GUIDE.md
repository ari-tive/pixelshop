# pixelshop user guide

[Overview](../README.md) · [Install](#install) · [Editor](#using-the-editor) · [Professional tools](#professional-workspace) · [Photography](#high-resolution-screenshots)

Color grading and high-resolution screenshots for Minecraft Java Edition on **Fabric**. This guide covers the original 26.2 build. Check [versions and port differences](VERSIONS.md) for other releases.

**Gamma 1.0.0** includes 12 [presets](../src/main/resources/assets/pixelshop/presets.json), live color grading and 160 adjustable values. The HUD hides while editing and returns when you close the editor.

Install one file, `pixelshop-26.2-1.0.0-gamma.jar`. Remove previous Full and Lite JARs from the instance's mods folder. Press **Right Shift → Settings** and select a mode at the top. Click **Done** to save or **Cancel** to revert.

| Mode | Available tools |
| --- | --- |
| Lightweight | Light, Color, Photo filter, Effects, built-in looks and the gallery. Skips editor blur and refreshes the open histogram every two seconds. |
| Normal | All 12 standard adjustment sections. Default for new installations. |
| Professional | Normal tools plus LUTs, masks, custom presets, photo editing, experimental capture sizes and other advanced controls. |

Changing modes keeps the current base grade. Professional effects and capture overrides are inactive outside Professional mode. Normal and Professional retain the optional Low-end mode switch.

Gamma reads `config/pixelshop.json` first, including the old Professional toggle. If only `config/pixelshop-lite.json` exists, Gamma opens it in Lightweight mode. **Done** writes the unified `pixelshop.json` and leaves the Lite file untouched.

**Screenshot flicker** and **Screenshot details** start enabled in all modes. F2 and F8 flash the screen after a successful save. **Details appear only on photos**, never on the live HUD. The original PNG stays clean. A matching `.pixelshop.json` stores the enabled fields so you can switch **Details on/off** in Screenshots without duplicating a large image. The default setting controls gallery visibility. Disable individual fields under **Settings → Details and position** before capture to exclude them from the file. Coordinates are included by default. Only share the clean PNG if the location is private. **Export** creates a second PNG with the current theme and visible fields baked in.

![Choose Lightweight, Normal or Professional](images/modes.png)

### Professional workspace

![Saved looks, active grade and library actions](images/presets.png)

Open **Settings** on the bottom bar. Select **Professional** at the top of the right inspector. Professional tools appear alongside the original tools in **Adjustments** on the left. Scroll that list to reach additional tools. The histogram stays above the controls on the right. Scroll those controls or use the arrows. The toolbar, preview and adjustments stay in place. Click a setting's value to type, press Enter to apply or Escape to go back. Click Done to save. Right-click an adjustment to pin it. Search and pins lets you find any of the 160 adjustments.

- **Grading and masks** includes auto exposure, neutral balance, scene sampling, filter intensity, RGB distance and luminance masks, clipping warnings and split preview. The picker reports RGB, hex and HSL and sets the mask target. Increase the radius to enable the mask.
- **Cinematic effects** includes bloom, color fringing, scratches, dust, halation, lens distortion, sharpening, depth blur, dithering, duotone and letterboxing. Depth depends on the renderer. F8 omits split preview, clipping warnings and lens distortion to keep tile edges aligned.
- **Adjustments → Custom presets → Library** lets you **Save current** under a new name or **Import** a `.look.json` file or a previous `pixelshop.json` (up to 1 MB). Imports bring in grading, effects and the LUT reference, leaving your interface, shortcuts and screenshot folder alone. Select a row, then choose **Load**, **Rename** or **Duplicate**. File changes take effect immediately. **Open folder** shows the files in `config/pixelshop/` for sharing. Use the **Shortcuts** tab to assign a look to each of four slots, then bind the keys in Minecraft Controls.
- **LUTs** — Place standard 0–1 domain RGB `.cube` LUTs with 2–64 samples per axis there too. Choose **Adjustments → LUTs** and turn on **Apply LUT**. Amber, Glacier and Faded film work immediately. Choosing a look switches it on. Scroll to **Open .cube folder** and **Refresh imported LUTs** for local files.
- **Intelligent profiles** matches the current server or world, biome, weather, day or night, then dimension in that order. Enter a preset name on a matching row. Clear it to remove the rule. The transition interpolates numeric settings.
- **Photography** adds composition guides, a timer, burst count and output dimensions. Width zero uses the toolbar resolution. Custom height requires Custom aspect. A five-second minimum applies above 3840 × 2160.
- **Workspace** controls UI scale, the FPS and renderer indicator and adaptive quality. Adaptive mode skips bloom, halation and depth blur under 30 FPS during play. Low-end mode skips these effects plus editor frost and flicker. The histogram remains available and samples every two seconds while expanded. Bind Toggle grade bypass in Controls for instant comparison.

### Editing and export

- Open **Screenshots → Edit** in Professional mode. Use the same color tools and hold Compare to see the original grade. Photo tools provides rotation, mirror, symmetric crop, resize, a favorite flag, album assignment and optional image clipboard copy. The gallery's upper-left button cycles through All, Favorites and named albums. Choose **Save copy** or confirm overwrite twice. Click Done in the main editor to persist album and favorite changes.
- The photo editor accepts PNGs up to 9 megapixels and 8192 pixels on either axis. Gallery previews use subsampling. The separate Details export supports larger pixelshop tiled PNGs by reading scanlines. Edited copies use PNG. Clipboard transfer requires desktop Java clipboard access.
- Photography can keep an ungraded F8 original, add text or a PNG logo from `config/pixelshop/`, and remove a color using the mask RGB and radius. Processed exports up to 34 megapixels are saved alongside the clean graded PNG. JPEG and WebP support adjustable quality. WebP requires FFmpeg on the system path. Transparency uses PNG or WebP. Above the processing limit the original PNG is retained. The gallery lists PNGs.
- Workspace adds panel opacity, accent hue, scale and an optional cached 32-point lookup for complex non-spatial grades. A lookup interpolates colors, so small differences are possible. Captures use the regular shader. Drag the inspector's top grip to move it or its left edge to resize. Click Adjustments to collapse the list. History keeps up to 80 grading checkpoints. The split preview handle appears when Split preview is above zero. Pro preset thumbnails sample the scene while the preset menu is open.

## Install

Use Minecraft Java 26.2 with Java 25, Fabric Loader 0.20.1 and Fabric API 0.161.2+26.2. Place one locally built pixelshop JAR and Fabric API in the instance's `mods` folder. Replace any older pixelshop JAR. Mod Menu 20.0.5 is optional. Install on the client only.

To build from source, run `./gradlew build` or `.\gradlew.bat build` on Windows with JDK 25. Find the mod in `build/libs`. To use a local Mod Menu JAR, add `-PmenuJar=/path/to/modmenu.jar`.

## Using the editor

1. Join a world and press **Right Shift** to open the editor. Mod Menu opens the same screen from **pixelshop → Configure**.
2. Click the current look at the top left to pick a preset. Start with **Neutral** to build a look from scratch.
3. Pick a tool on the left and adjust its settings on the right. Changing a grading value switches the preset name to **Custom**.
4. Hold **Compare** to see the original scene. Choose **Done** to save your settings or **Cancel** to restore the look you opened with.

For a cool, muted look, choose **Cold**. Its starting values are Temperature −24, Tint +3, Saturation 92% and Contrast +6. Raise Saturation to 100% to keep the cooler colors at their original intensity.

Scroll to reveal more controls. Drag a slider or a grading wheel, double-click a slider to reset it, or click its label and use the left and right arrow keys for fine adjustments. The curved arrow beside a tool's heading resets that section. **Reset** in the top bar restores the entire grade to Neutral.

### Include GUI

Check **Include GUI** in the top bar and choose **Done** to apply the grade to the entire game frame, including the hotbar, boss bars, chat and custom Minecraft screens. The pixelshop editor, picker, gallery and capture interface retain their own colors. Uncheck it to grade only the world. The default is off, including when upgrading from alpha. Switching presets keeps your choice.

HUDs drawn into Minecraft's main frame before presentation are included. Overlays drawn later or in a separate window are outside the filter. Lunar Client and Feather Client have not been verified. High-resolution F8 photos still exclude the HUD.

### Appearance

Open **Appearance** in the upper right to preview a theme. Choose **Glass** for cool translucent panels, **Iris** for violet, **Pearl** for a light workspace or **Graphite** for opaque charcoal panels without the blur pass. The center stays sharp. Changing the theme, histogram visibility or photo size keeps your grade and preset name intact. **Done** saves the changes in `config/pixelshop.json`. **Cancel** restores the previous settings.

The editor is built into pixelshop. No extra UI library is required.

### Editing tips

![Color grading wheels for shadows, midtones, highlights and global color](images/wheels.png)

*An earlier editor build showing the color wheels. Gamma adds Settings to the bottom bar.*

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

![Embedded gallery preview of a 64K capture](images/snow.png)

In singleplayer or multiplayer, choose a resolution along the bottom of the editor, click **Done**, then press **F8**. The photo is saved as a graded PNG without the HUD or held item. Use **Open file** or **Open folder** in the local chat message after saving. **F2** takes a normal Minecraft screenshot. Both pixelshop shortcuts can be changed in Controls.

In any mode, open **Right Shift → Settings → Screenshot folder → Choose folder**. Select an existing writable folder, then click **Done**. Standard F2 screenshots, F8 photos, their metadata and the gallery use that exact directory. Choose a dedicated folder because the gallery lists all PNGs there. Switching folders leaves existing files in place. **Restore Minecraft default** returns to the instance's `screenshots` folder.

| Mode | Image size |
| --- | ---: |
| 4K | 3,840 × 2,160 |
| 8K | 7,680 × 4,320 |
| 32K | 30,720 × 17,280 |
| 64K (experimental, Professional) | 61,440 × 34,560 |
| 128K (experimental, Professional) | 122,880 × 69,120 |

With **Professional mode** on, open **Adjustments → Photography → Extreme sizes**. Choose one size and click **Done**. F8 shows an estimated duration, available storage and uncompressed size before you start the countdown. Click the experimental size on the bottom bar to restore the regular sizes.

Extreme captures produce a single 16∶9 PNG per shot, with an optional ungraded copy. They bypass burst, custom dimensions and output conversion including watermarks. Allow plenty of time and disk space. Raw RGB alone is about 6.4 GB at 64K and 25.5 GB at 128K. The actual PNG size varies. The gallery uses an embedded 1,280 × 720 preview. Many image viewers cannot open these files, and full-resolution editing is unavailable.

8K and 32K start with a five-second warning and an estimated duration. Press the photo key again during the countdown to cancel. 4K starts immediately. Movement controls lock while pixelshop renders overlapping tiles. A slightly blurred still of the scene stays visible. **Esc** cancels the capture. Keep the window size fixed. The camera crops to a centered 16∶9 frame if the game window has a different shape.

32K can take several minutes. PNG size depends on the scene. The writer checks the destination drive before starting and every 4 MiB of compressed output, stopping if available space falls below 128 MiB. Allow extra space for bursts and ungraded copies. Time depends on window size and GPU. Animated textures and screen-space effects can create seams.

**On servers and LAN worlds**, choose a safe place and stand still. Only your input is locked. The server keeps running, so you can take damage and moving subjects can appear in multiple tiles. The capture cancels if you take damage or your character moves more than 0.1 blocks. Private singleplayer pauses during capture.

## Screenshot gallery

Press **Right Shift → Screenshots** to browse PNGs from the selected folder, including regular F2 screenshots. You can also reach the gallery through **Mod Menu → pixelshop → Configure → Screenshots**.

- Select a file or use the left and right arrows. **View** opens a larger preview. Click it or press **Esc** to return.
- **Rename** changes the file name. Enter a name and press **Save**. Existing files cannot be overwritten.
- **Delete** asks for confirmation and permanently removes the selected PNG. Choose **Cancel** or press **Esc** to keep it.
- **Refresh** picks up changes from outside the game. **Back** returns to the editor with your draft settings intact.

Previews load in the background at up to 1920 × 1080. The original photo retains its full resolution.

## Development checks

Run `./gradlew runClient` for a development instance. Use `./gradlew runClient -Pplaytest` only in a disposable development instance. World-based tests reuse one save marked with `.pixelshop-playtest` in `run/saves/`. The runner creates a dedicated world if no marked save exists. Tests write screenshots and change the development instance's settings. Successful `-Pstorage` and `-Pextreme` runs remove their temporary F2 and F8 photos and metadata. The default test covers the 8K countdown, cancelling 32K, an unpaused 4K shot and gallery navigation. Add `-PlargePhotos` to finish the 32K shot instead of cancelling. Use `-Pplaytest -Ppanels` for Beta config migration, mode switching and Lightweight presets. Use `-Pplaytest -Pfeatures` for the professional workspace, screenshot themes, F8 outputs and gallery edit checks. The playtest entrypoint is excluded from normal builds.

Add `-Pstudio` to exercise theme switching, color controls and preset selection. Add `-Pstudio -Pfull` to follow that with the default playtest.

Use `-Pplaytest -Paudit` to compare GPU output for individual controls, exercise the gallery and check settings in-game. Look for AUDIT results and completion markers in the client log.

### Beta 5 checks

In a disposable development instance, use `-Pplaytest -Plibrary` with `runClient` to exercise custom presets, shortcuts and cancelling 128K. Use `-Pplaytest -Pextreme` for a full 64K capture. The standalone `ExtremeAudit` exercises the 128K writer and preview reader using a generated pattern.

On the test machine, a 64K singleplayer capture took about nine minutes and produced a 172 MB PNG. The gallery reader verified the dimensions and loaded its embedded preview. The 128K test verified the preview and decompressed all 69,120 scanlines of a synthetic PNG. A full in-world 128K capture remains unverified.

### Beta 4 storage test

Run `./gradlew runClient -Pplaytest -Pstorage` in a disposable development instance to exercise folder persistence, F2, a full 32K F8 capture and the gallery reader. The test sets a temporary folder programmatically. On the test machine, the 30,720 × 17,280 PNG finished with 1.52 GB initially free and occupied 23 MB. Compression varies by scene.

### Beta 3 test coverage

The Fabric 26.2 development client ran on Intel UHD Graphics. Full passed 197 GPU image comparisons and Lite passed 42. Each test compares pixels before and after changing a setting on a generated chart. Dependent controls have their prerequisite enabled. Neutral must preserve the input. The other cases must change it. These checks catch inactive controls but do not measure artistic accuracy or frame rate.

| Test | Result |
| --- | --- |
| Full rendering | All 160 base controls, 12 presets, three bundled LUTs, one imported cube and 21 professional effects or controls passed. Depth blur and focus need a depth-bearing scene for visual evaluation. |
| Lite rendering | All 30 exposed controls and 12 presets passed. |
| Interface | All 21 Full sections opened. Both editions expanded and populated the low-end histogram. Include GUI applied to the game HUD and a custom screen while editor controls kept their colors. |
| Files and capture | Both editions saved 4K and 8K PNGs, preserved input restoration, tested all four themes and corners, renamed and deleted test images and processed a synthetic 35 MP streaming export. |
| Full-only checks | Preset files, singleplayer profile transitions, sampling, pins, search, numeric entry, crop, rotation, mirroring, resize, timer, burst, ungraded copies, transparency, PNG, JPEG and WebP passed on this machine. |

Beta 3 blocked the 32K capture on disk space. The Beta 4 storage test above covers the replacement check. Multiplayer, third-party HUDs, desktop clipboard transfer and some shortcut, album and overwrite workflows remain unverified.

Use `-Pplaytest -Ppanels` to click through the combined Adjustments list, scroll, move and resize the inspector, and switch back to Normal mode. Use `-Pplaytest -PguiChecks` to compare HUD and custom screen captures with Include GUI off and on.
