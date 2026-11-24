// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.deploy;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.impl.persistence.entity.DeploymentEntity;
import org.operaton.bpm.engine.impl.persistence.entity.ResourceEntity;
import org.sangam.engine.deploy.ModelCodeAllowList;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * SL-160 (independent review of slice 1): every model shipped on the server class path ({@code packs/<pack>/...}) goes
 * through the real deploy-time pre-deployer, {@link ModelCodeAllowList.DeployRule}, with no host approval (the server
 * default), one new deployment per pack as the start-up pack deployment does. A delegate or listener class a shipped
 * pack names but the reviewed list does not would make a real server refuse the pack and stop the tenant's pack set;
 * this test fails first.
 */
class ShippedPacksPassModelCodeAllowListTest {

    @Test
    void everyShippedPackPassesTheServerAllowList() throws IOException {
        Map<String, List<Resource>> byPack = new TreeMap<>();
        Map<Resource, String> names = new java.util.HashMap<>();
        for (Resource r : new PathMatchingResourcePatternResolver().getResources("classpath*:packs/**/*")) {
            String url = r.getURL().toString();
            String name = r.getFilename();
            if (name == null || !isModel(name)) {
                continue;
            }
            int at = url.lastIndexOf("/packs/");
            String rest = url.substring(at + "/packs/".length());
            String pack = rest.contains("/") ? rest.substring(0, rest.indexOf('/')) : rest;
            byPack.computeIfAbsent(pack, k -> new ArrayList<>()).add(r);
            names.put(r, rest);
        }
        assertTrue(byPack.size() > 20, "too few shipped packs found on the class path: " + byPack.keySet());

        ModelCodeAllowList.DeployRule rule = new ModelCodeAllowList.DeployRule(Map.of(), Map.of());
        List<String> refused = new ArrayList<>();
        int models = 0;
        for (Map.Entry<String, List<Resource>> pack : byPack.entrySet()) {
            DeploymentEntity d = new DeploymentEntity();
            d.setName(pack.getKey());
            d.setNew(true);
            for (Resource r : pack.getValue()) {
                ResourceEntity e = new ResourceEntity();
                e.setName(names.get(r));
                try (InputStream in = r.getInputStream()) {
                    e.setBytes(in.readAllBytes());
                }
                d.addResource(e);
                models++;
            }
            try {
                rule.deploy(d);
            } catch (RuntimeException ex) {
                refused.add(ex.getMessage());
            }
        }
        assertTrue(models > 100, "too few shipped models: " + models);
        assertTrue(refused.isEmpty(), "shipped packs the real server would refuse at deploy: " + refused);
    }

    private static boolean isModel(String n) {
        String l = n.toLowerCase(java.util.Locale.ROOT);
        return Set.of(".bpmn", ".bpmn20.xml", ".cmmn", ".cmmn11.xml", ".cmmn.xml").stream().anyMatch(l::endsWith);
    }
}
