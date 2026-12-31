package io.github.hiveko.vanillafinest.helper.setup;

import static io.github.hiveko.vanillafinest.helper.testing.Game.json;
import static io.github.hiveko.vanillafinest.helper.testing.Game.read;
import static io.github.hiveko.vanillafinest.helper.testing.Game.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.gson.JsonObject;
import com.moulberry.axiom.Axiom;
import io.github.hiveko.vanillafinest.helper.setup.FolderSetup.Row;
import io.github.hiveko.vanillafinest.helper.testing.Game;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.LanguageManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

/** What the last button of the setup screen saves. The game around the screen is not running, so nothing is drawn. */
class SetupScreenApplyTest {
    private Game game;
    private MockedStatic<Minecraft> minecraft;
    private MockedStatic<Compat> compat;
    private MockedStatic<Integrations> mods;
    private MockedStatic<Integrations.Iris> iris;
    private MockedStatic<Integrations.Cbbg> cbbg;
    private MockedStatic<Integrations.Edges> edges;
    private MockedStatic<SetupModule> module;
    private Options options;
    private OptionInstance<Integer> distance;
    private Screen parent;
    private SetupScreen screen;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void start() throws Exception {
        game = new Game().mod("litematica", "0.29").mod("axiom", Game.testedVersion("axiom"));
        Texts.english();
        options = mock(Options.class);
        distance = mock(OptionInstance.class);
        when(options.renderDistance()).thenReturn(distance);
        Minecraft client = mock(Minecraft.class);
        LanguageManager languages = mock(LanguageManager.class);
        when(languages.getSelected()).thenReturn("en_us");
        when(client.getLanguageManager()).thenReturn(languages);
        set(Minecraft.class, client, "options", options);
        minecraft = mockStatic(Minecraft.class);
        minecraft.when(Minecraft::getInstance).thenReturn(client);
        compat = mockStatic(Compat.class);
        mods = mockStatic(Integrations.class);
        iris = mockStatic(Integrations.Iris.class);
        iris.when(Integrations.Iris::pack).thenReturn("");
        cbbg = mockStatic(Integrations.Cbbg.class);
        edges = mockStatic(Integrations.Edges.class);
        module = mockStatic(SetupModule.class);
        parent = mock(Screen.class);
        screen = new SetupScreen(parent);
        set(Screen.class, screen, "minecraft", client);
    }

    @AfterEach
    void end() throws IOException {
        for (MockedStatic<?> mocked : List.of(module, edges, cbbg, iris, mods, compat, minecraft)) mocked.close();
        Texts.use(new JsonObject());
        game.close();
    }

    private static void set(Class<?> owner, Object of, String name, Object value) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(of, value);
    }

    private void choose(String name, Object value) throws ReflectiveOperationException {
        set(SetupScreen.class, screen, name, value);
    }

    @SuppressWarnings("unchecked")
    private <T> T state(String name) throws ReflectiveOperationException {
        Field field = SetupScreen.class.getDeclaredField(name);
        field.setAccessible(true);
        return (T) field.get(screen);
    }

    private void call(String name) throws ReflectiveOperationException {
        Method method = SetupScreen.class.getDeclaredMethod(name);
        method.setAccessible(true);
        try {
            method.invoke(screen);
        } catch (InvocationTargetException e) {
            throw new AssertionError(e.getCause());
        }
    }

    @Test
    void whatWasNotChangedIsNotWritten() throws Exception {
        call("loadState");
        assertEquals(List.of(Row.SCHEMATICS, Row.BLUEPRINTS), state("rows"));
        call("applyAndClose");
        assertFalse(Files.exists(game.config.resolve("litematica.json")));
        assertFalse(Files.exists(game.config.resolve("axiom/axiom.json")));
        assertEquals("true", game.setting("setup.done"));
        assertEquals("", game.setting("homefolders.axiom.config.done"), "no choice was made");
        mods.verify(() -> Integrations.setVoxyEnabled(anyBoolean()), never());
        cbbg.verify(() -> Integrations.Cbbg.set(anyBoolean()), never());
        edges.verify(() -> Integrations.Edges.set(anyBoolean()), never());
        iris.verify(() -> Integrations.Iris.apply(any()), never());
        verify(distance, never()).set(any());
        module.verify(SetupModule::updatePointers);
        verify(options).save();
        compat.verify(() -> Compat.setScreen(parent));
    }

    @Test
    void onlyTheChangedFoldersAreWritten() throws Exception {
        call("loadState");
        String mine = game.root.resolve("mine").toString();
        this.<Map<Row, String>>state("folders").put(Row.SCHEMATICS, mine);
        call("applyAndClose");
        assertEquals(mine, json(game.config.resolve("litematica.json")).getAsJsonObject("Generic").get("customSchematicBaseDirectory").getAsString());
        assertFalse(Files.exists(game.config.resolve("axiom/axiom.json")));
    }

    @Test
    void pickingTheFolderThatIsSetIsAChoiceToo() throws Exception {
        Path axiom = write(game.config.resolve("axiom/axiom.json"), "{\"blueprint\":{\"customPath\":\"\"}}");
        Axiom.running("");
        call("loadState");
        this.<Set<Row>>state("foldersPicked").add(Row.BLUEPRINTS);
        call("applyAndClose");
        assertEquals("true", game.setting("homefolders.axiom.config.done"));
        assertEquals("{\"blueprint\":{\"customPath\":\"\"}}", read(axiom));
    }

    @Test
    void theScreenAlsoClosesWhenAFolderIsUncertain() throws Exception {
        Path axiom = write(game.config.resolve("axiom/axiom.json"), "{bro");
        Axiom.running("");
        call("loadState");
        this.<Set<Row>>state("foldersPicked").add(Row.BLUEPRINTS);
        call("applyAndClose");
        assertEquals("{bro", read(axiom));
        assertEquals("true", game.setting("setup.done"));
        compat.verify(() -> Compat.setScreen(parent));
    }

    @Test
    void voxySwitchedOnSetsItsRenderDistance() throws Exception {
        choose("voxyOn", true);
        call("applyAndClose");
        mods.verify(() -> Integrations.setVoxyEnabled(true));
        verify(distance).set(16);
    }

    @Test
    void thePlayersRenderDistanceStaysOtherwise() throws Exception {
        choose("voxyInitial", true);
        choose("voxyOn", true);
        call("applyAndClose");
        mods.verify(() -> Integrations.setVoxyEnabled(anyBoolean()), never());
        choose("voxyOn", false);
        call("applyAndClose");
        mods.verify(() -> Integrations.setVoxyEnabled(false));
        choose("voxyInitial", false);
        choose("voxyOn", true);
        mods.when(Integrations::runningOnVulkan).thenReturn(true);
        call("applyAndClose");
        verify(distance, never()).set(any());
    }

    @Test
    void changedPictureSettingsAreSaved() throws Exception {
        choose("gradientsOn", true);
        choose("edgesOn", false);
        choose("edgesInitial", true);
        call("applyAndClose");
        cbbg.verify(() -> Integrations.Cbbg.set(true));
        edges.verify(() -> Integrations.Edges.set(false));
    }

    /** Both reload parts of the game, which has to be back on the screen before. */
    @Test
    void theShaderIsSwitchedAfterTheScreenClosed() throws Exception {
        iris.when(Integrations.Iris::installed).thenReturn(true);
        choose("shaderInitial", Look.Shader.NONE);
        choose("shader", new Look.Shader("Some.zip", "Some", ""));
        call("applyAndClose");
        InOrder order = inOrder(Compat.class, Integrations.Iris.class);
        order.verify(compat, () -> Compat.setScreen(parent));
        order.verify(iris, () -> Integrations.Iris.apply("Some.zip"));
    }

    @Test
    void theShaderListIsReadAgainAndTheChoiceKept() throws Exception {
        Files.createDirectories(game.dir.resolve("shaderpacks"));
        choose("shader", new Look.Shader("Gone.zip", "Gone", ""));
        choose("shaderInitial", null);
        call("refreshShaderTexts");
        assertEquals(Look.Shader.NONE, state("shader"));
        assertEquals("Some", Look.withoutZip("Some.ZIP"));
        assertEquals(".zip", Look.withoutZip(".zip"));
    }
}
