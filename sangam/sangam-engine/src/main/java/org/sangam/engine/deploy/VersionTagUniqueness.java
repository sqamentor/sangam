// SPDX-License-Identifier: Apache-2.0
package org.sangam.engine.deploy;

import java.util.List;

import org.operaton.bpm.engine.ProcessEngineException;
import org.operaton.bpm.engine.impl.context.Context;
import org.operaton.bpm.engine.impl.persistence.deploy.Deployer;
import org.operaton.bpm.engine.impl.persistence.entity.DeploymentEntity;
import org.operaton.bpm.engine.impl.persistence.entity.ProcessDefinitionEntity;
import org.operaton.bpm.engine.repository.ProcessDefinition;
import org.operaton.bpm.engine.repository.ProcessDefinitionQuery;

/**
 * SD-669 F2: a process version tag names one definition. A call activity bound by {@code versionTag} fails with
 * ENGINE-03045 when one (key, versionTag, tenant) matches two definitions, so a new deployment that would add a second
 * definition with an existing (key, versionTag) in the same tenant scope is refused with
 * {@value #CODE}. The deployment must carry a new version tag. Repair of a duplicate that already exists: keep the
 * older definition, and delete (or, with running instances, migrate and then delete) the newer deployment through
 * the deployment admin API; the refusal names both definition ids.
 */
public final class VersionTagUniqueness {

    public static final String CODE = "DUPLICATE_VERSION_TAG";

    private VersionTagUniqueness() {
    }

    /** Post-deployer: runs after the BPMN deployer has created the new definitions, inside the deploy transaction. */
    public static final class DeployRule implements Deployer {

        @Override
        public void deploy(DeploymentEntity deployment) {
            if (!deployment.isNew()) {
                return;
            }
            List<ProcessDefinitionEntity> defs = deployment.getDeployedArtifacts(ProcessDefinitionEntity.class);
            if (defs == null) {
                return;
            }
            for (ProcessDefinitionEntity d : defs) {
                String tag = d.getVersionTag();
                if (tag == null || tag.isBlank()) {
                    continue;
                }
                ProcessDefinitionQuery q = Context.getProcessEngineConfiguration().getRepositoryService()
                        .createProcessDefinitionQuery().processDefinitionKey(d.getKey()).versionTag(tag);
                q = d.getTenantId() == null ? q.withoutTenantId() : q.tenantIdIn(d.getTenantId());
                for (ProcessDefinition other : q.list()) {
                    if (!other.getId().equals(d.getId()) && !deployment.getId().equals(other.getDeploymentId())) {
                        throw new ProcessEngineException("409 " + CODE + ": process '" + d.getKey() + "' version tag '"
                                + tag + "' is already deployed (definition " + other.getId() + ", deployment "
                                + other.getDeploymentId() + ") in tenant " + d.getTenantId()
                                + "; deploy the change under a new version tag");
                    }
                }
            }
        }
    }
}
