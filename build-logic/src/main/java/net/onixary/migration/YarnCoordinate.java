package net.onixary.migration;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

record YarnCoordinate(String group, String name, String version, String classifier) {
    private static final Pattern COORDINATE = Pattern.compile("^([A-Za-z0-9_.-]+):([A-Za-z0-9_.-]+):([A-Za-z0-9_.+\\-]+)(?::([A-Za-z0-9_.-]+))?$");

    static YarnCoordinate validate(String coordinate, String minecraftVersion) {
        Matcher matcher = COORDINATE.matcher(coordinate);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid Yarn coordinate: " + coordinate);
        }
        YarnCoordinate parsed = new YarnCoordinate(matcher.group(1), matcher.group(2), matcher.group(3), matcher.group(4));
        if (!parsed.group().equals("net.fabricmc") || !parsed.name().equals("yarn")) {
            throw new IllegalArgumentException("The source mapping must be net.fabricmc:yarn, got " + coordinate);
        }
        if (parsed.classifier() == null || !parsed.classifier().equals("v2")) {
            throw new IllegalArgumentException("Use the Tiny v2 Yarn artifact classifier, for example net.fabricmc:yarn:" + minecraftVersion + "+build.3:v2");
        }
        if (!parsed.version().startsWith(minecraftVersion + "+") && !parsed.version().equals(minecraftVersion)) {
            throw new IllegalArgumentException("Yarn mapping " + parsed.version() + " does not match this project's Minecraft " + minecraftVersion);
        }
        return parsed;
    }

    String artifactNotation() {
        return group + ':' + name + ':' + version + ':' + classifier;
    }
}
