// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.adapter.operaton;

/**
 * One transaction around the engine reads of one request (SG-15). Engine queries outside a transaction each open,
 * use and commit their own; inside this one they join it, so a request with N reads makes one commit instead of N, on
 * one connection. Plain Java (M-141c); the Spring host's implementation is
 * {@code org.sangam.rest.config.SpringReadTransactions}.
 *
 * <p>Contract: propagation REQUIRED with the <b>default</b> isolation and no read-only flag: a non-default isolation
 * makes the transaction manager read and restore {@code getTransactionIsolation()} on every transaction, a hidden
 * round trip on PostgreSQL ({@code TxSupport} uses READ_COMMITTED for that reason, which these reads do not need).
 *
 * <p>Rules for the work inside (both hold for {@link OperatonTaskAdapter}):
 * <ul>
 *   <li>No engine exception is swallowed inside: a failed engine command marks the joined transaction rollback-only,
 *       and a swallowed one would end in an unexpected-rollback error instead of the mapped problem. Exceptions that
 *       leave the work roll back and are rethrown unchanged.</li>
 *   <li>No call inside asks for a second connection of the same pool (no new transaction, no audit write): that is
 *       the SL-43 pool-deadlock pattern.</li>
 * </ul>
 */
public interface ReadTransactions {

    /**
     * The read work run inside. A dedicated type, not {@code java.util.function.Supplier}, so a call-graph scan
     * (L-47, GetHandlersNeverWriteTest) resolves it to the read lambdas handed here only, not to every Supplier lambda.
     */
    @FunctionalInterface
    interface Work<T> {
        T read();
    }

    /** Joins the current transaction or starts one around {@code work}. */
    <T> T inReadTx(Work<T> work);
}
