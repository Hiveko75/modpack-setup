package io.github.hiveko.vanillafinest.helper.datapacks;

import static io.github.hiveko.vanillafinest.helper.testing.Game.names;
import static io.github.hiveko.vanillafinest.helper.testing.Game.read;
import static io.github.hiveko.vanillafinest.helper.testing.Game.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.hiveko.vanillafinest.helper.testing.Game;
import io.github.hiveko.vanillafinest.helper.testing.Links;
import io.github.hiveko.vanillafinest.helper.testing.StagedDisk;
import io.github.hiveko.vanillafinest.helper.testing.StagedDisk.Access;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Data packs of another version are moved out of a world, and none is ever lost. */
class RetiredDatapacksTest {
    private Game game;
    private Path world;
    private Path packs;
    private Path moved;

    @BeforeEach
    void start() throws IOException {
        game = new Game();
        world = game.root.resolve("saves/World");
        packs = Files.createDirectories(world.resolve("datapacks"));
        moved = world.resolve(RetiredDatapacks.MOVED_DIR);
        list("Old.zip");
    }

    @AfterEach
    void end() throws IOException {
        game.close();
    }

    private void list(String... lines) {
        write(game.config.resolve("modpack-setup/retired-datapacks.txt"), String.join("\n", lines) + "\n");
    }

    @Test
    void onlyTheListedOnesAreMoved() {
        list("# of the 26.2 pack", "", " Old.zip ", "Folder", "Not there.zip");
        write(packs.resolve("Old.zip"), "old");
        write(packs.resolve("New.zip"), "new");
        write(packs.resolve("Folder/pack.mcmeta"), "{}");
        RetiredDatapacks.moveOut(packs);
        assertEquals(List.of("New.zip"), names(packs));
        assertEquals("old", read(moved.resolve("Old.zip")));
        assertEquals("{}", read(moved.resolve("Folder/pack.mcmeta")));
    }

    @Test
    void nothingHappensWithoutAFolderOrAList() throws IOException {
        RetiredDatapacks.moveOut(null);
        RetiredDatapacks.moveOut(world.resolve("nowhere"));
        Files.delete(game.config.resolve("modpack-setup/retired-datapacks.txt"));
        write(packs.resolve("Old.zip"), "old");
        RetiredDatapacks.moveOut(packs);
        assertEquals(List.of("Old.zip"), names(packs));
        assertFalse(Files.exists(moved));
    }

    @Test
    void theSamePackIsKeptOnceAndADifferentOneBesideIt() {
        for (String content : new String[]{"one", "one", "two", "two", "three", "one"}) {
            write(packs.resolve("Old.zip"), content);
            RetiredDatapacks.moveOut(packs);
            assertEquals(List.of(), names(packs));
        }
        assertEquals(List.of("Old (2).zip", "Old (3).zip", "Old.zip"), names(moved));
        assertEquals("one", read(moved.resolve("Old.zip")));
        assertEquals("two", read(moved.resolve("Old (2).zip")));
        assertEquals("three", read(moved.resolve("Old (3).zip")));
    }

    @Test
    void foldersAreNeverTakenForTheSame() {
        list("Folder", ".hidden");
        for (int i = 0; i < 2; i++) {
            write(packs.resolve("Folder/pack.mcmeta"), "{}");
            write(packs.resolve(".hidden/pack.mcmeta"), "{}");
            RetiredDatapacks.moveOut(packs);
        }
        assertEquals(List.of(".hidden", ".hidden (2)", "Folder", "Folder (2)"), names(moved));
    }

    @Test
    void thePackStaysWhenBothFoldersAreTheSame() {
        write(packs.resolve("Old.zip"), "old");
        Links.folder(moved, packs);
        RetiredDatapacks.moveOut(packs);
        assertEquals("old", read(packs.resolve("Old.zip")));
        assertEquals(List.of("Old.zip"), names(packs));
    }

    @Test
    void thePackStaysWhenItsFolderIsALinkToTheOther() throws IOException {
        Files.createDirectories(moved);
        write(moved.resolve("Old.zip"), "old");
        Files.delete(packs);
        Links.folder(packs, moved);
        RetiredDatapacks.moveOut(packs);
        assertEquals("old", read(moved.resolve("Old.zip")));
        assertEquals(List.of("Old.zip"), names(moved));
    }

    @Test
    void aFileThatComesFirstIsNotReplaced() {
        write(packs.resolve("Old.zip"), "old");
        RetiredDatapacks.moveOut(StagedDisk.on(packs, (access, file) -> {
            if (access == Access.MOVE && file.endsWith("Old.zip")) write(file, "came first");
        }));
        assertEquals("came first", read(moved.resolve("Old.zip")));
        assertEquals("old", read(moved.resolve("Old (2).zip")));
        assertEquals(List.of(), names(packs));
    }

    @Test
    void oneThatCannotBeComparedIsKeptBesideTheOther() {
        write(packs.resolve("Old.zip"), "old");
        write(moved.resolve("Old.zip"), "old");
        RetiredDatapacks.moveOut(StagedDisk.on(packs, (access, file) -> {
            if (access == Access.READ) throw new IOException("in use");
        }));
        assertEquals(List.of("Old (2).zip", "Old.zip"), names(moved));
    }

    @Test
    void oneThatCannotBeMovedStaysAndTheNextIsStillMoved() {
        list("Old.zip", "Other.zip");
        write(packs.resolve("Old.zip"), "old");
        write(packs.resolve("Other.zip"), "other");
        RetiredDatapacks.moveOut(StagedDisk.on(packs, (access, file) -> {
            if (access == Access.MOVE && file.endsWith("Old.zip")) throw new IOException("in use");
        }));
        assertEquals(List.of("Old.zip"), names(packs));
        assertEquals(List.of("Other.zip"), names(moved));
    }

    @Test
    void onlyPlainFileNamesAreTakenFromTheList() {
        list("../Old.zip", "a/b.zip", "a\\b.zip", ".", "..", "/Old.zip", "x\0y.zip", "Good.zip");
        assertEquals(List.of("Good.zip"), RetiredDatapacks.names());
        if (File.separatorChar == '\\') {
            list("D:Old.zip", "C:", "a?.zip", "Good.zip");
            assertEquals(List.of("Good.zip"), RetiredDatapacks.names());
        }
    }

    @Test
    void aListThatCannotBeReadMovesNothing() {
        write(packs.resolve("Old.zip"), "old");
        game.during((access, file) -> {
            if (access == Access.READ) throw new IOException("in use");
        });
        RetiredDatapacks.moveOut(packs);
        assertEquals(List.of("Old.zip"), names(packs));
        assertTrue(RetiredDatapacks.names().isEmpty());
    }
}
