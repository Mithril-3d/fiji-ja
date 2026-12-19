package io.github.imagej_ja;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads English-to-Japanese translation entries from JSON (SolidCraft-style flat key-value map).
 * External override file (Fiji.app/plugins/imagej-ja/ja.json) takes precedence over bundled resource.
 */
public final class TranslationCatalog {

    private static final String BUNDLED_RESOURCE = "/locales/ja.json";
    private static final Type MAP_TYPE = new TypeToken<Map<String, String>>() {}.getType();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Pattern TRAILING_SHORTCUT = Pattern.compile("^(.*?)(\\s*\\[[^\\]]+\\])(\\.{3})?$");

    private volatile Map<String, String> entries = Collections.emptyMap();
    private final Set<String> untranslated = ConcurrentHashMap.newKeySet();

    public TranslationCatalog() {
        reload();
    }

    public Path getExternalDir() {
        String pluginsProp = System.getProperty("plugins.dir");
        if (pluginsProp != null && !pluginsProp.isEmpty()) {
            Path p = Paths.get(pluginsProp);
            if (!p.getFileName().toString().equalsIgnoreCase("plugins")) {
                p = p.resolve("plugins");
            }
            return p.resolve("imagej-ja");
        }
        return Paths.get(System.getProperty("user.home"), ".imagej-ja");
    }

    public Path getExternalCatalogPath() {
        return getExternalDir().resolve("ja.json");
    }

    public Path getUntranslatedDumpPath() {
        return getExternalDir().resolve("untranslated.json");
    }

    public synchronized void reload() {
        Map<String, String> merged = new LinkedHashMap<>();

        // 1. Load bundled default catalog
        try (InputStream is = TranslationCatalog.class.getResourceAsStream(BUNDLED_RESOURCE)) {
            if (is != null) {
                try (Reader r = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                    Map<String, String> bundled = GSON.fromJson(r, MAP_TYPE);
                    if (bundled != null) {
                        merged.putAll(bundled);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[imagej-ja] Failed to load bundled catalog: " + e.getMessage());
        }

        // 2. Overlay external user catalog if present
        Path ext = getExternalCatalogPath();
        if (Files.isRegularFile(ext)) {
            try (Reader r = Files.newBufferedReader(ext, StandardCharsets.UTF_8)) {
                Map<String, String> custom = GSON.fromJson(r, MAP_TYPE);
                if (custom != null) {
                    merged.putAll(custom);
                }
            } catch (Exception e) {
                System.err.println("[imagej-ja] Failed to load external catalog (" + ext + "): " + e.getMessage());
            }
        }

        this.entries = Collections.unmodifiableMap(merged);
    }

    public int size() {
        return entries.size();
    }

    /**
     * Translates an English UI label. Returns null if no translation exists.
     */
    public String translate(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        if ("-".equals(raw)) {
            return null;
        }

        // Exact match
        String hit = entries.get(raw);
        if (hit != null && !hit.isEmpty()) {
            return hit;
        }

        // Trimmed match (preserving leading/trailing spaces)
        String trimmed = raw.trim();
        if (!trimmed.equals(raw)) {
            hit = entries.get(trimmed);
            if (hit != null && !hit.isEmpty()) {
                return hit;
            }
        }

        // Trailing colon fallback: "Width:" -> translate("Width") + ":"
        if (trimmed.endsWith(":")) {
            String base = trimmed.substring(0, trimmed.length() - 1).trim();
            hit = entries.get(base);
            if (hit != null && !hit.isEmpty()) {
                return hit + ":";
            }
        }

        // Trailing ellipsis fallback: "Gaussian Blur..." or "Save as ..." -> translate(base) + "..."
        if (trimmed.endsWith("...")) {
            String base = trimmed.substring(0, trimmed.length() - 3).trim();
            hit = entries.get(base + "...");
            if (hit != null && !hit.isEmpty()) {
                return hit;
            }
            hit = entries.get(base);
            if (hit != null && !hit.isEmpty()) {
                return hit.endsWith("...") ? hit : (hit + "...");
            }
        }

        // Trailing shortcut fallback: "Main Window [enter]", "Start Animation [\]", "Reslice [/]..."
        Matcher m = TRAILING_SHORTCUT.matcher(trimmed);
        if (m.matches()) {
            String base = m.group(1).trim();
            String bracket = m.group(2);
            String ellipsis = m.group(3) != null ? m.group(3) : "";
            String baseHit = entries.get(base + ellipsis);
            if (baseHit != null && !baseHit.isEmpty()) {
                if (!ellipsis.isEmpty() && baseHit.endsWith("...")) {
                    return baseHit.substring(0, baseHit.length() - 3) + bracket + "...";
                }
                return baseHit + bracket;
            }
            baseHit = entries.get(base);
            if (baseHit != null && !baseHit.isEmpty()) {
                return baseHit + bracket + ellipsis;
            }
        }

        // Record untranslated candidate in memory only (capped to avoid unbounded growth)
        if (untranslated.size() < 2000 && shouldRecordUntranslated(trimmed)) {
            untranslated.add(trimmed);
        }
        return null;
    }

    private static boolean shouldRecordUntranslated(String text) {
        if (text.length() < 2) return false;
        // Skip strings that already contain Japanese characters
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u3040' && c <= '\u9FFF') {
                return false;
            }
        }
        // Skip purely numeric/punctuation strings
        boolean hasLetter = false;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetter(text.charAt(i))) {
                hasLetter = true;
                break;
            }
        }
        return hasLetter;
    }

    public Path dumpUntranslated() throws IOException {
        Path dir = getExternalDir();
        Files.createDirectories(dir);
        Path out = getUntranslatedDumpPath();
        Map<String, String> sorted = new TreeMap<>();
        for (String key : untranslated) {
            if (!entries.containsKey(key)) {
                sorted.put(key, "");
            }
        }
        try (Writer w = Files.newBufferedWriter(out, StandardCharsets.UTF_8)) {
            GSON.toJson(sorted, w);
        }
        return out;
    }

    public int getUntranslatedCount() {
        return untranslated.size();
    }
}
