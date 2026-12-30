# Panoramaxxing

Capture and display menu panoramas in Minecraft 1.7.10.

## Features

* Capture six square PNGs from one viewpoint at 512, 1024 or 2048 pixels per face.
* Browse saved panoramas by name or date and check the face resolution.
* Inspect a capture in a draggable 360-degree preview before leaving the world.
* Frame each shot behind the title logo and buttons before applying it.
* Export a capture as a Java Edition resource pack.
* Use a saved capture or the active resource pack's panorama at display resolution.
* Adjust blur strength, blur type and the panorama gradient independently.
* Adjust rotation speed, pitch and vertical field of view with or without blur.
* Keep the same rotation across ClearMyBackground menus.
* Use Custom Main Menu's panorama textures while keeping its layout, artwork and buttons.
* Optionally show the moving panorama while FluxLoading opens a saved world.

## Capture

Run `/panorama` or press **Capture panorama**. The name starts with the date and time selected.
Type to replace it or keep it and choose 512, 1024 (default) or 2048 pixels per face and press **Capture** or Enter.
Use `/panorama 512`, `/panorama 1024` or `/panorama 2048` to skip setup.
With [GTNH Controlling](https://github.com/GTNewHorizons/Controlling) 2.2.4, **Shift+F2** opens
setup and **F2** takes a screenshot. Change **Capture panorama** in Controls.
Without combo support the key starts unbound.

Watch the blue progress bar on the capture screen. Click **Cancel** or press **Esc** to
cancel. When saving finishes, choose **Review**, **Set as Panorama** or **Done**. The screen
stays open until you dismiss it. The numeric commands use the same progress and result screen.

The six files go in `panoramas/<name>/` under the game directory. Duplicate names get a number.
`panorama_0.png` through `panorama_5.png` face south, west, north, east, up and down.
Wait for terrain to load. Capture uses the active camera and includes active Angelica shaders.
With shaders on, Panoramaxxing holds shader time steady and gives each direction the same eight
frames for temporal effects to settle. It blends overlapping edges and corners. The extra passes
can pause the game, especially at 2048 px. The PNGs keep the requested resolution.

With BSL v10.1.8 and Complementary Reimagined and Unbound r5.10.1, including Euphoria Patches
1.11.7, capture keeps the shader's vignette off the six faces. When detected, the edge shading
is saved separately as `vignette.png`. Full-resolution playback applies it once across the screen.
Gameplay keeps your shader settings. Reflections and shadows can still vary by direction.
Recapture older scenes to use the new shading.

### Distant Horizons

With Distant Horizons rendering enabled, Panoramaxxing checks for pending terrain loads after
the countdown and warms up each direction before saving it. The extra wait lasts up to five
seconds. You can still cancel during the wait. If the queue stays busy, the capture screen lets
you know the capture will use the terrain available now.

Let distant terrain generate before taking a shot in a new area. Capture does not generate
missing terrain. Tested with Distant Horizons 3.4.1.1-GTNH.

### Supernova

After the countdown, capture checks loaded chunks around the camera for unfinished Supernova
lighting. Supernova and Distant Horizons share the same five-second wait. If lighting is still
changing when time runs out, the capture screen warns you and the shot uses the current light.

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

## Gallery

Click the painting to the left of **Language** on the main menu, or run `/panorama gallery`
in a world. Use **Sort** to switch between newest first and alphabetical folder names.
Dates come from `panorama_0.png` so editing a shot keeps its place. The gear opens
the same settings as **Mods > Panoramaxxing > Config**. If Carbon Config overrides the
Forge screen, the gear opens Carbon too. Turn off **Main menu button** to hide the painting.

Each thumbnail shows the saved opening view or a crop of the front face. The active panorama has a
green border. The mouse wheel scrolls smoothly by half a row per notch. Drag the scrollbar
to move directly to a position. Click a thumbnail to review it.
**Back** or **Esc** from review returns to the same position in the gallery.

A Custom Main Menu scene installed from **Modpack Assets** appears first with a yellow
**CMM** badge and name. A yellow border indicates the scene is active. Hover to see
its namespace and scene ID. Click the tile to edit the installed scene directly.

An enabled panorama resource pack appears ahead of local captures, marked **Active** with a lock.
Click it for **Resourcepacks** to change the pack selection. Its menu offers only
**Duplicate**, which opens Import with the visible scene selected. The pack tile is
read-only and cannot be starred. Local captures remain editable and exportable.
**Set as Panorama** is disabled while the pack controls the menu.

Click the star on a thumbnail to add or remove a favourite. The star in the gallery header
switches between all panoramas and favourites. **Shuffle on start** is off by default.
Turn it on to start Minecraft with a random favourite. It skips the current panorama
when another favourite is available. An empty favourites list keeps your current choice.
You can also toggle this under **Mods > Panoramaxxing > Config**.

Click the three lines in the upper left of a tile to open its menu.

- **Set as Panorama** applies the saved view and keeps the gallery open.
- **Duplicate** previews a separate copy with the same faces, vignette and settings.
  Keep the suggested name (`Forest (copy)`, `Forest (copy 2)`, etc.) or edit it before confirming.
- **Export** opens the export screen directly. **Back** returns to the gallery.
- **Delete** asks for confirmation. Remove the star from a favourite to enable deletion.
  The confirmation lists affected dimensions. Deleting a local panorama clears those
  assignments and restores the default menu if the shot was active. Source packs stay intact.

With a compatible **Scrolling Extras** build enabled, the gallery uses its wheel step
multiplier, duration and easing. Dragging the scrollbar still follows the pointer directly.
Without the mod or with it disabled, the gallery uses its built-in wheel animation.

### Import a resource pack or six PNGs

Click the folder between the star and the gear in **Panorama Gallery**.

- **Import from Resourcepack** lists installed ZIPs and folders, including disabled packs.
- **Import from File** accepts an external ZIP, one PNG face or an Immersive Panoramas `view.json`.

Select a scene if the pack contains several. Drag the background to look around.
The three bottom-right buttons stay visible during the preview.

- **Play** or **Pause** controls rotation.
- **M** shows the main menu over the panorama. Its buttons highlight on hover.
  Clicking them leaves you in the preview. Click **M** again to return.
- The rightmost button or **F1** hides the import form. Press **Esc** to restore it.

Looking around leaves the saved opening view unchanged. Edit the suggested name
and click **Import** to return to the gallery with the new tile in view.
Open the tile in Review to adjust the camera and effects. Click the floppy disk
to **Save**. **Set as Panorama** saves and applies your changes.
**Export** writes a separate resource pack.

The source stays untouched. Copies live in `panoramas/` and get a numbered suffix
if the name is taken. All six faces must be square, the same size and at most
8192 pixels per side. By default, Import and Duplicate preserve the original PNGs.
For faces larger than 2048 pixels, tick **Downsample** to save a 2048px copy
that uses less graphics memory. The checkbox resets when you choose another
scene. Preview thumbnails and hardware texture limits do not change saved files.

For loose files, select any `panorama_0.png` through `panorama_5.png` or
`face_0.png` through `face_5.png`. The importer finds the five matching files
in the same folder and suggests the folder name. Loose imports use your default
camera and effects unless the capture includes a saved view.

For **Immersive Panoramas**, choose `view.json` or any `panorama_*.png` in the
same capture folder. Both open with the saved pitch and field of view (limited
to 20-120 degrees). The first face already points in the player's direction,
so the editor shows yaw 0. Camera bobbing and world identifiers stay out of the
local copy. If `view.json` is missing or unreadable, choose a PNG to import
with the default camera. The `face_*.png` set always uses the default camera.

Vanilla title packs store their faces at `assets/minecraft/textures/gui/title/background/panorama_0.png` through
`panorama_5.png`. Panoramaxxing also imports its optional camera, motion, effects and
vignette from the same pack. Stars and the startup preference stay local.

**Import from Resourcepack** also lists each complete scene referenced by
`assets/panoramaxxing/dimensions.json` once per pack, even when several destinations
use it. Both folders and ZIPs work without enabling the pack. The local copy keeps
the scene's own settings and vignette. Importing a scene leaves its assignments alone.

[Panorandom](https://github.com/Nettakrim/Panorandom#resourcepacks) named sets and nested folders
appear as separate scenes. For [Vistas](https://github.com/TerraformersMC/Vistas/wiki/Documentation),
each complete cubemap listed in `assets/<namespace>/panoramas.json` can be imported
individually. Layer compositing, custom rotation, overlays and music are omitted.

## Preview

**Review** opens the new panorama. **Back** returns to the saved result. **Set as Panorama**
applies the shot and returns to the game. The **Panorama applied** confirmation closes
automatically after 2.6 seconds. Use `/panorama preview` to review the newest shot later
or `/panorama preview <name>` to open a specific one.

**Review Panorama** shows the shot behind the vanilla or Custom Main Menu buttons. You can
drag across them without activating them. Scroll to zoom. **Menu UI** hides or shows the
logo and buttons. The bottom-left button plays or stops rotation in Review, Inspect and Export.
**Back** stays in the bottom-right corner. **Stop** returns to the opening angle. In Inspect it
returns to the last view you set by hand.

* **Inspect** opens the full-size view. Toggle **Effects** to compare it with the original.
  From the Effects tab it starts with effects on. Drag and zoom, then choose **Use this view**
  to bring that angle back to review. **Back** or **Esc** leaves your draft unchanged.
* **Camera** opens first. Adjust the opening yaw, pitch and vertical FOV above the preview.
* **Motion** switches between Vanilla and Idle Camera. Vanilla rotates at the selected speed.
  Zero stops rotation and negative values reverse it. **Reset speed** restores the configured
  speed without restarting the pan.
  Idle Camera uses An Extra Touch's sway pattern. **Start delay** runs once when
  playback starts, then **Fade in** brings the sway up to full intensity. Mouse
  and keyboard activity leave the timer running. **Reset sway** restores the
  default delay, intensity, frequency and fade-in time.
* In **Effects**, click **Blur**, **Gradient** or **Filter** to cycle through the choices.
  Set blur strength to zero to turn it off. Greyscale and Sepia have a separate strength
  slider. Use **< Effects** or Esc to return from a detail panel.
* Scroll over a slider for fine adjustments. Right-click a control to reset its group.
* Hover over **Export** for the name and resolution.
* **Save** writes edits to `panoramas/<name>/frame.properties` and keeps Review
  open. If that panorama is already active, the menu picks up the saved edits.
* **Set as Panorama** saves the edits and selects this shot for the menu.
* **Undo** (Ctrl+Z) and **Redo** (Ctrl+Y or Ctrl+Shift+Z) work across Camera,
  Motion and Effects. A slider drag counts as one edit. The last 100 edits are
  available until you leave Review, including edits made before saving.
* The Forge reset icon resets all settings. **Save** clears this shot's overrides
  after a reset. You can undo a reset like any other edit.
* **Back** or **Esc** from Review discards pending edits.

Unchanged settings follow your Forge config. Static menus disable Play. Image-only
Custom Main Menu layouts have no panorama to preview, so Menu UI stays off.

## Export a resource pack

Open **Review Panorama** with `/panorama preview` and click **Export**. Enter a pack name and
description, then click **Export ZIP**. Choose the file name and location in the system
Save dialog. **Open Folder** shows the result. To install the ZIP, copy it to
`resourcepacks/` and enable it in Resource Packs. Repeated names get a numbered suffix.
Cancelling the dialog returns to the draft without writing anything.

Every ZIP is a universal Java Edition pack with a 128x128 icon and the original six PNGs
at the vanilla title screen paths. It uses format 1 and declares support through Java 26.4.1.
Java 1.9 through 1.20.1 may display a version warning.

**Include Panoramaxxing settings** adds `assets/panoramaxxing/panorama.json` and the capture's
`vignette.png` if present. Version 1 stores the draft opening view, rotation in degrees per
second, optional idle motion, blur, colour filter, both strengths and gradient. Playback does not change the exported angle. **Reset all**
omits the camera so the recipient's usual pitch and FOV apply. Other clients can use the six
images on their own.

Enable the ZIP in **Options > Resource Packs**. The enabled pack supplying all six
visible vanilla faces takes priority over the local selection and startup shuffle.
Normal pack order applies. The pack can supply its own camera and effects but does
not need a `panorama.json`. Missing settings use your configured defaults.
Disabling the last panorama pack restores your saved local selection.

## Set a modpack default with Custom Main Menu

Use **Review Panorama > Export > Modpack Assets** to create a default background
that players can replace with their own panoramas. The generated folder follows
TX Loader's layout. Export leaves your installed menu and resource packs untouched.

1. Enter a **Namespace** for the modpack and a **Scene ID** for this panorama.
   For example, use `modpack` and `moss_view`. Keep **Include Panoramaxxing settings**
   checked to include the draft camera, motion, effects and any saved vignette.
2. Click **Create Folder** and choose a parent directory. **Open Folder** opens
   the new `modpack-moss_view/` subfolder. Repeated exports get numbered folders.
3. Merge the exported `config` folder into the modpack root. TX Loader finds the
   six original PNGs under `config/txloader/load/modpack/textures/gui/panoramas/moss_view/`.
4. Click **Copy JSON**. In `config/CustomMainMenu/mainmenu.json`, replace the
   `"panorama": { ... }` entry inside `"other"` with the copied text. The exported
   `custommainmenu.json` also contains this entry inside an outer pair of braces.
5. Restart the client. To check the default, select **Default** under **Menu panorama**
   and disable any resource pack that replaces the vanilla panorama.

Changing the Scene ID lets you ship multiple scenes. The menu loads the one
referenced by its `images` path. Panoramaxxing reads settings beside that scene's
images. Player selections and enabled panorama resource packs retain priority.

### Edit an installed scene

Open the yellow **CMM** tile in the gallery. The original capture can be gone.
**Save** updates the installed scene's `panorama.json` and refreshes the preview.
**Set as Panorama** clears the local selection so the installed scene appears again.
An active panorama resource pack still takes priority. **Save** alone keeps the current
selection. **Duplicate** creates an independent local copy. The CMM tile has no favourite star.

If the installed menu shares files with dimension panoramas, **Delete** lists the
destinations that use them. Remove those references before deleting the scene.
Otherwise **Delete** asks for confirmation before restoring the vanilla image path in
`config/CustomMainMenu/mainmenu.json` and removing the six installed faces,
`panorama.json` and `vignette.png`. Other files in the folder stay in place.
Save and Delete affect the running instance. If you keep the pack sources elsewhere,
sync the changes back before rebuilding the pack.

## Playback

Run `/panorama use` to select the newest shot or `/panorama use <name>` for a specific one.
To choose an older shot, open **Mods > Panoramaxxing > Config**, click **Menu panorama** to cycle
through saved captures, then click **Done**. Your choice persists across restarts.
Select **Default** or run `/panorama reset` to clear the local selection.
While a panorama pack is active, `/panorama use` leaves the selection unchanged.

Open **Mods > Panoramaxxing > Config** and choose **Blur strength** (0 to 100) and
**Blur type** (Vanilla, Gaussian, Box or Blur Legacy when available). Click **Done** to apply. Strength `0` draws the
scene at display resolution with no blur. Vanilla at `50` keeps the original menu renderer unless a colour filter or Blur Legacy gradient is active.
A pack with no blur settings follows your config.

With a compatible **Blur Legacy** build, edit the panorama in **Effects**. The gallery gear
opens Panoramaxxing's own config. Its **Blur Legacy effects** section sets defaults for
panoramas. Editing or importing a shot leaves the regular in-game blur settings alone.

* Cycle **Blur** to **Blur Legacy** for a radius from 0 to 100 pixels. Click the button
  beside Radius to choose Auto, 1x (full), 2x (half) or 4x (quarter) downsampling.
* **Gradient** cycles through Off, Vanilla and Blur Legacy independently of blur.
  With Blur Legacy selected, click **Edit gradient...** to set both colours, opacity,
  angle and rainbow mode. Enter six RGB hex digits and press Tab to switch fields.
  With a compatible AngelLib, click a colour square to preview colour and opacity on the
  panorama. The picker pauses rainbow mode while you edit. **Done** keeps the choice
  and **Cancel** discards it. The Forge config picker also accepts AARRGGBB hex values.
* **Fades...** controls Blur Legacy effects. Hover over **Blur curve** or **Gradient curve**
  to see what changes. **Test** fades out and back in. Each effect fades in when it
  first appears or resumes after a frame without it. Continuous menu backgrounds keep
  the effect active. With the FluxLoading panorama enabled, fade-out starts when
  the loading overlay begins to fade. Closing a normal menu stops drawing immediately.

Exports store the Blur Legacy preset as `appearance.blurType` set to `BlurLegacy`
and its radius in `appearance.blurStrength`. The gradient choice lives in
`appearance.legacyGradient` and its style in `appearance.blurLegacy`. Clients without the
API use Vanilla 50 for nonzero Blur Legacy radii, preserving the zero setting.

**Colour filter** defaults to None. Greyscale and Sepia use OpenGL 2.0 and apply only
to the background. **Colour filter strength** runs from 0 (original colours) to 100 (full
effect). Gallery thumbnails and capture files stay unfiltered.

Set rotation to `0` to hold the current view or use a negative speed to reverse it.
Reset all three camera settings to restore the original camera motion.
The gradient setting also applies to ClearMyBackground, AngelLib menu backgrounds and the FluxLoading panorama.
It takes precedence over AngelLib's `milkyPanorama` without changing its saved value.

Rotation and Idle Camera sway continue across menu screens, including Wawel Auth's
account manager and Vintage Resourcify's browser. Both use ClearMyBackground's
submenu shading when installed. Switching off the panorama gradient leaves the
controls and their own panels shaded. In-world menus keep their usual backgrounds.

**Custom Main Menu** works with the original 1.9.2 release and the GTNH 1.15.0 fork.
Both respect the menu's animation speed, fixed panorama position and `gradient=false`.
ClearMyBackground and FluxLoading can reuse the scene without drawing the menu controls.

**FluxLoading panorama** is off by default. Turn it on to show the menu panorama when opening a saved world.
World thumbnails stay unchanged. If the menu panorama or OpenGL 3.0 framebuffers are unavailable,
FluxLoading keeps its usual background.

### Dimension panoramas

Open **Panorama Gallery > Dimensions** and click a destination name. Check one
local shot for a fixed view or several for a random choice on each trip. Choose
**Use Default** to restore the pack's views or the normal loading screen.

**Done** updates that row. **Save** applies all rows. **Cancel** in the picker
discards one row's changes. **Cancel** in the list discards the whole draft.
To edit a pack scene, import a local copy first.

The list includes registered mod dimensions and IDs found in saved choices or
dimension maps. Scroll with the mouse wheel, arrow keys or the scrollbar that
appears when the list overflows.

While an enabled resource pack provides dimension panoramas, the list stays
read-only. You can scroll and use **Cancel**. Disable those packs in **Resource
Packs** to edit again. Each pack overrides only the destinations it defines.
Your saved choices stay intact. Title-only packs and maps installed under
`config/panoramaxxing/dimensions/` leave the editor unlocked.

The gallery and Forge config share the same settings. Under **Dimension panoramas**,
each line has the form `ID=capture folder`. For example, `-1=Nether` uses the local
`panoramas/Nether/` when entering the Nether. Repeat the ID on separate lines for a
random choice. FluxLoading handles transitions independently of the saved-world switch
and title panorama.

#### Preview assigned panoramas

In **Dimensions** or **Export**, click a populated thumbnail to open a full-screen
preview. Click the row name or **Change** to edit the choices. Thumbnails also
work on the read-only Dimensions screen.

- Use the arrows or Left and Right keys to cycle through the row in order.
  Drag to look around, then press Space or click Play to resume motion.
- Main Menu shows the current menu layout. Its buttons respond to hover only.
  With FluxLoading installed, a destination shows the terrain loading overlay
  and uses its shader to fade between views. Without it you see the panorama alone.
- Use F1 or the eye button to hide the overlay and labels. Play and visibility
  remain available. Escape restores hidden controls or returns to the list.

Previews use up to 1024 pixels per face. They leave the full-size files, export
choices, active menu and random selection history alone.

#### Export title and dimension panoramas

1. Open **Panorama Gallery > Export**. Each pack starts empty. You can export
   titles, destinations or both, even while a resource pack locks your personal
   assignments. Use the tile menu or **Review Panorama** for a single capture.
2. Select **Main Menu** or a dimension to choose its panoramas. One shot fixes
   the view. Several give a random title on each client launch or a random
   loading screen on each trip. The title stays the same across menus and
   resource reloads. **Done** confirms a row. **Cancel** leaves it unchanged.
3. **Start from... > Saved dimensions** copies your personal assignments when
   the dimension rows are empty. It leaves the title alone. Use **Clear**
   and **Done** in any row to exclude it. Import pack scenes to the gallery
   first if you want to include them.
4. Press **Next**. Click **Format** to switch between **Resource Pack** and
   **Modpack Assets**. Set the pack name and a unique namespace such as
   `adventura_arcana`. Leave **Include Panoramaxxing settings** checked to keep
   camera, motion, effects and vignette settings. **Back** lets you change the
   selections without losing the file options.
5. Use **Export ZIP** to select a ZIP destination or **Create Folder** to select
   a parent directory for a new folder named after the pack. Install the ZIP
   as a resource pack or merge the exported `config` into your pack.
   Repeated exports get numbered names. Exporting leaves the current title alone.
6. The first checked title doubles as the ZIP's vanilla fallback. For Modpack
   Assets, copy the panorama block from `custommainmenu.json` into `other` in
   `config/CustomMainMenu/mainmenu.json`. CMM uses the first title on its own.
   With Panoramaxxing, the installed list supplies the random choices. Remove
   a scene from the title list before deleting it through the CMM tile.

After saving, **Back** returns to the same draft so you can export the other
format. Leaving the exporter discards the draft. Personal assignments stay intact.

#### Update a panorama pack

1. Finish editing your new shots in the gallery. Open **Gallery > Export >
   Start from...** and choose **Resource Pack ZIP** or **Modpack Assets Folder**.
   For a folder, pick the exported directory that contains `config`.
2. Check the title, dimension and gallery counts. **Load** replaces the export
   draft and adds any missing shots to your gallery. **Cancel** leaves both
   alone. The source pack and your personal dimension choices stay untouched.
3. To add a Nether transition, choose **Change** beside Nether, check your
   new shot alongside the current ones and press **Done**. Press **Next** to
   review the export options and save a new copy.

The loader expects a Gallery export with one panorama map and one namespace.
**Start from...** reads the exported `packName` and `namespace` and uses the
`titles` list for menu panoramas. For a single panorama use **Import** instead.
The loader matches all six PNG files by content, including any exported
appearance settings and vignette. A different edit gets a separate gallery
entry. Name conflicts get a numbered suffix. A missing or unreadable scene
stops the load before it can replace the draft.

#### Dimension pack layout

Use the same JSON in either layout. Here the Nether alternates between two scenes.
The Overworld always shows the valley. Hand-written maps only need `packName`
and `namespace` if you want to reopen them in the export editor.

```json
{
  "version": 1,
  "packName": "Landscapes",
  "namespace": "example",
  "dimensions": {
    "-1": ["example:lava", "example:basalt"],
    "0": ["example:valley"]
  }
}
```

| Layout | Map | Folder for `example:lava` |
| --- | --- | --- |
| Modpack | `config/panoramaxxing/dimensions/example.json` | `config/txloader/load/example/textures/gui/panoramas/lava/` |
| Resource pack | `assets/panoramaxxing/dimensions.json` | `assets/example/textures/gui/panoramas/lava/` |

To assemble a pack by hand, reuse the same Modpack Assets scene folders. Each contains `panorama_0.png`
through `panorama_5.png` and optionally `panorama.json` and `vignette.png`. The same scene
can appear in several lists. For the modpack layout copy the exported `config` folder
into the instance and add the map. Dimension playback reads these files directly,
even without TX Loader or Custom Main Menu. For a ZIP place `pack.mcmeta` beside
`assets/`. Leave out the vanilla title faces to keep the player's menu unchanged.

An optional `titles` array in the same JSON lists title choices in selection
order. A ZIP can use `"titles": ["title", "example:valley"]`. The reserved
`title` refers to the six vanilla title faces and can also be used in the
dimension lists. Modpack Assets uses named scenes for every entry, e.g.
`"titles": ["example:lava", "example:valley"]`. The first entry must match
the installed CMM image path. Each scene is stored once even when shared.

On arrival Panoramaxxing tries enabled resource packs in priority order, then
the personal assignment, then installed maps in filename order. Each map supplies its
own list. The game chooses randomly from that list and avoids repeating the last scene
for that destination when possible. If a scene fails to load it tries the remaining
choices, then the next source. With no usable scene, normal loading continues.
Reload resources with F3+T after editing installed maps.

## Dependencies

* [Minecraft Forge 1.7.10](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html)
* [UniMixins](https://github.com/LegacyModdingMC/UniMixins/releases)

Client only. Custom Main Menu, [ClearMyBackground](https://github.com/RuiXuqi/ClearMyBackground/tree/1.7.10) and [FluxLoading](https://github.com/Midnight145/FluxLoading-1.7.10) are optional.

## Building

Use JDK 25 and run `VERSION=0.0.1 ./gradlew build`. The mod JAR is in `build/libs/`.

## Credits

Angelic Industries. The cross and settings button come from [Vintage Resourcify](https://github.com/AngelicIndustries/VintageResourcify)
(settings art from Waystones-X and BetterWaystonesMenu by Loxoz). The pixel spinner comes from [Wawel Auth](https://github.com/AngelicIndustries/WawelAuth).

The star textures come from [Cherished Worlds Legacy](https://github.com/AngelicIndustries/CherishedWorldsLegacy), the Angelic Industries backport of Cherished Worlds by Illusive Soulworks (LGPL-3.0-or-later).

The file picker icon is by DarkBumus from Vintage Resourcify. Save, Undo and Redo use
the unmodified [Carbon Config](https://github.com/Carbon-Config-Project/CarbonConfig)
icon sheet by Meduris and Speiger (Apache-2.0).

The preview toggle uses the original Iris widget sheet and button layout from
[Angelica](https://github.com/GTNewHorizons/Angelica) 2.2.56 (LGPL-3.0).

The tile menu and lock icons come from Packed Packs via [Vintage Packed Packs](https://github.com/JackOfNoneTrades/VintagePackedPacks)
([MIT notice](src/main/resources/assets/panoramaxxing/third_party_licenses/packed-packs-MIT.txt)).
The standalone M was rendered in Blockbench with Ewan Howell's Minecraft Title Generator,
using Minecraft Ten and Cracked Old (Pixelated) by Yanuar Mohendra and ShrimpSnail.

## License

[LGPLv3](LICENSE)
