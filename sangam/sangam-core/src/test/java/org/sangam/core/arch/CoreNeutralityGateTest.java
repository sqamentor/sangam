// SPDX-License-Identifier: Apache-2.0
package org.sangam.core.arch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * SD-659 / SD-660 core-neutrality gate. The core modules (engine, core, config, rest-core, security, server) never name a
 * department, a State or a department system, in code, string literals, resource names or configuration: system-specific
 * handling belongs to the outer layer (connector plug-ins, adapters, packs, profile data). Comments are ignored (they may
 * cite the lesson a generic rule came from). Identifiers are split into words (camelCase, '_', '-', '.', '/'), so
 * {@code IfmsBudget} is found and {@code ModelHistory} is not "Delhi". Pending items sit on a shrink-only ratchet with
 * their reason: a new hit fails, and so does a ratchet entry whose hit is gone. Promotion of an outer-layer workaround
 * into core goes through docs/records/SANGAM-CORE-LEARNING-REGISTER.md as a generic capability, never under its
 * department's name. Run from sangam-core, so the reactor root is the parent folder.
 */
class CoreNeutralityGateTest {

    static final List<String> CORE_MODULES = List.of("sangam-engine", "sangam-core", "sangam-config", "sangam-rest-core",
            "sangam-security", "sangam-server");

    /** Department, department-system and State/UT words (lower case, one word each; multi-word names joined). */
    static final Set<String> WORDS = Set.of(
            "ifms", "phed", "pfms", "rajkosh", "ifmis", "cfms", "wamis",
            "rajasthan", "jaipur", "bihar", "odisha", "orissa", "gujarat", "kerala", "punjab", "haryana", "karnataka",
            "maharashtra", "tamilnadu", "telangana", "andhra", "uttarpradesh", "madhyapradesh", "westbengal", "assam",
            "jharkhand", "chhattisgarh", "uttarakhand", "himachal", "goa", "delhi", "manipur", "meghalaya", "mizoram",
            "nagaland", "sikkim", "tripura", "arunachal", "ladakh", "puducherry", "chandigarh", "lakshadweep");

    /** State names written as two words; only these are joined (so "if (ms" is not a word). */
    static final Set<String> JOINED = Set.of("tamilnadu", "uttarpradesh", "madhyapradesh", "westbengal", "andhrapradesh",
            "himachalpradesh", "arunachalpradesh");

    /** Pending items "path" -> reason. Shrink-only. */
    static final Map<String, String> RATCHET = Map.of(
            "sangam-server/src/main/java/org/sangam/server/bridge/ChannelRuntimeBinder.java",
            "SD-659 step 3: connector type switch names the IFMS connector; replaced by the connector SPI");

    private static final Pattern TOKEN = Pattern.compile("[A-Za-z][A-Za-z0-9]*");
    private static final Pattern CAMEL = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])");

    record Hit(String path, int line, String word, String text) {
    }

    @Test
    void coreModulesNameNoDepartmentOrState() throws IOException {
        Path root = Path.of("..").toAbsolutePath().normalize();
        List<Hit> hits = new ArrayList<>();
        int files = 0;
        for (String m : CORE_MODULES) {
            Path base = root.resolve(m).resolve("src/main");
            if (!Files.isDirectory(base)) {
                continue;
            }
            List<Path> all;
            try (Stream<Path> s = Files.walk(base)) {
                all = s.filter(Files::isRegularFile).sorted().toList();
            }
            for (Path p : all) {
                String rel = root.relativize(p).toString().replace('\\', '/');
                files++;
                scanName(rel, hits);
                if (textFile(rel)) {
                    scan(rel, Files.readString(p, StandardCharsets.UTF_8), hits);
                }
            }
        }
        assertTrue(files > 500, "the gate must see the core sources; saw " + files + " under " + root);
        Set<String> seen = new LinkedHashSet<>();
        List<String> violations = new ArrayList<>();
        for (Hit h : hits) {
            seen.add(h.path());
            if (!RATCHET.containsKey(h.path())) {
                violations.add(h.path() + ":" + h.line() + " [" + h.word() + "]  |  " + h.text());
            }
        }
        List<String> stale = RATCHET.keySet().stream().filter(k -> !seen.contains(k)).sorted().toList();
        assertTrue(violations.isEmpty(), "SD-660 core-neutrality: department/State names in core modules (move the"
                + " handling to a connector plug-in, adapter, pack or profile data):\n" + String.join("\n", violations));
        assertTrue(stale.isEmpty(), "core-neutrality ratchet entries that no longer match (fixed: remove them): " + stale);
    }

    static boolean textFile(String rel) {
        String r = rel.toLowerCase(Locale.ROOT);
        return Stream.of(".java", ".properties", ".yml", ".yaml", ".xml", ".json", ".sql", ".bpmn", ".dmn", ".html", ".ts",
                ".txt", "imports").anyMatch(r::endsWith) || r.contains("/meta-inf/services/");
    }

    static void scanName(String rel, List<Hit> hits) {
        String name = rel.substring(rel.indexOf("/src/main/") + "/src/main/".length());
        String w = firstWord(name);
        if (w != null) {
            hits.add(new Hit(rel, 0, w, "(file name)"));
        }
    }

    static void scan(String rel, String text, List<Hit> hits) {
        String code = rel.endsWith(".java") ? stripJavaComments(text) : stripLineComments(text);
        String[] lines = code.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String w = firstWord(lines[i]);
            if (w != null) {
                hits.add(new Hit(rel, i + 1, w, lines[i].strip()));
            }
        }
    }

    /** The first department/State word in the text, or null. Multi-word State names match when written together. */
    static String firstWord(String text) {
        Matcher t = TOKEN.matcher(text);
        List<String> words = new ArrayList<>();
        while (t.find()) {
            for (String part : CAMEL.split(t.group())) {
                words.add(part.toLowerCase(Locale.ROOT));
            }
        }
        for (int i = 0; i < words.size(); i++) {
            if (WORDS.contains(words.get(i))) {
                return words.get(i);
            }
            if (i + 1 < words.size() && JOINED.contains(words.get(i) + words.get(i + 1))) {
                return words.get(i) + words.get(i + 1);
            }
        }
        return null;
    }

    static String stripJavaComments(String text) {
        StringBuilder out = new StringBuilder(text.length());
        int i = 0;
        int n = text.length();
        while (i < n) {
            char ch = text.charAt(i);
            if (text.startsWith("//", i)) {
                int j = text.indexOf('\n', i);
                i = j < 0 ? n : j;
            } else if (text.startsWith("/*", i)) {
                int j = text.indexOf("*/", i + 2);
                j = j < 0 ? n : j + 2;
                out.append(text.substring(i, j).replaceAll("[^\n]", " "));
                i = j;
            } else if (ch == '"') {
                int j = i + 1;
                while (j < n && text.charAt(j) != '"' && text.charAt(j) != '\n') {
                    j += text.charAt(j) == '\\' ? 2 : 1;
                }
                j = Math.min(j + 1, n);
                out.append(text, i, j);
                i = j;
            } else {
                out.append(ch);
                i++;
            }
        }
        return out.toString();
    }

    static String stripLineComments(String text) {
        StringBuilder out = new StringBuilder();
        for (String l : text.split("\n", -1)) {
            String s = l.stripLeading();
            out.append(s.startsWith("#") || s.startsWith("--") || s.startsWith("//") ? "" : l).append('\n');
        }
        return out.toString();
    }

    /** Planted proof: the gate finds each kind of leak and ignores comments and look-alike words. */
    @Test
    void theGateCatchesPlantedLeaks() {
        List<Hit> hits = new ArrayList<>();
        scan("sangam-server/src/main/java/X.java", """
                class X {
                    Object c = IfmsBudget.TYPE;
                    String s = "phed-water";
                    String st = "Rajasthan";
                    String mp = "MadhyaPradesh";
                    ModelHistoryLevels fine; // IFMS PHED Rajasthan in a comment
                    /* pfms in a block comment */
                }
                """, hits);
        scan("sangam-config/src/main/resources/application.yml", "# ifms comment\nsangam.x.bihar: 1\n", hits);
        scanName("sangam-core/src/main/resources/packs/phed/flow.bpmn", hits);
        assertEquals(List.of("ifms", "phed", "rajasthan", "madhyapradesh", "bihar", "phed"),
                hits.stream().map(Hit::word).toList(), "hits: " + hits);
        assertEquals(null, firstWord("ModelHistoryLevels goal treasury budget if (ms <= 0)"));
    }
}
