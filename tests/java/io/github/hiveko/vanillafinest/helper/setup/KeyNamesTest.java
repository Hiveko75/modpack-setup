package io.github.hiveko.vanillafinest.helper.setup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.InputConstants;
import io.github.hiveko.vanillafinest.helper.testing.Game;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import us.kenny.ModifierManager;
import us.kenny.MultiKeyBindingManager;
import us.kenny.core.MultiKeyBinding;

/** The names of keys in the setup texts, also with Multi Key Bindings' modifiers and extra keys. */
class KeyNamesTest {
    private static final String ID = "iris.keybind.toggleShaders";
    private Game game;
    private MockedStatic<Minecraft> minecraft;
    private MockedStatic<InputConstants> keys;
    private KeyMapping mapping;

    @BeforeEach
    void start() throws Exception {
        game = new Game();
        Texts.english();
        mapping = mock(KeyMapping.class);
        when(mapping.getName()).thenReturn(ID);
        when(mapping.saveString()).thenReturn("key.keyboard.f12");
        when(mapping.getTranslatedKeyMessage()).thenReturn(Component.literal("Left Control + F12"));
        KeyMapping other = mock(KeyMapping.class);
        when(other.getName()).thenReturn("key.jump");
        Options options = mock(Options.class);
        set(Options.class, "keyMappings", options, new KeyMapping[]{other, mapping});
        Minecraft client = mock(Minecraft.class);
        set(Minecraft.class, "options", client, options);
        minecraft = mockStatic(Minecraft.class);
        minecraft.when(Minecraft::getInstance).thenReturn(client);
        InputConstants.Key f12 = key("key.keyboard.f12", "F12");
        keys = mockStatic(InputConstants.class);
        keys.when(() -> InputConstants.getKey("key.keyboard.f12")).thenReturn(f12);
    }

    @AfterEach
    void end() throws IOException {
        keys.close();
        minecraft.close();
        ModifierManager.modifiers = Map.of();
        MultiKeyBindingManager.bindings = Map.of();
        Texts.use(new JsonObject());
        game.close();
    }

    private static void set(Class<?> owner, String name, Object of, Object value) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(of, value);
    }

    private static InputConstants.Key key(String id, String name) {
        InputConstants.Key key = mock(InputConstants.Key.class);
        when(key.getName()).thenReturn(id);
        when(key.getDisplayName()).thenReturn(Component.literal(name));
        return key;
    }

    @Test
    void withoutMultiKeyBindingsTheGamesOwnNameIsUsed() {
        assertEquals("Left Control + F12", KeyNames.name(ID));
        when(mapping.isUnbound()).thenReturn(true);
        assertEquals(SetupTexts.get("key.notset"), KeyNames.name(ID));
        assertEquals(SetupTexts.get("key.notset"), KeyNames.name("unknown"));
    }

    @Test
    void theModifiersAreShortAndNamedOnce() {
        game.mod("multi-key-bindings", "1.4.1");
        assertEquals("F12", KeyNames.name(ID));
        ModifierManager.modifiers = Map.of(ID, List.of(key("key.keyboard.left.control", "Left Control"),
                key("key.keyboard.right.control", "Right Control"), key("key.keyboard.left.alt", "Left Alt"),
                key("key.keyboard.left.shift", "Left Shift"), key("key.keyboard.g", "G")));
        assertEquals("Ctrl + Alt + Shift + G + F12", KeyNames.name(ID));
        assertEquals("Press Ctrl + Alt + Shift + G + F12.", KeyNames.fill("Press {key:" + ID + "}."));
    }

    @Test
    void theExtraKeysFollow() {
        game.mod("multi-key-bindings", "1.4.1");
        MultiKeyBindingManager.bindings = Map.of(ID, List.of(new MultiKeyBinding(null), new MultiKeyBinding(key("key.keyboard.h", "H"))));
        assertEquals("F12" + SetupTexts.get("key.or") + "H", KeyNames.name(ID));
        when(mapping.isUnbound()).thenReturn(true);
        assertEquals("H", KeyNames.name(ID));
    }

    @Test
    void whenTheModifiersCannotBeReadTheGamesNameHasThem() {
        game.mod("multi-key-bindings", "2.0");
        ModifierManager.modifiers = null;
        assertEquals("Left Control + F12", KeyNames.name(ID));
    }

    @ParameterizedTest
    @CsvSource({"Home, a", "Insert, az", "F7, az", "Ö, az", "B, a", "Space, a", "5, az", "2, a", "'', a"})
    void theHungarianArticleFitsTheName(String name, String article) {
        assertEquals(article, KeyNames.hungarianArticle(name));
    }
}
