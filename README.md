# Panoramaxxing

Turn a view from your Minecraft world into a moving main menu background.

![Panoramaxxing logo](images/logo_small.png)

## Features

* Capture a 360-degree panorama in vanilla, with [Angelica](https://github.com/GTNewHorizons/Angelica) or with [SwanSong](https://github.com/vfx-dev/SwanSong) shaders.
* Preview the view behind your menu buttons, adjust the camera and effects, and shuffle favourites at startup.
* Import panoramas or share them as Java Edition resource packs.
* Keep the camera moving across menus with [ClearMyBackground](https://github.com/RuiXuqi/ClearMyBackground).
* Use your own background with [Custom Main Menu](https://github.com/GTNewHorizons/Custom-Main-Menu) (CMM).
* Pick loading panoramas for each dimension with [FluxLoading](https://github.com/Midnight145/FluxLoading-1.7.10).

## Dependencies

Panoramaxxing is client-only.

* [Minecraft Forge 1.7.10](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html)
* [UniMixins](https://github.com/LegacyModdingMC/UniMixins) [![curse](images/icons/curse.png)](https://www.curseforge.com/minecraft/mc-mods/unimixins) [![modrinth](images/icons/modrinth.png)](https://modrinth.com/mod/unimixins/versions) [![git](images/icons/git.png)](https://github.com/LegacyModdingMC/UniMixins/releases)

## Take your first panorama

Run `/panorama` in a world. With [GTNH Controlling](https://github.com/GTNewHorizons/Controlling)
and combo bindings enabled, **Shift+F2** opens the same screen. **F2** still takes a screenshot.
Otherwise the shortcut starts unbound. You can assign **Capture panorama** in Controls.

Choose a name and resolution, then click **Capture**. Use **Review** to frame the shot
and **Set as Panorama** to apply it. To return later, click the painting beside Language
on the main menu or run `/panorama gallery`.

**Seeing a lock?** An enabled resource pack overrides your local choice. Disable it
to restore your selection, or duplicate its panorama to edit a local copy.

## Capture tips

* Let distant terrain load before capturing with [Distant Horizons](https://github.com/GTNewHorizons/DistantHorizons).
  Panoramaxxing waits up to five seconds for terrain and [Supernova](https://github.com/GTNewHorizons/supernova)
  lighting to settle.
* Use [GTNH Freecam](https://github.com/GTNewHorizons/Freecam) to position the camera.
  Stay in the same camera mode until capture finishes.
* For an unblurred view, set **Blur strength** to zero. Turn **Gradient** off to remove the white haze.

## Wiki

[Wiki home](wiki/Home.md)

* [Capture commands, editing and imports](wiki/panoramas.md)
* [Sharing packs and choosing dimension backgrounds](wiki/packs.md)
* [Modpack setup, CMM and file layout](wiki/modpacks.md)

## Credits

* [Cherished Worlds](https://github.com/illusivesoulworks/cherishedworlds) by Illusive Soulworks for the favourite stars (LGPL-3.0-or-later).
* [Packed Packs](https://github.com/fishstiz/packed_packs) by FishStiz for the menu and lock icons ([MIT](src/main/resources/assets/panoramaxxing/third_party_licenses/packed-packs-MIT.txt)).
* [Carbon Config](https://github.com/Carbon-Config-Project/CarbonConfig) by Meduris and Speiger for the save, undo, redo and delete icons (Apache-2.0).
* [Angelica](https://github.com/GTNewHorizons/Angelica) for the Iris preview toggle and widget sheet (LGPL-3.0).
* [Wawel Auth](https://github.com/AngelicIndustries/WawelAuth) for the loading spinner.

## Building

Run `VERSION=0.0.1 ./gradlew build` with JDK 25. The JAR goes into `build/libs/`.

[Licensed under LGPLv3](LICENSE)
