package io.github.hiveko.vanillafinest.helper.folders;

/**
 * Minecraft 1.21.11: the method of {@code net.minecraft.client.Screenshot} that makes the screenshots folder
 * (a lambda inside Screenshot.grab; its first {@code new File(File, String)} is {@code <game folder>/screenshots}). The build
 * tools leave lambdas under Fabric's intermediary name, which is also the name in the running game. Used by
 * ScreenshotFolderMixin.
 */
public final class ScreenshotSave {
    public static final String METHOD = "method_68157";

    private ScreenshotSave() {}
}
