package io.github.hiveko.vanillafinest.helper.testing;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** A second game, in a process of its own, that has a file locked until it is closed. */
public final class OtherGame implements AutoCloseable {
    private final Process process;

    private OtherGame(Process process) {
        this.process = process;
    }

    public static OtherGame locks(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        ProcessBuilder start = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", System.getProperty("java.class.path"), OtherGame.class.getName(), file.toString());
        start.environment().remove("JAVA_TOOL_OPTIONS");
        OtherGame other = new OtherGame(start.redirectError(ProcessBuilder.Redirect.INHERIT).start());
        String said = other.process.inputReader().readLine();
        if (!"locked".equals(said)) throw new AssertionError("the second game did not start: " + said);
        return other;
    }

    /** Its lock ends with it, however it ends. */
    @Override
    public void close() {
        process.destroyForcibly();
        try {
            process.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public static void main(String[] args) throws IOException {
        try (FileChannel channel = FileChannel.open(Path.of(args[0]), StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             FileLock lock = channel.lock()) {
            System.out.println(lock.isValid() ? "locked" : "not locked");
            while (System.in.read() >= 0) {
                // until the test ends it
            }
        }
    }
}
