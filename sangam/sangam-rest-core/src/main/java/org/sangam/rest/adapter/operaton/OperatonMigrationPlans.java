// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.adapter.operaton;

import java.util.ArrayList;
import java.util.List;

import org.operaton.bpm.engine.RuntimeService;
import org.operaton.bpm.engine.migration.MigrationInstructionValidationReport;
import org.operaton.bpm.engine.migration.MigrationPlanBuilder;
import org.operaton.bpm.engine.migration.MigrationPlanValidationException;
import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.OpsPort.MigrationInstruction;
import org.sangam.rest.port.OpsPort.MigrationPlanRequest;
import org.sangam.rest.support.SlotVariableGuard;

/** Builds engine migration plans from {@link MigrationPlanRequest} and maps the engine's validation report (split out of {@link OperatonOpsAdapter}, M-098). */
final class OperatonMigrationPlans {

    private OperatonMigrationPlans() {
    }

    static boolean empty(List<?> l) {
        return l == null || l.isEmpty();
    }

    /**
     * FLOWABLE-INTO-OPERATON FC-18: Operaton migration instructions are 1:1; a 1:N or N:1 instruction is expanded into its pairs, which the
     * engine validates (a source activity may map to one target only, so a real 1:N split is rejected with a clear
     * validation error).
     */
    static org.operaton.bpm.engine.migration.MigrationPlan build(RuntimeService runtimeService, MigrationPlanRequest request) {
        return OperatonSupport.call(() -> {
            MigrationPlanBuilder b = runtimeService.createMigrationPlan(request.sourceDefinitionId(),
                    request.targetDefinitionId());
            if (request.mapEqualActivities()) {
                b = b.mapEqualActivities();
            }
            if (request.instructions() != null) {
                for (MigrationInstruction ins : request.instructions()) {
                    if (OperatonMigrationPlans.empty(ins.sourceActivityIds()) || OperatonMigrationPlans.empty(ins.targetActivityIds())) {
                        throw ApiProblem.badRequest("INVALID_INSTRUCTION",
                                "every instruction needs sourceActivityIds and targetActivityIds");
                    }
                    for (String s : ins.sourceActivityIds()) {
                        for (String t : ins.targetActivityIds()) {
                            var ib = b.mapActivities(s, t);
                            b = ins.updateEventTrigger() ? ib.updateEventTrigger() : ib;
                        }
                    }
                }
            }
            if (request.variables() != null && !request.variables().isEmpty()) {
                b = b.setVariables(SlotVariableGuard.callerVariables(request.variables()));
            }
            try {
                return b.build();
            } catch (MigrationPlanValidationException e) {
                throw new InvalidPlan(e);   // an ApiProblem passes OperatonSupport.call unchanged
            }
        });
    }

    /** Carries the engine's validation report out of {@link OperatonSupport#call}. */
    static final class InvalidPlan extends ApiProblem {
        final transient MigrationPlanValidationException report;

        InvalidPlan(MigrationPlanValidationException e) {
            super(422, "MIGRATION_PLAN_INVALID", e.getMessage());
            this.report = e;
        }
    }

    static List<String> failures(MigrationPlanValidationException e) {
        List<String> out = new ArrayList<>();
        if (e.getValidationReport() != null) {
            for (MigrationInstructionValidationReport r : e.getValidationReport().getInstructionReports()) {
                var mi = r.getMigrationInstruction();
                for (String failure : r.getFailures()) {
                    out.add(mi.getSourceActivityId() + " -> " + mi.getTargetActivityId() + ": " + failure);
                }
            }
        }
        if (out.isEmpty()) {
            out.add(e.getMessage());
        }
        return out;
    }

    static List<MigrationInstruction> instructions(org.operaton.bpm.engine.migration.MigrationPlan plan) {
        return plan.getInstructions().stream()
                .map(i -> new MigrationInstruction(List.of(i.getSourceActivityId()), List.of(i.getTargetActivityId()),
                        i.isUpdateEventTrigger()))
                .toList();
    }
}
