package io.github.hiveko.vanillafinest.helper;

import static io.github.hiveko.vanillafinest.helper.testing.Game.names;
import static io.github.hiveko.vanillafinest.helper.testing.Game.read;
import static io.github.hiveko.vanillafinest.helper.testing.Game.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.hiveko.vanillafinest.helper.testing.Game;
import io.github.hiveko.vanillafinest.helper.testing.Links;
import io.github.hiveko.vanillafinest.helper.testing.StagedDisk.Access;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** config/modpack-setup.properties: edited by hand, by this game and by a second one. */
class HelperSettingsTest {
    private Game game;

    @BeforeEach
    void start() {
        game = new Game();
    }

    @AfterEach
    void end() throws IOException {
        game.close();
    }

    /** A second game or an editor saves, so that neither the size nor the time of the file tells. */
    private void saveUnnoticed(String text) {
        long time = game.settings().toFile().lastModified();
        assertEquals(read(game.settings()).length(), text.length(), "the same size");
        write(game.settings(), text);
        assertTrue(game.settings().toFile().setLastModified(time));
    }

    @Test
    void aKeyIsKeptWithTheOthersAlsoAfterARestart() {
        write(game.settings(), "a=1\n");
        assertFalse(HelperSettings.has("b"));
        assertEquals("fallback", HelperSettings.get("b", "fallback"));
        HelperSettings.set("b", "őű é = \\ :");
        HelperSettings.set("c", null);
        game.restart();
        assertEquals("1", HelperSettings.get("a", ""));
        assertEquals("őű é = \\ :", HelperSettings.get("b", ""));
        assertTrue(HelperSettings.has("c"));
        assertEquals("", HelperSettings.get("c", "fallback"));
        assertTrue(read(game.settings()).chars().allMatch(c -> c < 0x80), "as Properties writes it");
        assertEquals(List.of("modpack-setup.properties"), names(game.config));
    }

    @Test
    void anEditByHandCountsWithoutARestart() {
        write(game.settings(), "a=1\n");
        assertEquals("1", HelperSettings.get("a", ""));
        write(game.settings(), "a=two\n");
        assertEquals("two", HelperSettings.get("a", ""));
        assertTrue(game.settings().toFile().delete());
        assertEquals("", HelperSettings.get("a", ""));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "folder.x=C:\\Games\\new            | C:\\Games\\new",
        "folder.x: C:\\Games\\user          | C:\\Games\\user",
        "folder.x=C:\\\\Games\\\\new        | C:\\Games\\new",
        "folder.x=C\\:\\\\Games\\\\new      | C:\\Games\\new",
        "folder.x=C:/Games/new              | C:/Games/new",
        "folder.x=\\\\server\\share\\me     | \\\\server\\share\\me",
        "folder.x=\\\\\\\\server\\\\share   | \\\\server\\share",
        "folder.x=\\\\server\\u0151\\\\me   | \\serverő\\me",
        "folder.x=\\\\a\\user               | \\\\a\\user",
        "folder.x=x\\u0151                  | xő",
        "folder.x=x\\u01                    | x\\u01",
        "folder.x=x\\u01zz                  | x\\u01zz",
        "folder.x=x\\\\user                 | x\\user",
    })
    void windowsPathsWrittenByHandAreReadAsTheyWereMeant(String line, String expected) throws IOException {
        assertEquals(expected, HelperSettings.parse("a=1\r\n" + line + "\rb=2").getProperty("folder.x"));
        assertEquals("2", HelperSettings.parse(line + "\nb=2").getProperty("b"));
    }

    @Test
    void whatThisClassWritesIsReadBackTheSame() throws IOException {
        for (String value : new String[]{"\\\\server\\share", "\\\\server\\:x", "C:\\new\\user", "\\u0151", "\\", "\\\\", " x "}) {
            HelperSettings.set("folder.x", value);
            game.restart();
            assertEquals(value, HelperSettings.get("folder.x", ""));
        }
    }

    @Test
    void anEditAtTheSameMomentIsKept() {
        write(game.settings(), "a=1\nb=1\n");
        assertEquals("1", HelperSettings.get("a", ""));
        saveUnnoticed("a=1\nb=2\n");
        assertTrue(HelperSettings.setIfSaved("a", "9"));
        assertEquals("9", game.setting("a"));
        assertEquals("2", game.setting("b"));
        assertEquals("2", HelperSettings.get("b", ""));
    }

    @Test
    void givesUpWhenSomethingKeepsChangingTheFile() {
        write(game.settings(), "n=0\n");
        AtomicInteger saves = new AtomicInteger();
        game.during((access, file) -> {
            if (access == Access.CREATE) write(game.settings(), "n=" + saves.incrementAndGet() + "\n");
        });
        assertFalse(HelperSettings.setIfSaved("a", "1"));
        assertEquals(3, saves.get());
        assertEquals("n=3\n", read(game.settings()));
        assertFalse(HelperSettings.has("a"));
        assertEquals(List.of("modpack-setup.properties"), names(game.config));
    }

    @Test
    void aFileThatCannotBeReadIsNeverWrittenOver() {
        write(game.settings(), "a=1\n");
        assertEquals("1", HelperSettings.get("a", ""));
        write(game.settings(), "a=two\n");
        game.during((access, file) -> {
            if (access == Access.READ) throw new IOException("in use");
        });
        assertEquals("1", HelperSettings.get("a", ""), "the value from before");
        assertFalse(HelperSettings.missing("b"), "it could be there");
        assertFalse(HelperSettings.setIfSaved("a", "3"));
        assertFalse(HelperSettings.setIfStill("a", "1", "3"));
        HelperSettings.set("b", "until the game closes");
        assertEquals("until the game closes", HelperSettings.get("b", ""));
        assertEquals("a=two\n", read(game.settings()));

        game.undisturbed().restart();
        assertEquals("two", HelperSettings.get("a", ""));
        assertFalse(HelperSettings.has("b"));
    }

    @Test
    void aFileThatCannotBeReadAtTheStartGivesTheDefaults() {
        write(game.settings(), "a=1\n");
        game.during((access, file) -> {
            if (access == Access.READ) throw new IOException("in use");
        });
        assertEquals("fallback", HelperSettings.get("a", "fallback"));
        assertFalse(HelperSettings.missing("a"));
    }

    @Test
    void whenItCannotBeWrittenTheAnswerSaysSo() {
        write(game.settings(), "a=1\n");
        game.during((access, file) -> {
            if (access == Access.CREATE) throw new IOException("disk full");
        });
        assertFalse(HelperSettings.setIfSaved("a", "2"));
        assertEquals("1", HelperSettings.get("a", ""));
        HelperSettings.set("a", "2");
        assertEquals("2", HelperSettings.get("a", ""), "counts until the game closes");
        assertEquals("a=1\n", read(game.settings()));
    }

    @Test
    void aFileThatCannotBeComparedIsReadAgain() {
        write(game.settings(), "a=1\n");
        AtomicInteger reads = new AtomicInteger();
        game.during((access, file) -> {
            if (access == Access.READ && reads.incrementAndGet() == 2) throw new IOException("in use");
        });
        assertTrue(HelperSettings.setIfSaved("b", "2"));
        assertEquals("1", game.setting("a"));
        assertEquals("2", game.setting("b"));
        assertEquals(4, reads.get());
    }

    @Test
    void aKeyIsSetOnlyWhileItHasTheExpectedValue() {
        write(game.settings(), "a=1\nb=2\n");
        assertFalse(HelperSettings.setIfStill("a", "2", "x"));
        assertEquals("a=1\nb=2\n", read(game.settings()));
        assertTrue(HelperSettings.setIfStill("a", "1", "x"));
        assertTrue(HelperSettings.setIfStill("c", "", "y"), "not there is the same as empty");
        assertEquals("x", game.setting("a"));
        assertEquals("2", game.setting("b"));
        assertEquals("y", game.setting("c"));

        String text = read(game.settings());
        saveUnnoticed(text.replace("a=x", "a=z"));
        assertFalse(HelperSettings.setIfStill("a", "x", "w"), "changed by a second game");
        assertEquals("z", game.setting("a"));
    }

    @Test
    void missingLooksAtTheFileItself() {
        assertTrue(HelperSettings.missing("a"), "no file");
        write(game.settings(), "a=1\nb=2\n");
        assertFalse(HelperSettings.missing("a"));
        assertTrue(HelperSettings.missing("c"));
        saveUnnoticed("a=1\nc=2\n");
        assertFalse(HelperSettings.missing("c"), "set by a second game");
    }

    @Test
    void nothingIsMissingWhenTheFileCannotBeReadAgain() {
        write(game.settings(), "a=1\n");
        assertEquals("1", HelperSettings.get("a", ""));
        game.during((access, file) -> {
            if (access == Access.READ) throw new IOException("in use");
        });
        assertFalse(HelperSettings.missing("c"));
    }

    @Test
    void aLinkedSettingsFileStaysALink() {
        Path real = write(game.root.resolve("real.properties"), "a=1\n");
        Links.file(game.settings(), real);
        assertTrue(HelperSettings.setIfSaved("b", "2"));
        assertTrue(Files.isSymbolicLink(game.settings()));
        assertTrue(read(real).contains("a=1") && read(real).contains("b=2"));
    }

    @Test
    void theFilesOfTheOldNameAreTakenOverOnce() {
        write(game.config.resolve("vanilla-finest-helper.properties"), "a=old\n");
        write(game.config.resolve("vanilla-finest-helper/setup/welcome.md"), "hello");
        write(game.config.resolve("vanilla-finest-helper.home-folders.done"), "old");
        write(game.config.resolve("modpack-setup.home-folders.done"), "new");
        OldFiles.takeOver(game.config, org.slf4j.LoggerFactory.getLogger("test"));
        assertEquals("old", HelperSettings.get("a", ""));
        assertEquals("hello", read(game.config.resolve("modpack-setup/setup/welcome.md")));
        assertEquals("new", read(game.config.resolve("modpack-setup.home-folders.done")), "both there: the new one counts");
        assertEquals("old", read(game.config.resolve("vanilla-finest-helper.home-folders.done")));
    }
}
