// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.port;

/**
 * Whether a segregation-of-duties exception named on a task completion is real. The variable {@code sodExceptionId}
 * is only a reference the actor gives; the exception lifts a conflict only when the server holds it approved, unexpired,
 * for this tenant, person, case and duty, and it is consumed when used. Listeners are instantiated by the engine, so
 * they find the lookup here. The server installs the security-table lookup; until then, and in any host that installs
 * nothing, every named exception is refused (fail closed).
 */
public final class SodExceptions {

    /** One use of an exception: who claims it, on which case (business key, process instance) and step. */
    public record Claim(String tenant, String exceptionId, String person, String businessKey, String processInstanceId,
                        String step, String taskKey) {
    }

    /** Consumes the exception and answers true only when it is approved, unexpired and granted for this claim. */
    @FunctionalInterface
    public interface Lookup {
        boolean consume(Claim claim);
    }

    /** Refuses every exception. */
    public static final Lookup DENY = claim -> false;

    private static volatile Lookup installed = DENY;

    private SodExceptions() {
    }

    /** Installs the lookup; null restores {@link #DENY}. */
    public static void install(Lookup lookup) {
        installed = lookup == null ? DENY : lookup;
    }

    /** Restores {@link #DENY} (tests). */
    public static void reset() {
        installed = DENY;
    }

    /** True only when the installed lookup verified and consumed the exception. */
    public static boolean consume(Claim claim) {
        return claim != null && claim.exceptionId() != null && !claim.exceptionId().isBlank()
                && installed.consume(claim);
    }
}
