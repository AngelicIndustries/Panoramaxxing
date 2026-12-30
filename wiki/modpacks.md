[Panoramaxxing wiki](Home.md) / Modpack setup

# Ship a default panorama

Choose a [resource pack](packs.md) if an enabled pack should take priority.
For a default players can replace in the gallery, export **Modpack Assets**
and use [Custom Main Menu](https://github.com/GTNewHorizons/Custom-Main-Menu)
with TX Loader. Dimension backgrounds work without either mod.

## Install Modpack Assets

1. Export one scene from its tile or [build a bundle](packs.md#export-several-backgrounds).
   Pick a unique namespace such as `adventura_arcana`. Choose **Create Folder**
   and select a parent directory.
2. Merge the exported `config/` into your modpack's `config/`. Keep the rest
   of the modpack's configuration in place.
3. For a title background, open the exported `custommainmenu.json`. Copy the
   `"panorama": { ... }` entry into the `"other"` object in
   `config/CustomMainMenu/mainmenu.json`, replacing the old panorama entry.
   Keep the rest of the existing menu layout.
4. Restart the client. Disable title resource packs and set **Menu panorama**
   to **Default** to see the installed scene. With multiple titles, CMM alone
   shows the first one. Panoramaxxing picks one on startup.

## Edit the installed scene

The yellow **CMM** tile edits the installed files directly. **Save** updates
`panorama.json`. **Set as Panorama** also clears the local selection.
Use **Duplicate** for a separate local copy. Sync changes back to your pack
sources before rebuilding.

Remove shared title or dimension references before deleting an installed scene.
Deletion restores CMM's vanilla image path and removes the scene's six images,
settings and vignette.

## File layout

The same map works in both formats. This example alternates between two Nether
views and uses the valley in the Overworld.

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

| File | Resource pack ZIP | Modpack Assets |
| --- | --- | --- |
| Map | `assets/panoramaxxing/dimensions.json` | `config/panoramaxxing/dimensions/example.json` |
| Scene folder for `example:lava` | `assets/example/textures/gui/panoramas/lava/` | `config/txloader/load/example/textures/gui/panoramas/lava/` |

Each scene contains `panorama_0.png` through `panorama_5.png` in south, west,
north, east, up and down order. Keep optional `panorama.json` and `vignette.png`
beside them. Multiple destinations can share one scene. In a ZIP, put
`pack.mcmeta` beside `assets/`.

To add title choices, include a top-level `titles` array.

* **ZIP** uses `"titles": ["title", "example:valley"]`. The reserved `title`
  points to the vanilla faces in `assets/minecraft/textures/gui/title/background/`.
  Its settings and vignette go in `assets/panoramaxxing/`. Omit the vanilla
  faces and title list for a dimensions-only pack.
* **Modpack Assets** uses named scenes such as
  `"titles": ["example:lava", "example:valley"]`. The first entry must match
  CMM's panorama image path.

Keep `packName` and `namespace` to reopen the bundle in the exporter.
Press **F3+T** after editing an installed map.
