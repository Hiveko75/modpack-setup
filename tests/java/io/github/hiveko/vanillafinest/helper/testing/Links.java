package io.github.hiveko.vanillafinest.helper.testing;

import static org.junit.jupiter.api.Assumptions.abort;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;

/** Links as a player can have them. */
public final class Links {
    private Links() {}

    /** A folder link; on Windows a junction, which needs no special rights. Also to a folder that is not there. */
    public static Path folder(Path link, Path target) {
        try {
            Files.createDirectories(link.getParent());
            try {
                return Files.createSymbolicLink(link, target);
            } catch (IOException | UnsupportedOperationException e) {
                Process made = new ProcessBuilder("cmd", "/c", "mklink", "/J", link.toString(), target.toString())
                        .redirectErrorStream(true).start();
                String said = new String(made.getInputStream().readAllBytes());
                if (made.waitFor() != 0) throw new AssertionError("no link: " + said, e);
                return link;
            }
        } catch (IOException e) {
            throw new AssertionError(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }

    /** A link to a file. The test ends here, as not for this system, where the player has no right to make one. */
    public static Path file(Path link, Path target) {
        try {
            Files.createDirectories(link.getParent());
            return Files.createSymbolicLink(link, target);
        } catch (IOException | UnsupportedOperationException e) {
            return abort("no right to make a link to a file here: " + e);
        }
    }

    /** The link leads somewhere else from now on. */
    public static void redirect(Path link, Path target) {
        try {
            Files.delete(link);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        folder(link, target);
    }

    public static boolean is(Path path) throws IOException {
        BasicFileAttributes is = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        return is.isSymbolicLink() || is.isOther();
    }
}
