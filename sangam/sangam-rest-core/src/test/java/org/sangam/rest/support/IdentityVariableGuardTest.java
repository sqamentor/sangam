// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.support;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

/**
 * The identity segregation of duties compares with (who started the case, on which seat, who acted since) is derived
 * by the server. Every REST write path converts the caller's variables through {@link SlotVariableGuard}, which
 * refuses those names, so a caller cannot name another person or seat as the initiator or rewrite the actor log.
 */
class IdentityVariableGuardTest {

    @ParameterizedTest
    @ValueSource(strings = {"initiator", "initiatorPerson", "initiatorSeat", "actingSeat", "actorLog",
            "lastActorPerson", "lastActorSeat", "sangamInitiator", "sangamInitiatorSeatId"})
    void aCallerCannotWriteAnIdentityVariable(String name) {
        org.sangam.rest.port.ApiProblem e = assertThrows(org.sangam.rest.port.ApiProblem.class,
                () -> SlotVariableGuard.callerVariables(Map.of(name, "someone.else")));
        assertTrue(e.toString().contains(SlotVariableGuard.IDENTITY_CODE) || String.valueOf(e.getMessage()).contains(name),
                e.toString());
        assertThrows(RuntimeException.class, () -> SlotVariableGuard.refuse(List.of("amount", name)));
    }

    @Test
    void ordinaryBusinessVariablesPass() {
        assertDoesNotThrow(() -> SlotVariableGuard.refuse(List.of("amount", "payeeName", "sodExceptionId")));
    }
}
