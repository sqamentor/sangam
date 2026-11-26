// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * SD-659 step 7 (generic lesson L-25): when the server does not start, the report names the failing component first,
 * so an operator never has to read a long stack to learn whether it was the database, the schema migration, the web
 * port, a pack, a connector plug-in, the identity issuer or configuration. The component is chosen from the whole cause
 * chain (first match in this order); the deepest message is kept. It never prints a secret value: only exception
 * types and messages, which the guards already keep free of secrets.
 */
public final class StartupSelfCheck extends AbstractFailureAnalyzer<Throwable> {

    public enum Component {
        PACK, CONNECTOR_PLUGIN, SCHEMA_MIGRATION, DATABASE, WEB_SERVER, IDENTITY, CONFIGURATION, UNKNOWN
    }

    @Override
    protected FailureAnalysis analyze(Throwable root, Throwable cause) {
        Component c = classify(root);
        String deepest = deepest(root);
        return new FailureAnalysis("Sangam start-up self-check: failing component = " + c + " (" + deepest + ")",
                action(c), root);
    }

    static Component classify(Throwable t) {
        List<String> chain = new ArrayList<>();
        for (Throwable x = t; x != null && chain.size() < 64; x = x.getCause() == x ? null : x.getCause()) {
            chain.add((x.getClass().getName() + " " + x.getMessage()).toLowerCase(Locale.ROOT));
        }
        String all = String.join("\n", chain);
        if (all.contains("pack_invalid") || all.contains("pack_directory_invalid") || all.contains("two versions of pack")
                || all.contains("org.sangam.packs")) {
            return Component.PACK;
        }
        if (all.contains("duplicate_connector_type") || all.contains("unknown enterprise connector type")) {
            return Component.CONNECTOR_PLUGIN;
        }
        if (all.contains("liquibase") || all.contains("flyway")) {
            return Component.SCHEMA_MIGRATION;
        }
        if (all.contains("java.sql.") || all.contains("datasource") || all.contains("hikari") || all.contains("jdbc")) {
            return Component.DATABASE;
        }
        if (all.contains("portinuse") || all.contains("webserverexception") || all.contains("unable to start web server")
                || all.contains("address already in use")) {
            return Component.WEB_SERVER;
        }
        if (all.contains("issuer") || all.contains("jwk") || all.contains("oauth2") || all.contains("oidc")) {
            return Component.IDENTITY;
        }
        if (all.contains("bindexception") || all.contains("bindvalidation") || all.contains("illegalargumentexception")
                || all.contains("property")) {
            return Component.CONFIGURATION;
        }
        return Component.UNKNOWN;
    }

    static String deepest(Throwable t) {
        Throwable x = t;
        int n = 0;
        while (x.getCause() != null && x.getCause() != x && n++ < 64) {
            x = x.getCause();
        }
        return x.getClass().getSimpleName() + ": " + x.getMessage();
    }

    static String action(Component c) {
        return switch (c) {
            case PACK -> "Fix or remove the named pack (manifest, version, missing file) in the class path or sangam.packs.data-dirs.";
            case CONNECTOR_PLUGIN -> "Put the connector plug-in jar on the class path, or remove the duplicate factory.";
            case SCHEMA_MIGRATION -> "Check the schema migration log and the database user's rights; never edit migrated rows by hand.";
            case DATABASE -> "Check the datasource URL, user and reachability of the database.";
            case WEB_SERVER -> "Check that the port is free and the web server settings (server.port, TLS) are valid.";
            case IDENTITY -> "Check the identity issuer URL, its keys and the tenant's issuer settings.";
            case CONFIGURATION -> "Check the configuration value named in the message.";
            case UNKNOWN -> "Read the cause below.";
        };
    }
}
