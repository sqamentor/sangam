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

    /** SD-584 step 3: {@code when} on the strict Sangam FEEL engine and on the lenient stock one: fail-closed on both. */
    @Test
    void whenIsEvaluatedOverCaseVariablesAndRefusesFailClosed() {
        for (org.operaton.bpm.dmn.feel.impl.FeelEngine feel : List.of(org.sangam.feel.SangamFeel.feelEngine(),
                new org.operaton.bpm.dmn.feel.impl.scala.ScalaFeelEngineFactory().createInstance())) {
            String which = feel.getClass().getSimpleName();
            java.util.function.BiFunction<String, org.operaton.bpm.engine.variable.context.VariableContext, Object> ev = feel::evaluateSimpleExpression;
            Map<String, Object> high = Map.of("amount", 84_000_000L);
            Map<String, Object> low = Map.of("amount", 40_000_000L);
            org.junit.jupiter.api.Assertions.assertTrue(ProfileChecksDelegate.holds("amount > 50000000", "QC", "x", high, ev), which);
            org.junit.jupiter.api.Assertions.assertFalse(ProfileChecksDelegate.holds("amount > 50000000", "QC", "x", low, ev), which);
            for (Object bad : new Object[] {"amount > (", "amount + 1", "", 5}) {
                String m = org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class,
                        () -> ProfileChecksDelegate.holds(bad, "QC", "x", high, ev), which + " " + bad).getMessage();
                org.junit.jupiter.api.Assertions.assertTrue(m.startsWith(ProfileChecksDelegate.CONDITION_INVALID), which + " " + m);
            }
            String m = org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class,
                    () -> ProfileChecksDelegate.holds("other > 5", "QC", "x", high, ev), which).getMessage();
            org.junit.jupiter.api.Assertions.assertTrue(m.startsWith(ProfileChecksDelegate.CONDITION_VARIABLE_MISSING)
                    && m.contains("other"), which + " " + m);
        }
    }
}
