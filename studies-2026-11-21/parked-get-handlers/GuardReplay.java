// Read-only study tool (parked-get-handlers, 2026-11-21): replays the algorithm of
// sangam-server/src/test/java/org/sangam/server/arch/GetHandlersNeverWriteTest.java (1cc66b2f) on class files
// that already exist on disk, and runs what-if variants. It reads class files only; it writes only to argv[1].
import org.springframework.asm.AnnotationVisitor;
import org.springframework.asm.ClassReader;
import org.springframework.asm.ClassVisitor;
import org.springframework.asm.Handle;
import org.springframework.asm.Label;
import org.springframework.asm.MethodVisitor;
import org.springframework.asm.Opcodes;
import org.springframework.asm.Type;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

public class GuardReplay {

    static final String GET_MAPPING = "Lorg/springframework/web/bind/annotation/GetMapping;";
    static final String REQUEST_MAPPING = "Lorg/springframework/web/bind/annotation/RequestMapping;";
    static final Set<String> WRITE_CALLBACK_OWNERS = Set.of("org/sangam/core/layer/Transactions", "org/sangam/core/api/EngineAdapter");
    static final Set<String> WRITE_CALLBACK_NAMES = Set.of("inTransaction", "inEngineTransaction");
    static final Set<String> JDBC_OWNERS = Set.of("java/sql/Statement", "java/sql/PreparedStatement", "java/sql/CallableStatement");
    static final Set<String> JDBC_WRITES = Set.of("executeUpdate", "executeLargeUpdate", "executeBatch", "executeLargeBatch");

    record M(String owner, String name, String desc) {
        @Override
        public String toString() {
            return owner.replace('/', '.') + "." + name;
        }
    }

    static final class Model {
        final Map<String, String> superOf = new HashMap<>();
        final Map<String, List<String>> interfacesOf = new HashMap<>();
        final Map<String, Set<String>> subtypes = new HashMap<>();
        final Set<M> declared = new HashSet<>();
        final Map<M, Set<M>> calls = new HashMap<>();
        final Map<String, Set<M>> lambdaImpls = new HashMap<>();
        final Set<M> sources = new LinkedHashSet<>();
        final Set<M> jdbcSinkCallers = new HashSet<>();
        final Map<M, Integer> firstLine = new HashMap<>();
        final Map<String, String> classPrefix = new HashMap<>();
        final Map<M, String> methodPath = new HashMap<>();
        final Map<M, String> httpMethod = new HashMap<>();
        final Set<String> testOwners = new HashSet<>();
        final Map<String, String> sourceFile = new HashMap<>();
        final Map<M, Map<M, Integer>> callLine = new HashMap<>();
        private final Map<M, Set<M>> targetCache = new HashMap<>();

        void subtype(String sub, String sup) {
            subtypes.computeIfAbsent(sup, k -> new HashSet<>()).add(sub);
        }

        Set<String> allSubtypes(String t) {
            Set<String> out = new HashSet<>();
            Deque<String> q = new ArrayDeque<>(List.of(t));
            while (!q.isEmpty()) {
                String c = q.pop();
                if (out.add(c)) {
                    q.addAll(subtypes.getOrDefault(c, Set.of()));
                }
            }
            return out;
        }

        Set<String> allSupertypes(String t) {
            Set<String> out = new HashSet<>();
            Deque<String> q = new ArrayDeque<>(List.of(t));
            while (!q.isEmpty()) {
                String c = q.pop();
                if (c != null && out.add(c)) {
                    if (superOf.containsKey(c)) {
                        q.add(superOf.get(c));
                    }
                    q.addAll(interfacesOf.getOrDefault(c, List.of()));
                }
            }
            return out;
        }

        Set<M> targets(M call) {
            return targetCache.computeIfAbsent(call, this::computeTargets);
        }

        private Set<M> computeTargets(M call) {
            Set<M> out = new HashSet<>();
            for (String sup : allSupertypes(call.owner())) {
                M m = new M(sup, call.name(), call.desc());
                if (declared.contains(m)) {
                    out.add(m);
                }
            }
            for (String sub : allSubtypes(call.owner())) {
                M m = new M(sub, call.name(), call.desc());
                if (declared.contains(m)) {
                    out.add(m);
                }
                out.addAll(lambdaImpls.getOrDefault(sub + "." + call.name(), Set.of()));
            }
            return out;
        }

        void clearCache() {
            targetCache.clear();
        }
    }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        Path out = Path.of(args[1]);
        Files.createDirectories(out);
        // The CI class path of sangam-server's tests (surefire XML of run 44875222868): server test-classes and classes,
        // plus the main classes of 31 modules.
        String[] modules = {"sangam-onboarding", "sangam-config", "sangam-ledger", "sangam-billing", "sangam-registry",
                "sangam-resources", "sangam-case", "sangam-programme", "sangam-geo", "sangam-field",
                "sangam-connectors-health", "sangam-core", "sangam-rest", "sangam-rest-core", "sangam-persistence",
                "sangam-engine", "sangam-feel", "sangam-assembly", "sangam-security", "sangam-security-bridge",
                "sangam-integration", "sangam-flowable-ports", "sangam-packs", "sangam-ai", "sangam-ops", "sangam-backup",
                "sangam-kube", "sangam-compliance", "sangam-cell", "sangam-host-conformance", "sangam-channels",
                "sangam-modeller"};
        List<String[]> variants = List.of(
                new String[] {"V0-guard-as-is", "tests", "nofix"},
                new String[] {"V1-main-only", "notests", "nofix"},
                new String[] {"V2-tests-plus-EngineTxSupport-fix", "tests", "fix"},
                new String[] {"V3-main-only-plus-EngineTxSupport-fix", "notests", "fix"});
        for (String[] v : variants) {
            Model model = new Model();
            List<Path> dirs = new ArrayList<>();
            dirs.add(root.resolve("sangam-server/target/classes"));
            if (v[1].equals("tests")) {
                dirs.add(root.resolve("sangam-server/target/test-classes"));
            }
            for (String m : modules) {
                dirs.add(root.resolve(m).resolve("target/classes"));
            }
            for (Path d : dirs) {
                Path r = d.resolve("org/sangam");
                if (!Files.isDirectory(r)) {
                    System.out.println("MISSING " + d);
                    continue;
                }
                boolean test = d.toString().replace('\\', '/').endsWith("/test-classes");
                try (Stream<Path> s = Files.walk(r)) {
                    for (Path f : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".class"))::iterator) {
                        try (InputStream in = Files.newInputStream(f)) {
                            read(model, in, test);
                        }
                    }
                }
            }
            if (v[2].equals("fix")) {
                applyEngineTxSupportFix(model);
            }
            run(model, v[0], out);
        }
    }

    /** What-if: EngineTxSupport.inTxWithStatus line 87 back to engine.inEngineTransaction(c -> ...) (as at 42439c36). */
    static void applyEngineTxSupportFix(Model model) {
        String ets = "org/sangam/rest/support/EngineTxSupport";
        Set<M> readLambdas = model.lambdaImpls.getOrDefault("org/sangam/core/api/ReadWork.read", new HashSet<>());
        M moved = null;
        for (M l : new ArrayList<>(readLambdas)) {
            if (l.owner().equals(ets) && l.name().equals("lambda$inTxWithStatus$0")) {
                readLambdas.remove(l);
                model.lambdaImpls.computeIfAbsent("java/util/function/Function.apply", k -> new HashSet<>()).add(l);
                moved = l;
            }
        }
        M inTx = null;
        for (M m : model.calls.keySet()) {
            if (m.owner().equals(ets) && m.name().equals("inTxWithStatus")) {
                inTx = m;
            }
        }
        boolean replaced = false;
        if (inTx != null) {
            Set<M> cs = model.calls.get(inTx);
            for (M c : new ArrayList<>(cs)) {
                if (c.name().equals("inEngineReadTransaction")) {
                    cs.remove(c);
                    cs.add(new M(c.owner(), "inEngineTransaction", "(Ljava/util/function/Function;)Ljava/lang/Object;"));
                    replaced = true;
                }
            }
        }
        model.clearCache();
        System.out.println("fix applied: lambda moved=" + moved + " call replaced=" + replaced + " in " + inTx);
    }

    static void run(Model model, String name, Path out) throws IOException {
        Set<M> sinkCallers = new HashSet<>(model.jdbcSinkCallers);
        for (Map.Entry<M, Set<M>> e : model.calls.entrySet()) {
            for (M call : e.getValue()) {
                if (WRITE_CALLBACK_NAMES.contains(call.name()) && isWriteCallbackOwner(model, call.owner())) {
                    sinkCallers.add(e.getKey());
                }
            }
        }
        Map<M, Set<M>> callers = new HashMap<>();
        for (Map.Entry<M, Set<M>> e : model.calls.entrySet()) {
            for (M call : e.getValue()) {
                for (M t : model.targets(call)) {
                    callers.computeIfAbsent(t, k -> new HashSet<>()).add(e.getKey());
                }
            }
        }
        Map<M, M> next = new HashMap<>();
        Deque<M> q = new ArrayDeque<>();
        for (M s : sinkCallers) {
            next.put(s, s);
            q.add(s);
        }
        while (!q.isEmpty()) {
            M m = q.pop();
            for (M c : callers.getOrDefault(m, Set.of())) {
                if (!next.containsKey(c)) {
                    next.put(c, m);
                    q.add(c);
                }
            }
        }
        Set<String> bad = new TreeSet<>();
        List<String> detail = new ArrayList<>();
        List<String> pass = new ArrayList<>();
        Map<String, Integer> sinkCount = new TreeMap<>();
        Map<String, Integer> hopCount = new TreeMap<>();
        int failingSources = 0;
        for (M src : model.sources) {
            M hit = next.containsKey(src) ? src
                    : model.targets(src).stream().filter(next::containsKey).findFirst().orElse(null);
            String where = model.httpMethod.getOrDefault(src, "?") + " " + model.classPrefix.getOrDefault(src.owner(), "")
                    + model.methodPath.getOrDefault(src, "") + "  " + src + " (" + model.sourceFile.getOrDefault(src.owner(), "?")
                    + ":" + model.firstLine.getOrDefault(src, -1) + ")" + (model.testOwners.contains(src.owner()) ? " [TEST CLASS]" : "");
            if (hit != null) {
                failingSources++;
                List<String> path = new ArrayList<>();
                List<String> pathLines = new ArrayList<>();
                if (!hit.equals(src)) {
                    path.add(src.toString());
                }
                M m = hit;
                M prev = hit.equals(src) ? null : src;
                for (int i = 0; i < 40; i++) {
                    path.add(m.toString());
                    pathLines.add(m + " [" + model.sourceFile.getOrDefault(m.owner(), "?") + ":" + model.firstLine.getOrDefault(m, -1)
                            + (prev != null ? ", called at line " + lineOfCall(model, prev, m) + " of " + prev.name() : "") + "]"
                            + (model.testOwners.contains(m.owner()) ? " [TEST]" : ""));
                    M n = next.get(m);
                    if (n.equals(m)) {
                        break;
                    }
                    prev = m;
                    m = n;
                }
                String sinkName = path.get(path.size() - 1);
                sinkCount.merge(sinkName, 1, Integer::sum);
                for (String hop : new LinkedHashSet<>(path.subList(1, path.size()))) {
                    hopCount.merge(hop, 1, Integer::sum);
                }
                bad.add(String.join("\n      -> ", path));
                detail.add("FAIL " + where + "\n      -> " + String.join("\n      -> ", pathLines));
            } else {
                pass.add("PASS " + where);
            }
        }
        List<String> summary = new ArrayList<>();
        summary.add(name + ": " + bad.size() + " of " + model.sources.size()
                + " GET handlers reach a write (guard's own count = distinct path strings); failing sources (by method) = "
                + failingSources + "; passing = " + pass.size());
        summary.add("test-class sources: " + model.sources.stream().filter(s -> model.testOwners.contains(s.owner())).count());
        summary.add("-- sink callers ending the reported paths (count of handlers):");
        sinkCount.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue())
                .forEach(e -> summary.add("  " + e.getValue() + "  " + e.getKey()));
        summary.add("-- hops shared by >= 3 reported paths (count of handlers):");
        hopCount.entrySet().stream().filter(e -> e.getValue() >= 3).sorted((a, b) -> b.getValue() - a.getValue())
                .forEach(e -> summary.add("  " + e.getValue() + "  " + e.getKey()));
        summary.add("-- passing handlers:");
        summary.addAll(pass);
        Files.write(out.resolve(name + "-summary.txt"), summary);
        Files.write(out.resolve(name + "-failing.txt"), detail);
        Files.write(out.resolve(name + "-guard-format.txt"), bad);
        System.out.println(summary.get(0));
    }

    static int lineOfCall(Model model, M caller, M callee) {
        Map<M, Integer> lines = model.callLine.getOrDefault(caller, Map.of());
        // direct call of the callee or of any method of the same name (dispatch / lambda edge)
        for (Map.Entry<M, Integer> e : lines.entrySet()) {
            if (model.targets(e.getKey()).contains(callee)) {
                return e.getValue();
            }
        }
        return -1;
    }

    static boolean isWriteCallbackOwner(Model model, String owner) {
        if (WRITE_CALLBACK_OWNERS.contains(owner)) {
            return true;
        }
        return model.allSupertypes(owner).stream().anyMatch(WRITE_CALLBACK_OWNERS::contains);
    }

    static void read(Model model, InputStream in, boolean test) throws IOException {
        new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
            String owner;

            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                owner = name;
                if (test) {
                    model.testOwners.add(name);
                }
                if (superName != null) {
                    model.superOf.put(name, superName);
                    model.subtype(name, superName);
                }
                List<String> ifs = interfaces == null ? List.of() : List.of(interfaces);
                model.interfacesOf.put(name, ifs);
                ifs.forEach(i -> model.subtype(name, i));
            }

            @Override
            public void visitSource(String source, String debug) {
                model.sourceFile.put(owner, source);
            }

            @Override
            public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                if (!REQUEST_MAPPING.equals(descriptor)) {
                    return null;
                }
                return new AnnotationVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitArray(String n) {
                        if (!"value".equals(n) && !"path".equals(n)) {
                            return null;
                        }
                        return new AnnotationVisitor(Opcodes.ASM9) {
                            @Override
                            public void visit(String n2, Object value) {
                                model.classPrefix.merge(owner, String.valueOf(value), (a, b) -> a + "|" + b);
                            }
                        };
                    }
                };
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] ex) {
                M self = new M(owner, name, desc);
                model.declared.add(self);
                Set<M> out = model.calls.computeIfAbsent(self, k -> new HashSet<>());
                Map<M, Integer> lines = model.callLine.computeIfAbsent(self, k -> new HashMap<>());
                return new MethodVisitor(Opcodes.ASM9) {
                    int line = -1;

                    @Override
                    public void visitLineNumber(int l, Label start) {
                        line = l;
                        model.firstLine.merge(self, l, Math::min);
                    }

                    AnnotationVisitor paths(String kind) {
                        return new AnnotationVisitor(Opcodes.ASM9) {
                            final Set<String> methods = new HashSet<>();

                            @Override
                            public AnnotationVisitor visitArray(String n) {
                                if ("value".equals(n) || "path".equals(n)) {
                                    return new AnnotationVisitor(Opcodes.ASM9) {
                                        @Override
                                        public void visit(String n2, Object value) {
                                            model.methodPath.merge(self, String.valueOf(value), (a, b) -> a + "|" + b);
                                        }
                                    };
                                }
                                if ("method".equals(n)) {
                                    return new AnnotationVisitor(Opcodes.ASM9) {
                                        @Override
                                        public void visitEnum(String n2, String d, String value) {
                                            methods.add(value);
                                        }
                                    };
                                }
                                return null;
                            }

                            @Override
                            public void visitEnd() {
                                if (kind.equals("GET")) {
                                    model.sources.add(self);
                                    model.httpMethod.put(self, "GET");
                                } else if (methods.isEmpty() || methods.contains("GET") || methods.contains("HEAD")) {
                                    model.sources.add(self);
                                    model.httpMethod.put(self, methods.isEmpty() ? "ANY(RequestMapping)" : String.join("/", methods));
                                }
                            }
                        };
                    }

                    @Override
                    public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                        if (GET_MAPPING.equals(descriptor)) {
                            return paths("GET");
                        }
                        if (REQUEST_MAPPING.equals(descriptor)) {
                            return paths("RM");
                        }
                        return null;
                    }

                    @Override
                    public void visitMethodInsn(int op, String o, String n, String d, boolean itf) {
                        if (JDBC_OWNERS.contains(o) && JDBC_WRITES.contains(n)) {
                            model.jdbcSinkCallers.add(self);
                            return;
                        }
                        if (!o.startsWith("[")) {
                            M c = new M(o, n, d);
                            out.add(c);
                            lines.putIfAbsent(c, line);
                        }
                    }

                    @Override
                    public void visitInvokeDynamicInsn(String n, String d, Handle bsm, Object... args) {
                        if (!"java/lang/invoke/LambdaMetafactory".equals(bsm.getOwner()) || args.length < 2
                                || !(args[1] instanceof Handle impl)) {
                            return;
                        }
                        String iface = Type.getReturnType(d).getInternalName();
                        M target = new M(impl.getOwner(), impl.getName(), impl.getDesc());
                        model.lambdaImpls.computeIfAbsent(iface + "." + n, k -> new HashSet<>()).add(target);
                    }
                };
            }
        }, ClassReader.SKIP_FRAMES);
    }
}
