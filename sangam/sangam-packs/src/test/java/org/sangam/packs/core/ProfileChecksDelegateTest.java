// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/** The entry filter of the checks pattern: process and point match by value, absent or {@code *} matches any. */
class ProfileChecksDelegateTest {

    static List<Object> ids(List<Map<String, Object>> l) {
        return l.stream().map(m -> m.get("id")).toList();
    }

    @Test
    void entriesForThisProcessAndPointInProfileOrder() {
        List<Object> list = List.of(
                Map.of("id", "a", "role", "R1", "processKey", "proc-1", "point", "p"),
                Map.of("id", "b", "role", "R2", "processKey", "proc-2", "point", "p"),
                Map.of("id", "c", "role", "R3", "point", "p"),
                Map.of("id", "d", "role", "R4", "processKey", "*", "point", "q"),
                Map.of("id", "e", "role", "R5"));
        assertEquals(List.of("a", "c", "e"), ids(ProfileChecksDelegate.applicable(list, "proc-1", "p")));
        assertEquals(List.of("d", "e"), ids(ProfileChecksDelegate.applicable(list, "proc-1", "q")));
        assertEquals(List.of(), ids(ProfileChecksDelegate.applicable(null, "proc-1", "p")));
        assertEquals(List.of(), ids(ProfileChecksDelegate.applicable("not a list", "proc-1", "p")));
    }
}
