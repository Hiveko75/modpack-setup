package io.github.hiveko.vanillafinest.helper.homefolders;

import static io.github.hiveko.vanillafinest.helper.testing.Game.json;
import static io.github.hiveko.vanillafinest.helper.testing.Game.read;
import static io.github.hiveko.vanillafinest.helper.testing.Game.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** One World Folder gets the real worlds folder when the launcher moved the home folder. */
class OneWorldFolderPathTest {
    private Path config;
    private Path file;
    private Path minecraft;

    @BeforeEach
    void start(@TempDir Path folder) throws Exception {
        config = folder;
        file = config.resolve("oneworldfolder/oneworldfolder.json");
        minecraft = Files.createDirectories(config.resolve("home/.minecraft"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"n\":null,\"x\":[1,null]}", "{\"n\":null,\"x\":[1,null],\"external_saves_directory\":\"--auto-detect\"}",
        "{\"external_saves_directory\":\" \",\"n\":null,\"x\":[1,null]}", "{\"external_saves_directory\":null,\"n\":null,\"x\":[1,null]}"})
    void theRealFolderIsSetAndTheOtherSettingsAreKept(String text) {
        write(file, text);
        assertTrue(OneWorldFolderPath.run(config, true, minecraft));
        JsonObject json = json(file);
        assertEquals(minecraft.resolve("saves").toString(), json.get("external_saves_directory").getAsString());
        assertTrue(json.has("n") && json.get("n").isJsonNull());
        assertEquals("[1,null]", json.get("x").toString());
        assertEquals(3, json.size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"external_saves_directory\":\"/mine\"}", "{\"external_saves_directory\":[]}", "[]", "{bro"})
    void thePlayersFolderAndADamagedFileAreLeftAlone(String text) {
        write(file, text);
        assertFalse(OneWorldFolderPath.run(config, true, minecraft));
        assertEquals(text, read(file));
    }

    @Test
    void theFileIsMadeOnlyWhenItIsNeeded() {
        assertFalse(OneWorldFolderPath.run(config, false, minecraft));
        assertFalse(OneWorldFolderPath.run(config, true, null));
        assertFalse(OneWorldFolderPath.run(config, true, minecraft.resolve("gone")));
        assertFalse(Files.exists(file));
        assertTrue(OneWorldFolderPath.run(config, true, minecraft));
        assertTrue(json(file).has("external_saves_directory"));
    }
}
