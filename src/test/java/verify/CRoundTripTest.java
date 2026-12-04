package verify;

import org.flowable.bpmn.converter.BpmnXMLConverter;
import org.flowable.bpmn.model.BaseElement;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.ExtensionAttribute;
import org.flowable.bpmn.model.ExtensionElement;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.MultiInstanceLoopCharacteristics;
import org.flowable.bpmn.model.Activity;
import org.flowable.bpmn.model.Event;
import org.flowable.bpmn.model.MessageEventDefinition;
import org.flowable.common.engine.api.io.InputStreamProvider;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.repository.ProcessDefinition;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** C-1: converter-only round trip with a line diff and an in-memory model check. C-2: original XML preserved by the engine. */
class CRoundTripTest {

    static final List<String> FIXTURES = List.of("e46-wf4.bpmn", "e46-wf7.bpmn", "e46-wf9.bpmn", "e46-wf8.bpmn", "e46-wf5.bpmn");

    static InputStreamProvider isp(byte[] b) {
        return () -> new ByteArrayInputStream(b);
    }

    @Test
    void c1_converterRoundTrip() {
        try (Support.Log log = new Support.Log("C1-roundtrip")) {
            for (String name : FIXTURES) {
                byte[] orig = Support.fixture("original/" + name);
                BpmnModel model = new BpmnXMLConverter().convertToBpmnModel(isp(orig), false, false);
                byte[] out = new BpmnXMLConverter().convertToXML(model);
                String o = new String(orig, StandardCharsets.UTF_8), x = new String(out, StandardCharsets.UTF_8);
                log.line("\n##### " + name + " sha256(orig)=" + Support.sha256(orig) + " sha256(export)=" + Support.sha256(out));
                log.line("counts orig/export: 'oneifms:'=" + count(o, "oneifms:") + "/" + count(x, "oneifms:")
                        + " 'acme:'=" + count(o, "acme:") + "/" + count(x, "acme:")
                        + " loopDataInputRef=" + count(o, "loopDataInputRef") + "/" + count(x, "loopDataInputRef")
                        + " inputDataItem=" + count(o, "inputDataItem") + "/" + count(x, "inputDataItem")
                        + " flowable:collection=" + count(o, "flowable:collection") + "/" + count(x, "flowable:collection")
                        + " flowable:elementVariable=" + count(o, "flowable:elementVariable") + "/" + count(x, "flowable:elementVariable")
                        + " messageRef=\"msgAck\"=" + count(o, "messageRef=\"msgAck\"") + "/" + count(x, "messageRef=\"msgAck\"")
                        + " messageRef=\"TREASURY_ACK\"=" + count(o, "messageRef=\"TREASURY_ACK\"") + "/" + count(x, "messageRef=\"TREASURY_ACK\""));
                modelRetention(model, log);
                log.line("--- diff (normalised lines: comments removed, trimmed; '-' original only, '+' export only) ---");
                diff(norm(o), norm(x)).forEach(log::line);
            }
        }
    }

    /** Does the parsed BpmnModel still hold what the export drops? */
    static void modelRetention(BpmnModel model, Support.Log log) {
        for (FlowElement fe : model.getMainProcess().getFlowElements()) {
            StringBuilder sb = new StringBuilder();
            ext(fe, sb);
            if (fe instanceof Activity a && a.getLoopCharacteristics() != null) {
                MultiInstanceLoopCharacteristics mi = a.getLoopCharacteristics();
                sb.append(" MI{inputDataItem=").append(mi.getInputDataItem()).append(", collectionString=").append(mi.getCollectionString())
                  .append(", elementVariable=").append(mi.getElementVariable()).append(", sequential=").append(mi.isSequential()).append('}');
            }
            if (fe instanceof Event ev) {
                ev.getEventDefinitions().forEach(d -> {
                    if (d instanceof MessageEventDefinition md) sb.append(" messageRef(model)=").append(md.getMessageRef());
                });
            }
            if (sb.length() > 0) log.line("  model " + fe.getId() + " (" + fe.getClass().getSimpleName() + "):" + sb);
        }
        model.getMessages().forEach(m -> {
            StringBuilder sb = new StringBuilder();
            ext(m, sb);
            log.line("  model message id=" + m.getId() + " name=" + m.getName() + sb);
        });
    }

    static void ext(BaseElement be, StringBuilder sb) {
        for (Map.Entry<String, List<ExtensionAttribute>> e : be.getAttributes().entrySet())
            for (ExtensionAttribute a : e.getValue())
                sb.append(" attr{").append(a.getNamespace()).append('}').append(a.getName()).append('=').append(a.getValue());
        for (Map.Entry<String, List<ExtensionElement>> e : be.getExtensionElements().entrySet())
            for (ExtensionElement x : e.getValue())
                sb.append(" extElem{").append(x.getNamespace()).append('}').append(x.getName()).append(x.getAttributes().keySet());
    }

    @Test
    void c2_originalXmlPreservedByEngine() throws Exception {
        try (Support.Log log = new Support.Log("C2-original-preserved")) {
            ProcessEngine engine = Support.defaultConfig(false).buildProcessEngine();
            List<String> all = new ArrayList<>(FIXTURES);
            all.add("e46-wf8-child.bpmn");
            var b = engine.getRepositoryService().createDeployment().name("c2");
            for (String n : all) b.addInputStream(n, new ByteArrayInputStream(Support.fixture("original/" + n)));
            String dep = b.deploy().getId();
            for (String n : all) {
                byte[] orig = Support.fixture("original/" + n);
                byte[] stored;
                try (InputStream in = engine.getRepositoryService().getResourceAsStream(dep, n)) { stored = in.readAllBytes(); }
                log.line("getResourceAsStream(" + n + "): byteIdentical=" + Arrays.equals(orig, stored) + " sha256=" + Support.sha256(stored));
            }
            for (ProcessDefinition pd : engine.getRepositoryService().createProcessDefinitionQuery().deploymentId(dep).list()) {
                byte[] viaModel;
                try (InputStream in = engine.getRepositoryService().getProcessModel(pd.getId())) { viaModel = in.readAllBytes(); }
                byte[] orig = Support.fixture("original/" + pd.getResourceName());
                log.line("getProcessModel(" + pd.getKey() + ") resource=" + pd.getResourceName() + " byteIdentical=" + Arrays.equals(orig, viaModel));
            }
            engine.close();
        }
    }

    static int count(String s, String sub) {
        int c = 0;
        for (int i = s.indexOf(sub); i >= 0; i = s.indexOf(sub, i + 1)) c++;
        return c;
    }

    static List<String> norm(String s) {
        String noComments = s.replaceAll("(?s)<!--.*?-->", "");
        List<String> r = new ArrayList<>();
        for (String l : noComments.split("\\R")) if (!l.isBlank()) r.add(l.trim());
        return r;
    }

    /** Plain LCS line diff (no third-party library). */
    static List<String> diff(List<String> a, List<String> b) {
        int[][] L = new int[a.size() + 1][b.size() + 1];
        for (int i = a.size() - 1; i >= 0; i--)
            for (int j = b.size() - 1; j >= 0; j--)
                L[i][j] = a.get(i).equals(b.get(j)) ? L[i + 1][j + 1] + 1 : Math.max(L[i + 1][j], L[i][j + 1]);
        List<String> out = new ArrayList<>();
        int i = 0, j = 0;
        while (i < a.size() || j < b.size()) {
            if (i < a.size() && j < b.size() && a.get(i).equals(b.get(j))) { i++; j++; }
            else if (j < b.size() && (i == a.size() || L[i][j + 1] >= L[i + 1][j])) out.add("+ " + b.get(j++));
            else out.add("- " + a.get(i++));
        }
        return out;
    }
}
