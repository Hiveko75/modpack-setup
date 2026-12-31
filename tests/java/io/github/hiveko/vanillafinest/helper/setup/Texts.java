package io.github.hiveko.vanillafinest.helper.setup;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.hiveko.vanillafinest.helper.testing.Game;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** The setup screen's texts, which the running game loads for its language. */
final class Texts {
    private Texts() {}

    static void english() throws IOException {
        try (var in = new InputStreamReader(Texts.class.getResourceAsStream("/assets/modpack-setup/setup/en_us.json"), StandardCharsets.UTF_8)) {
            use(JsonParser.parseReader(in).getAsJsonObject());
        }
    }

    static void use(JsonObject texts) {
        Game.reset(SetupTexts.class, "texts", texts);
    }
}
