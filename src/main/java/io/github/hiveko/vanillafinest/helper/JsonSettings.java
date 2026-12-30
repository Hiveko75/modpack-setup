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
     * @return false when the change said that nothing is to be written
     * @throws JsonParseException when the file (or the default) is no group of settings; it is left as it is
     * @throws IOException when it cannot be read or written, is gone all of a sudden, or keeps changing; it is left as it is
     */
    public static boolean change(Path file, Path modpackDefault, Edit edit) throws IOException {
        boolean wasThere = false;
        for (int attempt = 0; attempt < TRIES; attempt++) {
            String text = text(file);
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
            if (ResourcePackUpdate.write(file, GSON.toJson(json) + "\n", () -> has(file, text))) return true;
        }
        throw new IOException("something else keeps changing " + file);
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
