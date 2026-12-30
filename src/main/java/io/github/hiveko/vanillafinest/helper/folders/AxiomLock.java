package io.github.hiveko.vanillafinest.helper.folders;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Two games started from the same instance take turns with Axiom's blueprint folder: one setting it by itself, the other
 * saving what the player chose. The lock is the system's own, on an empty file that stays: it ends with the game that
 * holds it, also after a crash. Nobody waits longer than asked for. Where the system has no such locks, there is none.
 */
public final class AxiomLock implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("Modpack Setup");
    private static final long PAUSE_MILLIS = 20;

    private final FileChannel channel;
    private final boolean busy;

    private AxiomLock(FileChannel channel, boolean busy) {
        this.channel = channel;
        this.busy = busy;
    }

    static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("modpack-setup").resolve("axiom.lock");
    }

    /** Takes the lock, trying for this long when another game has it. */
    public static AxiomLock take(long waitMillis) {
        FileChannel channel = null;
        try {
            Files.createDirectories(file().getParent());
            channel = open(file());
            long start = System.nanoTime();
            while (!locked(channel)) {
                if (System.nanoTime() - start >= waitMillis * 1_000_000) {
                    close(channel);
                    return new AxiomLock(null, true);
                }
                Thread.sleep(PAUSE_MILLIS);
            }
            return new AxiomLock(channel, false);
        } catch (IOException e) {
            LOGGER.warn("Axiom blueprints: {} cannot be locked ({}); going on without", file(), e.toString());
            close(channel);
            return new AxiomLock(null, false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            close(channel);
            return new AxiomLock(null, true);
        }
    }

    /** Only an ordinary file is opened: a link is not followed, and a pipe could hold up the game. Nothing in it changes. */
    private static FileChannel open(Path file) throws IOException {
        if (!Files.notExists(file, LinkOption.NOFOLLOW_LINKS) && !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("not an ordinary file");
        }
        return FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
    }

    private static boolean locked(FileChannel channel) throws IOException {
        try {
            return channel.tryLock() != null;
        } catch (OverlappingFileLockException e) {
            return false; // held by this same game
        }
    }

    /** True when another game had it all the time. */
    public boolean busy() {
        return busy;
    }

    @Override
    public void close() {
        close(channel);
    }

    /** Closing the file ends the lock. */
    private static void close(FileChannel channel) {
        if (channel == null) return;
        try {
            channel.close();
        } catch (IOException e) {
            LOGGER.warn("Axiom blueprints: {} could not be closed ({})", file(), e.toString());
        }
    }
}
