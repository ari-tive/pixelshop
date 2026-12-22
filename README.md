# pixelshop

Color grading and high-resolution screenshots for Minecraft Java Edition **26.2** on **Fabric**.

**In development.** This repository contains the first 12 [preset definitions](src/main/resources/assets/pixelshop/presets.json). There is no playable build yet. The editor, shortcuts and screenshot modes below are planned for the client mod.

## Using the editor

1. Join a world and press **Right Shift** to open the editor. Mod Menu will open the same screen from **pixelshop → Configure**.
2. Pick a preset to see its settings on the sliders. Start with **Neutral** to build a look from scratch.
3. Adjust light, color, curves or grading wheels while watching the world preview. Changing a value switches the preset name to **Custom**.
4. Hold **Compare** to see the original scene. Choose **Done** to save your settings or **Cancel** to restore the look you opened with.

For a cool, muted look, choose **Cold**. Its starting values are Temperature −24, Tint +3, Saturation 92% and Contrast +6. Raise Saturation to 100% to keep the cooler colors at their original intensity.

## Presets

Each preset starts from neutral and changes only the listed settings in its recipe. Switching from Sepia to Grayscale clears the tint and sets Saturation to 0%.

| Look | Presets |
| --- | --- |
| Original | Neutral |
| Monochrome | Grayscale, Silver Print, Sepia |
| Light and weather | Cold, Golden Hour, Dusk, Clear Day |
| Stylized color | Teal & Orange, Faded Film, Forest, Soft Pastel |

## Taking screenshots

Choose a resolution in **Capture**, save the grade and press **F8**. The planned output is a PNG in the game's `screenshots` folder with the current grade applied. **F2** keeps its usual Minecraft behavior.

| Mode | Image size |
| --- | ---: |
| 4K | 3,840 × 2,160 |
| 8K | 7,680 × 4,320 |
| 32K | 30,720 × 17,280 |

For longer captures, wait for the camera lock to release before moving. **Esc** cancels the capture. On multiplayer servers, other players and mobs can keep moving while the camera is locked.
