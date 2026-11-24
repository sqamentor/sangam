// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.overlay;

/**
 * A layered-process change or resolution refused by a guard of D-23 section 1.3 (G1-G9), fail closed. {@link #code()}
 * is the HTTP status and refusal code, e.g. {@code 409 LOWER_LAYER_LOCKED}; the REST layer maps it unchanged.
 */
public final class OverlayRefusal extends RuntimeException {

    /** G1: an overlay step outside a state-declared insertion point. */
    public static final String INSERT_POINT_NOT_ALLOWED = "422 INSERT_POINT_NOT_ALLOWED";
    /** G2: an inserted step with decision power (approve, final reject). */
    public static final String OUTCOME_NOT_ALLOWED = "422 OUTCOME_NOT_ALLOWED";
    /** G3: removing, skipping or disabling a step of a lower layer. */
    public static final String LOWER_LAYER_LOCKED = "409 LOWER_LAYER_LOCKED";
    /** G4: an overlay touching the state minimum (Maker, Checker, Approver, Receiver steps). */
    public static final String STATE_MINIMUM = "422 STATE_MINIMUM";
    /** G5: the actor is not the one configuring owner of the process in that office. */
    public static final String NOT_PROCESS_OWNER = "403 NOT_PROCESS_OWNER";
    /** G6: the actor configures outside the own office / DDO code / department. */
    public static final String OUT_OF_JURISDICTION = "403 OUT_OF_JURISDICTION";
    /** G7: a second active Approver seat in one process and office (SD-571 Q3). */
    public static final String SINGLE_HOLDER_ROLE = "422 SINGLE_HOLDER_ROLE";
    /** G9: an inserted step without an active seat in the case's office (blocks that office only, SD-571 Q6). */
    public static final String STEP_UNSTAFFED = "422 STEP_UNSTAFFED";
    /** Maker-checker of a layer change (D-23 section 1.4). */
    public static final String SAME_MAKER_CHECKER = "422 SOD_VIOLATION";
    /** The activating actor is not the approver the layer needs (AD for L1, HOD for L2, state cell for L0). */
    public static final String NOT_APPROVER = "403 NOT_LAYER_APPROVER";
    /** D-23 section 1.5: back-dated effective dates are refused. */
    public static final String BACK_DATED = "422 EFFECTIVE_DATE_IN_PAST";
    public static final String INVALID = "422 VALIDATION_FAILED";
    /** No active L0 template for the process on the date. */
    public static final String NO_TEMPLATE = "422 NO_STATE_TEMPLATE";
    /** A frozen fingerprint whose stored versions no longer give the same effective process (tampering). */
    public static final String FINGERPRINT_MISMATCH = "409 FINGERPRINT_MISMATCH";

    private final String code;

    public OverlayRefusal(String code, String message) {
        super(code + ": " + message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
