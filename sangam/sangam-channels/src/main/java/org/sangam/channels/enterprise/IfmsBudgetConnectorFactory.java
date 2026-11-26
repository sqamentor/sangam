// SPDX-License-Identifier: Apache-2.0
package org.sangam.channels.enterprise;

import static org.sangam.channels.spi.EnterpriseConnectorFactory.optionalUri;
import static org.sangam.channels.spi.EnterpriseConnectorFactory.required;

import java.net.URI;
import java.util.Map;

import org.sangam.channels.spi.EnterpriseConnectorFactory;
import org.sangam.core.integration.ConnectorProfile;
import org.sangam.core.integration.SangamConnector;

/** Plug-in factory for the IFMS budget connector (SD-629/SD-637/SD-657); IFMS stays the budget owner. */
public final class IfmsBudgetConnectorFactory implements EnterpriseConnectorFactory {

    @Override
    public String type() {
        return IfmsBudget.TYPE;
    }

    @Override
    public SangamConnector create(Context c, String id, ConnectorProfile profile, Map<String, String> m) {
        return IfmsBudget.connector(id, profile,
                new IfmsBudget.Settings(URI.create(required(m, "budget-base")), URI.create(required(m, "identity-base")),
                        required(m, "source-system"), m.get("minor-units-per-rupee"), optionalUri(m, "bill-base"),
                        optionalUri(m, "document-base"), optionalUri(m, "payment-base")),
                c.tokens().oauth2(URI.create(required(m, "token-uri")), required(m, "client-id"), required(m, "client-secret-ref"),
                        m.get("scope"), c.secrets(), c.transport()),
                c.transport());
    }
}
