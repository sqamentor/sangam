// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.core;

import org.operaton.bpm.engine.ProcessEngineException;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.sangam.packs.port.ConnectorResult;
import org.sangam.packs.port.OperationStatus;

/**
 * SD-670 (owner, 2026-11-27, "A"): a connector that is missing or not configured is a configuration gap, not a
 * business outcome. The case never ends REJECTED for it: the step throws a technical error instead of taking the
 * failure path, so the engine keeps the case at this step (job retries, then an incident the admin sees in the
 * incident console, audited by the engine's incident history). Once the connector is bound, a retry (automatic while
 * retries remain, or the admin's incident retry) runs the step again with the same operation id.
 */
public final class ConnectorHold {

    public static final String CODE = "CONNECTOR_NOT_CONFIGURED";
    public static final String HOLD = "CONNECTOR_NOT_CONFIGURED_HOLD";

    private ConnectorHold() {
    }

    /** True when {@code r} is the configuration-gap refusal. */
    public static boolean isConfigurationGap(ConnectorResult r) {
        return r != null && r.status() == OperationStatus.FAILED && CODE.equals(r.reasonCode());
    }

    /** Throws the hold when {@code r} is the configuration gap; otherwise returns {@code r}. */
    public static ConnectorResult holdIfNotConfigured(DelegateExecution ex, String connector, ConnectorResult r) {
        if (isConfigurationGap(r)) {
            throw new ProcessEngineException(HOLD + ": connector '" + connector + "' is not configured for tenant "
                    + Vars.tenant(ex) + " (" + r.message() + "); the case waits at '" + ex.getCurrentActivityId()
                    + "' and resumes when the connector is configured (retry the incident)");
        }
        return r;
    }
}
