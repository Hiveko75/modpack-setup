# Modpack Setup

This mod was called Vanilla Finest Helper (id `vanilla-finest-helper`) until 24 December 2026. It takes over the old
settings on the first start, and Fabric Loader leaves the old jar out when both are in the mods folder.

The players' side of the Vanilla Finest modpacks, in one Fabric mod: the setup screen, an automatic GUI
scale, and where screenshots, schematics, replays and blueprints are kept. It changes little between pack
versions.

## Setup screen (all versions)

One screen for everything the player sets, in five steps: **Welcome**, **Settings**, **Folders**, **Look**
and **Ready to play**. It opens on the first start of an instance (`setup.done=true` in
`config/modpack-setup.properties` afterwards), from the settings icon on the title and pause
screens, and from Mod Menu's Configure button.

- Drawn like Options opened from the title screen: panorama, blur, the real Minecraft logo, then a fixed
  panel of 430×262 GUI pixels with Minecraft's own buttons, sliders, font and tooltips (so resource packs
  and Enhanced Tooltips style it). On small windows the panel shrinks and the step scrolls.
- Minecraft's own settings (languages, mouse, key bindings, graphics API, render distance, GUI scale)
  apply at once, as in Options. Voxy, the two picture switches, the folders and the look are applied with ✔.
- Every other mod is optional and reached by name: Language Reload (several languages), Multi Key
  Bindings (profile name), Keycaps (Keyboard Map), Voxy, cbbg (Smooth Gradients; its settings class is
  found by its shape, since cbbg's jars rename it), Presentation Tweaks (Smooth Edges,
  its FXAA: On is High), Iris, Iris Shader Folder, Packed Packs
  (profiles), Screenshot Gallery, Litematica, Flashback (Settings), Axiom, EaseGUI (animations kept off
  this screen).
- Texts: `assets/modpack-setup/setup/<language>.json` in the jar (English, Hungarian, and since 1.1.0 Russian, Ukrainian, German, French, Spanish, Brazilian Portuguese, Italian, Polish, Czech, Dutch, Turkish, Japanese, Korean, Simplified and Traditional Chinese; those fifteen not yet checked by native speakers); a file
  with the same name in `config/modpack-setup/setup/` wins per text, so the wording changes without
  a new build. `{key:<key binding id>}` (or `{key:minihud:<hotkey>}` for malilib) shows a key's current name.
- **Welcome text:** the modpack's own, so the jar has none. The pack ships
  `config/modpack-setup/setup/welcome.md` (Markdown) and `welcome.<language>.md` for other
  languages (Vanilla Finest: `welcome.hu_hu.md`); reopen the setup screen to see a change. Without one the
  Welcome page says which file to create and where (`welcome.missing` in the language files). The links
  at the end of the text (a line of text links) are the pack's too: `welcome.links` in the pack's
  `config/modpack-setup/setup/en_us.json` (and `<language>.json` for translated labels), e.g.
  `"welcome.links": [{"label": "Discord", "url": "https://…"}]`; none in the jar.
- **Folder pointers:** when a folder is kept outside the instance (the Minecraft, Desktop or Documents
  preset, or a folder set in the mod's own settings), a shortcut is written where the files would normally
  be, e.g. `screenshots/Screenshots are in Documents - Minecraft - screenshots.url` (`.webloc` on macOS,
  `.desktop` on Linux) plus a `.txt` with the full path. Checked at start-up, when the setup screen applies
  its folders and when Litematica's, Flashback Settings' or a Cloth Config settings screen (Screenshot
  Gallery) closes. Only Modpack Setup's own files are replaced or removed (they carry a marker line); never a
  real folder link, so exporting the instance does not copy the shared files.
- Look page: "Style" is the Packed Packs profile; "Shaders" lists every shader pack in Iris's folder.
  With Iris Shader Folder installed, the list uses its filter, order, colours and tooltips
  (`config/iris_shader_folder.properties`), the same as Iris's own shader list. "None" comes first.

## Shader Folder tooltips (all versions)

Iris Shader Folder's tooltip texts are in one language. With Shader Folder 1.4.x installed, Modpack Setup
shows each text in the game's language when `<lang>.json` (in the jar or in
`config/modpack-setup/setup/`) has a `"shader.tooltips"` object that maps the English text to the
translation, in Iris's shader list and on the setup screen. Without a translation the text stays as it is.
A written `\n` in a tooltip rule becomes a line break (Shader Folder keeps each rule on one line), and a
text without a translation of its own is translated line by line.

A shader pack that has a tooltip rule there shows only that tooltip: Shader Folder would put the pack's own
description (from its `shaders/lang` file or `pack.json`) above it, and Modpack Setup leaves that out. Packs
without a rule, such as ones added by hand, keep their own description.

## Packed Packs profile descriptions (all versions)

Packed Packs keeps one description per resource or data pack profile, in one language. With Packed Packs
2.4.x or 2.5.x installed, the profile list's tooltip (and the setup screen's Style tooltip) shows each line in the
game's language when `<lang>.json` has a `"profile.descriptions"` object that maps the English line to the
translation. The profile files and Packed Packs' edit form keep the English text, so it is never saved
translated.

## GUI scale module (all versions)

An automatic GUI scale chosen from the window's width: `guiscale.rules` (`width:scale` pairs; the highest
width not wider than the window wins) and `guiscale.mode` (`auto` or a number) in
`config/modpack-setup.properties`. The default table gives 640×360 GUI pixels on every 16:9
screen (1280 → 2, 1920 → 3, 2560 → 4, 3840 → 6). It stays off while GUI Scaler is installed; the setup
screen's slider then switches GUI Scaler's own automatic setting.

The fixes for the packs' mods are a separate mod,
[Modpack Patches](https://github.com/Hiveko75/modpack-patches), which is bound to the mod
versions each pack ships.

## Data packs of other pack versions (all versions)

The worlds are shared between the versions of the modpack. Simple Datapacks copies this version's data packs into
a world and replaces the files of the same name, but a data pack that only another version has stays in the world.
If it does not load with this Minecraft version, the world cannot be opened ("Failed to load registries"), for
example a 26.1.2 world with "DnT Stronghold Overhaul LITE" in 26.3, which has the full "DnT Stronghold Overhaul".
Right before the game lists a world's data packs, the files named in
`config/modpack-setup/retired-datapacks.txt` (one per line, from the modpack) are moved from the world's
`datapacks` folder into `datapacks-moved-by-vanilla-finest` in the world folder. The log says which file was moved.
Without the list file nothing happens; a line that is not a plain file name is skipped. When a different file of the
same name was moved out earlier, both are kept (`Name (2).zip`); when it is exactly the same file, one copy is kept
there. When a link makes both folders one and the same, the data packs stay where they are, and the log says so.

## Resource pack profile after an update

An update of the modpack replaces Packed Packs' profiles, but the packs that are switched on are in the game's
`options.txt`, which belongs to the player. The modpack ships `config/packed_packs/__version.json` with version 0 as a
signal, only in the main config folder, so that every update writes it. On the next start, before the game reads its
options, Modpack Setup looks for the locked profile closest to the player's list, writes its packs into `options.txt`
and sets the version to 1. Without this step Packed Packs would apply the default profile to everyone.

- Packs the player added stay on, in their place. Packs of earlier modpack versions go: they are in
  `modpack-setup.old-resource-packs.txt` in the jar (up to 24 December 2026) or in
  `config/modpack-setup/known-resource-packs.txt`, which is brought up to date at every start. When an update of the
  list fails, that file keeps the packs of the earlier version as well, until an update of the modpack works. A pack of the
  earlier version that you add back in that time may be switched off by that update.
- When `__version.json` is missing or damaged, your list stays as it is, also when that hides an update; the next update
  applies the profile again. Only a version of 0 counts as an update.
- A list that shares less than half with every profile, or fits a profile the player made at least as well, is not
  changed.
- The game drops a pack made for another Minecraft version from the list unless `incompatibleResourcePacks` in
  `options.txt` names it too. The profile's packs are all added there; the game takes the ones that fit off again.
- Packs of the profile that the player had switched off are on again, as when the profile is selected by hand.
- In a new instance Packed Packs applies the default profile itself.

The file must not go into a modpack with a Modpack Setup (or Vanilla Finest Helper) that does not have this step.

## Version check

A folder is only handled when its mod is installed in a version the module was made for, listed per
Minecraft version in `platform/mc<version>/resources/modpack-setup.modules.properties` and
compared with the number part of the mod's version. With another version that folder is left alone and
the log says why (`Flashback replays module off: made for Flashback 0.43.6, found …`).

| Minecraft | Flashback | Axiom |
|---|---|---|
| 26.4 | 0.43.6, 0.50.x | 6.1.x, 6.2.x |
| 26.3 | 0.43.6, 0.50.x | 6.1.x, 6.2.x |
| 26.2 | 0.43.6 | 6.1.x, 6.2.x |
| 26.1.2 | 0.43.3, 0.43.6 | 6.1.x, 6.2.x |
| 1.21.11 | 0.39.10 | 6.1.x, 6.2.x |
| 1.21.1 | 0.39.10 | 6.1.x, 6.2.x |

## Home folders module (first start of an instance, off by default)

**Off by default:** screenshots, schematics, replays and blueprints stay in the
instance's own folders (each mod's default). To use the shared Minecraft folder instead, set
`homefolders.enabled=true` in `config/modpack-setup.properties`; the module then runs once
on the next start. Instances where an earlier test build already ran it keep the folders it set.

When switched on, the first time an instance starts, this module points the folder settings of three
mods at the player's shared Minecraft folder, so all instances use the same folders:

| Mod | Setting | Folder |
|---|---|---|
| Screenshot Gallery 2.x | screenshot folder, for saving and for the gallery (`customScreenshotDir`) | `<minecraft>/screenshots` |
| Litematica | custom schematic folder, switched on | `<minecraft>/schematics` |
| Flashback Settings | Flashback's replay folder (`replayFolder`) | `<minecraft>/flashback/replays` |

- `<minecraft>` is the launcher's Minecraft folder, found the way One World Folder finds it:
  `%APPDATA%\.minecraft` on Windows, `~/Library/Application Support/minecraft` on macOS,
  `~/.minecraft` on Linux. If it does not exist, nothing is changed.
- **When the launcher moves the home folder:** the Modrinth App (seen in 0.25.1) starts the game on macOS and Linux
  with a home folder of its own, `<app folder>/instance-data/home`, also with its sandbox off. `~` then means the
  user's real home folder here: the one the system keeps for the account. With the app's sandbox on nothing is
  changed, because the real home folder is closed to the game there. In the same case One World Folder, which
  would look for the worlds inside the app's data and show "Cannot find custom saves location", gets the real
  folder: `external_saves_directory` in `config/oneworldfolder/oneworldfolder.json` is set to `<minecraft>/saves`
  as long as it is missing or still `--auto-detect`. That happens on every start, also with this module off,
  and never replaces a folder you wrote there yourself.
- It runs once per instance, before the mods read their settings, and leaves the file
  `config/modpack-setup.home-folders.done`. After that it never changes these settings
  again. Delete that file to let it run once more.
- A folder the player already chose for one of these three mods is kept: a setting that names a folder which exists on this
  computer is not changed. An empty setting, or a folder that is not there, is replaced. (Axiom: see the next section.)
- Only the settings files of installed mods are changed. A missing settings file is started from
  the modpack's default for it (`config/modpack_defaults/config/`). What happens when something else saves the same file at
  that moment is described under [Settings files of other mods](#settings-files-of-other-mods).
- With Screenshot Gallery's folder set, the game saves new screenshots there and the gallery shows
  that folder. Screenshot Gallery 1.x (Minecraft 1.21.1) has no such setting.

## Folders module (Flashback, Axiom, screenshots without Screenshot Gallery)

More folders Modpack Setup sets:

| Mod | Folder | How | Versions |
|---|---|---|---|
| Flashback (without Flashback Settings) | where replays are saved and listed | Flashback has no setting, so Modpack Setup redirects `Flashback.getReplayFolder`; the folder is `folder.flashback.replays` in `config/modpack-setup.properties` | see the table above |
| Axiom | blueprint folder | Axiom's own setting: `customPath` in the `blueprint` part of `config/axiom/axiom.json` (Axiom reads it once at start-up; the folder must exist, Modpack Setup creates it) | 6.1.x, 6.2.x |
| Minecraft (without Screenshot Gallery) | where screenshots are saved | the game has no setting, so Modpack Setup redirects its save step (`Screenshot.grab`: `lambda$grab$2` on 26.4, 26.3, 26.2, `lambda$grab$0` on 26.1.2, `method_68157` on 1.21.11, `_grab` on 1.21.1); the folder is `folder.screenshots` in `config/modpack-setup.properties` | all versions |
| Essential (without Screenshot Gallery) | the folder Essential's Screenshot Manager shows | Essential has no setting either; Modpack Setup redirects `HelpersKt.getScreenshotFolder` to the same folder | 26.3; Essential 1.5.x |

- Empty means the mod's own folder in the instance (`flashback/replays`, `config/axiom/blueprints`); any
  other value is the folder to use (a full path).
- When switched on, the Home folders module sets both to the shared Minecraft folder once (see
  above). By default both stay empty (the instance's own folders).
- Axiom's folder is set once per instance. A folder already set in Axiom's settings is kept, also while its drive is not
  connected, and that counts as done too. From then on the module leaves the setting alone, also when you empty it in Axiom.
- When Axiom's folder cannot be set or `axiom.json` cannot be read, it is tried again at the next start. Until it is done, an
  empty setting in Axiom's own screen does not count as a choice and can still be filled.
- Picking a folder on the setup screen and finishing it counts as done, also **Modpack** when that was selected already, and also when
  the Home folders module is switched on later. When the folder or the note about it in `config/modpack-setup.properties`
  cannot be saved, or `axiom.json` cannot be read to check it, the log says so, and the choice may not last after a restart.
- When two games run from the same instance, Modpack Setup's own changes to this setting take turns, as long as the empty file
  `config/modpack-setup/axiom.lock` can be locked. At the start, the module skips the step while the other game has the lock
  and tries again at the next start. A choice on the setup screen tries for about one second to get it. After that, or when
  the file cannot be locked at all, Modpack Setup tries to save without the lock. Changes by both games at the same moment
  can then conflict, and one of them can be lost. Axiom's own settings screen does not use the lock.
- The setup screen's Folders page sets these folders; Mod Menu's Configure button for Modpack Setup opens the same
  screen. Axiom's own settings screen shows and changes the same Axiom setting.
- In the file, a Windows path can be written with `/` (`D:/Pictures/Minecraft`), with `\\` or with single backslashes, but
  use the same way for the whole path. The same goes for a folder on the network: `//server/share/folder` is the simplest,
  `\\server\share\folder` as Windows shows it works too, and with doubled backslashes it is `\\\\server\\share\\folder`. Use
  `/` when the name after the server starts with `#`, `!` or `=`, or with a small `u` followed by four characters from
  0-9, a-f or A-F, like `uA1b2team`.
- When `config/modpack-setup.properties` cannot be read or written, the two folders kept in it stay as they were, whatever
  is chosen on the setup screen. The log says so. Settings you change in the file while the game is running
  are normally kept when the setup screen saves; comments in the file are not. When the same setting is changed in both
  places, the setup screen's choice counts. A change saved in the last moment before the file is replaced can be lost.
- The shortcut the setup screen leaves in the modpack's folder is only removed when Modpack Setup noted it as finished and
  its content is still exactly what Modpack Setup wrote. One you changed, or another file with its name, stays, and no new
  shortcut is made while that name is taken.
- These shortcuts stay until you delete them, also when they lead to the old folder: one from an earlier version (1.0.0, 1.0.1,
  the first 1.1.0, and test builds up to 30 December 2026), one whose note could not be saved, and one that could not be read or
  removed when the folder changed, even if another program had it open only for a moment. Modpack Setup forgets such a shortcut
  rather than risk deleting a file of yours later. The log says when an old one could not be removed.
- When a second game may be making or removing the same shortcut, or a crash left that unfinished less than a minute ago, no
  shortcut is made. The folder itself still changes.
- Modpack Setup knows its shortcut only by its name and content. If you delete it and make one with exactly the same name and
  content yourself, it is taken for Modpack Setup's. A change made between the last look at the file and its removal, normally
  a tiny fraction of a second, is not noticed.
- Flashback reads the setting each time (a change counts at once); Axiom only at start-up.
- Screenshots without Screenshot Gallery: new screenshots go to the new folder at once. With Essential (26.3),
  its Screenshot Manager picks up the folder when the game starts, so it shows the new folder after a restart (the
  setup screen says so). With Screenshot Gallery 2.x installed its own setting is used and neither hook is applied;
  with Screenshot Gallery 1.x (1.21.1 pack) the row stays hidden, since its gallery would not show another folder. Essential is closed source; if its method is not found, the hook is skipped and Essential keeps its
  own folder.
- When Flashback Settings is installed (26.3, 26.2), its own setting decides the replay folder and the
  Modpack Setup's Flashback hook is not applied.
- Files are never moved: replays or blueprints already saved stay where they are.
- The Flashback hook is in its own mixin configuration (`modpack-setup.mixins.json`,
  not required), so if another mod ever loads Flashback's class too early, the hook is skipped with an
  error in the log instead of stopping the game. Axiom cannot be hooked at all: its mixin plugin loads
  Axiom's main class before other mods' mixins are prepared (that crashed an earlier test build at start-up).

## Settings files of other mods

Modpack Setup changes the folder settings of Screenshot Gallery, Litematica, Flashback Settings and Axiom. While the game is
running, the first three normally save their own file when a folder is chosen on the setup screen, in their own way. The rest of
this section is about the files Modpack Setup writes itself: in the Home folders module, always for Axiom, and for the others
when they cannot be reached in the game. It does not apply to One World Folder's settings file, which is written directly when
the game starts, without these checks.

- The file is read, the folder is changed in it, and it is replaced only if it still has the text that was read. If something
  else saved it meanwhile, or a file appeared where there was none, it is read again and only the folder is changed in the new
  content. After three tries, or when the file is suddenly gone, Modpack Setup gives up and leaves it as it is.
- A file that cannot be read, is no valid JSON, or is a link that leads nowhere is left as it is. The same goes when there is
  no file yet and the modpack's default for it cannot be read. A link to a file that is there stays a link. When it, or a link
  above it, leads somewhere else before the file is replaced, Modpack Setup stops and replaces neither file.
- When a folder could not be saved, the log says so. On the setup screen you can choose it again. The Home folders module tries
  again at the next start, except when a file of the three mods in its table is no valid JSON: then that mod is skipped for good.
- **What this cannot prevent:** the last look at the file and its replacement are two steps. Something that saves the file
  between them, normally within a tiny fraction of a second, is overwritten. Another program or mod that read the file earlier
  can also write its old content over the new folder later. When a link is changed in that same tiny moment, the folder can
  end up in the file it led to before; if Modpack Setup notices that afterwards, it counts as not saved.
- The new content goes into a file next to the old one first and then takes its place in one step. On a drive that cannot do
  this in one step, it is replaced the ordinary way, and a crash or power cut at that moment can damage or lose the file.

## Files

| File | Minecraft |
|---|---|
| `modpack-setup-*+mc26.4.jar` | 26.4 |
| `modpack-setup-*+mc26.3.jar` | 26.3 |
| `modpack-setup-*+mc26.2.jar` | 26.2 |
| `modpack-setup-*+mc26.1.2.jar` | 26.1.2 |
| `modpack-setup-*+mc1.21.11.jar` | 1.21.11 |
| `modpack-setup-*+mc1.21.1.jar` | 1.21, 1.21.1 |

The Flashback hook is in a non-required mixin configuration (`modpack-setup.mixins.json`): if
a mod ever loads Flashback's class too early, the hook is skipped (an error in the log) instead of
stopping the game.

## Building

GitHub Actions: *Build* builds every jar; *Release* builds them and publishes a release with the
version's `CHANGELOG.md` section as notes. Locally (Java 25 and 21):

```
./gradlew build -Pmc=26.3        # or 26.4, 26.2, 26.1.2 -> build/libs
./gradlew -p mc1.21.11 build     # -> mc1.21.11/build/libs
./gradlew -p mc1.21.1 build      # -> mc1.21.1/build/libs
```

The regression tests are in `tests/java` and run on all six versions, against the classes of that version. Each test
gets a game folder of its own in the temporary folder. Mods that the module works with are replaced by small stand-ins
with the same names, and nothing of the tests gets into the jars. The *SonarQube* workflow runs them before each scan and
measures with JaCoCo which lines they reach. It stops when a test fails, when a test in `tests/java` is skipped or did not run,
and when a report is missing, old, or lacks lines of a file. After the scan it compares SonarQube's coverage with the reports.

A test with parameters has to run with exactly the values that `.github/sonar/test-cases.json` lists for it, so a value that is
added, changed or taken out has to be changed there too. The check does not notice when a test without parameters is taken out
of `tests/java`; Git shows that.

To run the tests on this computer, set `JAVA_HOME_21_X64` and `JAVA_HOME_25_X64` to a Java 21 and 25:

```
bash .github/mc-gradle.sh 26.3 -Pmc=26.3 -I .github/sonar/bytecode.gradle -PanalysisTarget=26.3 analysisCoverage
./gradlew -p mc1.21.1 -I "$PWD/.github/sonar/bytecode.gradle" -PanalysisTarget=1.21.1 analysisCoverage
```

The first line works for every 26.x version, the second for 1.21.11 too. The results are in `build/sonar/<version>`: `results`
for the tests, `jacoco.xml` for the coverage. `analysisTests` instead of `analysisCoverage` runs the tests alone. On Windows
the three tests that need a link to a file or Linux file rights may be skipped when the system does not allow them.

The setup screen and the GUI scale module are written once, for 26.x, in `platform/mc26/java` (used by
the 26.4, 26.3, 26.2 and 26.1.2 builds). What differs by version is in `platform/mc<version>/java/.../setup/Compat.java`:
the folder picker (SDL3 on 26.3 and 26.4, LWJGL's tinyfd on GLFW versions), the key values malilib keeps, showing a
screen (`Minecraft.gui` from 26.2), the graphics API (OpenGL or Vulkan from 26.2, OpenGL before), drawing
calls, tooltips, links and the icon button. The 1.21.11 and 1.21.1 builds copy `platform/mc26/java` with a
short list of renames (`GuiGraphicsExtractor` → `GuiGraphics`, `extractRenderState` → `render`,
`Identifier` → `ResourceLocation` on 1.21.1, the mouse methods on 1.21.1; see their `build.gradle`). The 26.4 build copies it the same way through
`platform/mc26.4/mc26-renames.txt`: screens draw with only the `GuiGraphicsExtractor` there (mouse position and
partial tick come from it), and the in-world separator ids are taken from `Compat`.

Client-side only, needs Fabric API. Settings are in `config/modpack-setup.properties`.

## Source and licence

Modpack Setup is made for the Vanilla Finest modpacks and ships inside them; it is not published
on its own. The source is public so that players can see what it does with their folders and settings.

It is **not open source**: all rights reserved, see [LICENSE](LICENSE). Please don't copy the code into
other projects or include the mod in other modpacks without asking. Bug reports and questions are
welcome as issues.
