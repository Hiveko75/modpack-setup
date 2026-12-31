package io.github.hiveko.vanillafinest.helper;

import static io.github.hiveko.vanillafinest.helper.testing.Game.json;
import static io.github.hiveko.vanillafinest.helper.testing.Game.names;
import static io.github.hiveko.vanillafinest.helper.testing.Game.read;
import static io.github.hiveko.vanillafinest.helper.testing.Game.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.hiveko.vanillafinest.helper.testing.Game;
import io.github.hiveko.vanillafinest.helper.testing.Links;
import io.github.hiveko.vanillafinest.helper.testing.StagedDisk;
import io.github.hiveko.vanillafinest.helper.testing.StagedDisk.Access;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Another mod's settings file: only our setting changes, and what another program saves meanwhile stays. */
class JsonSettingsTest {
    private Game game;
    private Path file;
    private Path preset;

    @BeforeEach
    void start() {
        game = new Game();
        file = game.config.resolve("other.json");
        preset = game.root.resolve("default.json");
    }

    @AfterEach
    void end() throws IOException {
        game.close();
    }

    /** Sets "mine"; {@code meanwhile} happens after the file was read for the first time. */
    private boolean set(Path file, Runnable meanwhile) throws IOException {
        AtomicInteger tries = new AtomicInteger();
        return JsonSettings.change(file, preset, json -> {
            if (tries.getAndIncrement() == 0) meanwhile.run();
            json.addProperty("mine", "new");
            return true;
        });
    }

    private boolean set(Path file) throws IOException {
        return set(file, () -> { });
    }

    private static JsonObject parse(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    @Test
    void theOtherSettingsStay() throws IOException {
        write(file, "{\"a\":1,\"mine\":\"old\",\"text\":\"<b> & 'c' = ő\"}");
        assertTrue(set(file));
        assertEquals(parse("{\"a\":1,\"mine\":\"new\",\"text\":\"<b> & 'c' = ő\"}"), json(file));
        assertTrue(read(file).contains("<b> & 'c' = ő"), "readable, not as codes");
        assertEquals(List.of("other.json"), names(game.config), "no temporary file is left");
    }

    @Test
    void settingsWithoutAValueStay() throws IOException {
        String others = "\"top\":null,\"group\":{\"in\":null,\"deep\":{\"x\":null}},\"list\":[null,1,{\"y\":null}],\"word\":\"null\"";
        write(file, "{" + others + "}");
        assertTrue(set(file));
        assertTrue(set(file));
        assertEquals(parse("{" + others + ",\"mine\":\"new\"}"), json(file));
    }

    @Test
    void aSettingClearedByAnotherProgramMeanwhileStaysCleared() throws IOException {
        write(file, "{\"b\":1}");
        assertTrue(set(file, () -> write(file, "{\"b\":null}")));
        assertEquals(parse("{\"b\":null,\"mine\":\"new\"}"), json(file));
    }

    @Test
    void whatIsSavedMeanwhileIsKept() throws IOException {
        write(file, "{\"a\":1}");
        assertTrue(set(file, () -> write(file, "{\"a\":2,\"b\":[1,2]}")));
        assertEquals(parse("{\"a\":2,\"b\":[1,2],\"mine\":\"new\"}"), json(file));
    }

    @Test
    void aChangeIsNoticedByTheTextNotByTimeOrSize() throws IOException {
        write(file, "{\"a\":1}");
        FileTime time = Files.getLastModifiedTime(file);
        assertTrue(set(file, () -> {
            write(file, "{\"a\":7}");
            assertTrue(file.toFile().setLastModified(time.toMillis()));
        }));
        assertEquals(7, json(file).get("a").getAsInt());
    }

    @Test
    void withoutAFileTheModpacksDefaultIsTheStart() throws IOException {
        write(preset, "{\"from\":\"default\",\"empty\":null}");
        assertTrue(set(file));
        assertEquals(parse("{\"from\":\"default\",\"empty\":null,\"mine\":\"new\"}"), json(file));
        assertEquals("{\"from\":\"default\",\"empty\":null}", read(preset));
    }

    @Test
    void withoutFileAndDefaultOnlyOurSettingIsWritten() throws IOException {
        Path deeper = game.config.resolve("not/there/yet.json");
        assertTrue(set(deeper));
        assertEquals(parse("{\"mine\":\"new\"}"), json(deeper));
    }

    @Test
    void aFileThatAppearsMeanwhileCountsMoreThanTheDefault() throws IOException {
        write(preset, "{\"from\":\"default\"}");
        assertTrue(set(file, () -> write(file, "{\"from\":\"player\"}")));
        assertEquals(parse("{\"from\":\"player\",\"mine\":\"new\"}"), json(file));
    }

    @Test
    void nothingIsWrittenWhenTheChangeSaysSo() throws IOException {
        write(file, "{ \"a\" : 1 }");
        assertFalse(JsonSettings.change(file, preset, json -> false));
        assertEquals("{ \"a\" : 1 }", read(file));
    }

    @Test
    void givesUpAfterThreeTriesAndLeavesTheOthersFile() {
        write(file, "{\"n\":0}");
        AtomicInteger tries = new AtomicInteger();
        assertThrows(IOException.class, () -> JsonSettings.change(file, preset, json -> {
            write(file, "{\"n\":" + tries.incrementAndGet() + "}");
            json.addProperty("mine", "new");
            return true;
        }));
        assertEquals(3, tries.get());
        assertEquals("{\"n\":3}", read(file));
        assertEquals(List.of("other.json"), names(game.config));
    }

    @Test
    void aFileRemovedMeanwhileIsNotMadeAnew() {
        write(file, "{\"a\":1}");
        assertThrows(IOException.class, () -> set(file, () -> assertTrue(file.toFile().delete())));
        assertEquals(List.of(), names(game.config));
    }

    @Test
    void aFileThatIsHalfWrittenMeanwhileIsLeftAlone() {
        write(file, "{\"a\":1}");
        assertThrows(IOException.class, () -> set(file, () -> write(file, "{\"a\":")));
        assertEquals("{\"a\":", read(file));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{\"a\":", "[1]", "null", "\"x\"", "{} x"})
    void aFileOrDefaultWithoutSettingsIsLeftAsItIs(String text) throws IOException {
        write(file, text);
        assertThrows(JsonParseException.class, () -> set(file));
        assertEquals(text, read(file));

        Files.delete(file);
        write(preset, text);
        assertThrows(JsonParseException.class, () -> set(file));
        assertEquals(List.of(), names(game.config));
    }

    @Test
    void aFileThatIsNoTextIsLeftAsItIs() throws IOException {
        byte[] bytes = {'{', '"', (byte) 0xff, '"', ':', '1', '}'};
        Files.write(file, bytes);
        assertThrows(IOException.class, () -> set(file));
        org.junit.jupiter.api.Assertions.assertArrayEquals(bytes, Files.readAllBytes(file));
    }

    @Test
    void aFileThatCannotBeReadOnceMoreIsNotReplaced() {
        write(file, "{\"a\":1}");
        AtomicInteger reads = new AtomicInteger();
        Path staged = StagedDisk.on(file, (access, path) -> {
            if (access == Access.READ && reads.incrementAndGet() % 2 == 0) throw new IOException("in use");
        });
        assertThrows(IOException.class, () -> set(staged));
        assertEquals("{\"a\":1}", read(file));
        assertEquals(List.of("other.json"), names(game.config));
    }

    // ---- links

    @Test
    void theFileBehindALinkIsChangedAndTheLinkStays() throws IOException {
        Path real = Files.createDirectories(game.root.resolve("real"));
        Path link = Links.folder(game.root.resolve("link"), real);
        write(real.resolve("other.json"), "{\"a\":1}");
        assertTrue(set(link.resolve("other.json"), () -> write(link.resolve("other.json"), "{\"a\":2}")));
        assertEquals(parse("{\"a\":2,\"mine\":\"new\"}"), json(real.resolve("other.json")));
        assertTrue(Links.is(link));
        assertTrue(set(link.resolve("new/one.json")));
        assertEquals(parse("{\"mine\":\"new\"}"), json(real.resolve("new/one.json")));
    }

    @Test
    void aLinkedFileStaysALink() throws IOException {
        Path real = write(game.root.resolve("real.json"), "{\"a\":1}");
        Links.file(file, real);
        assertTrue(set(file));
        assertTrue(Files.isSymbolicLink(file));
        assertEquals(parse("{\"a\":1,\"mine\":\"new\"}"), json(real));
    }

    @Test
    void neitherFileChangesWhenTheLinkLeadsElsewhereMeanwhile() throws IOException {
        Path a = game.root.resolve("a");
        Path b = game.root.resolve("b");
        write(a.resolve("other.json"), "{\"x\":1}");
        write(b.resolve("other.json"), "{\"x\":1}");
        Path link = Links.folder(game.root.resolve("link"), a);
        Path linked = link.resolve("other.json");
        assertThrows(IOException.class, () -> set(linked, () -> {
            Links.redirect(link, b);
            write(a.resolve("other.json"), "{\"x\":2}");
        }));
        assertEquals("{\"x\":2}", read(a.resolve("other.json")));
        assertEquals("{\"x\":1}", read(b.resolve("other.json")));
        assertEquals(List.of("other.json"), names(a));
        assertEquals(List.of("other.json"), names(b));

        assertTrue(set(linked), "the next time it is about the new place");
        assertEquals(parse("{\"x\":1,\"mine\":\"new\"}"), json(b.resolve("other.json")));
        assertEquals("{\"x\":2}", read(a.resolve("other.json")));
    }

    @Test
    void aLinkRedirectedInTheLastMomentIsReportedAsNotSaved() {
        Path a = game.root.resolve("a");
        Path b = game.root.resolve("b");
        write(a.resolve("other.json"), "{\"x\":1}");
        write(b.resolve("other.json"), "{\"x\":1}");
        Path link = Links.folder(game.root.resolve("link"), a);
        Path staged = StagedDisk.on(link.resolve("other.json"), (access, path) -> {
            if (access == Access.MOVE) Links.redirect(link, b);
        });
        assertThrows(IOException.class, () -> set(staged));
        assertEquals("{\"x\":1}", read(b.resolve("other.json")), "the file it leads to now was never compared");
    }

    @Test
    void nothingIsMadeBehindALinkThatLeadsNowhere() {
        Path gone = game.root.resolve("gone");
        Path link = Links.folder(game.root.resolve("link"), gone);
        assertThrows(IOException.class, () -> set(link.resolve("other.json")));
        assertFalse(Files.exists(gone));
    }

    @Test
    void nothingIsMadeWhenTheDefaultCannotBeReached() {
        preset = Links.folder(game.root.resolve("link"), game.root.resolve("gone")).resolve("default.json");
        assertThrows(IOException.class, () -> set(file));
        assertEquals(List.of(), names(game.config));
    }
}
