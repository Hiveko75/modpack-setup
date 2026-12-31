package io.github.hiveko.vanillafinest.helper.setup;

import static io.github.hiveko.vanillafinest.helper.testing.Game.names;
import static io.github.hiveko.vanillafinest.helper.testing.Game.read;
import static io.github.hiveko.vanillafinest.helper.testing.Game.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import io.github.hiveko.vanillafinest.helper.HelperSettings;
import io.github.hiveko.vanillafinest.helper.setup.FolderSetup.Row;
import io.github.hiveko.vanillafinest.helper.testing.Game;
import io.github.hiveko.vanillafinest.helper.testing.StagedDisk.Access;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The shortcut in the modpack's own folder: only one that was surely made here is ever removed. */
class FolderLinksTest {
    private static final String KEY = "setup.folders.link.schematics";
    private static final String NAME = "Litematica schematics (opens the folder).url";
    private Game game;
    /** The modpack's own folder, the shortcut in it, and two folders the player can choose. */
    private Path own;
    private Path link;
    private Path a;
    private Path b;

    @BeforeEach
    void start() throws IOException {
        game = new Game().system("Windows 11");
        own = game.dir.resolve("schematics");
        link = own.resolve(NAME);
        a = Files.createDirectories(game.root.resolve("a"));
        b = Files.createDirectories(game.root.resolve("b"));
        Texts.english();
    }

    @AfterEach
    void end() throws IOException {
        Texts.use(new JsonObject());
        game.close();
    }

    private static void choose(Path folder) {
        FolderLinks.update(Row.SCHEMATICS, folder.toString());
    }

    private static void chooseOwn() {
        FolderLinks.update(Row.SCHEMATICS, "");
    }

    private static String shortcut(Path folder) {
        return "[InternetShortcut]\r\nURL=" + folder.toUri() + "\r\n";
    }

    private static String made(Path folder) {
        return "made|" + NAME + "|" + folder.toUri();
    }

    private static String unfinished(Path folder, long secondsAgo) {
        return "|" + (Instant.now().getEpochSecond() - secondsAgo) + "-other|" + NAME + "|" + folder.toUri();
    }

    private String note() {
        return game.setting(KEY);
    }

    /** Another game writes its note into the settings file. */
    private void otherGameNotes(String note) {
        write(game.settings(), KEY + "=" + note.replace("\\", "\\\\") + "\nx=1\n");
    }

    @Test
    void itFollowsTheChosenFolderAndGoesWithIt() {
        choose(a);
        assertEquals(shortcut(a), read(link));
        assertEquals(made(a), note());
        choose(b);
        assertEquals(shortcut(b), read(link));
        assertEquals(made(b), note());
        chooseOwn();
        assertEquals(List.of(), names(own));
        assertEquals("", note());
    }

    @Test
    void theModpacksOwnFolderAndTextsThatAreNoPathGetNone() {
        choose(own);
        FolderLinks.update(Row.SCHEMATICS, null);
        FolderLinks.update(Row.SCHEMATICS, "x\0y");
        assertEquals(List.of(), names(own));
        assertEquals("", note());
    }

    @Test
    void everySystemGetsItsOwnKind() throws IOException {
        Path folder = Files.createDirectories(game.root.resolve("a & b"));
        String address = folder.toUri().toString();
        game.system("Mac OS X");
        choose(folder);
        Path webloc = own.resolve("Litematica schematics (opens the folder).webloc");
        assertTrue(read(webloc).contains("<string>" + address.replace("&", "&amp;") + "</string>"));
        assertEquals(1, names(own).size());

        game.system("Linux");
        choose(folder);
        assertEquals(List.of("Litematica schematics (opens the folder).desktop"), names(own), "the one for macOS is gone");
        assertEquals("[Desktop Entry]\nType=Link\nName=Litematica schematics (opens the folder)\nIcon=folder\nURL=" + address + "\n",
                read(own.resolve("Litematica schematics (opens the folder).desktop")));
        chooseOwn();
        assertEquals(List.of(), names(own));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '>', quoteCharacter = '`', value = {
        "` a/b:c*?\"|d  . `>a b c d.url",
        "`..`>Folder.url",
    })
    void theNameIsOneThatEverySystemAllows(String text, String expected) {
        JsonObject texts = new JsonObject();
        texts.addProperty("folders.link.name", text);
        Texts.use(texts);
        choose(a);
        assertEquals(List.of(expected), names(own));
    }

    // ---- files of the player

    @Test
    void aFileWithItsNameIsNeitherReplacedNorRemoved() {
        write(link, "mine");
        choose(a);
        assertEquals("mine", read(link));
        assertEquals("", note());
        chooseOwn();
        assertEquals("mine", read(link));
    }

    @Test
    void oneThatThePlayerChangedStays() {
        choose(a);
        write(link, shortcut(a) + "; mine\r\n");
        choose(b);
        assertEquals(shortcut(a) + "; mine\r\n", read(link));
        assertEquals("", note());
        chooseOwn();
        assertTrue(Files.exists(link));

        write(link, shortcut(b).replace("InternetShortcut", "internetShortcut"));
        HelperSettings.set(KEY, made(b));
        chooseOwn();
        assertTrue(Files.exists(link), "the same length, another content");
    }

    @Test
    void theSameFileMadeByThePlayerLaterStays() {
        choose(a);
        chooseOwn();
        write(link, shortcut(a));
        choose(b);
        chooseOwn();
        assertEquals(shortcut(a), read(link));
    }

    @Test
    void aFolderWithItsNameStays() throws IOException {
        HelperSettings.set(KEY, made(a));
        Files.createDirectories(link);
        chooseOwn();
        assertTrue(Files.isDirectory(link));
        assertEquals("", note());
    }

    @ParameterizedTest
    @ValueSource(strings = {"%s", "%s|%s", "|%s|%s", "made", "made|", "made|%s", "made||%s", "|", "||", "|x", "|12-", "|-other|%s|%s", "|x-other|%s|%s"})
    void notesOfEarlierVersionsAndUnfinishedOnesClaimNothing(String note) {
        otherGameNotes(String.format(note, NAME, a.toUri()));
        write(link, shortcut(a));
        chooseOwn();
        assertEquals(shortcut(a), read(link));
        assertEquals("", note());
        assertEquals("1", game.setting("x"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"../outside.url", "..\\outside.url", "x\0y.url"})
    void aNoteCannotLeadOutOfTheFolder(String name) {
        Path outside = write(game.dir.resolve("outside.url"), shortcut(a));
        write(own.resolve("x"), "");
        HelperSettings.set(KEY, "made|" + name + "|" + a.toUri());
        chooseOwn();
        assertEquals(shortcut(a), read(outside));
        assertEquals("", note());
    }

    // ---- something goes wrong

    @ParameterizedTest
    @ValueSource(strings = {"READ", "DELETE"})
    void oneThatCannotBeReadOrRemovedIsForgotten(Access failing) {
        choose(a);
        game.during((access, file) -> {
            if (access == failing && file.equals(link)) throw new IOException("in use");
        });
        choose(b);
        assertEquals(shortcut(a), read(link));
        assertEquals("", note());
        game.undisturbed();
        choose(a);
        chooseOwn();
        assertEquals(shortcut(a), read(link), "by now it could be the player's");
    }

    @Test
    void noneIsMadeWhenItCannotBeNoted() {
        game.during((access, file) -> {
            if (access == Access.CREATE && !file.equals(link)) throw new IOException("disk full");
        });
        choose(a);
        assertEquals(List.of(), names(own));
        assertEquals("", note());
    }

    @Test
    void theOldOneStaysWhenTheSettingsCannotBeChanged() {
        choose(a);
        game.during((access, file) -> {
            if (access == Access.CREATE && !file.equals(link)) throw new IOException("disk full");
        });
        choose(b);
        assertEquals(shortcut(a), read(link));
        assertEquals(made(a), note());
        game.undisturbed();
        chooseOwn();
        assertFalse(Files.exists(link), "removed the next time");
    }

    @Test
    void aFileThatComesFirstIsNotReplacedNorClaimed() {
        game.during((access, file) -> {
            if (access == Access.CREATE && file.equals(link)) write(link, shortcut(a));
        });
        choose(a);
        game.undisturbed();
        assertEquals("", note());
        chooseOwn();
        assertEquals(shortcut(a), read(link));
    }

    @Test
    void aNoteThatCannotBeTakenBackClaimsNothing() {
        AtomicInteger notes = new AtomicInteger();
        game.during((access, file) -> {
            if (access == Access.CREATE && file.equals(link)) write(link, shortcut(a));
            else if (access == Access.CREATE && notes.incrementAndGet() > 1) throw new IOException("disk full");
        });
        choose(a);
        game.undisturbed();
        String left = note();
        assertTrue(left.startsWith("|") && left.endsWith("|" + NAME + "|" + a.toUri()), left);
        otherGameNotes(left.replaceFirst("\\d+", "1000"));
        chooseOwn();
        assertEquals(shortcut(a), read(link));
        assertEquals("", note());
    }

    @Test
    void halfAFileIsNotLeftBehind() {
        failWhileWriting(() -> { });
        assertEquals(List.of(), names(own));
        assertEquals("", note());
    }

    @Test
    void halfAFileThatSomethingElseChangedStays() {
        failWhileWriting(() -> write(link, "mine"));
        assertEquals("mine", read(link));
        assertEquals("", note());
    }

    @Test
    void halfAFileThatCannotBeRemovedIsNotClaimed() {
        AtomicInteger parts = new AtomicInteger();
        game.during((access, file) -> {
            if (!file.equals(link)) return;
            if (access == Access.WRITE && parts.incrementAndGet() == 3 || access == Access.DELETE) throw new IOException("drive gone");
        });
        choose(a);
        assertEquals(shortcut(a).substring(0, 16), read(link));
        assertEquals("", note());
    }

    private void failWhileWriting(Runnable meanwhile) {
        AtomicInteger parts = new AtomicInteger();
        game.during((access, file) -> {
            if (access == Access.WRITE && file.equals(link) && parts.incrementAndGet() == 3) {
                meanwhile.run();
                throw new IOException("disk full");
            }
        });
        choose(a);
        game.undisturbed();
    }

    @Test
    void nothingIsMadeWhereTheOwnFolderCannotBe() {
        write(own, "a file");
        choose(a);
        assertEquals("a file", read(own));
        assertEquals("", note());
    }

    // ---- two games at once

    @ParameterizedTest
    @ValueSource(longs = {0, 30, -30})
    void whatAnotherGameHasJustBegunIsLeftToIt(long secondsAgo) {
        String other = unfinished(a, secondsAgo);
        otherGameNotes(other);
        choose(b);
        assertEquals(other, note());
        assertEquals(List.of(), names(own));
    }

    @ParameterizedTest
    @ValueSource(longs = {90, -90, 86400})
    void anUnfinishedNoteIsALeftoverAfterAMinute(long secondsAgo) {
        otherGameNotes(unfinished(a, secondsAgo));
        choose(b);
        assertEquals(made(b), note());
        assertEquals(shortcut(b), read(link));
    }

    @Test
    void theNoteOfAnotherGameIsNotFinished() {
        String other = unfinished(b, 0);
        game.during((access, file) -> {
            if (access == Access.CLOSE && file.equals(link)) otherGameNotes(other);
        });
        choose(a);
        assertEquals(other, note());
        assertEquals(shortcut(a), read(link));
    }

    @Test
    void theNoteOfAnotherGameIsNotCleared() {
        choose(a);
        String other = unfinished(b, 0);
        game.during((access, file) -> {
            if (access == Access.DELETE && file.equals(link)) otherGameNotes(other);
        });
        choose(b);
        assertEquals(other, note());
        assertFalse(Files.exists(link), "no new one either");
    }

    @Test
    void theShortcutStaysWhenAnotherGameChangedTheNoteFirst() {
        choose(a);
        String other = "made|other.url|" + b.toUri();
        AtomicInteger looks = new AtomicInteger();
        game.during((access, file) -> {
            if (access == Access.CREATE && looks.getAndIncrement() == 0) otherGameNotes(other);
        });
        chooseOwn();
        assertEquals(other, note());
        assertEquals(shortcut(a), read(link));
    }

    @Test
    void noNoteIsEverTheSameTwice() {
        AtomicInteger seen = new AtomicInteger();
        java.util.Set<String> notes = new java.util.HashSet<>();
        game.during((access, file) -> {
            if (access == Access.CREATE && file.equals(link)) {
                seen.incrementAndGet();
                notes.add(note());
            }
        });
        for (int i = 0; i < 20; i++) {
            choose(a);
            chooseOwn();
        }
        assertEquals(20, seen.get());
        assertEquals(20, notes.size());
    }
}
