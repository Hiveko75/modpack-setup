package io.github.hiveko.vanillafinest.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.hiveko.vanillafinest.helper.testing.Game;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** A module is only on with a version of its mod that it was made for. */
class ModuleCheckTest {
    private Game game;

    @BeforeEach
    void start() {
        game = new Game();
    }

    @AfterEach
    void end() throws IOException {
        game.close();
    }

    @ParameterizedTest
    @CsvSource({"0.43.6-for-MC26.3, 0.43.6", "5.3.0+26.3, 5.3.0", "7, 7", "1.2.x, 1.2", "1..2, 1", "v1.2, v1.2", "'', ''"})
    void onlyTheNumberOfAVersionIsCompared(String version, String number) {
        assertEquals(number, ModuleCheck.numberPart(version));
    }

    @Test
    void aModuleIsOnlyOnWithAVersionItWasMadeFor() {
        assertTrue(ModuleCheck.inThisVersion("axiom"));
        assertFalse(ModuleCheck.matches("axiom"), "not installed");
        assertEquals("not installed", ModuleCheck.installedVersion("axiom"));
        String tested = Game.testedVersion("axiom");
        game.mod("axiom", tested + "+any");
        assertTrue(ModuleCheck.matches("axiom"));
        assertEquals(tested + "+any", ModuleCheck.installedVersion("axiom"));
        assertTrue(ModuleCheck.expectedText("axiom").startsWith("The axiom mod "));
        game.mod("axiom", "0.1");
        assertFalse(ModuleCheck.matches("axiom"));
        game.mod("unknown", "1.0");
        assertFalse(ModuleCheck.inThisVersion("unknown") || ModuleCheck.matches("unknown"));
        assertEquals("other", ModuleCheck.modName("other"));
        assertEquals("minecraft", ModuleCheck.modId("minecraft.screenshots"));
    }
}
