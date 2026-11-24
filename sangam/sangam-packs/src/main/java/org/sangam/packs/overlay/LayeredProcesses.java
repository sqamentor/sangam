// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.overlay;

/**
 * Process-wide holder of the installed {@link LayeredProcessService} (like {@code ProfileBindings}). Nothing installed
 * = no layered configuration: a case starts on its pack alone, as before. The server installs the JDBC-backed service.
 */
public final class LayeredProcesses {

    private static volatile LayeredProcessService service;

    private LayeredProcesses() {
    }

    public static void install(LayeredProcessService s) {
        service = s;
    }

    public static LayeredProcessService service() {
        return service;
    }
}
