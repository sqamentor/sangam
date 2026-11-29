// SPDX-License-Identifier: Apache-2.0
package org.sangam.core.assignment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** EV-M-1425: the rule that chooses who gets the next step, without an engine. */
class NextAssigneeTest {

    @AfterEach
    void reset() {
        NextAssignee.setDefaultWhenSeveral(null);
        System.clearProperty(NextAssignee.PROPERTY);
    }

    @Test
    void aPickOnTheListIsHonoured() {
        assertEquals(new NextAssignee.Choice("B", "explicit selection"),
                NextAssignee.choose(List.of("A", "B"), "B", NextAssignee.WhenSeveral.CHOICE_REQUIRED).orElseThrow());
    }

    @Test
    void aPickOffTheListIsRefusedWithAStableCode() {
        NextAssignee.Refused r = assertThrows(NextAssignee.Refused.class,
                () -> NextAssignee.choose(List.of("A", "B"), "Z", NextAssignee.WhenSeveral.FIRST));
        assertEquals(NextAssignee.NOT_ELIGIBLE, r.code());
        assertTrue(r.getMessage().startsWith("422 NEXT_SEAT_NOT_ELIGIBLE: "), r.getMessage());
        assertThrows(NextAssignee.Refused.class,
                () -> NextAssignee.choose(List.of(), "Z", NextAssignee.WhenSeveral.FIRST), "empty list, any pick");
    }

    @Test
    void oneCandidateIsAssignedWithoutAPickInEitherMode() {
        for (NextAssignee.WhenSeveral w : NextAssignee.WhenSeveral.values()) {
            assertEquals(new NextAssignee.Choice("A", "only eligible"),
                    NextAssignee.choose(List.of("A"), null, w).orElseThrow());
        }
    }

    @Test
    void severalWithoutAPickTakeTheFirstUnderFirst() {
        assertEquals(new NextAssignee.Choice("A", "first eligible"),
                NextAssignee.choose(List.of("A", "B"), null, NextAssignee.WhenSeveral.FIRST).orElseThrow());
    }

    @Test
    void severalWithoutAPickAreRefusedUnderChoiceRequired() {
        NextAssignee.Refused r = assertThrows(NextAssignee.Refused.class,
                () -> NextAssignee.choose(List.of("A", "B"), null, NextAssignee.WhenSeveral.CHOICE_REQUIRED));
        assertEquals(NextAssignee.CHOICE_REQUIRED, r.code());
        assertTrue(r.getMessage().startsWith("422 NEXT_SEAT_CHOICE_REQUIRED: "), r.getMessage());
    }

    @Test
    void noCandidateAndNoPickLeaveTheStepItsFallback() {
        assertEquals(Optional.empty(), NextAssignee.choose(List.of(), null, NextAssignee.WhenSeveral.CHOICE_REQUIRED));
    }

    @Test
    void theOneCarrierWinsAndSelectedSeatIsAnAlias() {
        Map<String, Object> v = new HashMap<>();
        assertEquals(null, NextAssignee.pick(v));
        v.put(NextAssignee.LEGACY_PICK, "OLD");
        assertEquals("OLD", NextAssignee.pick(v));
        v.put(NextAssignee.PICK, "NEW");
        assertEquals("NEW", NextAssignee.pick(v));
        v.put(NextAssignee.PICK, " ");
        assertEquals("OLD", NextAssignee.pick(v), "blank is no pick");
    }

    @Test
    void theDefaultIsFirstAndCanBeSetPlatformWideOrPerStep() {
        assertEquals(NextAssignee.WhenSeveral.FIRST, NextAssignee.defaultWhenSeveral());
        System.setProperty(NextAssignee.PROPERTY, "choice-required");
        assertEquals(NextAssignee.WhenSeveral.CHOICE_REQUIRED, NextAssignee.defaultWhenSeveral());
        NextAssignee.setDefaultWhenSeveral(NextAssignee.WhenSeveral.FIRST);
        assertEquals(NextAssignee.WhenSeveral.FIRST, NextAssignee.defaultWhenSeveral(), "configured wins");
        assertEquals(NextAssignee.WhenSeveral.CHOICE_REQUIRED, NextAssignee.effective("CHOICE_REQUIRED"), "step wins");
        assertEquals(NextAssignee.WhenSeveral.FIRST, NextAssignee.effective(" "));
        assertThrows(IllegalArgumentException.class, () -> NextAssignee.WhenSeveral.parse("random"));
    }
}
