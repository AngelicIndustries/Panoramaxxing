# Panoramaxxing

Sharp menu panoramas for Minecraft 1.7.10.

## Features

* Draw the active resource pack's six panorama faces at display resolution.
* Toggle sharp rendering and the panorama gradient independently.
* Adjust rotation speed, pitch and vertical field of view with or without blur.
* Keep the same rotation across ClearMyBackground menus.
* Use Custom Main Menu's panorama textures while keeping its layout, artwork and buttons.
* Optionally show the moving panorama while FluxLoading opens a saved world.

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
