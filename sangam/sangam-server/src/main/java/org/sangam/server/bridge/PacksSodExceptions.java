// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.bridge;

import java.sql.Connection;
import java.util.Objects;

import org.sangam.packs.port.SodExceptions;
import org.sangam.ports.support.EngineTx;
import org.sangam.rest.support.TxSupport;

/**
 * {@link SodExceptions} on the security table {@code SEC_SOD_EXCEPTION}. An exception lifts a segregation-of-duties
 * conflict only when a higher authority approved it through the admin route (status {@code APPROVED}, or
 * {@code GRANTED} from the security service), it has not expired, and it was granted for this tenant, this person,
 * this case (the business key or the process instance id) and this duty (the step, its task key, or {@code *}). It is
 * consumed by the same statement ({@code USED}), so it lifts one conflict once. Inside an engine command the update runs
 * on the command's connection and commits or rolls back with the completion.
 */
public final class PacksSodExceptions implements SodExceptions.Lookup {

    static final String CONSUME = "UPDATE SEC_SOD_EXCEPTION SET status='USED', used_at=%1$s WHERE tenant_id=?"
            + " AND exception_id=? AND person_id=? AND status IN ('APPROVED','GRANTED') AND expires_at > %1$s"
            + " AND case_id IN (?,?) AND duty IN (?,?,'*')";

    private final TxSupport tx;
    private final String sql;

    public PacksSodExceptions(TxSupport tx) {
        this.tx = Objects.requireNonNull(tx, "tx");
        this.sql = String.format(CONSUME, tx.dialect().now());
    }

    @Override
    public boolean consume(SodExceptions.Claim c) {
        if (c.tenant() == null || c.exceptionId() == null || c.person() == null) {
            return false;
        }
        String caseA = c.businessKey() != null ? c.businessKey() : c.processInstanceId();
        String caseB = c.processInstanceId() != null ? c.processInstanceId() : caseA;
        String dutyA = c.step() != null ? c.step() : c.taskKey();
        String dutyB = c.taskKey() != null ? c.taskKey() : dutyA;
        if (caseA == null || dutyA == null) {
            return false;
        }
        Object[] p = {c.tenant(), c.exceptionId(), c.person(), caseA, caseB, dutyA, dutyB};
        int n = EngineTx.inCommand() ? update(EngineTx.connection(), p) : tx.withConnection(con -> update(con, p));
        return n == 1;
    }

    private int update(Connection con, Object[] p) {
        try (var ps = con.prepareStatement(sql)) {
            for (int i = 0; i < p.length; i++) {
                ps.setString(i + 1, (String) p[i]);
            }
            return ps.executeUpdate();
        } catch (java.sql.SQLException e) {
            throw new IllegalStateException("SoD exception lookup failed", e);
        }
    }
}
