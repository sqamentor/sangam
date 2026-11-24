// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.sangam.packs.spi.ModelGuard;

/**
 * Slice 2 item 1: a process declares in data ({@code sangam.singleRole}) the role tags that may act at exactly one user
 * task; ModelGuard (run by PackDeployer before every deploy) refuses a model where such a tag is held by zero or by
 * more than one user task, with code {@code SINGLE_ROLE_VIOLATION}.
 */
class ModelGuardSingleRoleTest {

    static byte[] model(String declared, String... taskGroups) {
        StringBuilder tasks = new StringBuilder();
        StringBuilder flows = new StringBuilder();
        String prev = "s";
        for (int i = 0; i < taskGroups.length; i++) {
            String g = taskGroups[i];
            String attr = g.startsWith("prop:") ? "" : " operaton:candidateGroups=\"" + g + "\"";
            String ext = g.startsWith("prop:") ? "<extensionElements><operaton:properties><operaton:property name=\"sangam.role\" value=\""
                    + g.substring(5) + "\"/></operaton:properties></extensionElements>" : "";
            tasks.append("<userTask id=\"u").append(i).append('"').append(attr).append('>').append(ext).append("</userTask>");
            flows.append("<sequenceFlow id=\"f").append(i).append("\" sourceRef=\"").append(prev).append("\" targetRef=\"u")
                    .append(i).append("\"/>");
            prev = "u" + i;
        }
        flows.append("<sequenceFlow id=\"fe\" sourceRef=\"").append(prev).append("\" targetRef=\"e\"/>");
        String props = declared == null ? "" : "<extensionElements><operaton:properties><operaton:property name=\"sangam.singleRole\" value=\""
                + declared + "\"/></operaton:properties></extensionElements>";
        return ("""
                <?xml version="1.0" encoding="UTF-8"?>
                <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                             xmlns:operaton="http://operaton.org/schema/1.0/bpmn" id="d" targetNamespace="slice2">
                  <process id="p" isExecutable="true" operaton:historyTimeToLive="30">%s
                    <startEvent id="s"/>%s<endEvent id="e"/>%s
                  </process>
                </definitions>
                """).formatted(props, tasks, flows).getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void noDeclarationNoCheck() {
        assertEquals(List.of(), ModelGuard.check("m.bpmn", model(null, "roleA", "roleA")));
    }

    @Test
    void roleOnExactlyOneTaskPasses() {
        assertEquals(List.of(), ModelGuard.check("m.bpmn", model("roleA", "roleA", "roleB, roleC", "roleB")));
        assertEquals(List.of(), ModelGuard.check("m.bpmn", model("roleA,roleC", "roleA", "roleB,roleC")));
        assertEquals(List.of(), ModelGuard.check("m.bpmn", model("tagX", "roleA", "prop:tagX")));
    }

    @Test
    void roleOnTwoTasksRefused() {
        List<String> v = ModelGuard.check("m.bpmn", model("roleA", "roleA", "roleB,roleA"));
        assertEquals(1, v.size(), v.toString());
        assertTrue(v.get(0).startsWith(ModelGuard.SINGLE_ROLE_VIOLATION), v.get(0));
        assertTrue(v.get(0).contains("[u0, u1]"), v.get(0));
    }

    @Test
    void roleOnNoTaskRefused() {
        List<String> v = ModelGuard.check("m.bpmn", model("roleZ", "roleA"));
        assertEquals(1, v.size(), v.toString());
        assertTrue(v.get(0).contains("held by 0 user task(s)"), v.get(0));
    }
}
