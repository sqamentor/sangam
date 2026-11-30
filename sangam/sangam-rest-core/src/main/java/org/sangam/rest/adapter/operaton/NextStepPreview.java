// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.adapter.operaton;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.operaton.bpm.engine.RepositoryService;
import org.operaton.bpm.engine.TaskService;
import org.operaton.bpm.model.bpmn.BpmnModelInstance;
import org.operaton.bpm.model.bpmn.instance.EndEvent;
import org.operaton.bpm.model.bpmn.instance.ExclusiveGateway;
import org.operaton.bpm.model.bpmn.instance.ExtensionElements;
import org.operaton.bpm.model.bpmn.instance.FlowNode;
import org.operaton.bpm.model.bpmn.instance.IntermediateThrowEvent;
import org.operaton.bpm.model.bpmn.instance.ManualTask;
import org.operaton.bpm.model.bpmn.instance.ScriptTask;
import org.operaton.bpm.model.bpmn.instance.SequenceFlow;
import org.operaton.bpm.model.bpmn.instance.ServiceTask;
import org.operaton.bpm.model.bpmn.instance.SendTask;
import org.operaton.bpm.model.bpmn.instance.Gateway;
import org.operaton.bpm.model.bpmn.instance.UserTask;
import org.operaton.bpm.model.bpmn.instance.operaton.OperatonField;
import org.operaton.bpm.model.bpmn.instance.operaton.OperatonProperties;
import org.operaton.bpm.model.bpmn.instance.operaton.OperatonProperty;

import org.sangam.core.assignment.NextAssignee;
import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.WorkspacePort;

/**
 * EV-M-1425: who can get the next step after a user task, computed from the model's own resolution rule for that
 * step (contract C-1). From the task, the model is followed along its only path through steps that run without a
 * person (service, script and throw steps; an exclusive gateway with a single way out) to the first element that
 * resolves a seat:
 * <ul>
 *   <li>a service task whose {@link NextAssignee.Rule} is known (for example the pack seat resolution step): its
 *       preview, the same list the step computes at commit;</li>
 *   <li>a user task with seat configuration ({@code sangam.seat}, {@code sangam.seatVariable}, {@code sangam.level}) or
 *       a {@code seat:} candidate group: {@link NextAssignee#RESOLVED_AT_STEP} (one seat, resolved with vacancy and
 *       SoD escalation when the task is created, so no choice);</li>
 *   <li>a user task without seat configuration: {@link NextAssignee.Status#NO_SEAT_RESOLUTION};</li>
 *   <li>an end event: {@link NextAssignee.Status#NO_NEXT_STEP}.</li>
 * </ul>
 * Anything else is {@link NextAssignee.Status#UNDETERMINED} with a reason, never a guess: a gateway with several ways
 * out ({@link NextAssignee#GATEWAY_UNDECIDED}, decided by data not yet submitted), or a call, sub-process, catch
 * event or other wait state ({@link NextAssignee#WAIT_STATE_BEFORE_STEP}).
 */
public final class NextStepPreview {

    private static final Pattern SIMPLE_EXPR = Pattern.compile("^\\s*[$#]\\{\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*}\\s*$");
    private static final int MAX_STEPS = 64;

    private final RepositoryService repository;

    public NextStepPreview(RepositoryService repository) {
        this.repository = repository;
    }

    /** The preview after the user task {@code activityId} of {@code processDefinitionId}, with these variables. */
    public NextAssignee.Preview after(String tenantId, String processDefinitionId, String activityId,
                                      Map<String, Object> vars) {
        if (processDefinitionId == null || activityId == null) {
            return NextAssignee.Preview.undetermined(NextAssignee.MODEL_NOT_READABLE, null);
        }
        BpmnModelInstance model;
        try {
            model = repository.getBpmnModelInstance(processDefinitionId);
        } catch (RuntimeException e) {
            return NextAssignee.Preview.undetermined(NextAssignee.MODEL_NOT_READABLE, null);
        }
        FlowNode from = model == null ? null : model.getModelElementById(activityId) instanceof FlowNode f ? f : null;
        if (from == null) {
            return NextAssignee.Preview.undetermined(NextAssignee.MODEL_NOT_READABLE, activityId);
        }
        return walk(tenantId, from, vars);
    }

    /** Actions whose candidates are the next step's (completion); the others keep the org-unit list (R82). */
    static final Set<String> NEXT_STEP_ACTIONS = Set.of("APPROVE", "FORWARD", "COMPLETE", "RESUBMIT");

    static boolean isCompletion(String action) {
        return action == null || NEXT_STEP_ACTIONS.contains(action.toUpperCase(java.util.Locale.ROOT));
    }

    /**
     * Maps a seat id of the preview to the candidate the port answers with. A dedicated type, not
     * {@code java.util.function.Function}, so a call-graph scan (L-47, GetHandlersNeverWriteTest) resolves the mapper
     * to its own implementations instead of to every Function lambda (as EV-M-1407 did with TenantSwitch).
     */
    @FunctionalInterface
    interface SeatMapper {
        WorkspacePort.CandidateSeat candidate(String seatId);
    }

    /** The preview after the open task {@code taskId}, with its current variables, as the port's answer. */
    WorkspacePort.NextStepCandidates candidates(TaskService tasks, String taskId, SeatMapper seat) {
        org.operaton.bpm.engine.task.Task t = OperatonSupport.readCall(() -> tasks.createTaskQuery().taskId(taskId)
                .singleResult());
        if (t == null) {
            throw new ApiProblem(404, "NOT_FOUND", "task " + taskId + " not found");
        }
        Map<String, Object> vars = OperatonSupport.readCall(() -> tasks.getVariables(taskId));
        NextAssignee.Preview p = after(t.getTenantId(), t.getProcessDefinitionId(), t.getTaskDefinitionKey(),
                vars == null ? Map.of() : vars);
        List<WorkspacePort.CandidateSeat> list = new java.util.ArrayList<>();
        for (String s : p.seats()) {
            list.add(seat.candidate(s));
        }
        return new WorkspacePort.NextStepCandidates(p.status().name(), p.reasonCode(), p.stepId(),
                p.whenSeveral() == null ? null : p.whenSeveral().wire(), list);
    }

    /**
     * EV-M-1425 at commit: a {@code pick} must be on the next step's list when that step has one (CHOICE or FIXED),
     * computed with the variables as they will be after the submission; else 422 {@code NEXT_SEAT_NOT_ELIGIBLE}. The
     * step itself re-validates in the same transaction (the authority); an UNDETERMINED step is left to that step.
     * Nothing happens without a bound preview or without a pick.
     */
    static void requireEligible(NextStepPreview preview, org.operaton.bpm.engine.task.Task t, String pick,
                                Map<String, Object> after) {
        if (preview == null || pick == null) {
            return;
        }
        NextAssignee.Preview p = preview.after(t.getTenantId(), t.getProcessDefinitionId(), t.getTaskDefinitionKey(),
                after);
        if (p.hasList() && !p.seats().contains(pick)) {
            throw ApiProblem.unprocessable(NextAssignee.NOT_ELIGIBLE, "The chosen seat " + pick
                    + " is not eligible for the next step " + p.stepId() + " (eligible now: " + p.seats() + ")");
        }
    }

    static NextAssignee.Preview walk(String tenantId, FlowNode from, Map<String, Object> vars) {
        FlowNode node = from;
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < MAX_STEPS; i++) {
            Collection<SequenceFlow> out = outgoing(node);
            if (out.isEmpty()) {
                return node == from ? new NextAssignee.Preview(NextAssignee.Status.NO_NEXT_STEP, null, null, null,
                        List.of()) : NextAssignee.Preview.undetermined(NextAssignee.WAIT_STATE_BEFORE_STEP, node.getId());
            }
            if (out.size() > 1) {
                return NextAssignee.Preview.undetermined(NextAssignee.GATEWAY_UNDECIDED, node.getId());
            }
            node = out.iterator().next().getTarget();
            if (node == null || !seen.add(node.getId())) {
                return NextAssignee.Preview.undetermined(NextAssignee.GATEWAY_UNDECIDED, node == null ? null
                        : node.getId());
            }
            if (node instanceof EndEvent) {
                return new NextAssignee.Preview(NextAssignee.Status.NO_NEXT_STEP, null, node.getId(), null, List.of());
            }
            if (node instanceof UserTask u) {
                return userTask(u);
            }
            if (node instanceof ServiceTask s) {
                Map<String, String> fields = fields(s, vars);
                var rule = NextAssignee.ruleFor(s.getOperatonClass(), fields);
                if (rule.isPresent()) {
                    return rule.get().preview(tenantId, s.getId(), fields, vars);
                }
                continue;
            }
            if (node instanceof ScriptTask || node instanceof ManualTask || node instanceof IntermediateThrowEvent
                    || node instanceof ExclusiveGateway
                    || node instanceof SendTask) {
                continue;
            }
            if (node instanceof Gateway) {
                return NextAssignee.Preview.undetermined(NextAssignee.GATEWAY_UNDECIDED, node.getId());
            }
            return NextAssignee.Preview.undetermined(NextAssignee.WAIT_STATE_BEFORE_STEP, node.getId());
        }
        return NextAssignee.Preview.undetermined(NextAssignee.WAIT_STATE_BEFORE_STEP, node.getId());
    }

    /** The flows out of {@code node} by their {@code sourceRef} (a model need not list {@code <outgoing>}). */
    private static Collection<SequenceFlow> outgoing(FlowNode node) {
        List<SequenceFlow> out = new java.util.ArrayList<>();
        for (SequenceFlow f : node.getModelInstance().getModelElementsByType(SequenceFlow.class)) {
            if (f.getSource() != null && node.getId().equals(f.getSource().getId())) {
                out.add(f);
            }
        }
        return out;
    }

    private static NextAssignee.Preview userTask(UserTask u) {
        Map<String, String> props = properties(u);
        boolean seatConfig = props.containsKey("sangam.seat") || props.containsKey("sangam.seatVariable")
                || (props.containsKey("sangam.level") && props.containsKey("sangam.designation"));
        String groups = u.getOperatonCandidateGroups();
        if (!seatConfig && groups != null) {
            for (String g : groups.split(",")) {
                if (g.trim().startsWith("seat:")) {
                    seatConfig = true;
                    break;
                }
            }
        }
        if (seatConfig) {
            return NextAssignee.Preview.undetermined(NextAssignee.RESOLVED_AT_STEP, u.getId());
        }
        return new NextAssignee.Preview(NextAssignee.Status.NO_SEAT_RESOLUTION, null, u.getId(), null, List.of());
    }

    /** The element's {@code operaton:field}s; a {@code ${name}} field takes the variable's value (null if unset). */
    static Map<String, String> fields(ServiceTask s, Map<String, Object> vars) {
        Map<String, String> out = new LinkedHashMap<>();
        ExtensionElements ext = s.getExtensionElements();
        if (ext == null) {
            return out;
        }
        for (OperatonField f : ext.getElementsQuery().filterByType(OperatonField.class).list()) {
            String v = f.getOperatonStringValue();
            if (v == null && f.getOperatonString() != null) {
                v = f.getOperatonString().getTextContent();
            }
            if (v == null) {
                v = f.getOperatonExpression();
                if (v == null && f.getOperatonExpressionChild() != null) {
                    v = f.getOperatonExpressionChild().getTextContent();
                }
                if (v != null) {
                    Matcher m = SIMPLE_EXPR.matcher(v);
                    Object val = m.matches() ? vars.get(m.group(1)) : null;
                    v = val == null ? null : String.valueOf(val);
                }
            }
            if (v != null) {
                out.put(f.getOperatonName(), v.trim());
            }
        }
        return out;
    }

    private static Map<String, String> properties(UserTask u) {
        Map<String, String> out = new LinkedHashMap<>();
        ExtensionElements ext = u.getExtensionElements();
        if (ext == null) {
            return out;
        }
        for (OperatonProperties ps : ext.getElementsQuery().filterByType(OperatonProperties.class).list()) {
            for (OperatonProperty p : ps.getOperatonProperties()) {
                if (p.getOperatonName() != null) {
                    out.put(p.getOperatonName(), p.getOperatonValue());
                }
            }
        }
        return out;
    }
}
