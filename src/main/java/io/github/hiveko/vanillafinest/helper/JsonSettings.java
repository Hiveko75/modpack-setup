package io.github.hiveko.vanillafinest.helper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/** Changes a setting in the JSON file of another mod, and keeps what something else saves in it at the same time. */
public final class JsonSettings {
    /** Settings without a value ({@code null}) are written too; Gson leaves them out otherwise. */
    private static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeNulls().create();
    private static final int TRIES = 3;

    /** The change itself. It is made again on the new content when the file changed meanwhile. */
    @FunctionalInterface
    public interface Edit {
        /** False when nothing is to be written. */
        boolean apply(JsonObject json) throws IOException;
    }

    private JsonSettings() {}

    /**
     * Reads the file, makes the change and replaces the file, only while it still has the text the change was made in.
     * Otherwise it is read again. Without a file, the start is the modpack's default for it, or no settings at all; a file
     * that appears before the new one is in place counts as a change too. Something that saves between the last look and the
     * replacement is not noticed.
     *
     * <p>When the file, or a folder above it, is a link, everything is done in the one file it leads to at first. A link that
     * leads somewhere else by then ends it, and neither file is replaced (after the last look, only the first one can be).
     *
     * @return false when the change said that nothing is to be written
     * @throws JsonParseException when the file (or the default) is no group of settings; it is left as it is
     * @throws IOException when it cannot be read or written, is gone all of a sudden, keeps changing, or is a link that leads
     *     somewhere else meanwhile
     */
    public static boolean change(Path file, Path modpackDefault, Edit edit) throws IOException {
        Path target = ResourcePackUpdate.target(file);
        boolean wasThere = false;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            String text = text(target);
            sameTarget(file, target);
            if (text == null && wasThere) throw new IOException(file + " was removed meanwhile");
            JsonObject json;
            try {
                json = text != null ? parse(file, text) : start(modpackDefault);
            } catch (JsonParseException e) {
                if (attempt == 0) throw e;
                throw new IOException(file + " is being changed by something else", e); // perhaps only half written yet
            }
            wasThere |= text != null;
            if (!edit.apply(json)) return false;
            boolean replaced = ResourcePackUpdate.replace(target, GSON.toJson(json) + "\n",
                    () -> ResourcePackUpdate.leadsTo(file, target) && has(target, text));
            sameTarget(file, target);
            if (replaced) return true;
        }
        throw new IOException("something else keeps changing " + file);
    }

    private static void sameTarget(Path file, Path target) throws IOException {
        if (!ResourcePackUpdate.leadsTo(file, target)) throw new IOException(file + " no longer leads to " + target);
    }

    /** Null only when it is certain that there is no such file. */
    private static String text(Path file) throws IOException {
        return ResourcePackUpdate.absent(file) ? null : Files.readString(file, StandardCharsets.UTF_8);
    }

    private static boolean has(Path file, String text) {
        try {
            return Objects.equals(text(file), text);
        } catch (IOException e) {
            return false;
        }
    }

    private static JsonObject start(Path modpackDefault) throws IOException {
        String text = text(modpackDefault);
        return text == null ? new JsonObject() : parse(modpackDefault, text);
    }

    private static JsonObject parse(Path file, String text) {
        JsonElement json;
        try {
            json = JsonParser.parseString(text);
        } catch (JsonParseException e) {
            throw new JsonParseException(file + " is not readable as JSON; left as it is", e);
        }
        if (!json.isJsonObject()) throw new JsonParseException(file + " has no settings in it; left as it is");
        return json.getAsJsonObject();
    }
}
