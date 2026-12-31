[Panoramaxxing wiki](Home.md) / Capturing and editing

# Capturing and editing panoramas

## Take your first panorama

Run `/panorama` in a world. With [GTNH Controlling](https://github.com/GTNewHorizons/Controlling)
and combo bindings enabled, **Shift+F2** opens the same screen. **F2** still takes a screenshot.
Otherwise the shortcut starts unbound. You can assign **Capture panorama** in Controls.

Choose a name and resolution, then click **Capture**. Use **Review** to frame the shot
and **Set as Panorama** to apply it. To return later, click the painting beside Language
on the main menu or run `/panorama gallery`.

**Seeing a lock?** An enabled resource pack overrides your local choice. Disable it
to restore your selection, or duplicate its panorama to edit a local copy.

## Commands

| Command | Result |
| --- | --- |
| `/panorama` | Choose a name and resolution. The default is 1024 pixels per face. |
| `/panorama 512`, `/panorama 1024`, `/panorama 2048` | Capture immediately after the countdown with a timestamp as the name. |
| `/panorama cancel` | Cancel a pending capture. |
| `/panorama gallery` | Browse local panoramas and installed backgrounds. |
| `/panorama preview [name]` | Review a saved panorama. Omit the name for the newest shot. |
| `/panorama use [name]` | Apply a local panorama. Omit the name for the newest shot. |
| `/panorama reset` | Clear the local choice and return to the default background. |

Names can contain spaces. Captures live in `panoramas/<name>/` under the game directory.
Repeated names get a number. The trash button on **Panorama saved** asks for confirmation
before deleting the new shot.

## Getting a clean shot

* Use [GTNH Freecam](https://github.com/GTNewHorizons/Freecam) to position the camera.
  Stay in the same camera mode until capture finishes. Hold **F4** and tap **1** through **9**
  to place a tripod. Repeat the shortcut to return to it during the same session.
  Turn off **Hide self in Freecam** to include your character.
* Panoramaxxing hides [An Extra Touch](https://github.com/AngelicIndustries/AnExtraTouch)
  breath particles during capture. You can leave breath enabled in game.
* Let distant terrain load before capturing with [Distant Horizons](https://github.com/GTNewHorizons/DistantHorizons).
  Capture waits up to five seconds for pending terrain and [Supernova](https://github.com/GTNewHorizons/supernova)
  lighting, then uses the available view. A warning means the scene may still be changing.
* Shader captures can pause the client, especially at 2048 pixels. Reflections and shadows
  can vary by direction. Keep `vignette.png` with the six faces if Panoramaxxing saved one.
* For an unblurred view, set **Blur strength** to zero. Turn **Gradient** off to remove the white haze.

## SwanSong

Choose a shader pack that already renders correctly in your world. Panoramaxxing uses
the active pack. On a GeForce RTX 4070 Ti with SwanSong 1.3.7, Beddium and FalseTweaks,
we tested the following packs at their default settings.

* [Miniature Shader 2.19](https://modrinth.com/shader/miniature-shader/version/LWmZ94RG)
* [Aragorn's Light Shader 1.0.1](https://modrinth.com/shader/aragorns-light-shader/version/oyOpTyyp)
* [Cinematic Color Correction 3.1](https://modrinth.com/shader/cinematic-color-correction/version/EYZyCjXF)
* [RetroVision 1.0](https://modrinth.com/shader/retrovision/version/MEu4fjJq)

These four were tested without RPLE. If you use RPLE, check that your shader pack supports it.

## Imports

Use the folder button in the gallery to import from an installed resource pack
or a file. Installed packs can be disabled. Pick one scene from a multi-scene pack.
Importing makes a local copy and leaves the source and dimension choices alone.

| Source | What to select |
| --- | --- |
| Resource pack | A ZIP, an installed pack folder or a scene in a Panoramaxxing bundle |
| Loose files | Any one of six matching `panorama_0.png` to `panorama_5.png` or `face_0.png` to `face_5.png` files |
| Immersive Panoramas | `view.json` or a neighbouring `panorama_*.png` to keep pitch and field of view |
| Panorandom or Vistas | A complete cubemap in the pack. Vistas layers, music and overlays stay in the source pack. |

All six images must be square, equally sized and at most 8192 pixels per side.
For faces above 2048 pixels, **Downsample** saves a smaller 2048-pixel copy.
Leave it unchecked to keep the original images.

## Editing a shot

Drag to look around and scroll to zoom. In **Inspect**, choose **Use this view**
to keep the angle. In the import preview, **M** shows the menu layout and **F1**
hides the form. Looking around there leaves the opening angle unchanged.

* **Save** updates the shot without selecting it. **Set as Panorama** saves and selects it.
  **Back** discards unsaved edits. Use **Ctrl+Z** and **Ctrl+Y** to undo and redo.
* **Motion** controls rotation or sway. A negative speed reverses rotation.
  **Idle Camera** starts after its delay and fades in even while you use the menu.
* **Effects** controls blur, gradient and colour filter. With a compatible Blur Legacy build,
  the blur radius and custom gradient are independent of your regular in-game blur.
* **Reset all** followed by **Save** clears the shot's overrides. Unchanged settings
  follow the defaults under **Mods > Panoramaxxing > Config**.

To rotate local shots on launch, star them and enable **Shuffle on start**.
Remove the star before deleting a favourite.

[Share a pack or set dimension backgrounds](packs.md)
