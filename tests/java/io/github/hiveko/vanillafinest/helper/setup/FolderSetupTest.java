package io.github.hiveko.vanillafinest.helper.setup;

import static io.github.hiveko.vanillafinest.helper.testing.Game.json;
import static io.github.hiveko.vanillafinest.helper.testing.Game.names;
import static io.github.hiveko.vanillafinest.helper.testing.Game.read;
import static io.github.hiveko.vanillafinest.helper.testing.Game.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.moulberry.axiom.Axiom;
import io.github.hiveko.vanillafinest.helper.setup.FolderSetup.Row;
import io.github.hiveko.vanillafinest.helper.testing.Game;
import io.github.hiveko.vanillafinest.helper.testing.StagedDisk.Access;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** The Folders page writes into each mod's own settings, here into their files: the mods themselves are not running. */
class FolderSetupTest {
    private Game game;
    private String mine;

    @BeforeEach
    void start() throws IOException {
        game = new Game();
        mine = game.root.resolve("mine").toString();
        Texts.english();
    }

    @AfterEach
    void end() throws IOException {
        Texts.use(new JsonObject());
        game.close();
    }

    private void modsWithSettings() {
        game.mod("screenshotgallery", "2.1").mod("litematica", "0.29").mod("flashback", "1").mod("flashback-settings", "1.6")
                .mod("axiom", Game.testedVersion("axiom"));
    }

    /** The files with the settings of the four rows. */
    private Path file(Row row) {
        return game.config.resolve(switch (row) {
            case SCREENSHOTS -> "screenshotgallery.json";
            case SCHEMATICS -> "litematica.json";
            case REPLAYS -> "flashbacksettings.json";
            case BLUEPRINTS -> "axiom/axiom.json";
        });
    }

    private int shortcuts(Row row) {
        return names(FolderSetup.effective(row, "")).size();
    }

    @ParameterizedTest
    @EnumSource(Row.class)
    void aFolderIsWrittenIntoTheModsFileAndReadBack(Row row) {
        modsWithSettings();
        write(file(row), "{\"n\":null}");
        assertTrue(FolderSetup.available(row));
        assertEquals("", FolderSetup.read(row));
        FolderSetup.write(row, " " + mine + " ");
        assertEquals(mine, FolderSetup.read(row));
        assertTrue(json(file(row)).get("n").isJsonNull());
        assertTrue(Files.isDirectory(Path.of(mine)));
        assertEquals(1, shortcuts(row));
        FolderSetup.write(row, null);
        assertEquals("", FolderSetup.read(row));
        assertEquals(0, shortcuts(row));
    }

    @ParameterizedTest
    @EnumSource(Row.class)
    void aDamagedFileStaysAndGetsNoShortcut(Row row) {
        modsWithSettings();
        write(file(row), "{bro");
        assertEquals("", FolderSetup.read(row));
        FolderSetup.write(row, mine);
        assertEquals("{bro", read(file(row)));
        assertEquals(0, shortcuts(row));
    }

    @Test
    void litematicasPartIsMadeOrKeptAndNeverReplaced() {
        modsWithSettings();
        Path file = file(Row.SCHEMATICS);
        write(file, "{\"Generic\":{\"k\":null,\"customSchematicBaseDirectory\":\"/off\"}}");
        assertEquals("", FolderSetup.read(Row.SCHEMATICS), "its switch is off");
        FolderSetup.write(Row.SCHEMATICS, mine);
        assertTrue(json(file).getAsJsonObject("Generic").get("k").isJsonNull());
        assertEquals(mine, FolderSetup.read(Row.SCHEMATICS));
        FolderSetup.write(Row.SCHEMATICS, "");

        write(file, "{\"Generic\":[1]}");
        FolderSetup.write(Row.SCHEMATICS, mine);
        assertEquals("{\"Generic\":[1]}", read(file));
        assertEquals(0, shortcuts(Row.SCHEMATICS));
    }

    @Test
    void withoutTheirSettingsModsThisModKeepsTheFolders() {
        game.mod("minecraft", Game.testedVersion("minecraft.screenshots")).mod("flashback", Game.testedVersion("flashback"));
        for (Row row : List.of(Row.SCREENSHOTS, Row.REPLAYS)) {
            assertTrue(FolderSetup.available(row));
            FolderSetup.write(row, mine);
            assertEquals(mine, FolderSetup.read(row));
            assertEquals(1, shortcuts(row));
        }
        assertEquals(mine, game.setting("folder.screenshots"));
        assertEquals(mine, game.setting("folder.flashback.replays"));
        assertFalse(FolderSetup.available(Row.SCHEMATICS) || FolderSetup.available(Row.BLUEPRINTS));
    }

    @Test
    void aSettingThatCannotBeSavedStaysAsItWasWithoutAShortcut() {
        game.mod("minecraft", Game.testedVersion("minecraft.screenshots")).mod("flashback", Game.testedVersion("flashback"));
        game.during((access, file) -> {
            if (access == Access.CREATE && !file.getParent().equals(FolderSetup.effective(Row.SCREENSHOTS, ""))) throw new IOException("disk full");
        });
        for (Row row : List.of(Row.SCREENSHOTS, Row.REPLAYS)) {
            FolderSetup.write(row, mine);
            assertEquals("", FolderSetup.read(row));
            assertEquals(List.of(), names(game.dir.resolve(row.sub)));
        }
    }

    @Test
    void aFolderThatCannotBeMadeIsNotSet() {
        modsWithSettings();
        for (String folder : new String[]{write(game.root.resolve("file"), "x").resolve("sub").toString(), "x\0y"}) {
            FolderSetup.write(Row.SCHEMATICS, folder);
            assertFalse(Files.exists(file(Row.SCHEMATICS)));
        }
    }

    @Test
    void keepingAFolderIsOnlyAChoiceForAxiom() {
        modsWithSettings();
        Axiom.running(mine);
        assertTrue(FolderSetup.keep(Row.SCHEMATICS, mine));
        assertFalse(Files.exists(game.settings()));
        write(file(Row.BLUEPRINTS), "{bro");
        assertFalse(FolderSetup.keep(Row.BLUEPRINTS, mine), "the file cannot be checked");
        write(file(Row.BLUEPRINTS), "{}");
        assertTrue(FolderSetup.keep(Row.BLUEPRINTS, " " + mine));
        assertEquals(mine, FolderSetup.read(Row.BLUEPRINTS));
        assertTrue(FolderSetup.keep(Row.BLUEPRINTS, null));
        assertEquals("", FolderSetup.read(Row.BLUEPRINTS));
    }
}
