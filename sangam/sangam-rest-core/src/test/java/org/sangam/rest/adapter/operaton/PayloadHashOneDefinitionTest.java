// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.adapter.operaton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.sangam.core.layer.MaterialHash;

/**
 * SD-669 F1: GET /tasks/{id} shows {@link PayloadHash#hash}; the pack approval binding compares
 * {@link MaterialHash}. They must be one definition: a pack that declares {@code materialFields} gets the hash of those
 * fields only on both sides, and a change to a non-material variable never invalidates an approval.
 */
class PayloadHashOneDefinitionTest {

    private static Map<String, Object> caseVars() {
        Map<String, Object> v = new HashMap<>();
        v.put("materialFields", "amount,payee");
        v.put("amount", new BigDecimal("1500.50"));
        v.put("payee", "P-1");
        v.put("remarks", "first look");
        v.put("caseVersion", 3L);
        return v;
    }

    @Test
    void theShownHashIsTheHashTheEngineCompares() {
        Map<String, Object> v = caseVars();
        assertEquals(MaterialHash.hash(v), PayloadHash.hash(v));
        assertEquals(java.util.List.of("amount", "payee"), PayloadHash.materialFields(v));
    }

    @Test
    void aNonMaterialChangeKeepsTheHashAndAMaterialChangeBreaksIt() {
        Map<String, Object> v = caseVars();
        String shown = PayloadHash.hash(v);
        v.put("remarks", "second look");
        v.put("caseVersion", 4L);
        assertEquals(shown, PayloadHash.hash(v));
        v.put("amount", new BigDecimal("1500.51"));
        assertNotEquals(shown, PayloadHash.hash(v));
    }

    @Test
    void withoutADeclarationEveryNonSangamVariableIsMaterialOnBothSides() {
        Map<String, Object> v = new HashMap<>(Map.of("a", 1L, "b", "x", "sangamInternal", "y"));
        assertEquals(java.util.List.of("a", "b"), PayloadHash.materialFields(v));
        assertEquals(MaterialHash.hash(v), PayloadHash.hash(v));
    }
}
