// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.operaton.bpm.engine.ProcessEngineException;
import org.operaton.bpm.engine.delegate.DelegateExecution;
import org.operaton.bpm.engine.delegate.Expression;
import org.operaton.bpm.engine.delegate.JavaDelegate;

import org.sangam.packs.port.ConnectorRequest;
import org.sangam.packs.port.ConnectorResult;
import org.sangam.packs.port.OperationStatus;
import org.sangam.packs.port.PackRuntime;

/**
 * Generic "checks at a declared point" (reusable BPMN pattern, packgen {@code extra_checks}): reads a list from the
 * case's bound configuration profile and keeps the entries that apply to this process and point. The model then maps the
 * roles to seats ({@link SeatResolutionDelegate} op {@code ROLES}) and runs one multi-instance user task per seat with
 * {@link SodGuardListener}; an empty list passes straight through. Which checks exist, for which process, at which
 * point and for which role is data of the profile, never of the code.
 *
 * <p>Profile entry shape at {@code path}: {@code {id, role, processKey?, point?}}; an entry without {@code processKey}
 * (or with {@code *}) applies to every process, without {@code point} (or {@code *}) to every point.
 *
 * <p>Fields: {@code path} (profile path, a literal of the model), {@code point} (the point id, a literal),
 * {@code processKey} (default: this process definition's key), {@code variable} (prefix, default {@code extraChecks}),
 * {@code max} (the bound the model declares for the check task, {@code sangam.maxCardinality}; default 10).
 * Sets {@code <variable>Roles} (comma list, in profile order), {@code <variable>Ids} and {@code <variable>Count}.
 *
 * <p>Fails closed: a profile read that did not complete is refused ({@code 422 CONFIG_UNAVAILABLE}), never read as "no
 * checks"; an entry without a role is refused ({@code 422 CONFIG_INVALID}). A profile that holds no list at the path
 * answers no checks. More applicable entries than {@code max} are refused ({@code 422 CHECKS_OVER_LIMIT}), never cut.
 */
public class ProfileChecksDelegate implements JavaDelegate {

    /** Refusal code when the profile declares more checks at a point than the model's bound. */
    public static final String OVER_LIMIT = "422 CHECKS_OVER_LIMIT";

    private Expression path;
    private Expression point;
    private Expression processKey;
    private Expression variable;
    private Expression max;

    @Override
    public void execute(DelegateExecution ex) {
        String p = Vars.field(path, ex);
        String pt = Vars.field(point, ex);
        if (p == null || pt == null) {
            throw new ProcessEngineException("ProfileChecksDelegate needs the fields path and point");
        }
        String key = Vars.field(processKey, ex, processKeyOf(ex));
        String v = Vars.field(variable, ex, "extraChecks");
        Map<String, Object> payload = Map.of("paths", p);
        String bk = ex.getProcessBusinessKey() == null ? ex.getProcessInstanceId() : ex.getProcessBusinessKey();
        ConnectorResult r = PackRuntime.gateway().query(new ConnectorRequest(Vars.tenant(ex),
                ProfileValueDelegate.CONNECTOR, ProfileValueDelegate.OPERATION, null, bk, ex.getProcessInstanceId(),
                Vars.withDirective(ex, ProfileValueDelegate.CONNECTOR, payload), Vars.hash(payload)));
        if (r == null || r.status() != OperationStatus.COMPLETED) {
            throw new ProcessEngineException("422 CONFIG_UNAVAILABLE: profile path " + p + " could not be read for point "
                    + pt + " (" + (r == null ? "no answer" : r.status()) + ")");
        }
        Object values = r.data().get("values");
        Object list = values instanceof Map<?, ?> m ? m.get(p) : null;
        List<String> ids = new ArrayList<>();
        List<String> roles = new ArrayList<>();
        for (Map<String, Object> e : applicable(list, key, pt)) {
            Object role = e.get("role");
            if (role == null || role.toString().isBlank()) {
                throw new ProcessEngineException("422 CONFIG_INVALID: entry " + e.get("id") + " of " + p + " has no role");
            }
            ids.add(String.valueOf(e.get("id")));
            roles.add(role.toString().trim());
        }
        int bound = Integer.parseInt(Vars.field(max, ex, "10").trim());
        if (roles.size() > bound) {
            throw new ProcessEngineException(OVER_LIMIT + ": " + roles.size() + " checks of " + p + " apply at point " + pt
                    + ", the model allows at most " + bound + " (sangam.maxCardinality)");
        }
        ex.setVariable(v + "Decision", null); // a decision of an earlier round never stands for this one
        ex.setVariable(v + "Roles", Vars.joinCsv(roles));
        ex.setVariable(v + "Ids", Vars.joinCsv(ids));
        ex.setVariable(v + "Count", roles.size());
        Object binding = r.data().get("binding");
        Vars.audit(ex, "CHECKS_RESOLVED", Vars.map("point", pt, "checks", ids, "roles", roles,
                "binding", binding == null ? null : binding.toString()));
    }

    /** The entries of {@code list} for process {@code key} at {@code point}, in order. Pure, tested without an engine. */
    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> applicable(Object list, String key, String point) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (!(list instanceof List<?> l)) {
            return out;
        }
        for (Object o : l) {
            if (o instanceof Map<?, ?> m && matches(m.get("processKey"), key) && matches(m.get("point"), point)) {
                out.add((Map<String, Object>) m);
            }
        }
        return out;
    }

    private static boolean matches(Object declared, String actual) {
        return declared == null || "*".equals(declared.toString()) || declared.toString().equals(actual);
    }

    private static String processKeyOf(DelegateExecution ex) {
        String def = ex.getProcessDefinitionId();
        return def == null ? null : def.split(":")[0];
    }
}
