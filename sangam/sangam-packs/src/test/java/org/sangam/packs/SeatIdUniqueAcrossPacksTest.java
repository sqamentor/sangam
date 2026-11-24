// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * Every pack's seed is loaded into one shared tenant, so a seat id that two packs declare with a different office or
 * role makes one seat overwrite the other: the other pack's office then has no seat of that role and IX.5 rule 1
 * answers 422 SEAT_UNRESOLVED. A seat id may be shared by packs only when every pack gives it the same office and role.
 */
class SeatIdUniqueAcrossPacksTest {

    private static final Pattern SEATS =
            Pattern.compile("\"seats\"\\s*:\\s*\\[(.*?)\\]\\s*,\\s*\"holdings\"", Pattern.DOTALL);
    private static final Pattern SEAT = Pattern.compile(
            "\\{\\s*\"id\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"role\"\\s*:\\s*\"([^\"]*)\"\\s*,\\s*\"office\"\\s*:\\s*\"([^\"]*)\"");

    /**
     * Known debt (found 2026-11-24 by this test, not yet fixed): these ids are declared with a different office or
     * role by two or more packs. Each needs its own fix and a pack version check. Remove an id from this list when
     * it is fixed. A new collision is never added here.
     */
    private static final Set<String> KNOWN_DEBT = Set.of("ACCOUNTING-OFFICER", "AML-COMPLIANCE", "BRANCH-MGR",
            "BUDGET-OFFICE", "CLAIMS-HANDLER", "CLAIMS-HEAD", "CLAIMS-MGR", "CLAIMS-REVIEW-COMMITTEE",
            "COMPLIANCE-OFFICER", "CREDIT-HEAD", "DPO", "FINANCIAL-COUNSELOR", "INVESTIGATOR", "LEGAL-COUNSEL",
            "LINE-MANAGER", "PRINCIPAL-OFFICER", "QA-HEAD", "REV-CYCLE-MGR", "REVIEWER", "TREATING-DOCTOR",
            "ZONAL-CREDIT");

    @Test
    void noSeatIdIsDeclaredDifferentlyByTwoPacks() throws IOException {
        Map<String, Set<String>> shapes = new TreeMap<>();
        int seats = 0;
        try (Stream<Path> files = Files.walk(Path.of("src/main/resources/packs"))) {
            for (Path seed : files.filter(p -> p.getFileName().toString().equals("seed.json")).toList()) {
                String pack = seed.getParent().getFileName().toString();
                Matcher block = SEATS.matcher(Files.readString(seed, StandardCharsets.UTF_8));
                if (!block.find()) continue;
                Matcher s = SEAT.matcher(block.group(1));
                while (s.find()) {
                    seats++;
                    shapes.computeIfAbsent(s.group(1), k -> new TreeSet<>())
                            .add("office " + s.group(3) + " role " + s.group(2) + " (" + pack + ")");
                }
            }
        }
        assertTrue(seats > 10, "seed scan found too few seats: " + seats);
        List<String> clashes = shapes.entrySet().stream()
                .filter(e -> !KNOWN_DEBT.contains(e.getKey()))
                .filter(e -> e.getValue().stream().map(v -> v.substring(0, v.indexOf(" ("))).distinct().count() > 1)
                .map(e -> e.getKey() + " -> " + e.getValue()).toList();
        assertTrue(clashes.isEmpty(),
                "seat id declared with a different office or role by two packs (one overwrites the other): " + clashes);
    }
}
