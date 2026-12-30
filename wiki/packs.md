[Panoramaxxing wiki](Home.md) / Packs and dimensions

# Sharing panoramas

## Share one background

Open a tile's menu and choose **Export**, or export from Review to use your
current edits. Pick **Resource Pack** and save the ZIP wherever you like.
To use it, put the ZIP in `resourcepacks/` and enable it under **Options > Resource Packs**.

The ZIP includes the six standard Java Edition title images. Some Minecraft versions
may show a pack version warning. **Include Panoramaxxing settings** adds the opening
view, motion, effects and optional vignette for players with the mod.

An enabled title pack takes priority over the local selection, startup shuffle
and CMM. Click the locked **Active** tile to manage resource packs. Choose
**Duplicate** to edit a local copy. Disabling the pack restores the previous choice.

## Set personal dimension backgrounds

With [FluxLoading](https://github.com/Midnight145/FluxLoading-1.7.10), open
**Gallery > Dimensions**. Select a destination, check one or more local shots
and press **Done**. Click **Save** in the list to apply your changes.

Several shots give a random choice on each trip. **Use Default** clears the
personal choice. The **FluxLoading panorama** option controls opening a saved
world separately.

If an enabled pack defines dimension panoramas, this list is read-only.
The pack overrides only the destinations it defines. Disable the pack to edit
your choices again. The game checks resource packs first, then personal choices,
then installed modpack maps.

## Export several backgrounds

1. Open **Gallery > Export**. Choose **Main Menu**, dimensions or both.
   **Start from... > Saved dimensions** copies your personal choices into an empty
   set of dimension rows.
2. Choose shots for each row. Multiple titles shuffle on launch. The first
   title is the fallback for players without Panoramaxxing.
3. Click a filled thumbnail to preview. Use the arrow keys to cycle through the
   choices and **F1** to hide the overlay. Previewing leaves the draft unchanged.
4. Click **Next**, choose a format, enter a name and namespace, then export.
   For **Modpack Assets**, follow the [installation guide](modpacks.md).

Exporting leaves your personal assignments alone. Leaving the exporter discards
the draft, so save a copy before closing it.

## Update a bundle

Choose **Gallery > Export > Start from...** and select a ZIP or the exported
Modpack Assets folder containing `config/`. The loader needs the name and
namespace from a gallery export. For an individual shot use [Import](panoramas.md#imports).

Check the counts before pressing **Load**. It replaces the current draft,
reuses matching local shots and adds missing ones to the gallery. Edit individual
shots in the gallery. To add a Nether background, open the Nether row and check
the new shot alongside the existing ones. Export a new copy to keep the source intact.
