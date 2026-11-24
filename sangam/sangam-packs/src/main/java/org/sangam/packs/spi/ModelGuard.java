// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.spi;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

import org.operaton.bpm.model.bpmn.Bpmn;
import org.operaton.bpm.model.bpmn.BpmnModelInstance;
import org.operaton.bpm.model.bpmn.instance.BaseElement;
import org.operaton.bpm.model.bpmn.instance.ExtensionElements;
import org.operaton.bpm.model.bpmn.instance.MultiInstanceLoopCharacteristics;
import org.operaton.bpm.model.bpmn.instance.Process;
import org.operaton.bpm.model.bpmn.instance.operaton.OperatonProperties;
import org.operaton.bpm.model.bpmn.instance.operaton.OperatonProperty;
import org.operaton.bpm.model.xml.instance.ModelElementInstance;

/**
 * Deploy-time checks for pack BPMN (ARCHITECTURE.md section 1.6, GP-09):
 * <ul>
 *   <li>every multi-instance activity must declare {@code sangam.maxCardinality} (an {@code operaton:property}) as a
 *       whole number from 1 to {@link #MAX_MULTI_INSTANCE}; a missing value, a non-number or a value outside that
 *       range is reported as a violation, never thrown (SL-148); large sets use one instance per item plus aggregation
 *       ({@link org.sangam.packs.core.BatchDelegate}), because multi-instance cost grows with n squared;</li>
 *   <li>every executable process must set {@code historyTimeToLive} (Operaton 2.2 rejects deployments without it
 *       when enforcement is on; government retention is governed by R61, not by the engine TTL).</li>
 * </ul>
 */
public final class ModelGuard {

    /** Largest multi-instance cardinality a pack may declare (committees, parallel comments, joint approvals). */
    public static final int MAX_MULTI_INSTANCE = 50;

    private ModelGuard() {
    }

    /** Returns the violations found in one BPMN file (empty when the model is acceptable). */
    public static List<String> check(String resourceName, byte[] bpmn) {
        List<String> out = new ArrayList<>();
        BpmnModelInstance model = Bpmn.readModelFromStream(new ByteArrayInputStream(bpmn));
        for (MultiInstanceLoopCharacteristics mi : model.getModelElementsByType(MultiInstanceLoopCharacteristics.class)) {
            ModelElementInstance parent = mi.getParentElement();
            String id = parent instanceof BaseElement b ? b.getId() : "?";
            Declared declared = declaredMax(parent);
            if (declared == null) {
                out.add(resourceName + ": multi-instance activity " + id
                        + " has no sangam.maxCardinality (GP-09: use one instance per item plus aggregation)");
                continue;
            }
            // SL-148: a missing or non-numeric value is a model violation reported like the others, never an exception
            if (declared.raw() == null || declared.raw().isBlank()) {
                out.add(resourceName + ": multi-instance activity " + id
                        + " declares sangam.maxCardinality without a value (GP-09: a whole number 1.." + MAX_MULTI_INSTANCE
                        + ")");
                continue;
            }
            Integer max = parse(declared.raw());
            if (max == null) {
                out.add(resourceName + ": multi-instance activity " + id + " declares sangam.maxCardinality '"
                        + declared.raw().trim() + "', which is not a whole number (GP-09: 1.." + MAX_MULTI_INSTANCE + ")");
            } else if (max < 1) {
                // the declared bound is the most instances the activity creates; below 1 it creates none
                out.add(resourceName + ": multi-instance activity " + id + " declares sangam.maxCardinality " + max
                        + " < 1 (GP-09: 1.." + MAX_MULTI_INSTANCE + ")");
            } else if (max > MAX_MULTI_INSTANCE) {
                out.add(resourceName + ": multi-instance activity " + id + " declares sangam.maxCardinality " + max
                        + " > " + MAX_MULTI_INSTANCE + " (GP-09)");
            }
        }
        for (Process p : model.getModelElementsByType(Process.class)) {
            if (p.isExecutable() && p.getOperatonHistoryTimeToLiveString() == null) {
                out.add(resourceName + ": process " + p.getId() + " has no historyTimeToLive");
            }
            out.addAll(singleRole(resourceName, p));
        }
        return out;
    }

    /** Process property: comma-separated role tags each of which must be held by exactly one user task. */
    public static final String SINGLE_ROLE = "sangam.singleRole";
    /** Violation code of {@link #SINGLE_ROLE}. */
    public static final String SINGLE_ROLE_VIOLATION = "SINGLE_ROLE_VIOLATION";
    /** User-task property naming the task's role tag(s), comma-separated, besides its {@code candidateGroups}. */
    public static final String ROLE = "sangam.role";

    /**
     * Data-declared single-role rule: a process lists in {@link #SINGLE_ROLE} the role tags that may act at only one
     * user task of the process. A tag matches a user task when it equals one of the task's {@code candidateGroups}
     * entries or one of its {@link #ROLE} property values. A tag held by no task or by more than one is a violation.
     */
    static List<String> singleRole(String resourceName, Process p) {
        List<String> out = new ArrayList<>();
        String declared = property(p, SINGLE_ROLE);
        if (declared == null || declared.isBlank()) {
            return out;
        }
        List<org.operaton.bpm.model.bpmn.instance.UserTask> tasks = new ArrayList<>(
                p.getChildElementsByType(org.operaton.bpm.model.bpmn.instance.UserTask.class));
        for (org.operaton.bpm.model.bpmn.instance.SubProcess sp
                : p.getChildElementsByType(org.operaton.bpm.model.bpmn.instance.SubProcess.class)) {
            tasks.addAll(sp.getModelInstance().getModelElementsByType(org.operaton.bpm.model.bpmn.instance.UserTask.class)
                    .stream().filter(t -> isInside(t, sp)).toList());
        }
        for (String raw : declared.split(",")) {
            String tag = raw.trim();
            if (tag.isEmpty()) {
                continue;
            }
            List<String> holders = new ArrayList<>();
            for (org.operaton.bpm.model.bpmn.instance.UserTask t : tasks) {
                if (tokens(t.getOperatonCandidateGroups()).contains(tag) || tokens(property(t, ROLE)).contains(tag)) {
                    holders.add(t.getId());
                }
            }
            if (holders.size() != 1) {
                out.add(SINGLE_ROLE_VIOLATION + ": " + resourceName + ": process " + p.getId() + " declares role '" + tag
                        + "' single, but it is held by " + holders.size() + " user task(s) " + holders);
            }
        }
        return out;
    }

    private static boolean isInside(ModelElementInstance e, ModelElementInstance container) {
        for (ModelElementInstance c = e.getParentElement(); c != null; c = c.getParentElement()) {
            if (c == container) {
                return true;
            }
        }
        return false;
    }

    private static List<String> tokens(String s) {
        if (s == null || s.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(s.split(",")).map(String::trim).filter(x -> !x.isEmpty()).toList();
    }

    private static String property(BaseElement b, String name) {
        ExtensionElements ext = b.getExtensionElements();
        if (ext == null) {
            return null;
        }
        for (OperatonProperties props : ext.getElementsQuery().filterByType(OperatonProperties.class).list()) {
            for (OperatonProperty prop : props.getOperatonProperties()) {
                if (name.equals(prop.getOperatonName())) {
                    return prop.getOperatonValue();
                }
            }
        }
        return null;
    }

    /** The {@code sangam.maxCardinality} property as written; {@code raw} is null when it has no value. */
    private record Declared(String raw) {
    }

    /** A whole number in int range, or null (not a number, a fraction, or out of range). */
    private static Integer parse(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Declared declaredMax(ModelElementInstance activity) {
        if (!(activity instanceof BaseElement b)) {
            return null;
        }
        ExtensionElements ext = b.getExtensionElements();
        if (ext == null) {
            return null;
        }
        for (OperatonProperties props : ext.getElementsQuery().filterByType(OperatonProperties.class).list()) {
            for (OperatonProperty p : props.getOperatonProperties()) {
                if ("sangam.maxCardinality".equals(p.getOperatonName())) {
                    return new Declared(p.getOperatonValue());
                }
            }
        }
        return null;
    }
}
