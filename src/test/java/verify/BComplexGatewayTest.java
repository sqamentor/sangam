package verify;

import org.flowable.bpmn.converter.BpmnXMLConverter;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.common.engine.api.io.InputStreamProvider;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.ProcessEngineConfiguration;
import org.flowable.engine.impl.cfg.ProcessEngineConfigurationImpl;
import org.flowable.engine.repository.DeploymentBuilder;
import org.flowable.validation.ProcessValidatorFactory;
import org.flowable.validation.ValidationError;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/** B-1 and B-2: complexGateway handling, with every documented option that could reject it. */
class BComplexGatewayTest {

    static final byte[] WF5 = Support.fixture("original/e46-wf5.bpmn");

    /** Same structure, but the planted element is NOT a BPMN 2.0 element at all: control for XSD validation. */
    static byte[] invalidControl() {
        return new String(WF5, StandardCharsets.UTF_8)
                .replace("<complexGateway id=\"CX_PLANTED\" name=\"Planted complex gateway\"/>", "<notABpmnElement id=\"CX_PLANTED\"/>")
                .getBytes(StandardCharsets.UTF_8);
    }

    static InputStreamProvider isp(byte[] b) {
        return () -> new ByteArrayInputStream(b);
    }

    @Test
    void b1_parseAndDeployPlainApi() throws Exception {
        try (Support.Log log = new Support.Log("B1-wf5-complexGateway")) {
            log.line("fixture original/e46-wf5.bpmn sha256=" + Support.sha256(WF5));
            BpmnModel model = new BpmnXMLConverter().convertToBpmnModel(isp(WF5), false, false);
            FlowElement cx = model.getMainProcess().getFlowElement("CX_PLANTED");
            log.line("BpmnXMLConverter (validateSchema=false, safeXml=false): CX_PLANTED class=" + cx.getClass().getName());
            String xml = new String(new BpmnXMLConverter().convertToXML(model), StandardCharsets.UTF_8);
            for (String l : xml.split("\n")) if (l.contains("CX_PLANTED")) log.line("  exported: " + l.trim());
            log.line("--- full exported XML ---\n" + xml);

            ProcessEngineConfiguration cfg = Support.defaultConfig(false);
            log.line(Support.describe(cfg));
            ProcessEngine engine = cfg.buildProcessEngine();
            String dep = engine.getRepositoryService().createDeployment()
                    .addInputStream("e46-wf5.bpmn", new ByteArrayInputStream(WF5)).deploy().getId();
            String pd = engine.getRepositoryService().createProcessDefinitionQuery().deploymentId(dep).singleResult().getId();
            FlowElement deployed = engine.getRepositoryService().getBpmnModel(pd).getMainProcess().getFlowElement("CX_PLANTED");
            log.line("RESULT B-1: deployment ACCEPTED id=" + dep + " procDef=" + pd + " engine model CX_PLANTED class=" + deployed.getClass().getName());
            engine.close();
        }
    }

    @Test
    void b2_documentedOptions() throws Exception {
        try (Support.Log log = new Support.Log("B2-wf5-options")) {
            // Root cause in the converter registry
            Field f = BpmnXMLConverter.class.getDeclaredField("convertersToBpmnMap");
            f.setAccessible(true);
            Map<?, ?> reg = (Map<?, ?>) f.get(null);
            log.line("converter registry: 'complexGateway' -> " + (reg.get("complexGateway") == null ? "NOT REGISTERED" : reg.get("complexGateway").getClass().getName()));
            log.line("converter registry: 'exclusiveGateway' -> " + reg.get("exclusiveGateway").getClass().getName());
            try {
                Class.forName("org.flowable.bpmn.model.ComplexGateway");
                log.line("model class org.flowable.bpmn.model.ComplexGateway EXISTS");
            } catch (ClassNotFoundException e) {
                log.line("model class org.flowable.bpmn.model.ComplexGateway does NOT exist in this Flowable version");
            }

            // Option 1: converter with XSD schema validation and safe XML on
            for (byte[][] pair : new byte[][][]{{WF5, "WF5".getBytes()}, {invalidControl(), "CONTROL(notABpmnElement)".getBytes()}}) {
                String label = new String(pair[1]);
                try {
                    BpmnModel m = new BpmnXMLConverter().convertToBpmnModel(isp(pair[0]), true, true);
                    FlowElement cx = m.getMainProcess().getFlowElement("CX_PLANTED");
                    log.line("convertToBpmnModel(validateSchema=true, enableSafeBpmnXml=true) " + label + ": ACCEPTED, CX_PLANTED="
                            + (cx == null ? "absent" : cx.getClass().getSimpleName()));
                } catch (Exception e) {
                    log.line("convertToBpmnModel(validateSchema=true, enableSafeBpmnXml=true) " + label + ": REJECTED " + Support.causeChain(e));
                }
            }

            // Option 2: default process validator on the parsed model
            BpmnModel m = new BpmnXMLConverter().convertToBpmnModel(isp(WF5), true, true);
            List<ValidationError> errs = new ProcessValidatorFactory().createDefaultProcessValidator().validate(m);
            log.line("default ProcessValidator on WF-5 model: " + errs.size() + " error(s)/warning(s)");
            for (ValidationError e : errs) log.line("   " + (e.isWarning() ? "WARN " : "ERROR ") + e.getActivityId() + " " + e.getProblem() + " " + e.getDefaultDescription());

            // Option 3: engine with enableSafeBpmnXml=true; deployment builder schema + BPMN validation explicitly on
            ProcessEngineConfiguration cfg = Support.defaultConfig(false);
            ((ProcessEngineConfigurationImpl) cfg).setEnableSafeBpmnXml(true);
            log.line(Support.describe(cfg));
            ProcessEngine engine = cfg.buildProcessEngine();
            for (byte[][] pair : new byte[][][]{{WF5, "WF5".getBytes()}, {invalidControl(), "CONTROL(notABpmnElement)".getBytes()}}) {
                String label = new String(pair[1]);
                DeploymentBuilder b = engine.getRepositoryService().createDeployment().addInputStream("x.bpmn", new ByteArrayInputStream(pair[0]));
                log.line("DeploymentBuilder defaults: " + flags(b));
                try {
                    String dep = b.deploy().getId();
                    String pd = engine.getRepositoryService().createProcessDefinitionQuery().deploymentId(dep).singleResult().getId();
                    FlowElement cx = engine.getRepositoryService().getBpmnModel(pd).getMainProcess().getFlowElement("CX_PLANTED");
                    log.line("deploy(enableSafeBpmnXml=true, xsd validation on, bpmn validation on) " + label + ": ACCEPTED CX_PLANTED="
                            + (cx == null ? "absent" : cx.getClass().getSimpleName()));
                } catch (Exception e) {
                    log.line("deploy(enableSafeBpmnXml=true, xsd validation on, bpmn validation on) " + label + ": REJECTED " + Support.causeChain(e));
                }
            }
            engine.close();
        }
    }

    private static String flags(DeploymentBuilder b) {
        StringBuilder sb = new StringBuilder();
        for (String n : List.of("isBpmn20XsdValidationEnabled", "isProcessValidationEnabled")) {
            try {
                Method mm = b.getClass().getMethod(n);
                sb.append(n).append('=').append(mm.invoke(b)).append(' ');
            } catch (Exception e) {
                sb.append(n).append("=?").append(' ');
            }
        }
        return sb.toString().trim();
    }
}
