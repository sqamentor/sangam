// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.support;

import java.util.Collection;
import java.util.Map;

import org.sangam.core.engine.DocumentSlotNames;
import org.sangam.rest.port.ApiProblem;

/**
 * Owner decision 385 (2), layer 2, on the REST side: the caller's variables of every write path (task completion and
 * return, worker completion, variable set, resubmission, process start and modification, message correlation, signals,
 * case commands) are converted with {@link #callerVariables} (or their names passed to {@link #refuse}), which answers
 * {@code 422 DOCUMENT_SLOT_VARIABLE} for a declared DSC document slot ({@link DocumentSlotNames}) before anything is
 * written. Only the document route ({@link DocumentSlots}) sets a slot.
 */
public final class SlotVariableGuard {

    public static final String CODE = DocumentSlotNames.CODE;

    private SlotVariableGuard() {
    }

    /** {@link TypedVariables#fromJson} of a caller's variables, refused when one names a declared slot. */
    public static Map<String, Object> callerVariables(Map<String, Object> json) {
        Map<String, Object> vars = TypedVariables.fromJson(json);
        refuse(vars.keySet());
        return vars;
    }

    /**
     * The refusal code for an engine-owned identity variable. The server derives who started a case and who acted on
     * it from the request's authenticated principal and seat; a caller never names them.
     */
    public static final String IDENTITY_CODE = "ENGINE_OWNED_VARIABLE";

    /**
     * Variables that carry the identity segregation of duties compares with: the initiator (person and seat), the
     * acting seat, and the actor log with its last-actor copies. Only the server writes them.
     */
    public static final java.util.Set<String> IDENTITY_NAMES = java.util.Set.of("initiator", "initiatorPerson",
            "initiatorSeat", "actingSeat", "actorLog", "lastActorPerson", "lastActorSeat", "sangamInitiator",
            "sangamInitiatorSeatId");

    /**
     * Refuses {@code 422 ENGINE_OWNED_VARIABLE} when any of {@code variableNames} is an engine-owned identity variable,
     * then {@code 422 DOCUMENT_SLOT_VARIABLE} when one is a declared slot.
     */
    public static void refuse(Collection<String> variableNames) {
        if (variableNames != null) {
            java.util.Set<String> hit = new java.util.TreeSet<>();
            for (String n : variableNames) {
                if (n != null && IDENTITY_NAMES.contains(n)) {
                    hit.add(n);
                }
            }
            if (!hit.isEmpty()) {
                throw ApiProblem.unprocessable(IDENTITY_CODE, "variable " + String.join(", ", hit)
                        + " names who started or acted on the case: only the server sets it, from the signed-in"
                        + " person and seat");
            }
        }
        try {
            DocumentSlotNames.refuse(variableNames);
        } catch (DocumentSlotNames.Refused e) {
            throw ApiProblem.unprocessable(CODE, e.detail());
        }
    }
}
