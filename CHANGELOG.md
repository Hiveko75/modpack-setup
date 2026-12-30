# Changelog

## 1.1.0

- **Replay folder on 26.1.2:** the Folders page has the Flashback replays again. Flashback 0.43.6 was not on the list of
  versions the module accepts there. (30 Dec, not tried in the game yet.)
- **Resource pack profile after an update, two corrections:** packs of the profile that are made for another Minecraft
  version, like some in Bare Bones, stay on when an update adds or renames them; the game took them off. And a list that
  fits a profile you saved yourself as well as one of the modpack's counts as yours and is not changed. When such an
  update fails, the next one still knows which packs came from the modpack. (30 Dec, not tried in the game yet.)
- **Windows paths in `config/modpack-setup.properties`:** a folder written by hand with single backslashes, like
  `C:\users\me\Pictures` or `\\server\share\Pictures`, is read as it was meant. Before, it was ignored or the whole file
  could not be read. (30 Dec.)
- **A folder that could not be saved** (the replay folder, or the screenshot folder without Screenshot Gallery): when Modpack
  Setup's settings file cannot be read or written, the folder stays as it was. Before, the log said it was changed and a
  shortcut to it was made. (30 Dec.)
- **Your files are left alone in more cases (30 Dec):**
  - a settings file of Screenshot Gallery, Litematica or Flashback Settings that cannot be read is no longer written over
    when a folder is chosen;
  - a file of yours with the same name as the shortcut to a folder is not replaced or removed;
  - a data pack moved out of a world no longer replaces a different one of the same name that was moved out earlier; and when a
    link makes both folders one and the same, the data pack stays where it is;
  - a shortcut to a folder that you changed yourself is not removed when the folder changes again. A shortcut that could not be
    finished, read or removed is not taken for Modpack Setup's later. It stays until you delete it, also when it leads to the old
    folder, and so does one made by an earlier version (up to 30 December 2026). Only the name and content are compared, so an
    identical shortcut of your own in the same place cannot be told apart;
  - two games that make or remove the same shortcut at once no longer finish or clear each other's note about it;
  - an edit made to `config/modpack-setup.properties` while the game is running is normally kept when the setup screen saves.
    When both change the same setting, the setup screen's choice counts;
  - the settings of Modpack Setup, Screenshot Gallery, Litematica, Flashback Settings and Axiom are written to a new file
    first when Modpack Setup changes them, so a crash while saving normally leaves the old file whole;
  - a settings file that is a link to a drive that is not connected is not replaced by an ordinary file. When a link to a
    settings file of another mod leads somewhere else before the file is replaced, neither file is changed;
  - when Modpack Setup writes a folder into a settings file of Screenshot Gallery, Litematica, Flashback Settings or Axiom itself,
    other settings saved in that file at the same time are normally kept, or the folder is not changed and the log says so.
    The README lists the cases in which a save can still be lost. (Not tried in the game yet.)
  - when Modpack Setup writes a settings file of another mod, the settings without a value (`null`) that it does not change
    itself no longer disappear from it;
- **Damaged `__version.json` of Packed Packs:** when the file is missing or cannot be read, the resource packs stay as you set
  them. Only an update of the modpack applies the profile again. (30 Dec, not tried in the game yet.)
- **Blueprint folder with the Home folders module:** when Axiom's folder cannot be set, it is tried again at the next start.
  A folder you have set in Axiom stays, also while its drive is not connected, and the module then leaves the setting alone for
  good. A folder you pick on the setup screen counts as well, also the instance's own folder, as long as it could be saved.
  Until one of these has happened, a setting that is empty in Axiom can still be filled. An `axiom.json` that cannot be read is
  left as it is. When two games run from the same instance, Modpack Setup's own changes to this setting take turns, as long as
  a lock file can be used. Without it, changes at the same moment can conflict. Axiom's settings screen does not use the lock.
  (30 Dec, not tried in the game yet.)
- **Screenshot folder on 1.21.11 without Screenshot Gallery:** the setting had no effect there. (30 Dec, not tried in the
  game yet.)
- **Fabric API is required**, as the setup screen does not work without it. The modpacks have it. (30 Dec.)
- **Worlds, desktop and documents folders with the Modrinth App on macOS and Linux:** the app (seen in 0.25.1) gives
  the game a home folder of its own, also with its sandbox off. One World Folder then looked for the worlds inside
  the app's data and its button only showed "Cannot find custom saves location", and the Minecraft, Desktop and
  Documents choices on the setup screen's Folders page pointed there as well. The user's real home folder is used
  now, and One World Folder's worlds folder setting is filled in when it is still automatic. A folder you set
  yourself is kept. Nothing changes with the app's sandbox on, or on Windows. (25 Dec. The worlds folder was tried in
  the game on a Mac; the folder choices and Linux were not yet.)
- **New name: Modpack Setup** (was Vanilla Finest Helper). The mod id is now `modpack-setup`, and the settings are in
  `config/modpack-setup.properties` and `config/modpack-setup/`. The old settings are taken over on the first start. When
  the old jar is still in the mods folder, only the new one is loaded. (24 Dec.)
- **Resource pack profile after an update:** the first start after an update of the modpack applies the new version of the
  profile you use, so new and renamed packs count at once. Packs you added yourself stay on. A list of your own that
  fits no profile is not changed. (24 Dec, not tried in the game yet.)
- **Setup screen texts** in 15 languages use the game's own words in more places, for example the main menu, the game
  menu and render distance. (24 Dec.)
- **Mod icon of its own:** three switches on teal, in the pixel style of Convenience Tweaks, Presentation Tweaks and
  Keycaps, in place of the modpack's grass block. (24 Dec.)
- **Smooth Edges switches Presentation Tweaks' FXAA**, on every Minecraft version. It only knew Hiveko's builds of
  Salt's Anti Aliasing, which the packs no longer have, so the button had disappeared. On means High; Medium, chosen
  in Presentation Tweaks' own settings, stays as long as the switch is not touched. (23 Dec.)
- **Game words in every language:** hotbar, inventory, locator bar, Creative, Spectator, Controls and Pick Block use
  the game's own words in each language (checked with the Vanilla Finest Translations term check). (Added on 18 Dec;
  the 1.1.0 files were replaced.)
- **Fifteen more languages for the setup screen:** Russian, Ukrainian, German, French, Spanish, Brazilian
  Portuguese, Italian, Polish, Czech, Dutch, Turkish, Japanese, Korean, Chinese (Simplified and Traditional), the
  same as Keycaps. Every text of the screen; the modpack's welcome text, links, shader tooltips and profile
  descriptions stay the pack's own files. Labels on buttons were measured with the game font against the English
  and Hungarian ones, and a few were shortened (for example "Масштаб GUI"). Not checked by native speakers yet.

## 1.0.1

- **Screenshot folder without Screenshot Gallery (all versions):** the setup screen's Screenshots row also works
  when Screenshot Gallery is not installed. The folder is kept in the helper's own settings (`folder.screenshots`)
  and the game saves new screenshots there. On 26.3 Essential's Screenshot Manager also shows that folder (after a
  restart; Essential edition). The Home folders module sets it to the shared Minecraft folder like the others.
  The Essential hook has its own mixin config (`vanilla-finest-helper.essential.mixins.json`), added by a preLaunch
  entrypoint after Essential's loader has put Essential into the game; a config naming Essential's classes from the
  start never finds them.
- **Minecraft 26.4:** new jar `vanilla-finest-helper-*+mc26.4.jar` with everything of the 26.3 jar. What 26.4
  changed: screens draw with the `GuiGraphicsExtractor` only (the mouse position comes from it), the GUI draw calls
  take a `GuiPipeline`, a widget's `visible` field is protected (`isVisible()` / `setVisible()`), the in-world
  separators are private, and `DynamicTexture` is gone (the Look page pictures are uploaded the way the game's own
  server icons are). The shared code reads and sets visibility through `Compat` now, on every version.

## 1.0.0

First version as the players' side of the Vanilla Finest modpacks. The earlier helper builds (never
published) also held the fixes for the packs' mods; those moved to Vanilla Finest Fixes.

- **Setup screen (all versions):** one screen for everything the player sets, in five steps, drawn like
  Options from the title screen (panorama, blur, the Minecraft logo) with Minecraft's own widgets, font and
  tooltips. It opens on the first start, from a settings icon on the title and pause screens, and from Mod
  Menu's Configure button. When the screen has room, the window grows so that the pages fit without
  scrolling; every page has the same height, so the ◀ ▶ buttons stay in place. Page names in yellow bold; the
  last page's ✔ button is green.
  - **Welcome to Vanilla Finest!:** the modpack's welcome text (Markdown with the current key names), the
    pack's links as a line of text links at its end, and the **Languages…** button with the chosen languages
    next to it: the menu language, the other languages inventory search uses, and "stone" in each of them as
    the example ("Menus and texts use English, the language on top of the list. Inventory search also in
    Hungarian ("Stone", "Kő")."). A line of the welcome text that starts with `{mod:id}` (also after "- " or
    "> ") is shown only when that mod is loaded; `{mod:a|b}` shows it when one of them is.
  - **Basic Settings,** fits without scrolling (each box's title in yellow starts its text): "Controls" (a short
    text about the keyboard map, Mouse Sensitivity, Keyboard Map… with Keycaps or Key Bindings… without it) and
    "Graphics", which takes the rest of the page (the text first, then graphics API, Voxy on/off, GUI scale and
    render distance). The text and the render distance tooltip take both distances from the settings: Voxy's
    from Voxy's own (120 chunks in the packs), the game's from its render distance. With Voxy on, the render
    distance is shown greyed out; switching Voxy on here sets it to 16, with Voxy already on it stays as it is. Under them "Better picture when playing without shaders": **Smooth Gradients** (cbbg on
    or off) and **Smooth Edges** (FXAA of the Vanilla Finest builds of Salt's Anti Aliasing on or off), each
    shown only when that mod is installed, applied with ✔ and listed on the last page. GUI Scale hint: "drag it to the far left for Automatic, otherwise it is set to a fixed size".
  - **Home Folders:** Modpack / Minecraft / Desktop / Documents, or one folder at a time, written into each
    mod's own setting. The preset tooltips name the files that go there, only for the installed mods
    ("Screenshots, Litematica schematics, Flashback replays and Axiom blueprints are saved in…"), and say
    whether they stay when the modpack is removed. "Good to know" is a bulleted list: why the Minecraft,
    Desktop or Documents folder is the safer choice, that each folder can be set below, and (with One World
    Folder) how to keep worlds in the launcher's folder. "Files already saved are not moved" is the Change…
    button's tooltip.
  - **Visual Style and Shaders:** the Packed Packs profile and the shader pack, with their descriptions as
    tooltips, and a preview picture for the chosen style and shader from
    `config/vanilla-finest-helper/setup/previews.zip` (made with Helper Preview Maker; the pack downloads it).
    Shaders are matched by name without version numbers, so the pictures still fit after a shader update; the
    picture is scaled to the screen's real pixels with a smooth filter. Without the zip, or for a style or
    shader that has no picture, a placeholder is shown. Every shader pack is listed, "None" first, as the
    pack's list goes from light to demanding.
  - **Ready to play:** the choices at a glance, applied with ✔.

  Texts in `config/vanilla-finest-helper/setup/` (English and Hungarian labels in the jar). The welcome text
  (`welcome.md`) and its links (`welcome.links`) are the modpack's own, kept there; the jar has neither, and
  without a text the Welcome page says which file to create. Key names in the texts follow the player's
  bindings, a combination written once and short with Multi Key Bindings ("Ctrl + F12"); `{a:<key binding
  id>}` gives the Hungarian article for the key's name ("a Home", "az Insert", "az F7").
  On 26.2, 26.1.2, 1.21.11 and 1.21.1 the folder picker is LWJGL's tinyfd; before 26.2 there is no graphics
  API to choose (a greyed-out "Graphics API: OpenGL" button) and Vulkan is never reported. On 1.21.11 (Voxy
  0.2.16) Voxy is switched off through its older renderer interface; 1.21.1 has no Voxy, and Screenshot
  Gallery 1.2 there has no folder setting, so that row is not shown.
- **Languages on the first start (with Language Reload):** the second language is the language of the
  computer's keyboard: the first layout that is not English, read from Windows' layout list, macOS's input
  sources or the Linux XKB layout. Without one it is the computer's own language. Menus stay in the first
  language (English in the packs). The Welcome page says why the language was added.
- **Shortcut in the modpack's folder:** when a folder is moved out of the modpack, a shortcut to the new
  place is left in the mod's own folder in the modpack ("Screenshots (opens the folder)"; .url on Windows,
  .webloc on macOS, .desktop on Linux). It is a file, not a folder link, so removing the modpack never
  deletes anything at the new place. It is kept up to date at start-up, when the setup screen applies its
  folders and when a folder mod's settings screen closes; it is replaced or removed when the folder changes
  again.
- **Icon row fitted to the menu** (title and pause screens): with eight icons the row is stretched between
  the left and right edges of the buttons above and below it, four icons over each half-width button, so
  the middle gap is the gap between those buttons. With any other number the row is centred and every gap
  is the gap between the half-width buttons (4 pixels on the title screen, 8 on the pause screen). While
  Flashback is recording, its pause button stays where Flashback puts it: only buttons standing side by side
  with the row count as part of it.
- **Shader Folder tooltips (all versions):** Iris Shader Folder's one-language tooltip texts are shown in
  the game's language from `"shader.tooltips"` in the helper's `<lang>.json` (English text → translation),
  in Iris's shader list and on the setup screen. A pack with a tooltip rule shows only that tooltip, without
  the pack's own description above it (packs without a rule keep theirs).
  A written `\n` in a tooltip rule is a line break, and untranslated texts are translated line by line.
- **Packed Packs profile descriptions (all versions):** resource and data pack profile descriptions are
  shown in the game's language, line by line, from `"profile.descriptions"` in the helper's `<lang>.json`
  (in Packed Packs' profile list and on the setup screen). The profile files keep the English text.
- **GUI scale (all versions):** an automatic GUI scale from the window's width (`guiscale.rules`,
  `guiscale.mode` in `config/vanilla-finest-helper.properties`; 640×360 GUI pixels on 16:9 screens). Off
  while GUI Scaler is installed; the setup screen's slider then switches GUI Scaler's own setting.
- **Folders (all versions):** where Flashback saves and lists replays (without Flashback Settings; the
  helper redirects `Flashback.getReplayFolder`) and where Axiom keeps blueprints (Axiom's own
  `blueprint.customPath` setting in `config/axiom/axiom.json`, which the helper writes). Empty means the
  mod's own folder in the instance. No settings screen of its own and no Mod Menu or Cloth Config
  dependency: the setup screen's Home Folders page sets these folders.
- **Home folders (all versions), off by default:** with `homefolders.enabled=true` in
  `config/vanilla-finest-helper.properties`, the first start of an instance points Screenshot Gallery
  (2.x), Litematica, Flashback (Flashback Settings, or the Folders setting) and Axiom at the shared
  Minecraft folder (`.minecraft`, found like One World Folder finds it). It runs once per instance and
  keeps a folder the player already chose.
- **Flashback 0.50.0** (26.3): checked and accepted by the Flashback module (replay folder).
- **Axiom 6.2:** recognised by the Folders module, so its blueprint folder shows up on the setup screen (the
  setting it writes is unchanged in 6.2.0).
- **Data packs of other pack versions (all versions):** a world made with another version of the modpack opens even
  when it holds a data pack that only that version has and that does not load here. The files listed in
  `config/vanilla-finest-helper/retired-datapacks.txt` are moved out of the world's `datapacks` folder into
  `datapacks-moved-by-vanilla-finest` before the world loads.
- **Settings icon on the older title screens** (Accessibility next to Quit Game, as in the 26.1.2 and 1.21.11
  packs): the icon stands above the Accessibility icon, beside the button over that row (in the packs: next to
  Gallery), so it does not collide with Skin Shuffle's button. When that place is taken, it goes right of
  Accessibility.
- **Packed Packs 2.4.x and 2.5.x:** profile descriptions are translated; profiles that Packed Packs 2.5 marks as
  archived are not offered on the Look page.
