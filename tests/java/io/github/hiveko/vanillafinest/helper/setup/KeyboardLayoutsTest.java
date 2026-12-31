package io.github.hiveko.vanillafinest.helper.setup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

import io.github.hiveko.vanillafinest.helper.testing.Game;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The languages of the keyboard, from what each system's own tool prints. */
class KeyboardLayoutsTest {
    private Game game;

    @BeforeEach
    void start() {
        game = new Game();
    }

    @AfterEach
    void end() throws IOException {
        game.close();
    }

    /** The languages when the system's tool prints this; null: there is no such tool. */
    private static List<String> languages(String printed) {
        Process process = mock(Process.class);
        try (var tools = mockConstruction(ProcessBuilder.class, (tool, context) -> {
            when(tool.redirectErrorStream(true)).thenReturn(tool);
            if (printed == null) when(tool.start()).thenThrow(new IOException("no such tool"));
            else when(tool.start()).thenReturn(process);
            when(process.getOutputStream()).thenReturn(OutputStream.nullOutputStream());
            when(process.waitFor(anyLong(), any())).thenReturn(true);
            when(process.getInputStream()).thenReturn(new ByteArrayInputStream(String.valueOf(printed).getBytes(StandardCharsets.UTF_8)));
        })) {
            List<String> found = KeyboardLayouts.locales().stream().map(Locale::toString).toList();
            assertEquals(1, tools.constructed().size());
            return found;
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Hungarian            | hu",
        "Hungarian - QWERTY   | hu",
        "Hungarian – QWERTY   | hu",
        "Swiss French         | fr",
        "Swiss German - X - Y | de",
        "Hungarian-QWERTY     | ''",
        "ABC - QWERTZ         | ''",
        "U.S.                 | ''",
    })
    void macNamesTheLanguageBeforeTheVariant(String name, String language) {
        game.system("Mac OS X");
        String expected = language;
        assertEquals(expected.isEmpty() ? List.of() : List.of(expected),
                languages("(\n    {\n        InputSourceKind = \"Keyboard Layout\";\n        \"KeyboardLayout ID\" = 1;\n"
                        + "        \"KeyboardLayout Name\" = \"" + name + "\";\n    }\n)\n"));
    }

    @Test
    void macListsSeveralAndInputMethods() {
        game.system("Mac OS X");
        assertEquals(List.of("hu", "de", "ja"), languages("{\"KeyboardLayout Name\" = Hungarian;}, {\"KeyboardLayout Name\" = German;},"
                + "{\"Bundle ID\" = \"com.apple.inputmethod.Kotoeri.RomajiTyping\";}"));
        assertEquals(List.of(), languages("\"KeyboardLayout Name\" = \"" + "x".repeat(5000)), "cut off");
    }

    @Test
    void windowsKeepsThePlayersOrder() {
        game.system("Windows 11");
        assertEquals(List.of("hu", "en_US", "pt_BR"), languages("\r\nHKEY_CURRENT_USER\\Keyboard Layout\\Preload\r\n"
                + "    2    REG_SZ    00000409\r\n    1    REG_SZ    0000040e\r\n    3    REG_SZ    00010416\r\n    4    REG_SZ    0000ffff\r\n"));
    }

    @Test
    void linuxCountriesBecomeLanguages() {
        assertEquals(List.of("hu", "cs", "en_US"), languages("rules:      evdev\nlayout:     hu,cz(qwerty),us\n"));
    }

    @Test
    void withoutTheToolThereAreNone() {
        for (String system : new String[]{"Windows 11", "Mac OS X"}) {
            game.system(system);
            assertEquals(List.of(), languages(null));
        }
    }
}
