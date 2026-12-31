package io.github.hiveko.vanillafinest.helper;

import static io.github.hiveko.vanillafinest.helper.testing.Game.json;
import static io.github.hiveko.vanillafinest.helper.testing.Game.names;
import static io.github.hiveko.vanillafinest.helper.testing.Game.read;
import static io.github.hiveko.vanillafinest.helper.testing.Game.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.hiveko.vanillafinest.helper.testing.Game;
import io.github.hiveko.vanillafinest.helper.testing.Links;
import io.github.hiveko.vanillafinest.helper.testing.StagedDisk;
import io.github.hiveko.vanillafinest.helper.testing.StagedDisk.Access;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The list of resource packs after an update of the modpack, and how a file is replaced. */
class ResourcePackUpdateTest {
    private static final String FAILED = "# The last update of the resource pack list failed";
    private Game game;
    private Path options;
    private Path version;
    private Path known;

    @BeforeEach
    void start() {
        game = new Game();
        options = game.dir.resolve("options.txt");
        version = game.config.resolve("packed_packs/__version.json");
        known = game.config.resolve("modpack-setup/known-resource-packs.txt");
        // the updated modpack: B is new, Old is gone
        profile("Finest", true, "vanilla", "file/A.zip", "file/B.zip");
        write(version, "{\"version\": 0}");
        write(known, "file/A.zip\nfile/Old.zip\nvanilla\n");
        options("vanilla", "file/A.zip", "file/Old.zip");
    }

    @AfterEach
    void end() throws IOException {
        game.close();
    }

    /** A profile of Packed Packs; the packs lowest first, as in options.txt. */
    private void profile(String name, boolean locked, String... packs) {
        JsonArray ids = new JsonArray();
        for (int i = packs.length - 1; i >= 0; i--) {
            ids.add(packs[i]);
            if (packs[i].startsWith("file/")) write(game.dir.resolve("resourcepacks").resolve(packs[i].substring(5)), "");
        }
        JsonObject json = new JsonObject();
        json.addProperty("locked", locked);
        json.add("packIds", ids);
        write(profileFile(name), json.toString());
    }

    private Path profileFile(String name) {
        return game.config.resolve("packed_packs/profiles/resourcepacks").resolve(name + ".profile.json");
    }

    private static String list(String... packs) {
        return new Gson().toJson(packs);
    }

    private void options(String... packs) {
        write(options, "fov:0.5\nresourcePacks:" + list(packs) + "\nincompatibleResourcePacks:[\"file/Mine.zip\"]\nlang:hu_hu\n");
    }

    private void start(String... expected) {
        ResourcePackUpdate.run(game.dir, game.config);
        assertEquals("resourcePacks:" + list(expected),
                read(options).lines().filter(line -> line.startsWith("resourcePacks:")).findFirst().orElseThrow());
    }

    private void assertUntouched() {
        String before = read(options);
        ResourcePackUpdate.run(game.dir, game.config);
        assertEquals(before, read(options));
    }

    // ---- after an update

    @Test
    void theUpdatedProfileIsSwitchedOn() {
        start("vanilla", "file/A.zip", "file/B.zip");
        assertEquals("fov:0.5\nresourcePacks:" + list("vanilla", "file/A.zip", "file/B.zip")
                + "\nincompatibleResourcePacks:" + list("file/Mine.zip", "file/A.zip", "file/B.zip") + "\nlang:hu_hu\n", read(options));
        assertEquals(1, json(version).get("version").getAsInt());
        assertEquals("file/A.zip\nfile/B.zip\nvanilla\n", read(known));
        assertUntouched();
    }

    @Test
    void thePlayersOwnPacksStayWhereTheyWere() {
        options("vanilla", "file/Low.zip", "file/A.zip", "file/Middle.zip", "file/Old.zip", "file/Top.zip");
        start("vanilla", "file/Low.zip", "file/A.zip", "file/Middle.zip", "file/B.zip", "file/Top.zip");
    }

    @Test
    void aListThatIsThePlayersOwnStays() {
        options("vanilla", "file/X.zip", "file/Y.zip");
        assertUntouched();
        assertEquals(1, json(version).get("version").getAsInt(), "Packed Packs would apply the default otherwise");
    }

    @Test
    void aProfileOfThePlayersThatFitsAsWellCounts() {
        options("vanilla", "file/A.zip", "file/B.zip");
        profile("Mine", false, "vanilla", "file/B.zip", "file/A.zip");
        assertUntouched();
    }

    @Test
    void switchedOffAndDamagedProfilesDoNotCount() {
        write(profileFile("Broken"), "{bro");
        write(profileFile("List"), "[]");
        write(profileFile("Empty"), "{\"locked\":true}");
        write(profileFile("Text"), "{\"locked\":true,\"packIds\":\"vanilla\"}");
        write(profileFile("Off"), "{\"locked\":true,\"inactive\":true,\"packIds\":[\"file/A.zip\",\"file/Old.zip\",\"vanilla\"]}");
        start("vanilla", "file/A.zip", "file/B.zip");
        assertFalse(read(known).contains("Old"));
    }

    @Test
    void packsThatOnlyAnotherEditionHasAreLeftOut() throws IOException {
        Files.delete(game.dir.resolve("resourcepacks/B.zip"));
        start("vanilla", "file/A.zip");
    }

    @Test
    void nothingIsDoneWithoutProfilesOfTheModpack() throws IOException {
        profile("Finest", false, "vanilla", "file/A.zip", "file/B.zip");
        assertUntouched();
        write(profileFile("Finest"), "{\"locked\":true,\"packIds\":[{}]}");
        assertUntouched();
        Files.delete(profileFile("Finest"));
        Files.delete(profileFile("Finest").getParent());
        assertUntouched();
        assertEquals("{\"version\": 0}", read(version));
    }

    @Test
    void aNewInstanceIsLeftToPackedPacks() throws IOException {
        write(options, "fov:0.5\n");
        assertUntouched();
        write(version, "damaged");
        assertUntouched();
        Files.delete(options);
        ResourcePackUpdate.run(game.dir, game.config);
        assertFalse(Files.exists(options));
        assertEquals("damaged", read(version));
    }

    @Test
    void theListIsFoundInTheFirstLineAndWithWindowsLineEnds() {
        write(options, "resourcePacks:" + list("vanilla", "file/A.zip") + "\r\nfov:0.5\r\n");
        ResourcePackUpdate.run(game.dir, game.config);
        assertEquals("incompatibleResourcePacks:" + list("file/A.zip", "file/B.zip") + "\nresourcePacks:"
                + list("vanilla", "file/A.zip", "file/B.zip") + "\r\nfov:0.5\r\n", read(options));
    }

    @Test
    void packedPacksOpensWithTheSameProfile() {
        profile("Cost $1", true, "vanilla", "file/A.zip", "file/Old.zip");
        Path settings = write(game.config.resolve("packed_packs/config.json"),
                "{\"resourcepacks\": {\"x\": 1, \"lastViewedProfile\": \"a \\\"b\\\"\"}, \"datapacks\": {\"lastViewedProfile\": \"stays\"}}");
        ResourcePackUpdate.run(game.dir, game.config);
        assertEquals("{\"resourcepacks\": {\"x\": 1, \"lastViewedProfile\": \"Cost $1\"}, \"datapacks\": {\"lastViewedProfile\": \"stays\"}}",
                read(settings));
    }

    // ---- the version file

    @ParameterizedTest
    @ValueSource(strings = {"{\"version\":0}", "{\"version\":0.0}", "{\"version\":0e5}", "{\"version\":-0}"})
    void zeroMeansAnUpdate(String text) {
        write(version, text);
        start("vanilla", "file/A.zip", "file/B.zip");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "[]", "{}", "{\"version\":null}", "{\"version\":\"0\"}", "{\"version\":true}", "{\"version\":[0]}",
        "{\"version\":0.5}", "{\"version\":4294967296}", "{\"version\":1e10000}"})
    void aDamagedVersionFileLeavesTheListAlone(String text) {
        write(version, text);
        assertUntouched();
        assertEquals(1, json(version).get("version").getAsInt());
        assertTrue(read(known).startsWith(FAILED), "it can hide an update: Old is still on");
        assertTrue(read(known).contains("file/Old.zip\n") && read(known).contains("file/B.zip\n"));
    }

    @Test
    void aMissingVersionFileLeavesTheListAlone() throws IOException {
        Files.delete(version);
        write(known, "file/A.zip\nfile/B.zip\nvanilla\n");
        assertUntouched();
        assertEquals(1, json(version).get("version").getAsInt());
        assertEquals("file/A.zip\nfile/B.zip\nvanilla\n", read(known), "nothing was hidden");
    }

    @Test
    void anOrdinaryStartOnlyRemembersThePacks() {
        write(version, "{\"version\":1}");
        assertUntouched();
        assertEquals("{\"version\":1}", read(version));
        assertEquals("file/A.zip\nfile/B.zip\nvanilla\n", read(known));
    }

    // ---- an update that fails

    @Test
    void theNextUpdateStillKnowsThePacksFromBeforeAFailedOne() {
        write(options, "resourcePacks:[broken\n");
        assertUntouched();
        assertEquals(1, json(version).get("version").getAsInt());
        assertTrue(read(known).startsWith(FAILED));

        String kept = read(known);
        options("vanilla", "file/A.zip", "file/Old.zip");
        assertUntouched();
        assertEquals(kept, read(known), "an ordinary start does not forget them");

        write(version, "{\"version\":0}");
        start("vanilla", "file/A.zip", "file/B.zip");
        assertEquals("file/A.zip\nfile/B.zip\nvanilla\n", read(known));
    }

    @Test
    void optionsThatCannotBeReadCountAsAFailedUpdate() {
        String before = read(options);
        StagedDisk.Step locked = (access, file) -> {
            if (access == Access.READ && file.equals(options)) throw new IOException("in use");
        };
        ResourcePackUpdate.run(StagedDisk.on(game.dir, locked), game.config);
        assertEquals(before, read(options));
        assertTrue(read(known).startsWith(FAILED));

        write(version, "damaged");
        ResourcePackUpdate.run(StagedDisk.on(game.dir, locked), game.config);
        assertEquals(1, json(version).get("version").getAsInt(), "there is a list, it only cannot be read");
    }

    @Test
    void optionsThatCannotBeWrittenStayWhole() {
        String before = read(options);
        ResourcePackUpdate.run(StagedDisk.on(game.dir, (access, file) -> {
            if (access == Access.MOVE) throw new IOException("in use");
        }), game.config);
        assertEquals(before, read(options));
        assertEquals(List.of("config", "options.txt", "resourcepacks"), names(game.dir));
        assertTrue(read(known).startsWith(FAILED));
    }

    @Test
    void theListIsUpdatedAlsoWhenPackedPacksSettingsCannotBeWritten() {
        Path settings = write(game.config.resolve("packed_packs/config.json"), "{\"resourcepacks\":{\"lastViewedProfile\":\"Other\"}}");
        ResourcePackUpdate.run(game.dir, StagedDisk.on(game.config, (access, file) -> {
            if (access == Access.MOVE && file.equals(settings)) throw new IOException("in use");
        }));
        assertTrue(read(options).contains("file/B.zip"));
        assertTrue(read(settings).contains("Other"));
        assertFalse(read(known).startsWith(FAILED));
    }

    @Test
    void aVersionFileThatCannotBeWrittenDoesNotStopTheStart() {
        ResourcePackUpdate.run(game.dir, StagedDisk.on(game.config, (access, file) -> {
            if (access == Access.MOVE) throw new IOException("in use");
        }));
        assertEquals("{\"version\": 0}", read(version));
        assertTrue(read(known).contains("file/Old.zip"));
    }

    @Test
    void profilesThatCannotBeListedChangeNothing() {
        String before = read(options);
        ResourcePackUpdate.run(game.dir, StagedDisk.on(game.config, (access, file) -> {
            if (access == Access.LIST) throw new IOException("in use");
        }));
        assertEquals(before, read(options));
    }

    // ---- replacing a file

    @Test
    void aSaveThatFailsLeavesTheOldFileWhole() {
        Path file = write(game.config.resolve("x.txt"), "old");
        for (Access failing : List.of(Access.CREATE, Access.WRITE, Access.CLOSE, Access.MOVE)) {
            AtomicInteger times = new AtomicInteger();
            Path staged = StagedDisk.on(file, (access, path) -> {
                if (access == failing && times.incrementAndGet() == (failing == Access.WRITE ? 2 : 1)) throw new IOException("disk full");
            });
            assertThrows(IOException.class, () -> ResourcePackUpdate.write(staged, "the new text of the file"));
            assertEquals("old", read(file));
        }
        assertThrows(IOException.class, () -> ResourcePackUpdate.write(file, "not text: \ud800"));
        assertEquals("old", read(file));
        assertEquals(List.of("packed_packs", "modpack-setup", "x.txt").stream().sorted().toList(), names(game.config));
    }

    @Test
    void theOldFileStaysWhenItIsNotAllowedAnyMore() throws IOException {
        Path file = write(game.root.resolve("x/x.txt"), "old");
        assertFalse(ResourcePackUpdate.write(file, "new", () -> {
            assertEquals("old", read(file));
            assertEquals(2, names(file.getParent()).size(), "the new one is ready next to it");
            return false;
        }));
        assertEquals("old", read(file));
        assertEquals(List.of("x.txt"), names(file.getParent()));
        assertTrue(ResourcePackUpdate.write(file, "new ő", () -> true));
        assertEquals("new ő", read(file));
    }

    @Test
    void aDiskThatCannotReplaceInOneStepIsWrittenTheOrdinaryWay() throws IOException {
        Path file = write(game.root.resolve("x/x.txt"), "old");
        AtomicInteger moves = new AtomicInteger();
        ResourcePackUpdate.write(StagedDisk.on(file, (access, path) -> {
            if (access == Access.MOVE && moves.incrementAndGet() == 1) throw new AtomicMoveNotSupportedException("a", "b", "not here");
        }), "new");
        assertEquals("new", read(file));
        assertEquals(2, moves.get());
        assertEquals(List.of("x.txt"), names(file.getParent()));
    }

    @Test
    void aTemporaryFileThatCannotBeRemovedIsNoFailure() throws IOException {
        Path file = write(game.root.resolve("x/x.txt"), "old");
        assertFalse(ResourcePackUpdate.write(StagedDisk.on(file, (access, path) -> {
            if (access == Access.DELETE) throw new IOException("in use");
        }), "new", () -> false));
        assertEquals("old", read(file));
    }

    @Test
    void aWriteProtectedFileIsLeftAlone() {
        Path file = write(game.root.resolve("x/x.txt"), "old");
        assertTrue(file.toFile().setWritable(false));
        assumeTrue(!Files.isWritable(file), "this user may write everything");
        assertThrows(IOException.class, () -> ResourcePackUpdate.write(file, "new"));
        assertEquals("old", read(file));
        assertEquals(List.of("x.txt"), names(file.getParent()));
    }

    @Test
    void theRightsOfTheFileStay() throws IOException {
        Path file = write(game.root.resolve("x/x.txt"), "old");
        assumeTrue(file.getFileSystem().supportedFileAttributeViews().contains("posix"), "this system has other rights");
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-r-----"));
        ResourcePackUpdate.write(file, "new");
        assertEquals("rw-r-----", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
    }

    // ---- where a file really is

    @Test
    void aFileIsAbsentOnlyWhenThatIsCertain() {
        assertFalse(ResourcePackUpdate.absent(options));
        assertTrue(ResourcePackUpdate.absent(game.dir.resolve("a/b/c.txt")));
        Path nowhere = Links.folder(game.root.resolve("link"), game.root.resolve("gone"));
        assertFalse(ResourcePackUpdate.absent(nowhere));
        assertFalse(ResourcePackUpdate.absent(nowhere.resolve("a/b.txt")));
        assertFalse(ResourcePackUpdate.absent(options.resolve("x.txt")), "below a file");
    }

    @Test
    void aPathWithoutLinksStaysAsItIs() throws IOException {
        assertEquals(options, ResourcePackUpdate.target(options));
        Path later = game.dir.resolve("not/yet.txt");
        assertEquals(later, ResourcePackUpdate.target(later));
        assertTrue(ResourcePackUpdate.leadsTo(later, later));
    }

    @Test
    void everyLinkOnTheWayIsFollowed() throws IOException {
        Path real = Files.createDirectories(game.root.resolve("real"));
        Path first = Links.folder(game.root.resolve("first"), real);
        Path second = Links.folder(game.root.resolve("second"), first);
        assertEquals(real.resolve("a/b.txt"), ResourcePackUpdate.target(second.resolve("a/b.txt")));
        assertTrue(ResourcePackUpdate.leadsTo(second.resolve("x"), real.resolve("x")));
        Links.redirect(first, Files.createDirectories(game.root.resolve("other")));
        assertFalse(ResourcePackUpdate.leadsTo(second.resolve("x"), real.resolve("x")));
        Files.delete(first);
        assertThrows(IOException.class, () -> ResourcePackUpdate.target(second.resolve("x")));
        assertFalse(ResourcePackUpdate.leadsTo(second.resolve("x"), real.resolve("x")));
    }

    @Test
    void whatCannotBeLookedAtCountsAsALink() throws IOException {
        AtomicInteger followed = new AtomicInteger();
        Path staged = StagedDisk.on(options, (access, path) -> {
            if (access == Access.LOOK && path.equals(game.dir)) throw new IOException("no right to look");
            if (access == Access.FOLLOW) followed.incrementAndGet();
        });
        assertEquals(options.toString(), ResourcePackUpdate.target(staged).toString());
        assertEquals(1, followed.get());
    }
}
