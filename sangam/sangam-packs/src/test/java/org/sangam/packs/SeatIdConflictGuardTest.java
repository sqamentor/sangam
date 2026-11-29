// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import org.sangam.packs.sim.InMemorySeatDirectory;

/**
 * EV-M-1415 (owner decision A): a seat id loaded twice is one shared seat only when role and office match; a different
 * role or office fails the load closed, naming the id, both seeds and both definitions, instead of one seat silently
 * replacing the other. Every shipped seed loads into one tenant without a conflict.
 */
class SeatIdConflictGuardTest {

    private static final String T = "seat-guard";

    private static InputStream seed(String seatId, String role, String office) {
        String json = "{\"offices\":[{\"id\":\"" + office + "\",\"parent\":\"\"}],\"seats\":[{\"id\":\"" + seatId
                + "\",\"role\":\"" + role + "\",\"office\":\"" + office + "\"}],\"holdings\":[{\"seat\":\"" + seatId
                + "\",\"person\":\"p." + office.toLowerCase() + "\",\"basis\":\"SUBSTANTIVE\",\"from\":\"2026-01-01\"}]}";
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void conflictingRedefinitionFailsClosedNamingBothSeeds() {
        InMemorySeatDirectory dir = new InMemorySeatDirectory();
        dir.load(T, seed("BRANCH-MGR", "BRANCHMGR", "BRANCH-LO"), "pack-a (seed.json)");
        RuntimeException e = assertThrows(RuntimeException.class,
                () -> dir.load(T, seed("BRANCH-MGR", "BRANCHMGR", "CLEARING"), "pack-b (seed.json)"));
        String m = e.getMessage();
        assertTrue(m.contains("SEAT_ID_CONFLICT") && m.contains("BRANCH-MGR") && m.contains("pack-a")
                && m.contains("pack-b") && m.contains("office BRANCH-LO") && m.contains("office CLEARING"), m);
        // fail closed: nothing of the refused seed was applied, the first seat is unchanged
        assertEquals(Optional.of("BRANCH-LO"), dir.officeOf(T, "BRANCH-MGR"));
        assertEquals(Optional.empty(), dir.seatForRole(T, "BRANCHMGR", "CLEARING"));
        assertThrows(RuntimeException.class,
                () -> dir.load(T, seed("BRANCH-MGR", "OTHERROLE", "BRANCH-LO"), "pack-c (seed.json)"));
        assertEquals(Optional.of("BRANCHMGR"), dir.roleOf(T, "BRANCH-MGR"));
    }

    @Test
    void identicalRedefinitionIsTheSameSharedSeat() {
        InMemorySeatDirectory dir = new InMemorySeatDirectory();
        dir.load(T, seed("HOO-1", "HOO", "PAO-OFFICE"), "pack-a (seed.json)");
        assertDoesNotThrow(() -> dir.load(T, seed("HOO-1", "HOO", "PAO-OFFICE"), "pack-b (seed.json)"));
        assertEquals(Optional.of("HOO-1"), dir.seatForRole(T, "HOO", "PAO-OFFICE"));
        assertEquals(Optional.of("PAO-OFFICE"), dir.officeOf(T, "HOO-1"));
    }

    @Test
    void everyShippedSeedLoadsIntoOneTenantWithoutConflict() throws IOException {
        List<Path> seeds = new ArrayList<>();
        for (Path root : List.of(Path.of("src/main/resources/packs"),
                Path.of("../sangam-compliance/src/main/resources/packs"))) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(root)) {
                files.filter(p -> p.getFileName().toString().equals("seed.json")).sorted().forEach(seeds::add);
            }
        }
        assertTrue(seeds.size() > 100, "seed scan found too few seeds: " + seeds.size());
        InMemorySeatDirectory dir = new InMemorySeatDirectory();
        List<String> conflicts = new ArrayList<>();
        for (Path s : seeds) {
            try (InputStream in = Files.newInputStream(s)) {
                dir.load(T, in, s.getParent().getFileName() + " (seed.json)");
            } catch (RuntimeException e) {
                conflicts.add(e.getMessage());
            }
        }
        assertTrue(conflicts.isEmpty(), conflicts.size() + " shipped seed(s) conflict: " + conflicts);
    }
}
