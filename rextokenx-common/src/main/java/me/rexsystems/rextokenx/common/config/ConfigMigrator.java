package me.rexsystems.rextokenx.common.config;

import org.yaml.snakeyaml.Yaml;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Adds keys present in the bundled jar resource but missing from the user's YAML config file,
 * preserving the user's existing values and comments. Creates a {@code .bak} backup the first
 * time it has to write to a file.
 *
 * <p>Limitations:
 * <ul>
 *   <li>Assumes the user's file uses the same indentation as the bundled template (2 spaces).</li>
 *   <li>Only adds missing keys; never removes or reorders existing ones.</li>
 *   <li>Only descends into sub-keys when both the bundled value and the user's value are maps.</li>
 * </ul>
 */
public final class ConfigMigrator {

    private ConfigMigrator() {
    }

    /**
     * Run a migration pass on {@code configFile}, pulling missing keys from {@code bundledStream}.
     *
     * @param configFile     the file the user is editing on disk
     * @param bundledStream  an InputStream over the bundled default YAML (closed by this method)
     * @param infoLog        callback for informational messages
     * @param warnLog        callback for warnings/errors that should not abort startup
     * @return the list of dotted paths that were added; empty if nothing changed
     */
    public static List<String> migrate(File configFile, InputStream bundledStream,
                                       Consumer<String> infoLog, Consumer<String> warnLog) {
        if (configFile == null || !configFile.exists()) {
            return Collections.emptyList();
        }

        Yaml yaml = new Yaml();

        // Load bundled template
        String bundledText;
        Map<String, Object> defaults;
        try (InputStream is = bundledStream) {
            if (is == null) {
                warnLog.accept("Bundled config resource not found, skipping migration.");
                return Collections.emptyList();
            }
            byte[] bytes = is.readAllBytes();
            bundledText = new String(bytes, StandardCharsets.UTF_8);
            defaults = yaml.load(new ByteArrayInputStream(bytes));
        } catch (IOException e) {
            warnLog.accept("Failed to read bundled config for migration: " + e.getMessage());
            return Collections.emptyList();
        }
        if (defaults == null) defaults = new LinkedHashMap<>();

        // Load user file
        String userText;
        Map<String, Object> current;
        try {
            byte[] bytes = Files.readAllBytes(configFile.toPath());
            userText = new String(bytes, StandardCharsets.UTF_8);
            current = yaml.load(new ByteArrayInputStream(bytes));
        } catch (IOException e) {
            warnLog.accept("Failed to read user config for migration: " + e.getMessage());
            return Collections.emptyList();
        }
        if (current == null) current = new LinkedHashMap<>();

        // Find missing paths (highest-level missing nodes only)
        List<String> missing = new ArrayList<>();
        findMissingPaths(defaults, current, "", missing);

        if (missing.isEmpty()) return Collections.emptyList();

        // Backup before mutating
        try {
            Path backup = configFile.toPath().resolveSibling(configFile.getName() + ".bak");
            Files.copy(configFile.toPath(), backup, StandardCopyOption.REPLACE_EXISTING);
            infoLog.accept("Backed up old config to " + backup.getFileName());
        } catch (IOException e) {
            warnLog.accept("Failed to backup config: " + e.getMessage());
        }

        // Inject each missing path
        String newContent = userText;
        List<String> applied = new ArrayList<>();
        for (String path : missing) {
            String segment = extractSegment(bundledText, path);
            if (segment == null) {
                warnLog.accept("Could not locate '" + path + "' in bundled config; skipping.");
                continue;
            }
            String updated = insertSegment(newContent, path, segment);
            if (updated != null) {
                newContent = updated;
                applied.add(path);
            } else {
                warnLog.accept("Could not insert '" + path + "' into user config; skipping.");
            }
        }

        if (applied.isEmpty()) return Collections.emptyList();

        try {
            Files.write(configFile.toPath(), newContent.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            warnLog.accept("Failed to write migrated config: " + e.getMessage());
            return Collections.emptyList();
        }

        return applied;
    }

    @SuppressWarnings("unchecked")
    private static void findMissingPaths(Map<String, Object> defaults, Map<String, Object> current,
                                         String prefix, List<String> result) {
        for (Map.Entry<String, Object> entry : defaults.entrySet()) {
            String key = entry.getKey();
            String fullPath = prefix.isEmpty() ? key : prefix + "." + key;
            if (!current.containsKey(key)) {
                result.add(fullPath);
            } else {
                Object dval = entry.getValue();
                Object cval = current.get(key);
                if (dval instanceof Map && cval instanceof Map) {
                    findMissingPaths((Map<String, Object>) dval, (Map<String, Object>) cval,
                            fullPath, result);
                }
            }
        }
    }

    /**
     * Extracts the text block for {@code path} from {@code bundledText}, including the immediately
     * preceding comment block (if any).
     */
    private static String extractSegment(String bundledText, String path) {
        String[] parts = path.split("\\.");
        String[] lines = bundledText.split("\n", -1);

        int lineIdx = findKeyLine(lines, parts);
        if (lineIdx < 0) return null;

        // Walk backward to gather preceding comment block (contiguous # lines and blank lines)
        int startIdx = lineIdx;
        while (startIdx > 0) {
            String prev = lines[startIdx - 1];
            String trimmed = prev.trim();
            if (trimmed.startsWith("#") || trimmed.isEmpty()) {
                startIdx--;
            } else {
                break;
            }
        }
        // Skip leading blank lines so we don't pollute the segment
        while (startIdx < lineIdx && lines[startIdx].trim().isEmpty()) startIdx++;

        // Find end of this key's block (first line at same/shallower depth that is not blank/comment)
        int keyDepth = countLeadingSpaces(lines[lineIdx]);
        int endIdx = lineIdx + 1;
        while (endIdx < lines.length) {
            String l = lines[endIdx];
            String trimmed = l.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                endIdx++;
                continue;
            }
            int d = countLeadingSpaces(l);
            if (d <= keyDepth) break;
            endIdx++;
        }
        // Trim trailing blank/comment lines (they belong to the next section)
        while (endIdx > lineIdx + 1) {
            String l = lines[endIdx - 1];
            if (l.trim().isEmpty() || l.trim().startsWith("#")) {
                endIdx--;
            } else {
                break;
            }
        }

        StringBuilder sb = new StringBuilder();
        for (int i = startIdx; i < endIdx; i++) {
            sb.append(lines[i]);
            sb.append('\n');
        }
        return sb.toString();
    }

    /**
     * Returns the line index in {@code lines} that defines the dotted {@code pathParts}, or -1.
     * Each level is expected to be indented by 2 spaces beyond its parent.
     */
    private static int findKeyLine(String[] lines, String[] pathParts) {
        int sectionStart = 0;
        int sectionEnd = lines.length;
        int parentDepth = -2; // so parentDepth + 2 == 0 for the first part
        int foundLine = -1;

        for (int p = 0; p < pathParts.length; p++) {
            String key = pathParts[p];
            int expectedDepth = parentDepth + 2;
            foundLine = -1;

            for (int i = sectionStart; i < sectionEnd; i++) {
                String line = lines[i];
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                int d = countLeadingSpaces(line);
                if (p > 0 && d <= parentDepth) {
                    // parent's section ended without finding the key
                    sectionEnd = i;
                    break;
                }
                if (d != expectedDepth) continue;
                String afterIndent = line.substring(d);
                if (afterIndent.equals(key + ":") || afterIndent.startsWith(key + ":")
                        || afterIndent.startsWith(key + " :")) {
                    foundLine = i;
                    break;
                }
            }
            if (foundLine < 0) return -1;

            parentDepth = countLeadingSpaces(lines[foundLine]);
            sectionStart = foundLine + 1;
            // Tighten sectionEnd to where this newly found key's block ends
            for (int i = sectionStart; i < sectionEnd; i++) {
                String line = lines[i];
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
                int d = countLeadingSpaces(line);
                if (d <= parentDepth) {
                    sectionEnd = i;
                    break;
                }
            }
        }
        return foundLine;
    }

    /**
     * Inserts {@code segment} into {@code userText} so that {@code path}'s parent section gets
     * the new key appended at its end. For top-level paths, {@code segment} is appended to the
     * end of file. Returns the updated text, or {@code null} on failure.
     */
    private static String insertSegment(String userText, String path, String segment) {
        String[] parts = path.split("\\.");

        if (parts.length == 1) {
            StringBuilder sb = new StringBuilder(userText);
            if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') sb.append('\n');
            sb.append('\n');
            sb.append(segment);
            return sb.toString();
        }

        String[] parentParts = new String[parts.length - 1];
        System.arraycopy(parts, 0, parentParts, 0, parts.length - 1);

        String[] lines = userText.split("\n", -1);
        int parentLine = findKeyLine(lines, parentParts);
        if (parentLine < 0) {
            // Parent missing — fall back to top-level append.
            StringBuilder sb = new StringBuilder(userText);
            if (sb.length() > 0 && sb.charAt(sb.length() - 1) != '\n') sb.append('\n');
            sb.append('\n');
            sb.append(segment);
            return sb.toString();
        }

        int parentDepth = countLeadingSpaces(lines[parentLine]);
        int insertAt = parentLine + 1;
        int lastNonBlank = parentLine;
        for (int i = parentLine + 1; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            int d = countLeadingSpaces(line);
            if (d <= parentDepth) {
                insertAt = lastNonBlank + 1;
                break;
            }
            lastNonBlank = i;
            insertAt = i + 1;
        }
        if (insertAt > lines.length) insertAt = lines.length;

        StringBuilder sb = new StringBuilder();
        // Reconstruct text up to insertAt
        for (int i = 0; i < insertAt; i++) {
            sb.append(lines[i]);
            // Re-add newline except possibly for last line
            if (i < lines.length - 1 || userText.endsWith("\n")) {
                sb.append('\n');
            }
        }
        sb.append(segment);
        for (int i = insertAt; i < lines.length; i++) {
            sb.append(lines[i]);
            if (i < lines.length - 1 || userText.endsWith("\n")) {
                sb.append('\n');
            }
        }
        return sb.toString();
    }

    private static int countLeadingSpaces(String line) {
        int n = 0;
        while (n < line.length() && line.charAt(n) == ' ') n++;
        return n;
    }
}
