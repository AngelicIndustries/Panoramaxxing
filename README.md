# Panoramaxxing

Capture and display menu panoramas in Minecraft 1.7.10.

## Features

* Capture six square PNGs from one viewpoint at 512, 1024 or 2048 pixels per face.
* Use a saved capture or the active resource pack's panorama at display resolution.
* Toggle sharp rendering and the panorama gradient independently.
* Adjust rotation speed, pitch and vertical field of view with or without blur.
* Keep the same rotation across ClearMyBackground menus.
* Use Custom Main Menu's panorama textures while keeping its layout, artwork and buttons.
* Optionally show the moving panorama while FluxLoading opens a saved world.

## Capture

Stand still and run `/panorama` for 1024 px faces, or specify `/panorama 512` or `/panorama 2048`.
You can also bind **Capture panorama** in Controls. Open the pause menu or press the key again
during the two-second delay to cancel.

The six files go in `panoramas/<timestamp>/` under the game directory.
`panorama_0.png` through `panorama_5.png` face south, west, north, east, up and down.
Wait for terrain to load. Capture uses the active camera and includes active Angelica shaders.
With shaders on, Panoramaxxing holds shader time steady, renders each direction twice and blends
overlapping edges and corners. The extra passes can briefly pause the game. The PNGs keep the
requested resolution.

Capture skips the vignette in BSL v10.1.8 and Complementary Reimagined and Unbound r5.10.1,
including their Euphoria Patches 1.11.7 variants. Gameplay keeps your shader settings.
Reflections and shadows can still vary by direction. Recapture older scenes to get the smoother joins.

### GTNH Freecam

With [GTNH Freecam](https://github.com/GTNewHorizons/Freecam) installed, tap **F4** to fly the camera.
For a reusable viewpoint, hold **F4**, tap **1** through **9** on the number row, then release **F4**.
Move the camera, let it settle and run `/panorama`. Repeat the shortcut to leave or recall that tripod
during the same session. Changing cameras during the countdown cancels the shot.

**Hide self in Freecam** is on by default. Turn it off in Panoramaxxing's config to include your
character in detached captures. In multiplayer, Freecam also requires a server that has it installed and enabled.

## Playback

After capture, open chat and click **Use as panorama**. Run `/panorama use` to select the newest shot.
To choose an older shot, open **Mods > Panoramaxxing > Config**, click **Menu panorama** to cycle
through saved captures, then click **Done**. Your choice persists across restarts.
Select **Default** or run `/panorama reset` to restore the resource pack or Custom Main Menu scene.

**Sharp panorama** is off by default. Enable it under **Mods > Panoramaxxing > Config** and click **Done**.
Set rotation to `0` to hold the current view or use a negative speed to reverse it.
With sharp rendering off, reset all three camera settings to restore the original camera motion.
The gradient setting also applies to ClearMyBackground, AngelLib menu backgrounds and the FluxLoading panorama.
It takes precedence over AngelLib's `milkyPanorama` without changing its saved value.

**Custom Main Menu 1.9.2** keeps its own renderer when sharp rendering is off.
Both modes respect its animation speed, fixed panorama position and `gradient=false`.
ClearMyBackground and FluxLoading can reuse the scene without drawing the menu controls.

**FluxLoading panorama** is off by default. Turn it on to use the menu panorama with FluxLoading's fade.
World thumbnails stay unchanged. If the menu panorama or OpenGL 3.0 framebuffers are unavailable,
FluxLoading keeps its usual background.

## Dependencies

* [Minecraft Forge 1.7.10](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html)
* [UniMixins](https://github.com/LegacyModdingMC/UniMixins/releases)

Client only. Custom Main Menu, [ClearMyBackground](https://github.com/RuiXuqi/ClearMyBackground/tree/1.7.10) and [FluxLoading](https://github.com/Midnight145/FluxLoading-1.7.10) are optional.

## Building

Use JDK 25 and run `VERSION=0.0.1 ./gradlew build`. The mod JAR is in `build/libs/`.

## Credits

Angelic Industries

## License

[LGPLv3](LICENSE)
