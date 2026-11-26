// SPDX-License-Identifier: Apache-2.0
package org.sangam.channels.spi;

import static org.sangam.channels.spi.EnterpriseConnectorFactory.required;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

import org.sangam.channels.enterprise.EnterpriseConnectors;
import org.sangam.channels.enterprise.JcoRfcClient;
import org.sangam.channels.enterprise.SapRfc;
import org.sangam.core.integration.ConnectorProfile;
import org.sangam.core.integration.SangamConnector;

/** The generic enterprise connectors shipped with sangam-channels, registered through ServiceLoader like any plug-in. */
public final class BuiltInConnectorFactories {

    private BuiltInConnectorFactories() {
    }

    public static final class SapOData implements EnterpriseConnectorFactory {
        @Override
        public String type() {
            return "sap-odata";
        }

        @Override
        public SangamConnector create(Context c, String id, ConnectorProfile profile, Map<String, String> m) {
            return EnterpriseConnectors.sapOData(id, profile, URI.create(required(m, "service-root")), required(m, "auth-ref"),
                    c.transport(), c.secrets());
        }
    }

    public static final class ServiceNow implements EnterpriseConnectorFactory {
        @Override
        public String type() {
            return "servicenow";
        }

        @Override
        public SangamConnector create(Context c, String id, ConnectorProfile profile, Map<String, String> m) {
            return EnterpriseConnectors.serviceNow(id, profile, URI.create(required(m, "instance")), required(m, "auth-ref"),
                    required(m, "correlation-column"), c.transport(), c.secrets());
        }
    }

    public static final class SapRfcFactory implements EnterpriseConnectorFactory {
        private final SapRfc.Client rfc = new JcoRfcClient();

        @Override
        public String type() {
            return "sap-rfc";
        }

        @Override
        public SangamConnector create(Context c, String id, ConnectorProfile profile, Map<String, String> m) {
            Map<String, String> extra = new LinkedHashMap<>();
            m.forEach((k, v) -> {
                if (k.startsWith("properties.")) {
                    extra.put(k.substring("properties.".length()), v);
                }
            });
            SapRfc.Destination d = new SapRfc.Destination(m.getOrDefault("destination", "sangam-" + c.tenant() + "-" + id),
                    required(m, "host"), required(m, "system-number"), required(m, "client"), required(m, "user"),
                    required(m, "password-ref"), m.getOrDefault("language", "EN"), Map.copyOf(extra));
            return SapRfc.connector(id, profile, d, rfc, c.egress(), c.secrets());
        }
    }
}
