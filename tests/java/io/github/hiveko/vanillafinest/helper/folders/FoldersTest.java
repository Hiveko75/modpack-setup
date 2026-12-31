package io.github.hiveko.vanillafinest.helper.folders;

import static io.github.hiveko.vanillafinest.helper.testing.Game.json;
import static io.github.hiveko.vanillafinest.helper.testing.Game.read;
import static io.github.hiveko.vanillafinest.helper.testing.Game.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.moulberry.axiom.Axiom;
import io.github.hiveko.vanillafinest.helper.folders.Folders.Seeded;
import io.github.hiveko.vanillafinest.helper.testing.Game;
import io.github.hiveko.vanillafinest.helper.testing.Links;
import io.github.hiveko.vanillafinest.helper.testing.LoadedAgain;
import io.github.hiveko.vanillafinest.helper.testing.StagedDisk.Access;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Axiom's own settings file and its settings in memory, and the two folders kept in this mod's settings. */
class FoldersTest {
    private static final String OLD = "/old/folder";
    private Game game;
    private Path file;
    private Path preset;
    private String chosen;

    @BeforeEach
    void start() {
        game = new Game().mod("axiom", Game.testedVersion("axiom"));
        file = game.config.resolve("axiom/axiom.json");
        preset = game.config.resolve("modpack_defaults/config/axiom/axiom.json");
        chosen = game.root.resolve("blueprints/mine").toString();
        Axiom.running(OLD);
    }

    @AfterEach
    void end() throws IOException {
        game.close();
    }

    private static JsonObject parse(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private String inFile() {
        return json(file).getAsJsonObject("blueprint").get("customPath").getAsString();
    }

    private static String with(String folder) {
        JsonObject blueprint = new JsonObject();
        blueprint.addProperty("customPath", folder);
        JsonObject json = new JsonObject();
        json.add("blueprint", blueprint);
        return json.toString();
    }

    // ---- reading

    @Test
    void theFolderIsReadFromTheFileElseFromTheModpacksDefault() {
        assertEquals("", Folders.value(Folders.AXIOM));
        assertEquals(Optional.of(""), Folders.axiomSaved());
        write(preset, with(" /preset "));
        assertEquals("/preset", Folders.value(Folders.AXIOM));
        write(file, with("/mine"));
        assertEquals("/mine", Folders.value(Folders.AXIOM));
        assertEquals(Optional.of("/mine"), Folders.axiomSaved());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{bro", "[]", "", "{\"blueprint\":1}", "{\"blueprint\":null}", "{\"blueprint\":{\"customPath\":null}}",
        "{\"blueprint\":{\"customPath\":[]}}"})
    void somethingUnexpectedIsNoAnswer(String text) {
        write(file, text);
        assertEquals("", Folders.value(Folders.AXIOM));
        assertEquals(Optional.empty(), Folders.axiomSaved());
        assertEquals(Seeded.PENDING, Folders.seedAxiom(chosen, () -> true));
        assertEquals(text, read(file));
        assertEquals(OLD, Axiom.folder());
    }

    @Test
    void whileAxiomRunsItsMemoryCounts() {
        write(file, with("/file"));
        assertEquals(OLD, Folders.current(Folders.AXIOM));
        Axiom.running(null);
        assertEquals("/file", Folders.current(Folders.AXIOM));
        Axiom.different();
        assertEquals("/file", Folders.current(Folders.AXIOM), "another version of Axiom");
    }

    /** The class of Axiom is there before its settings are, so both are loaded once more for this. */
    @Test
    void whileAxiomStartsTheFileCounts() throws Exception {
        write(file, with("/file"));
        System.setProperty(Axiom.STARTING, "true");
        try (LoadedAgain again = new LoadedAgain("com.moulberry.axiom.", "io.github.hiveko.vanillafinest.helper.")) {
            assertNull(again.loadClass("com.moulberry.axiom.Axiom").getField("configuration").get(null));
            Class<?> folders = again.loadClass(Folders.class.getName());
            Object axiom = folders.getField("AXIOM").get(null);
            assertEquals("/file", folders.getMethod("current", axiom.getClass()).invoke(null, axiom));
            Files.delete(file);
            write(preset, "{\"from\":\"default\"}");
            assertEquals(true, folders.getMethod("set", axiom.getClass(), String.class).invoke(null, axiom, chosen));
        } finally {
            System.clearProperty(Axiom.STARTING);
        }
        assertEquals(chosen, inFile());
        assertEquals("default", json(file).get("from").getAsString());
    }

    @Test
    void withoutAxiomItsMemoryIsNotLookedFor() throws IOException {
        game.close();
        game = new Game();
        Axiom.running(OLD);
        assertEquals("", Folders.current(Folders.AXIOM));
    }

    // ---- what the player chooses

    @Test
    void aChoiceIsSavedInTheFileAndInMemory() {
        write(file, "{\"n\":null,\"blueprint\":{\"customPath\":\"\",\"p\":null}}");
        assertTrue(Folders.set(Folders.AXIOM, " " + chosen + " "));
        JsonObject expected = parse("{\"n\":null,\"blueprint\":{\"p\":null}}");
        expected.getAsJsonObject("blueprint").addProperty("customPath", chosen);
        assertEquals(expected, json(file));
        assertEquals(chosen, Axiom.folder());
        assertTrue(Files.isDirectory(Path.of(chosen)), "Axiom only takes a folder that is there");
        assertTrue(Folders.set(Folders.AXIOM, null));
        assertEquals("", inFile());
        assertEquals("", Axiom.folder());
    }

    @Test
    void aChoiceIsAlsoSavedWithoutAxiomInMemory() {
        Axiom.different();
        write(preset, "{\"from\":\"default\"}");
        assertTrue(Folders.set(Folders.AXIOM, chosen));
        assertEquals(chosen, inFile());
        assertEquals("default", json(file).get("from").getAsString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{bro", "[]", "{\"blueprint\":[]}"})
    void aChoiceIsRefusedWhenTheFileIsNoSettings(String text) {
        write(file, text);
        assertFalse(Folders.set(Folders.AXIOM, chosen));
        assertEquals(text, read(file));
        assertEquals(OLD, Axiom.folder(), "so that the player can choose again");
    }

    @Test
    void aChoiceIsRefusedWhenItsFolderCannotBeMade() {
        Path inTheWay = write(game.root.resolve("file"), "x");
        assertFalse(Folders.set(Folders.AXIOM, inTheWay.resolve("sub").toString()));
        assertFalse(Folders.set(Folders.AXIOM, "x\0y"));
        assertFalse(Files.exists(file));
        assertEquals(OLD, Axiom.folder());
    }

    @Test
    void theTwoOtherFoldersAreKeptInThisModsSettings() {
        assertTrue(Folders.set(Folders.SCREENSHOTS, " " + chosen));
        assertEquals(chosen, game.setting("folder.screenshots"));
        assertEquals(chosen, Folders.value(Folders.SCREENSHOTS));
        assertEquals(chosen, Folders.current(Folders.SCREENSHOTS));
        assertEquals(chosen, Folders.override(Folders.SCREENSHOTS).toString());
        assertTrue(Files.isDirectory(Path.of(chosen)));
        assertNull(Folders.override(Folders.FLASHBACK), "not set: the mod's own folder");
        game.during((access, path) -> {
            if (access == Access.CREATE) throw new IOException("disk full");
        });
        assertFalse(Folders.set(Folders.FLASHBACK, chosen));
        assertEquals("", Folders.value(Folders.FLASHBACK));
    }

    @Test
    void aFolderThatCannotBeUsedIsNotUsed() {
        for (String folder : new String[]{"relative/folder", "x\0y", write(game.root.resolve("file"), "x").resolve("sub").toString()}) {
            Folders.set(Folders.FLASHBACK, folder);
            assertNull(Folders.override(Folders.FLASHBACK), folder);
        }
    }

    // ---- which folders, and where

    @Test
    void aFolderIsOnlyHandledInAVersionItWasMadeFor() {
        assertTrue(Folders.AXIOM.active());
        assertFalse(Folders.FLASHBACK.active());
        game.mod("flashback", Game.testedVersion("flashback")).mod("minecraft", Game.testedVersion("minecraft.screenshots"));
        assertTrue(Folders.FLASHBACK.active() && Folders.SCREENSHOTS.active());
        game.mod("flashback-settings", "1").mod("screenshotgallery", "2.0");
        assertFalse(Folders.FLASHBACK.active() || Folders.SCREENSHOTS.active(), "these have settings of their own");
        game.mod("axiom", "1.0.0");
        assertFalse(Folders.AXIOM.active());
    }

    @Test
    void theSharedFolderIsInTheLaunchersFolder() {
        assertEquals(game.minecraft().resolve("axiom/blueprints"), Folders.AXIOM.shared());
        game.system("SunOS");
        assertNull(Folders.AXIOM.shared());
    }

    // ---- set by itself at the first start

    @Test
    void anEmptySettingIsFilledOnce() {
        for (String text : new String[]{"{\"n\":null}", "{\"n\":null,\"blueprint\":{\"p\":null}}", "{\"n\":null,\"blueprint\":{\"p\":null,\"customPath\":\" \"}}"}) {
            write(file, text);
            Axiom.running("");
            assertEquals(Seeded.SET, Folders.seedAxiom(chosen, () -> true));
            assertEquals(chosen, inFile());
            assertTrue(json(file).has("n") && json(file).get("n").isJsonNull());
            assertEquals(text.contains("\"p\""), json(file).getAsJsonObject("blueprint").has("p"));
            assertEquals(chosen, Axiom.folder());
            assertEquals(Seeded.KEPT, Folders.seedAxiom("/another", () -> true));
            assertEquals(chosen, inFile());
        }
    }

    @Test
    void withoutAFileItStartsFromTheDefault() {
        write(preset, "{\"from\":\"default\"}");
        assertEquals(Seeded.SET, Folders.seedAxiom(chosen, () -> true));
        assertEquals("default", json(file).get("from").getAsString());
        assertEquals("{\"from\":\"default\"}", read(preset));
    }

    @Test
    void thePlayersFolderIsKeptAlsoWhenItIsNotThereNow() {
        write(file, with("/drive/not/connected"));
        assertEquals(Seeded.KEPT, Folders.seedAxiom(chosen, () -> true));
        assertEquals("/drive/not/connected", inFile());
        assertEquals(OLD, Axiom.folder());
    }

    @Test
    void nothingIsDoneWhenTheStepIsNotOpen() {
        write(file, "{}");
        assertEquals(Seeded.PENDING, Folders.seedAxiom(chosen, () -> false));
        AtomicInteger asked = new AtomicInteger();
        assertEquals(Seeded.PENDING, Folders.seedAxiom(chosen, () -> asked.incrementAndGet() == 1), "closed in the last moment");
        assertEquals("{}", read(file));
        assertEquals(OLD, Axiom.folder());
    }

    @Test
    void aFolderChosenMeanwhileIsKept() {
        write(file, "{}");
        AtomicInteger created = new AtomicInteger();
        game.during((access, path) -> {
            if (access == Access.CREATE && created.incrementAndGet() == 1) write(file, with("/chosen/in/another/game"));
        });
        assertEquals(Seeded.KEPT, Folders.seedAxiom(chosen, () -> true));
        assertEquals("/chosen/in/another/game", inFile());
        assertEquals(1, created.get(), "decided again on the new content");
    }

    @Test
    void otherSettingsSavedMeanwhileAreKept() {
        write(file, "{\"o\":1}");
        AtomicInteger created = new AtomicInteger();
        game.during((access, path) -> {
            if (access == Access.CREATE && created.incrementAndGet() == 1) write(file, "{\"o\":2}");
        });
        assertEquals(Seeded.SET, Folders.seedAxiom(chosen, () -> true));
        assertEquals(2, json(file).get("o").getAsInt());
        assertEquals(chosen, inFile());
        assertEquals(2, created.get());
    }

    @Test
    void givesUpWhenSomethingKeepsChangingTheFile() {
        write(file, "{\"o\":0}");
        AtomicInteger created = new AtomicInteger();
        game.during((access, path) -> {
            if (access == Access.CREATE) write(file, "{\"o\":" + created.incrementAndGet() + "}");
        });
        assertEquals(Seeded.PENDING, Folders.seedAxiom(chosen, () -> true));
        assertEquals("{\"o\":3}", read(file));
        assertEquals(OLD, Axiom.folder());
    }

    /** In use at the first look, and when the content is compared before the file is replaced. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void aFileThatCannotBeReadIsLeftForTheNextStart(int from) {
        write(file, "{\"o\":1}");
        AtomicInteger reads = new AtomicInteger();
        game.during((access, path) -> {
            if (access == Access.READ && reads.incrementAndGet() >= from) throw new IOException("in use");
        });
        assertEquals(Seeded.PENDING, Folders.seedAxiom(chosen, () -> true));
        assertEquals("{\"o\":1}", read(file));
        assertEquals(OLD, Axiom.folder());
        game.undisturbed();
        assertEquals(Seeded.SET, Folders.seedAxiom(chosen, () -> true));
    }

    @Test
    void aFolderThatCannotBeMadeIsLeftForTheNextStart() {
        write(file, "{}");
        assertEquals(Seeded.PENDING, Folders.seedAxiom(write(game.root.resolve("x"), "").resolve("sub").toString(), () -> true));
        assertEquals("{}", read(file));
    }

    /** The link leads elsewhere when the step is asked for the first time, for the second time, and when the file is replaced. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void whenTheLinkLeadsElsewhereTheStepStaysOpen(int moment) {
        Path a = game.root.resolve("a");
        Path b = game.root.resolve("b");
        write(a.resolve("axiom.json"), "{\"o\":1}");
        write(b.resolve("axiom.json"), "{\"o\":1}");
        Path link = Links.folder(file.getParent(), a);
        AtomicInteger asked = new AtomicInteger();
        game.during((access, path) -> {
            if (moment == 3 && access == Access.MOVE) Links.redirect(link, b);
        });
        assertEquals(Seeded.PENDING, Folders.seedAxiom(chosen, () -> {
            if (asked.incrementAndGet() == moment) Links.redirect(link, b);
            return true;
        }));
        assertEquals("{\"o\":1}", read(b.resolve("axiom.json")));
        if (moment == 1) assertEquals("{\"o\":1}", read(a.resolve("axiom.json")));
        assertEquals(OLD, Axiom.folder());

        game.undisturbed();
        assertEquals(Seeded.SET, Folders.seedAxiom(chosen, () -> true), "the next start is about the new place");
        assertTrue(read(b.resolve("axiom.json")).contains("customPath"));
    }
}
