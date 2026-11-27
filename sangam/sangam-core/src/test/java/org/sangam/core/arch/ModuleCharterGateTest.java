// SPDX-License-Identifier: Apache-2.0
package org.sangam.core.arch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * SD-666 Sangam charter gate: Sangam is a workflow product like Operaton/Flowable. Every reactor module carries a
 * class (docs/design/SANGAM-CORENESS-DESIGN.md section 7). A new module must be classified here, and a new module
 * that is a business domain (billing, ledger, budget, voucher, payment, programme, resources, field, geo, ...) or a
 * per-system connector fails the build: the domain and per-system modules that exist today sit on a shrink-only
 * ratchet until the owner decides their removal (a removed module must also leave the ratchet). Kept modules may not
 * carry a domain or connector name either. Run from sangam-core, so the reactor root is the parent folder.
 */
class ModuleCharterGateTest {

    enum Kind { KEEP, GENERIC_CAPABILITY, REVIEW, DOMAIN_TO_MOVE_OUT, PER_SYSTEM_CONNECTOR_TO_REMOVE }

    static final Map<String, Kind> MODULES = new LinkedHashMap<>();

    static {
        for (String m : List.of("sangam-bom", "sangam-core", "sangam-persistence", "sangam-feel", "sangam-engine",
                "sangam-assembly", "sangam-security", "sangam-security-bridge", "sangam-flowable-ports", "sangam-rest-core",
                "sangam-rest", "sangam-host-conformance", "sangam-server", "sangam-config", "sangam-case", "sangam-modeller",
                "sangam-ops", "sangam-onboarding", "sangam-cell", "sangam-control-plane", "sangam-gateway", "sangam-rollup",
                "sangam-kube", "sangam-backup", "deploy/operator", "sdks/java", "sdks/java-spring-boot",
                "sangam-spring-boot-starter", "sangam-quarkus-extension", "tools/sangam-cli", "tools/sangam-script-worker")) {
            MODULES.put(m, Kind.KEEP);
        }
        for (String m : List.of("sangam-esign", "sangam-pdf-validator", "sangam-ocr-sidecar", "sangam-ai")) {
            MODULES.put(m, Kind.GENERIC_CAPABILITY);
        }
        for (String m : List.of("sangam-integration", "sangam-packs", "sangam-channels", "sangam-compliance", "sangam-registry")) {
            MODULES.put(m, Kind.REVIEW);
        }
    }

    /** Shrink-only: the domain and per-system modules that exist today (owner decides removal, SD-666). */
    static final Map<String, Kind> RATCHET = Map.of(
            "sangam-ledger", Kind.DOMAIN_TO_MOVE_OUT,
            "sangam-billing", Kind.DOMAIN_TO_MOVE_OUT,
            "sangam-programme", Kind.DOMAIN_TO_MOVE_OUT,
            "sangam-resources", Kind.DOMAIN_TO_MOVE_OUT,
            "sangam-geo", Kind.DOMAIN_TO_MOVE_OUT,
            "sangam-field", Kind.DOMAIN_TO_MOVE_OUT,
            "sangam-connectors-health", Kind.PER_SYSTEM_CONNECTOR_TO_REMOVE,
            "connectors/sangam-connector-ifms", Kind.PER_SYSTEM_CONNECTOR_TO_REMOVE);

    /** A module name that says business domain or per-system connector. */
    static final Pattern DOMAIN_NAME = Pattern.compile("(?i)(?<![a-z])(billing|ledger|budget|voucher|payment|treasury|programme|program"
            + "|resources?|roster|booking|field|geo|gis|connector|connectors|erp|crm|ecommerce|e-commerce|ifms|pfms|sap|servicenow"
            + "|salesforce|shop|shopify|cart|invoice|tax|payroll|hrms)(?![a-z])"); // whole name parts only ("registry" is not "gis")

    private static final Pattern MODULE = Pattern.compile("<module>([^<]+)</module>");

    @Test
    void everyModuleFitsTheCharter() throws IOException {
        Path root = Path.of("..").toAbsolutePath().normalize();
        List<String> modules = modules(Files.readString(root.resolve("pom.xml"), StandardCharsets.UTF_8));
        assertTrue(modules.size() > 30, "reactor modules seen: " + modules);
        List<String> connectorDirs = new ArrayList<>();
        if (Files.isDirectory(root.resolve("connectors"))) {
            try (Stream<Path> s = Files.list(root.resolve("connectors"))) {
                s.filter(Files::isDirectory).forEach(d -> connectorDirs.add("connectors/" + d.getFileName()));
            }
        }
        List<String> problems = check(modules, connectorDirs);
        assertTrue(problems.isEmpty(), "SD-666 charter: " + String.join("\n", problems));
    }

    static List<String> modules(String pom) {
        List<String> out = new ArrayList<>();
        Matcher m = MODULE.matcher(pom);
        while (m.find()) {
            out.add(m.group(1).trim());
        }
        return out;
    }

    static List<String> check(List<String> modules, List<String> connectorDirs) {
        List<String> problems = new ArrayList<>();
        Set<String> seen = new TreeSet<>(modules);
        seen.addAll(connectorDirs);
        for (String m : seen) {
            if (RATCHET.containsKey(m)) {
                continue;
            }
            Kind k = MODULES.get(m);
            if (k == null) {
                problems.add(m + ": new module not classified (add it to MODULES with its charter test answer, or it goes"
                        + " to the consumer)" + (DOMAIN_NAME.matcher(m).find() || m.startsWith("connectors/")
                                ? "; its name says domain or per-system connector: it does not belong in Sangam" : ""));
            } else if (DOMAIN_NAME.matcher(m.replace("sangam-", "")).find()) {
                problems.add(m + ": classified " + k + " but its name says domain or per-system connector");
            }
        }
        for (String r : new TreeSet<>(RATCHET.keySet())) {
            if (!seen.contains(r)) {
                problems.add(r + ": no longer in the reactor; remove it from the ratchet (shrink-only)");
            }
        }
        return problems;
    }

    /** Planted proof: a new domain module, a new connector module and a kept module with a domain name all fail. */
    @Test
    void theGateCatchesPlantedModules() {
        List<String> base = new ArrayList<>(MODULES.keySet());
        base.addAll(RATCHET.keySet());
        assertEquals(List.of(), check(base, List.of("connectors/sangam-connector-ifms")));
        List<String> planted = new ArrayList<>(base);
        planted.add("sangam-voucher");
        List<String> p = check(planted, List.of("connectors/sangam-connector-ifms", "connectors/sangam-connector-shopify"));
        assertEquals(2, p.size(), p.toString());
        assertTrue(p.get(0).startsWith("connectors/sangam-connector-shopify: new module not classified"), p.toString());
        assertTrue(p.get(1).startsWith("sangam-voucher: new module not classified") && p.get(1).contains("does not belong"),
                p.toString());
        List<String> gone = new ArrayList<>(base);
        gone.remove("sangam-billing");
        assertEquals(List.of("sangam-billing: no longer in the reactor; remove it from the ratchet (shrink-only)"),
                check(gone, List.of("connectors/sangam-connector-ifms")));
    }
}
