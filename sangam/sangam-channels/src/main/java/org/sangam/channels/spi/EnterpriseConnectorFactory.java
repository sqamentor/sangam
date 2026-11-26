// SPDX-License-Identifier: Apache-2.0
package org.sangam.channels.spi;

import java.util.Map;

import org.sangam.channels.messenger.ProviderTokens;
import org.sangam.core.integration.ConnectorProfile;
import org.sangam.core.integration.SangamConnector;
import org.sangam.integration.connector.EgressPolicy;
import org.sangam.integration.connector.HttpTransport;
import org.sangam.integration.connector.SecretResolver;

/**
 * Plug-in point for enterprise connectors (SD-659 step 3). A factory is found by {@link java.util.ServiceLoader}
 * ({@code META-INF/services/org.sangam.channels.spi.EnterpriseConnectorFactory}) or as a Spring bean, and is chosen by
 * {@link #type()} from {@code sangam.channels.enterprise.<tenant>.<id>.type}. The core never names a connector type.
 */
public interface EnterpriseConnectorFactory {

    /** Lower-case type name, unique across the server. */
    String type();

    SangamConnector create(Context context, String id, ConnectorProfile profile, Map<String, String> settings);

    /** What the server hands every factory: the tenant's transport, egress list, secrets and token cache. */
    record Context(String tenant, HttpTransport transport, EgressPolicy egress, SecretResolver secrets, ProviderTokens tokens) {
    }

    static String required(Map<String, String> m, String key) {
        String v = m.get(key);
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException(key + " is required");
        }
        return v;
    }

    static java.net.URI optionalUri(Map<String, String> m, String key) {
        String v = m.get(key);
        return v == null || v.isBlank() ? null : java.net.URI.create(v);
    }
}
