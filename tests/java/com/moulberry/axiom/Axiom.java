package com.moulberry.axiom;

/** Stands in for Axiom's main class: the fields by which Modpack Setup reaches Axiom's settings in memory. */
public final class Axiom {
    /** Set before this class is loaded: Axiom is there, but has not read its settings yet. */
    public static final String STARTING = "modpack-setup.test.axiom-starting";
    private static final Configuration SETTINGS = Boolean.getBoolean(STARTING) ? null : new Configuration();
    /** The mod looks this field up by its name, and what is in it by the object's own class. */
    public static final Object configuration = SETTINGS;

    private Axiom() {}

    public static final class Configuration {
        public Blueprint blueprint;
    }

    public static final class Blueprint {
        public String customPath = "";
    }

    /** Axiom is running and has this folder in its settings. */
    public static void running(String folder) {
        SETTINGS.blueprint = new Blueprint();
        SETTINGS.blueprint.customPath = folder;
    }

    /** Axiom has no such settings, as in another version. */
    public static void different() {
        SETTINGS.blueprint = null;
    }

    public static String folder() {
        return SETTINGS.blueprint.customPath;
    }
}
