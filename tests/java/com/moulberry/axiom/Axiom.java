package com.moulberry.axiom;

/** Stands in for Axiom's main class: the fields by which Modpack Setup reaches Axiom's settings in memory. */
public final class Axiom {
    public static Configuration configuration;

    private Axiom() {}

    public static final class Configuration {
        public Blueprint blueprint = new Blueprint();
    }

    public static final class Blueprint {
        public String customPath = "";
    }

    /** Axiom is running and has this folder in its settings. */
    public static void running(String folder) {
        configuration = new Configuration();
        configuration.blueprint.customPath = folder;
    }

    public static String folder() {
        return configuration.blueprint.customPath;
    }
}
