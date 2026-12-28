# Panoramaxxing

Capture and display menu panoramas in Minecraft 1.7.10.

## Features

* Capture six square PNGs from one viewpoint at 512, 1024 or 2048 pixels per face.
* Inspect a capture in a draggable 360-degree preview before leaving the world.
* Frame each shot behind the title logo and buttons before applying it.
* Export a capture as a Java Edition resource pack.
* Use a saved capture or the active resource pack's panorama at display resolution.
* Toggle sharp rendering and the panorama gradient independently.
* Adjust rotation speed, pitch and vertical field of view with or without blur.
* Keep the same rotation across ClearMyBackground menus.
* Use Custom Main Menu's panorama textures while keeping its layout, artwork and buttons.
* Optionally show the moving panorama while FluxLoading opens a saved world.

## Capture

Stand still and run `/panorama` for 1024 px faces, or specify `/panorama 512` or `/panorama 2048`.
With [GTNH Controlling](https://github.com/GTNewHorizons/Controlling) 2.2.4, **Shift+F2** takes
a panorama and **F2** still takes a screenshot. Change **Capture panorama** in Controls.
Without combo support the key starts unbound.

The blue bar under **Creating panorama...** tracks capture through saving. Press the chat
key (normally **T**) to release the mouse and click the red cross to cancel. You can also press
the capture key again or run `/panorama cancel`. Opening the pause menu cancels the countdown.

The six files go in `panoramas/<timestamp>/` under the game directory.
`panorama_0.png` through `panorama_5.png` face south, west, north, east, up and down.
Wait for terrain to load. Capture uses the active camera and includes active Angelica shaders.
With shaders on, Panoramaxxing holds shader time steady and gives each direction the same eight
frames for temporal effects to settle. It blends overlapping edges and corners. The extra passes
can pause the game, especially at 2048 px. The PNGs keep the requested resolution.

With BSL v10.1.8 and Complementary Reimagined and Unbound r5.10.1, including Euphoria Patches
1.11.7, capture keeps the shader's vignette off the six faces. When detected, the edge shading
is saved separately as `vignette.png`. Sharp playback applies it once across the screen.
Gameplay keeps your shader settings. Reflections and shadows can still vary by direction.
Recapture older scenes to use the new shading.

### Distant Horizons

With Distant Horizons rendering enabled, Panoramaxxing checks for pending terrain loads after
the countdown and warms up each direction before saving it. The extra wait lasts up to five
seconds. You can still cancel during the wait. If the queue stays busy, the popup lets
you know the capture will use the terrain available now.

Let distant terrain generate before taking a shot in a new area. Capture does not generate
missing terrain. Tested with Distant Horizons 3.4.1.1-GTNH.

### Supernova

After the countdown, capture checks loaded chunks around the camera for unfinished Supernova
lighting. Supernova and Distant Horizons share the same five-second wait. If lighting is still
changing when time runs out, the popup warns you and the shot uses the current light.

For colored light, install ChunkAPI alongside Supernova. Check the scene in game first, since
shader packs can change how colored light appears. The dev client includes Supernova 0.1.3
and ChunkAPI 0.8.4.

### GTNH Freecam

With [GTNH Freecam](https://github.com/GTNewHorizons/Freecam) installed, tap **F4** to fly the camera.
For a reusable viewpoint, hold **F4**, tap **1** through **9** on the number row, then release **F4**.
Move the camera, let it settle and run `/panorama`. Repeat the shortcut to leave or recall that tripod
during the same session. Changing cameras during the countdown cancels the shot.

**Hide self in Freecam** is on by default. Turn it off in Panoramaxxing's config to include your
character in detached captures. In multiplayer, Freecam also requires a server that has it installed and enabled.

## Preview

The saved shot stays on screen until you dismiss it, apply it, start another shot or leave the world.
The **Panorama applied** confirmation closes automatically after 2.6 seconds. Open chat to
click **Preview** or **Use**. Returning from preview keeps the popup. Click the red **X** to dismiss it.
After dismissing it, run `/panorama preview` for the newest shot or `/panorama preview <timestamp>` for a specific one.

**Review Panorama** shows the shot behind the vanilla or Custom Main Menu buttons. You can
drag across them without activating them. Scroll to zoom. **Menu UI** hides or shows the
logo and buttons. **Stop** returns to the opening angle. **Play** previews rotation.

* **Inspect** opens a full-size sharp view. Drag and zoom, then choose **Use this view**
  to bring that angle back to review. **Back** or **Esc** leaves your draft unchanged.
* **Set as Main Menu** applies the shot. If you adjusted the view, it saves the opening yaw,
  pitch and FOV in `panoramas/<timestamp>/frame.properties`. Playback keeps the opening angle.
* **Defaults** followed by **Set as Main Menu** clears this shot's saved view.
* **Back** or **Esc** from review keeps the saved images and discards pending edits.

A saved view overrides the global pitch and FOV for that shot. Rotation speed, sharp rendering
and gradients follow your menu settings. Static menus disable Play. Image-only Custom Main Menu
layouts have no panorama to preview, so Menu UI stays off.

## Export a resource pack

Open **Review Panorama** with `/panorama preview` and click **Export**. Enter a pack name and
description, then click **Export ZIP**. **Open Folder** shows
the result in `resourcepacks/`. Repeated names get a numbered suffix. Export keeps the local
selection and saved view intact.

Every export is a universal Java Edition pack with a 128x128 icon and the original six PNGs
at the vanilla title screen paths. It uses format 1 and declares support through Java 26.4.1.
Java 1.9 through 1.20.1 may display a version warning.

**Include Panoramaxxing settings** adds `assets/panoramaxxing/panorama.json` and the capture's
`vignette.png` if present. Version 1 stores the draft opening view, rotation in degrees per
second, sharp rendering and gradient. Playback does not change the exported angle. **Defaults**
omits the camera so the recipient's usual pitch and FOV apply. Other clients can use the six
images on their own.

Enable the ZIP in **Options > Resource Packs**. A local capture takes priority. Run
`/panorama reset` to see the pack. Panoramaxxing reads settings only from the pack supplying
all six visible faces, including when Custom Main Menu uses the vanilla paths. Disabling the
pack restores your settings. The pack never edits the Forge config.

## Playback

Run `/panorama use` to select the newest shot.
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

Angelic Industries. The capture popup uses the cross from [Vintage Resourcify](https://github.com/AngelicIndustries/VintageResourcify)
and the pixel spinner from [Wawel Auth](https://github.com/AngelicIndustries/WawelAuth).

## License

[LGPLv3](LICENSE)
