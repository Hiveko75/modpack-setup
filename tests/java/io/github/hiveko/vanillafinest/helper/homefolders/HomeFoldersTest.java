package io.github.hiveko.vanillafinest.helper.homefolders;

import static io.github.hiveko.vanillafinest.helper.testing.Game.json;
import static io.github.hiveko.vanillafinest.helper.testing.Game.names;
import static io.github.hiveko.vanillafinest.helper.testing.Game.read;
import static io.github.hiveko.vanillafinest.helper.testing.Game.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.moulberry.axiom.Axiom;
import io.github.hiveko.vanillafinest.helper.HelperSettings;
import io.github.hiveko.vanillafinest.helper.folders.AxiomLock;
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
import org.junit.jupiter.params.provider.ValueSource;

/** The shared folders are set once, and only when the player asked for them; the player's own choice is always kept. */
class HomeFoldersTest {
    private static final String AXIOM_DONE = "homefolders.axiom.config.done";
    private Game game;
    private Path marker;
    private Path axiom;

    @BeforeEach
    void start() throws IOException {
        game = new Game();
        marker = game.config.resolve(HomeFolders.MARKER);
        axiom = game.config.resolve("axiom/axiom.json");
        Files.createDirectories(game.minecraft());
        write(game.settings(), "homefolders.enabled=true\n");
    }

    @AfterEach
    void end() throws IOException {
        game.close();
    }

    private void startGame() {
        game.restart();
        new HomeFolders().onPreLaunch();
    }

    private void threeMods() {
        game.mod("screenshotgallery", "2.1.0").mod("litematica", "0.29").mod("flashback-settings", "1.6");
    }

    private String shared(String folder) {
        return game.minecraft().resolve(folder).toString();
    }

    private String text(String file, String key) {
        return json(game.config.resolve(file)).get(key).getAsString();
    }

    private JsonObject generic() {
        return json(game.config.resolve("litematica.json")).getAsJsonObject("Generic");
    }

    private String blueprints() {
        return json(axiom).getAsJsonObject("blueprint").get("customPath").getAsString();
    }

    // ---- the settings of three mods

    @Test
    void theThreeModsGetTheSharedFoldersOnce() {
        threeMods();
        write(game.config.resolve("modpack_defaults/config/screenshotgallery.json"), "{\"from\":\"default\",\"customScreenshotDir\":\"\"}");
        write(game.config.resolve("litematica.json"), "{\"Generic\":{\"n\":null},\"Hotkeys\":null}");
        startGame();
        assertEquals(shared("screenshots"), text("screenshotgallery.json", "customScreenshotDir"));
        assertEquals("default", text("screenshotgallery.json", "from"));
        assertEquals(shared("schematics"), generic().get("customSchematicBaseDirectory").getAsString());
        assertTrue(generic().get("customSchematicBaseDirectoryEnabled").getAsBoolean());
        assertTrue(generic().get("n").isJsonNull() && json(game.config.resolve("litematica.json")).get("Hotkeys").isJsonNull());
        assertEquals(Path.of(shared("flashback"), "replays").toString(), text("flashbacksettings.json", "replayFolder"));
        assertTrue(Files.isDirectory(game.minecraft().resolve("flashback/replays")));
        assertEquals(3, read(marker).lines().filter(line -> line.contains(game.minecraft().toString())).count());

        write(game.config.resolve("flashbacksettings.json"), "{\"replayFolder\":\"\"}");
        startGame();
        assertEquals("", text("flashbacksettings.json", "replayFolder"), "the player's own from then on");
    }

    @Test
    void aFolderThatThePlayerChoseIsKept() throws IOException {
        threeMods();
        JsonObject mine = new JsonObject();
        for (String key : new String[]{"customScreenshotDir", "replayFolder", "customSchematicBaseDirectory"}) {
            mine.addProperty(key, Files.createDirectories(game.root.resolve("mine")).toString());
        }
        mine.addProperty("customSchematicBaseDirectoryEnabled", true);
        write(game.config.resolve("screenshotgallery.json"), mine.toString());
        write(game.config.resolve("flashbacksettings.json"), mine.toString());
        JsonObject litematica = new JsonObject();
        litematica.add("Generic", mine);
        write(game.config.resolve("litematica.json"), litematica.toString());
        startGame();
        assertEquals(mine, json(game.config.resolve("screenshotgallery.json")));
        assertEquals(mine, json(game.config.resolve("flashbacksettings.json")));
        assertEquals(mine, generic());
        assertEquals(List.of(), names(game.minecraft()));
    }

    @Test
    void aFolderThatIsNotThereOrSwitchedOffIsNoChoice() {
        threeMods();
        write(game.config.resolve("screenshotgallery.json"), "{\"customScreenshotDir\":\"/of/another/computer\"}");
        write(game.config.resolve("flashbacksettings.json"), "{\"replayFolder\":\"x\\u0000y\"}");
        JsonObject off = new JsonObject();
        off.addProperty("customSchematicBaseDirectory", game.root.toString());
        JsonObject litematica = new JsonObject();
        litematica.add("Generic", off);
        write(game.config.resolve("litematica.json"), litematica.toString());
        startGame();
        assertEquals(shared("screenshots"), text("screenshotgallery.json", "customScreenshotDir"));
        assertEquals(Path.of(shared("flashback"), "replays").toString(), text("flashbacksettings.json", "replayFolder"));
        assertEquals(shared("schematics"), generic().get("customSchematicBaseDirectory").getAsString());
    }

    @Test
    void filesThatAreNoSettingsStayAndTheOthersAreStillSet() {
        threeMods();
        write(game.config.resolve("screenshotgallery.json"), "{bro");
        write(game.config.resolve("litematica.json"), "{\"Generic\":[]}");
        startGame();
        assertEquals("{bro", read(game.config.resolve("screenshotgallery.json")));
        assertEquals("{\"Generic\":[]}", read(game.config.resolve("litematica.json")));
        assertTrue(Files.exists(game.config.resolve("flashbacksettings.json")));
        assertTrue(Files.exists(marker));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.9.4", "beta", "99999999999.0"})
    void anOlderOrUnknownScreenshotGalleryHasNoSuchSetting(String version) {
        game.mod("screenshotgallery", version);
        startGame();
        assertEquals(List.of("modpack-setup.home-folders.done", "modpack-setup.properties"), names(game.config));
    }

    @Test
    void aFileThatIsInUseIsTriedAgainAtTheNextStart() {
        threeMods();
        write(game.config.resolve("litematica.json"), "{\"x\":1}");
        game.during((access, file) -> {
            if (access == Access.READ && file.endsWith("litematica.json")) throw new IOException("in use");
        });
        startGame();
        assertEquals("{\"x\":1}", read(game.config.resolve("litematica.json")));
        assertFalse(Files.exists(marker));
        game.undisturbed();
        startGame();
        assertEquals(shared("schematics"), generic().get("customSchematicBaseDirectory").getAsString());
        assertTrue(Files.exists(marker));
    }

    // ---- when nothing is to be done

    @Test
    void foldersStayInTheInstanceUnlessThePlayerAsks() {
        threeMods();
        game.mod("axiom", Game.testedVersion("axiom"));
        write(game.settings(), "x=1\n");
        startGame();
        assertEquals(List.of("modpack-setup.properties"), names(game.config));
        assertEquals("x=1\n", read(game.settings()));
    }

    @Test
    void withoutAMinecraftFolderNothingIsChanged() throws IOException {
        threeMods();
        game.mod("axiom", Game.testedVersion("axiom"));
        Files.delete(game.minecraft());
        startGame();
        assertEquals(List.of("modpack-setup.home-folders.done", "modpack-setup.properties"), names(game.config));
        assertTrue(read(marker).contains("No Minecraft folder was found"));
        assertFalse(Files.exists(game.minecraft()));
    }

    @Test
    void theMinecraftFolderIsWhereEachSystemHasIt() {
        assertEquals(game.home.resolve(".minecraft"), HomeFolders.minecraftFolder());
        game.system("Mac OS X");
        assertEquals(game.home.resolve("Library/Application Support/minecraft"), HomeFolders.minecraftFolder());
        game.system("Windows 11");
        assertTrue(HomeFolders.minecraftFolder().endsWith(".minecraft"));
        game.system("SunOS");
        assertNull(HomeFolders.minecraftFolder());
    }

    @Test
    void theOtherStepsBeforeTheStartRunToo() {
        game.mod("packed_packs", "1").mod("oneworldfolder", "1");
        write(game.config.resolve("packed_packs/profiles/resourcepacks/A.profile.json"), "{\"locked\":true,\"packIds\":[\"vanilla\"]}");
        write(game.dir.resolve("options.txt"), "resourcePacks:[\"vanilla\"]\n");
        System.setProperty("user.home", game.root.resolve("instance-data/home").toString());
        Game.reset(RealHome.class, "found", game.home.toString());
        startGame();
        assertTrue(Files.exists(game.config.resolve("packed_packs/__version.json")));
        assertEquals(shared("saves"), text("oneworldfolder/oneworldfolder.json", OneWorldFolderPath.KEY));
    }

    // ---- the two folders of the Folders module

    @Test
    void theReplayFolderIsSetOnceInThisModsSettings() {
        game.mod("flashback", Game.testedVersion("flashback"));
        startGame();
        assertEquals(Path.of(shared("flashback"), "replays").toString(), game.setting("folder.flashback.replays"));
        assertEquals("true", game.setting("homefolders.flashback.done"));
        HelperSettings.set("folder.flashback.replays", "");
        startGame();
        assertEquals("", game.setting("folder.flashback.replays"));
    }

    @Test
    void aReplayFolderThatIsSetAlreadyIsKept() {
        game.mod("flashback", Game.testedVersion("flashback"));
        HelperSettings.set("folder.flashback.replays", "/mine");
        startGame();
        assertEquals("/mine", game.setting("folder.flashback.replays"));
        assertEquals("true", game.setting("homefolders.flashback.done"));
    }

    @Test
    void aReplayFolderThatCannotBeSavedIsTriedAgain() {
        game.mod("flashback", Game.testedVersion("flashback"));
        game.during((access, file) -> {
            if (access == Access.CREATE) throw new IOException("disk full");
        });
        startGame();
        assertEquals("homefolders.enabled=true\n", read(game.settings()));
        game.undisturbed();
        startGame();
        assertEquals(Path.of(shared("flashback"), "replays").toString(), game.setting("folder.flashback.replays"));
        assertEquals("true", game.setting("homefolders.flashback.done"));
    }

    @Test
    void axiomsFolderIsSetOnce() {
        game.mod("axiom", Game.testedVersion("axiom"));
        startGame();
        assertEquals(Path.of(shared("axiom"), "blueprints").toString(), blueprints());
        assertEquals("true", game.setting(AXIOM_DONE));
        write(axiom, "{}");
        startGame();
        assertEquals("{}", read(axiom));
    }

    @Test
    void axiomsFolderFromAnEarlierVersionIsCarriedOver() {
        game.mod("axiom", Game.testedVersion("axiom"));
        String earlier = game.root.resolve("earlier").toString();
        HelperSettings.set("folder.axiom.blueprints", earlier);
        startGame();
        assertEquals(earlier, blueprints());
    }

    @Test
    void axiomsFolderWaitsForTheNextStartWhenItCannotBeSet() {
        game.mod("axiom", Game.testedVersion("axiom"));
        write(axiom, "{bro");
        startGame();
        assertEquals("{bro", read(axiom));
        assertEquals("", game.setting(AXIOM_DONE));
        write(axiom, "{}");
        startGame();
        assertEquals(Path.of(shared("axiom"), "blueprints").toString(), blueprints());
        assertEquals("true", game.setting(AXIOM_DONE));
    }

    @Test
    void axiomsFolderIsLeftToTheGameThatSetsItRightNow() {
        game.mod("axiom", Game.testedVersion("axiom"));
        try (AxiomLock other = AxiomLock.take(0)) {
            assertFalse(other.busy());
            startGame();
            assertFalse(Files.exists(axiom));
            assertEquals("", game.setting(AXIOM_DONE));
        }
        startGame();
        assertEquals("true", game.setting(AXIOM_DONE));
    }

    /** Another game's player chooses the instance's own folder between this game's first look and its lock. */
    @Test
    void axiomsFolderIsNotSetAfterAChoiceInAnotherGame() {
        game.mod("axiom", Game.testedVersion("axiom"));
        game.during((access, file) -> {
            if (access == Access.LOCK) write(game.settings(), "homefolders.enabled=true\n" + AXIOM_DONE + "=true\n");
        });
        startGame();
        assertFalse(Files.exists(axiom));
        assertEquals("true", game.setting(AXIOM_DONE));
    }

    // ---- Axiom's folder on the setup screen

    @Test
    void aChoiceOnTheScreenIsFinal() {
        game.mod("axiom", Game.testedVersion("axiom"));
        Axiom.running("");
        String mine = game.root.resolve("mine").toString();
        assertTrue(HomeFolders.chooseAxiom(mine));
        assertEquals(mine, blueprints());
        assertTrue(HomeFolders.chooseAxiom(""));
        assertEquals("", blueprints());
        startGame();
        assertEquals("", blueprints(), "the instance's own folder is a choice too");
    }

    @Test
    void choosingTheFolderThatIsSetWritesNothing() {
        game.mod("axiom", Game.testedVersion("axiom"));
        String text = "{ \"blueprint\": { \"customPath\": \"/mine\" } }";
        write(axiom, text);
        Axiom.running("/mine");
        assertTrue(HomeFolders.chooseAxiom("/mine"));
        assertEquals(text, read(axiom));
        assertEquals("true", game.setting(AXIOM_DONE));
    }

    @Test
    void theFileCountsToo() {
        game.mod("axiom", Game.testedVersion("axiom"));
        write(axiom, "{\"blueprint\":{\"customPath\":\"/set/by/another/game\"}}");
        Axiom.running("");
        assertTrue(HomeFolders.chooseAxiom(""));
        assertEquals("", blueprints());
    }

    @Test
    void aFileThatCannotBeCheckedMakesTheAnswerUncertain() {
        game.mod("axiom", Game.testedVersion("axiom"));
        write(axiom, "{bro");
        Axiom.running("/mine");
        assertFalse(HomeFolders.chooseAxiom("/mine"));
        assertEquals("{bro", read(axiom));
        assertEquals("true", game.setting(AXIOM_DONE), "the choice still counts");
    }

    @Test
    void aChoiceThatCannotBeSavedIsNone() {
        game.mod("axiom", Game.testedVersion("axiom"));
        write(axiom, "{bro");
        Axiom.running("");
        assertFalse(HomeFolders.chooseAxiom(game.root.resolve("mine").toString()));
        assertEquals("{bro", read(axiom));
        assertEquals("", Axiom.folder());
        assertEquals("", game.setting(AXIOM_DONE));
    }

    @Test
    void thePlayersChoiceDoesNotWaitForeverForAnotherGame() {
        game.mod("axiom", Game.testedVersion("axiom"));
        String mine = game.root.resolve("mine").toString();
        try (AxiomLock other = AxiomLock.take(0)) {
            assertFalse(other.busy());
            assertTrue(HomeFolders.chooseAxiom(mine));
        }
        assertEquals(mine, blueprints());
    }
}
