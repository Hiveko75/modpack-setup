package io.github.hiveko.vanillafinest.helper.homefolders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Modrinth App gives the game another home folder on macOS and Linux. */
class RealHomeTest {
    @Test
    void theAccountsFolderIsUsedOnlyWhenTheAppMovedIt(@TempDir Path folder) throws Exception {
        String real = Files.createDirectories(folder.resolve("me")).toString();
        String moved = folder.resolve("app/instance-data/home").toString();
        assertEquals(real, RealHome.find(moved, "Linux", false, () -> real));
        assertEquals(real, RealHome.find(moved, "Mac OS X", false, () -> real));
        assertEquals(moved, RealHome.find(moved, "Windows 11", false, () -> real));
        assertEquals(moved, RealHome.find(moved, "Linux", true, () -> real), "closed on purpose in the sandbox");
        assertEquals("/home/me", RealHome.find("/home/me", "Linux", false, () -> real));
        assertEquals("", RealHome.find(null, "Linux", false, () -> real));
    }

    @Test
    void anUnusableAnswerOfTheSystemChangesNothing(@TempDir Path folder) {
        String moved = folder.resolve("instance-data/home").toString();
        for (String answer : new String[]{null, " ", "relative", "x\0y", folder.resolve("gone").toString()}) {
            assertEquals(moved, RealHome.find(moved, "Linux", false, () -> answer));
        }
        assertEquals(moved, RealHome.find(moved, "Linux", false, () -> {
            throw new UnsatisfiedLinkError("no JNA");
        }));
        assertTrue(RealHome.movedByModrinth(moved));
        assertFalse(RealHome.movedByModrinth("x\0y") || RealHome.movedByModrinth("") || RealHome.movedByModrinth("/home"));
    }
}
