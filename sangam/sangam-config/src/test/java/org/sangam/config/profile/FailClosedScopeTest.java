// SPDX-License-Identifier: Apache-2.0
package org.sangam.config.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.sangam.config.common.ConfigException;

/**
 * Slice 2 item 3: with {@code resolution.failClosed: true} in the chain (data, per tenant), a scope level without an
 * active profile (unknown lower-layer code) is an ERROR {@code SCOPE_UNRESOLVED}; without the key the old behaviour
 * stays (the higher layers are used).
 */
class FailClosedScopeTest {

    static final LocalDate D = LocalDate.of(2026, 6, 1);

    static ProfileDocument doc(String id, Map<String, Object> data) {
        return new ProfileDocument(id, "government", "1", LocalDate.of(2026, 4, 1), null, List.of(), List.of(), Map.of(),
                "test", Map.of(), List.of(), data);
    }

    static ProfileResolver resolver(boolean failClosed) {
        InMemoryProfileRepository repo = new InMemoryProfileRepository();
        repo.save(doc("T1", failClosed ? Map.of("resolution", Map.of("failClosed", true), "x", "root")
                : Map.of("x", "root")), ProfileRepository.Status.ACTIVE);
        repo.save(doc("T1.KNOWN", Map.of("x", "leaf")), ProfileRepository.Status.ACTIVE);
        return new ProfileResolver(repo, LayerModel.open());
    }

    static boolean unresolved(ResolvedProfile r) {
        return r.findings().stream().anyMatch(f -> f.isError() && f.code().equals(ProfileResolver.SCOPE_UNRESOLVED));
    }

    @Test
    void unknownLevelIsRefusedWhenDeclared() {
        ProfileResolver r = resolver(true);
        ResolvedProfile p = r.resolve("T1.UNKNOWN", D);
        assertTrue(unresolved(p), String.valueOf(p.findings()));
        assertEquals("PROFILE_INVALID", assertThrows(ConfigException.class,
                () -> r.resolveStrict("T1.UNKNOWN", null, D)).code());
    }

    @Test
    void knownLevelAndMissingOfficeOverlayStillResolve() {
        ProfileResolver r = resolver(true);
        ResolvedProfile p = r.resolve("T1.KNOWN", "NO-OVERLAY", D);
        assertFalse(unresolved(p), String.valueOf(p.findings()));
        assertEquals("leaf", p.get("x"));
        assertFalse(unresolved(r.resolve("T1", D)));
    }

    @Test
    void withoutTheKeyTheHigherLayerIsUsedAsBefore() {
        ResolvedProfile p = resolver(false).resolve("T1.UNKNOWN", D);
        assertFalse(unresolved(p), String.valueOf(p.findings()));
        assertEquals("root", p.get("x"));
    }

    @Test
    void aLowerLevelMayNotSwitchItOffForItself() {
        // the key is read from the merged chain; a missing level contributes nothing, so it cannot opt out
        ResolvedProfile p = resolver(true).resolve("T1.UNKNOWN.DEEPER", D);
        assertTrue(unresolved(p));
        assertTrue(p.findings().stream().anyMatch(f -> f.message().contains("T1.UNKNOWN")), String.valueOf(p.findings()));
    }

    @Test
    void anExistingLowerLevelSettingFalseDoesNotSwitchItOff() {
        InMemoryProfileRepository repo = new InMemoryProfileRepository();
        repo.save(doc("T1", Map.of("resolution", Map.of("failClosed", true), "x", "root")), ProfileRepository.Status.ACTIVE);
        repo.save(doc("T1.KNOWN", Map.of("resolution", Map.of("failClosed", false), "x", "leaf")),
                ProfileRepository.Status.ACTIVE);
        ResolvedProfile p = new ProfileResolver(repo, LayerModel.open()).resolve("T1.KNOWN.UNKNOWN", D);
        assertTrue(unresolved(p), "a lower level's false must not switch the check off: " + p.findings());
    }
}
