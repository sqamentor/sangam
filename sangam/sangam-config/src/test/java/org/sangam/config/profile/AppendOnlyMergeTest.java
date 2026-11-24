// SPDX-License-Identifier: Apache-2.0
package org.sangam.config.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.sangam.config.common.Finding;
import org.sangam.config.common.Tree;

/**
 * Append-only list paths ({@link ProfileResolver#APPEND_ONLY}): a document declares paths; every later document in the
 * chain may add entries there, never remove or change an earlier entry (ERROR, earlier entries kept). Proven under two
 * different layer configurations: an open model with keyed entries, and a strict three-layer model with plain entries.
 */
class AppendOnlyMergeTest {

    static final LocalDate FROM = LocalDate.of(2026, 4, 1);
    static final LocalDate AS_OF = LocalDate.of(2026, 11, 5);

    static ProfileDocument doc(String id, String layer, Map<String, Object> data) {
        return new ProfileDocument(id, layer, "1", FROM, null, List.of(), List.of(), Map.of(), "test", Map.of(),
                List.of(), data);
    }

    static ProfileResolver resolver(LayerModel model, ProfileDocument... docs) {
        InMemoryProfileRepository repo = new InMemoryProfileRepository();
        for (ProfileDocument d : docs) {
            repo.save(d, ProfileRepository.Status.ACTIVE);
        }
        return new ProfileResolver(repo, model);
    }

    static Map<String, Object> check(String id, String seat) {
        return Map.of("id", id, "seat", seat);
    }

    static List<String> ids(ResolvedProfile r, String path) {
        return Tree.maps(Tree.get(r.data(), path)).stream().map(m -> m.get("id").toString()).toList();
    }

    static List<Finding> violations(ResolvedProfile r) {
        return r.findings().stream().filter(f -> f.code().equals(ProfileResolver.APPEND_ONLY_VIOLATION)).toList();
    }

    // ---- configuration 1: open layer model, keyed entries ------------------------------------------------------

    static final ProfileDocument ROOT = doc("S", "root", Map.of(
            "appendOnly", List.of("rules.extra"),
            "rules", Map.of("extra", List.of(check("c1", "SEAT-A")))));

    @Test
    void lowerLayersMayAdd() {
        ProfileResolver r = resolver(LayerModel.open(), ROOT,
                doc("S.D", "unit", Map.of("rules", Map.of("extra", List.of(check("c2", "SEAT-B"))))),
                doc("S.D/O", "office", Map.of("rules", Map.of("extra", List.of(check("c3", "SEAT-C"))))));
        ResolvedProfile p = r.resolve("S.D", "O", AS_OF);
        assertEquals(List.of("c1", "c2", "c3"), ids(p, "rules.extra"));
        assertTrue(violations(p).isEmpty(), p.findings().toString());
    }

    @Test
    void removingAnUpperEntryIsAnErrorAndTheEntryStays() {
        ProfileResolver r = resolver(LayerModel.open(), ROOT,
                doc("S.D", "unit", Map.of("rules", Map.of("extra", List.of(check("c2", "SEAT-B"))))),
                doc("S.D/O", "office", Map.of("rules", Map.of("extra",
                        List.of(Map.of("id", "c2", "remove", true), check("c3", "SEAT-C"))))));
        ResolvedProfile p = r.resolve("S.D", "O", AS_OF);
        assertEquals(1, violations(p).size(), p.findings().toString());
        assertTrue(violations(p).get(0).message().contains("c2"));
        assertTrue(p.hasErrors());
        assertEquals(List.of("c1", "c2", "c3"), ids(p, "rules.extra"));
    }

    @Test
    void changingAnUpperEntryIsAnError() {
        ProfileResolver r = resolver(LayerModel.open(), ROOT,
                doc("S.D", "unit", Map.of("rules", Map.of("extra", List.of(check("c1", "SEAT-Z"))))));
        ResolvedProfile p = r.resolve("S.D", AS_OF);
        assertEquals(1, violations(p).size());
        assertEquals("SEAT-A", Tree.get(p.data(), "rules.extra.c1.seat"));
    }

    @Test
    void clearingTheParentIsAnError() {
        java.util.HashMap<String, Object> clear = new java.util.HashMap<>();
        clear.put("rules", null);
        ResolvedProfile p = resolver(LayerModel.open(), ROOT, doc("S.D", "unit", clear)).resolve("S.D", AS_OF);
        assertEquals(1, violations(p).size());
        assertEquals(List.of("c1"), ids(p, "rules.extra"));
    }

    @Test
    void withoutTheDeclarationTheLowerLayerMayReplace() {
        ProfileDocument root = doc("S", "root", Map.of("rules", Map.of("extra", List.of(check("c1", "SEAT-A")))));
        ResolvedProfile p = resolver(LayerModel.open(), root, doc("S.D", "unit", Map.of("rules", Map.of("extra",
                List.of(Map.of("id", "c1", "remove", true)))))).resolve("S.D", AS_OF);
        assertTrue(violations(p).isEmpty());
        assertFalse(p.hasErrors(), p.findings().toString());
    }

    // ---- configuration 2: strict layer model (base < unit < office), plain string entries ------------------------

    static final LayerModel STRICT = LayerModel.from(List.of("base", "unit", "office"));

    @Test
    void strictModelPlainList() {
        ProfileDocument base = doc("T", "base", Map.of("appendOnly", List.of("gates"), "gates", List.of("g1")));
        ProfileDocument unitOk = doc("T.U", "unit", Map.of("gates", List.of("g1", "g2")));
        ResolvedProfile ok = resolver(STRICT, base, unitOk).resolve("T.U", AS_OF);
        assertTrue(violations(ok).isEmpty(), ok.findings().toString());
        assertEquals(List.of("g1", "g2"), Tree.get(ok.data(), "gates"));

        // the unit layer declares its own entry append-only too; the office replaces the list without it
        ProfileDocument unit = doc("T.U", "unit", Map.of("appendOnly", List.of("gates"), "gates", List.of("g1", "g2")));
        ProfileDocument office = doc("T.U/O", "office", Map.of("gates", List.of("g3")));
        ResolvedProfile bad = resolver(STRICT, base, unit, office).resolve("T.U", "O", AS_OF);
        assertEquals(1, violations(bad).size(), bad.findings().toString());
        assertEquals(List.of("g1", "g2", "g3"), Tree.get(bad.data(), "gates"));
    }
}
