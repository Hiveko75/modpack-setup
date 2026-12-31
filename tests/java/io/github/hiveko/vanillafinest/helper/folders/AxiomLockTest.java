package io.github.hiveko.vanillafinest.helper.folders;

import static io.github.hiveko.vanillafinest.helper.testing.Game.read;
import static io.github.hiveko.vanillafinest.helper.testing.Game.write;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.hiveko.vanillafinest.helper.testing.Game;
import io.github.hiveko.vanillafinest.helper.testing.Links;
import io.github.hiveko.vanillafinest.helper.testing.OtherGame;
import io.github.hiveko.vanillafinest.helper.testing.StagedDisk.Access;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Two games take turns, and nobody is held up for long. */
class AxiomLockTest {
    private Game game;
    private Path file;

    @BeforeEach
    void start() {
        game = new Game();
        file = game.config.resolve("modpack-setup/axiom.lock");
    }

    @AfterEach
    void end() throws IOException {
        game.close();
    }

    @Test
    void theNextOneGetsItWhenTheFirstIsDone() {
        try (AxiomLock first = AxiomLock.take(0)) {
            assertFalse(first.busy());
            try (AxiomLock second = AxiomLock.take(0)) {
                assertTrue(second.busy());
            }
        }
        try (AxiomLock third = AxiomLock.take(0)) {
            assertFalse(third.busy());
        }
        assertEquals("", read(file));
    }

    @Test
    void anotherGameHasItUntilItEnds() throws IOException {
        try (OtherGame other = OtherGame.locks(file)) {
            try (AxiomLock lock = AxiomLock.take(0)) {
                assertTrue(lock.busy());
            }
        }
        try (AxiomLock lock = AxiomLock.take(1000)) {
            assertFalse(lock.busy());
        }
    }

    @Test
    void waitsForAnotherGameThatFinishesInTime() {
        AxiomLock first = AxiomLock.take(0);
        AtomicInteger tries = new AtomicInteger();
        game.during((access, path) -> {
            if (access == Access.LOCK && tries.incrementAndGet() == 3) first.close();
        });
        try (AxiomLock second = AxiomLock.take(60_000)) {
            assertFalse(second.busy());
        }
        assertEquals(3, tries.get());
    }

    @Test
    @Timeout(20)
    void givesUpWhenTheTimeIsOver() {
        AtomicInteger tries = new AtomicInteger();
        game.during((access, path) -> {
            if (access == Access.LOCK) tries.incrementAndGet();
        });
        try (AxiomLock first = AxiomLock.take(0)) {
            assertFalse(first.busy());
            tries.set(0);
            try (AxiomLock second = AxiomLock.take(0)) {
                assertTrue(second.busy());
            }
            assertEquals(1, tries.getAndSet(0), "no time to wait: one look");
            long start = System.nanoTime();
            try (AxiomLock third = AxiomLock.take(50)) {
                assertTrue(third.busy());
            }
            assertTrue(System.nanoTime() - start >= 50_000_000, "not before the time is over");
            assertTrue(tries.get() > 1, "looks again while it waits");
        }
    }

    @Test
    void anInterruptedWaitCountsAsBusyAndIsPassedOn() {
        try (AxiomLock first = AxiomLock.take(0)) {
            assertFalse(first.busy());
            Thread.currentThread().interrupt();
            try (AxiomLock second = AxiomLock.take(60_000)) {
                assertTrue(second.busy());
            }
            assertTrue(Thread.interrupted());
        }
    }

    @Test
    void whatIsInTheFileStays() {
        write(file, "a player's note");
        AxiomLock.take(0).close();
        assertEquals("a player's note", read(file));
    }

    @Test
    void goesOnWithoutALockWhereThereCanBeNone() throws IOException {
        Files.createDirectories(file);
        try (AxiomLock lock = AxiomLock.take(1000)) {
            assertFalse(lock.busy());
        }
        assertTrue(Files.isDirectory(file));
    }

    @Test
    void aLinkIsNotFollowed() {
        Path elsewhere = game.root.resolve("elsewhere");
        Links.folder(file, elsewhere);
        try (AxiomLock lock = AxiomLock.take(0)) {
            assertFalse(lock.busy());
        }
        assertFalse(Files.exists(elsewhere));
    }

    @Test
    void aFailingLockOrDiskHoldsNothingUp() {
        game.during((access, path) -> {
            if (access == Access.LOCK) throw new IOException("no locks here");
        });
        try (AxiomLock lock = AxiomLock.take(1000)) {
            assertFalse(lock.busy());
        }
        AtomicInteger closed = new AtomicInteger();
        game.during((access, path) -> {
            if (access == Access.CLOSE) {
                closed.incrementAndGet();
                throw new IOException("drive gone");
            }
        });
        AxiomLock lock = AxiomLock.take(0);
        assertFalse(lock.busy());
        lock.close();
        assertEquals(1, closed.get(), "the failure is only logged");
    }
}
