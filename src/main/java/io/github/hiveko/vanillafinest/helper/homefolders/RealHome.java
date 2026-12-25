package io.github.hiveko.vanillafinest.helper.homefolders;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The user's home folder.
 *
 * <p>That is Java's {@code user.home}, with one exception. The Modrinth App starts the game on macOS and Linux with
 * {@code -Duser.home} and {@code HOME} set to a folder of its own, {@code <app folder>/instance-data/home}. Its
 * sandbox needs that, but the app (seen in its code of 21 December 2026, version 0.25.1) does it with the sandbox
 * switched off too. Everything that looks for the launcher's Minecraft folder, the desktop or the documents folder
 * under the home folder then ends up inside the app's own data.
 *
 * <p>So when the home folder Java reports is such an {@code instance-data/home} folder and the game does not run in
 * the app's sandbox, the home folder of the user account is used: the one the system keeps for the account
 * ({@code getpwuid}), which no launcher can change. With the sandbox on nothing is changed, because the real home
 * folder is closed to the game there on purpose. Windows is left alone: the app does not move the home folder there.
 */
public final class RealHome {
    /** The app says so itself in the environment when its sandbox is on. */
    static final String SANDBOX_VARIABLE = "INSIDE_MODRINTH_SANDBOX";
    private static volatile String found;

    private RealHome() {}

    /** The home folder to build folders from; never null, empty when Java reports none. */
    public static String get() {
        String home = found;
        if (home == null) {
            home = find(System.getProperty("user.home", ""), System.getProperty("os.name", ""),
                    System.getenv(SANDBOX_VARIABLE) != null, RealHome::accountHome);
            found = home;
        }
        return home;
    }

    /** True when the launcher handed the game another home folder than the account's, and the real one is used. */
    public static boolean redirected() {
        return !get().equals(System.getProperty("user.home", ""));
    }

    /**
     * @param javaHome  what Java reports as the home folder
     * @param os        the system's name as Java reports it
     * @param sandboxed whether the game runs in the Modrinth App's sandbox
     * @param account   looks up the account's home folder; null when it cannot be found
     */
    static String find(String javaHome, String os, boolean sandboxed, Supplier<String> account) {
        if (javaHome == null) javaHome = "";
        if (sandboxed || os == null || os.toLowerCase(Locale.ROOT).contains("win") || !movedByModrinth(javaHome)) return javaHome;
        String real;
        try {
            real = account.get();
        } catch (Throwable t) {
            return javaHome;
        }
        if (real == null || real.isBlank()) return javaHome;
        try {
            Path folder = Paths.get(real);
            if (!folder.isAbsolute() || !Files.isDirectory(folder)) return javaHome;
            if (folder.normalize().equals(Paths.get(javaHome).normalize())) return javaHome;
            return folder.toString();
        } catch (InvalidPathException e) {
            return javaHome;
        }
    }

    /** The folder the Modrinth App gives the game as its home: {@code home} inside its {@code instance-data} folder. */
    static boolean movedByModrinth(String home) {
        try {
            Path folder = Paths.get(home).normalize();
            Path parent = folder.getParent();
            return folder.getFileName() != null && parent != null && parent.getFileName() != null
                    && folder.getFileName().toString().equals("home")
                    && parent.getFileName().toString().equals("instance-data");
        } catch (InvalidPathException e) {
            return false;
        }
    }

    /** The home folder the system keeps for the account the game runs as; null when it cannot be read. */
    private static String accountHome() {
        return Account.home(System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac"));
    }

    /** Kept apart so that this class also loads when JNA is missing; the game ships JNA on every system. */
    private static final class Account {
        private interface C extends com.sun.jna.Library {
            int getuid();

            com.sun.jna.Pointer getpwuid(int uid);
        }

        /**
         * Where the home folder's text pointer is in the 64-bit {@code struct passwd}: after name and password
         * (two pointers), user and group id (two ints) and the full name (one pointer) on Linux; macOS has a
         * change time and a class in front of the full name as well.
         */
        private static final long HOME_ON_LINUX = 32;
        private static final long HOME_ON_MACOS = 48;

        static String home(boolean macOs) {
            if (com.sun.jna.Native.POINTER_SIZE != 8) return null;
            C c = com.sun.jna.Native.load("c", C.class);
            com.sun.jna.Pointer entry = c.getpwuid(c.getuid());
            if (entry == null) return null;
            com.sun.jna.Pointer home = entry.getPointer(macOs ? HOME_ON_MACOS : HOME_ON_LINUX);
            return home == null ? null : home.getString(0, "UTF-8");
        }
    }
}
