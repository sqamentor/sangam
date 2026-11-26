// SPDX-License-Identifier: Apache-2.0
package org.sangam.channels.spi;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.TreeMap;

/**
 * Registry of enterprise connector factories by type (SD-659 step 3). Built once at start-up from ServiceLoader plus any
 * extra factories (Spring beans). Two factories for one type are refused (DUPLICATE_CONNECTOR_TYPE); a lookup of an unknown
 * type is refused and names the known types (fail closed).
 */
public final class EnterpriseConnectorTypes {

    private final Map<String, EnterpriseConnectorFactory> byType;

    private EnterpriseConnectorTypes(Map<String, EnterpriseConnectorFactory> byType) {
        this.byType = java.util.Collections.unmodifiableMap(new TreeMap<>(byType)); // sorted: stable refusal text
    }

    public static EnterpriseConnectorTypes discover(ClassLoader loader, Collection<? extends EnterpriseConnectorFactory> extra) {
        Map<String, EnterpriseConnectorFactory> m = new TreeMap<>();
        for (EnterpriseConnectorFactory f : ServiceLoader.load(EnterpriseConnectorFactory.class, loader)) {
            put(m, f);
        }
        for (EnterpriseConnectorFactory f : extra) {
            EnterpriseConnectorFactory seen = m.get(key(f));
            if (seen == null || seen.getClass() != f.getClass()) {
                put(m, f);
            }
        }
        return new EnterpriseConnectorTypes(m);
    }

    public static EnterpriseConnectorTypes of(List<? extends EnterpriseConnectorFactory> factories) {
        Map<String, EnterpriseConnectorFactory> m = new TreeMap<>();
        factories.forEach(f -> put(m, f));
        return new EnterpriseConnectorTypes(m);
    }

    private static String key(EnterpriseConnectorFactory f) {
        return f.type().toLowerCase(Locale.ROOT);
    }

    private static void put(Map<String, EnterpriseConnectorFactory> m, EnterpriseConnectorFactory f) {
        String t = key(f);
        if (t.isBlank()) {
            throw new IllegalStateException("connector factory " + f.getClass().getName() + " has no type");
        }
        EnterpriseConnectorFactory prev = m.putIfAbsent(t, f);
        if (prev != null) {
            throw new IllegalStateException("DUPLICATE_CONNECTOR_TYPE " + t + ": " + prev.getClass().getName() + " and "
                    + f.getClass().getName());
        }
    }

    public EnterpriseConnectorFactory require(String type) {
        EnterpriseConnectorFactory f = byType.get(type.toLowerCase(Locale.ROOT));
        if (f == null) {
            throw new IllegalArgumentException("unknown enterprise connector type " + type + " " + byType.keySet());
        }
        return f;
    }

    public java.util.Set<String> types() {
        return byType.keySet();
    }
}
