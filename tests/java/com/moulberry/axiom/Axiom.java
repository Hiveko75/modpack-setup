package com.moulberry.axiom;

/** Stands in for Axiom's main class: the fields by which Modpack Setup reaches Axiom's settings in memory. */
public final class Axiom {
    /** Set before this class is loaded: Axiom is there, but has not read its settings yet. */
    public static final String STARTING = "modpack-setup.test.axiom-starting";
    public static final Configuration configuration = Boolean.getBoolean(STARTING) ? null : new Configuration();

    private Axiom() {}

    public static final class Configuration {
        public Blueprint blueprint;
    }

    public static final class Blueprint {
        public String customPath = "";
    }

    /** Axiom is running and has this folder in its settings. */
    public static void running(String folder) {
        configuration.blueprint = new Blueprint();
        configuration.blueprint.customPath = folder;
    }

    /** Axiom has no such settings, as in another version. */
    public static void different() {
        configuration.blueprint = null;
    }

    public static String folder() {
        return configuration.blueprint.customPath;
    }
}
