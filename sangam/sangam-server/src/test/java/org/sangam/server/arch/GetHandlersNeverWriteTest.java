// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.arch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.asm.AnnotationVisitor;
import org.springframework.asm.ClassReader;
import org.springframework.asm.ClassVisitor;
import org.springframework.asm.Handle;
import org.springframework.asm.MethodVisitor;
import org.springframework.asm.Opcodes;
import org.springframework.asm.Type;

/**
 * Round 9 (CodeQL java/csrf-unprotected-request-type, 447 alerts): a GET handler must not reach a write.
 *
 * <p>The check mirrors CodeQL's call graph on the bytecode of every {@code org.sangam} class on this module's test
 * class path (all product modules): a call reaches every override in a subtype, and a call of a functional interface
 * method reaches every lambda and method reference of that interface, wherever it is created. CodeQL's
 * imprecision is the point: one shared {@code Function<Connection, T>} callback means a read reaches every write
 * lambda. Reads therefore run through {@code Transactions.read(ReadWork)} and
 * {@code EngineAdapter.inEngineReadTransaction(ReadWork)}, whose bodies never call a write callback.
 *
 * <p>Sources: methods annotated {@code @GetMapping}, or {@code @RequestMapping} with GET, HEAD or no method. Sinks:
 * {@code Transactions.inTransaction}, {@code EngineAdapter.inEngineTransaction}, and JDBC
 * {@code executeUpdate}/{@code executeLargeUpdate}/{@code executeBatch}.
 */
class GetHandlersNeverWriteTest {

    private static final String GET_MAPPING = "Lorg/springframework/web/bind/annotation/GetMapping;";
    private static final String REQUEST_MAPPING = "Lorg/springframework/web/bind/annotation/RequestMapping;";
    private static final Set<String> WRITE_CALLBACK_OWNERS = Set.of(
            "org/sangam/core/layer/Transactions", "org/sangam/core/api/EngineAdapter");
    private static final Set<String> WRITE_CALLBACK_NAMES = Set.of("inTransaction", "inEngineTransaction");
    private static final Set<String> JDBC_OWNERS = Set.of("java/sql/Statement", "java/sql/PreparedStatement",
            "java/sql/CallableStatement");
    private static final Set<String> JDBC_WRITES = Set.of("executeUpdate", "executeLargeUpdate", "executeBatch",
            "executeLargeBatch");

    /** A method: {@code owner.name desc}. */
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
        /** Functional interface method (iface, name) -> implementing lambda bodies / referenced methods. */
        final Map<String, Set<M>> lambdaImpls = new HashMap<>();
        final Set<M> sources = new LinkedHashSet<>();
        final Set<M> sinkCallers = new HashSet<>();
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

        /** Virtual dispatch: the declaration found upwards, every override in a subtype, every lambda of the type. */
        Set<M> targets(M call) {
            return targetCache.computeIfAbsent(call, this::computeTargets);
        }

        private Set<M> computeTargets(M call) {
            Set<M> out = new HashSet<>();
            if ("<init>".equals(call.name())) {
                // EV-M-1448: a constructor call (invokespecial) is not virtually dispatched; it runs the owner's own
                // constructor only, never a subtype's (every constructor calls Object.<init>, which would otherwise
                // fan out to every no-arg constructor scanned)
                if (declared.contains(call)) {
                    out.add(call);
                }
                return out;
            }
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
    }

    /** EV-M-1448: a constructor call resolves to its own class only; it does not fan out to subtypes' constructors. */
    @Test
    void aConstructorCallDoesNotFanOutToOtherConstructors() {
        Model m = new Model();
        m.superOf.put("p/Child", "java/lang/Object");
        m.subtype("p/Child", "java/lang/Object");
        m.superOf.put("p/Other", "p/Base");
        m.subtype("p/Other", "p/Base");
        M object = new M("java/lang/Object", "<init>", "()V");
        M base = new M("p/Base", "<init>", "()V");
        M child = new M("p/Child", "<init>", "()V");
        M other = new M("p/Other", "<init>", "()V");
        M run = new M("p/Base", "run", "()V");
        M runOther = new M("p/Other", "run", "()V");
        m.declared.addAll(List.of(object, base, child, other, run, runOther));
        assertEquals(Set.of(object), m.targets(object), "Object.<init> runs Object's constructor only");
        assertEquals(Set.of(base), m.targets(base), "Base.<init> does not reach Other.<init>");
        assertEquals(Set.of(run, runOther), m.targets(run), "an ordinary virtual call still reaches overrides");
    }

    @Test
    void noGetHandlerReachesAWriteCallbackOrAJdbcWrite() {
        Model model = load();
        assertTrue(model.sources.size() > 300, "GET handlers found: " + model.sources.size());

        // A call of a write callback, through its interface or an implementation type.
        for (Map.Entry<M, Set<M>> e : model.calls.entrySet()) {
            for (M call : e.getValue()) {
                if (WRITE_CALLBACK_NAMES.contains(call.name()) && isWriteCallbackOwner(model, call.owner())) {
                    model.sinkCallers.add(e.getKey());
                }
            }
        }
        // Reverse reachability from the methods that call a sink.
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
        for (M s : model.sinkCallers) {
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
        Set<String> flagged = new TreeSet<>();
        Map<String, List<M>> paths = new HashMap<>();
        for (M src : model.sources) {
            // a mapping on an interface method reaches the implementations
            M hit = next.containsKey(src) ? src
                    : model.targets(src).stream().filter(next::containsKey).findFirst().orElse(null);
            if (hit != null) {
                flagged.add(src.toString());
                List<String> path = new ArrayList<>();
                if (!hit.equals(src)) {
                    path.add(src.toString());
                }
                List<M> hops = new ArrayList<>();
                if (!hit.equals(src)) {
                    hops.add(src);
                }
                M m = hit;
                for (int i = 0; i < 40; i++) {
                    path.add(m.toString());
                    hops.add(m);
                    M n = next.get(m);
                    if (n.equals(m)) {
                        break;
                    }
                    m = n;
                }
                bad.add(String.join("\n      -> ", path));
                paths.put(src.toString(), hops);
            }
        }
        StringBuilder msg = new StringBuilder(bad.size() + " of " + model.sources.size()
                + " GET handlers reach a write (Transactions.inTransaction, EngineAdapter.inEngineTransaction or a JDBC"
                + " update); read through Transactions.read / inEngineReadTransaction instead:\n");
        bad.stream().limit(60).forEach(p -> msg.append("  ").append(p).append('\n'));
        try {
            Path report = Path.of("target", "get-handlers-write-report.txt");
            Files.createDirectories(report.getParent());
            Files.write(report, bad);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        Set<String> sourceNames = new TreeSet<>();
        model.sources.forEach(s -> sourceNames.add(s.toString()));
        List<String> violations = new ArrayList<>();
        for (String a : new TreeSet<>(ACCEPTED_AFTER_RATCHET.keySet())) {
            if (!flagged.contains(a)) {
                violations.add("accepted handler " + a + " no longer reaches a write; remove it from ACCEPTED_AFTER_RATCHET");
            }
        }
        long counted = flagged.stream().filter(h -> !ACCEPTED_AFTER_RATCHET.containsKey(h)).count();
        violations.addAll(ratchetViolations((int) counted, flagged, sourceNames, RECORDED_FLAGGED, CLEAN_HANDLERS));
        if (!violations.isEmpty()) {
            // EV-M-1462 guard: name every generic functional-interface hop on the counted paths, so a new hole shows
            // up as an actionable line (where to put a typed interface) instead of only a higher count
            List<String> holes = new ArrayList<>();
            for (String h : new TreeSet<>(paths.keySet())) {
                if (!ACCEPTED_AFTER_RATCHET.containsKey(h)) {
                    genericHoles(model, paths.get(h)).forEach(x -> holes.add(h + ": " + x));
                }
            }
            violations.add(holes.size() + " generic-type hole(s) on the counted paths (EV-M-1462):");
            holes.stream().limit(60).forEach(x -> violations.add("  " + x));
        }
        assertTrue(violations.isEmpty(), String.join("\n", violations) + "\n" + msg);
    }

    /**
     * EV-M-1462 guard: the hops of {@code path} where the scan crossed a call of a functional interface (Supplier,
     * Function, Predicate, ReadWork, ...) that it cannot resolve to one target, into a lambda or method reference that
     * some other caller hands in. Each is a generic-type hole: the path may not be real, and a dedicated typed
     * interface at that call cuts it. Empty when every hop of the path resolves to one target.
     */
    static List<String> genericHoles(Model model, List<M> path) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i + 1 < path.size(); i++) {
            M from = path.get(i);
            M to = path.get(i + 1);
            for (M call : model.calls.getOrDefault(from, Set.of())) {
                Set<M> targets = model.targets(call);
                if (targets.size() > 1 && targets.contains(to) && isLambdaOf(model, call, to)) {
                    out.add(from + " calls " + call + " (" + targets.size() + " targets); the scan follows it into "
                            + to + ", handed in elsewhere: give that call a dedicated typed interface");
                    break;
                }
            }
        }
        return out;
    }

    private static boolean isLambdaOf(Model model, M call, M target) {
        for (String t : model.allSubtypes(call.owner())) {
            if (model.lambdaImpls.getOrDefault(t + "." + call.name(), Set.of()).contains(target)) {
                return true;
            }
        }
        return false;
    }

    /** EV-M-1462: the guard names a planted Supplier hole, and is silent once the hole is gone. */
    @Test
    void theGuardNamesAGenericTypeHoleAndIsSilentWithoutIt() {
        M handler = new M("p/Controller", "get", "()V");
        M supplierGet = new M("java/util/function/Supplier", "get", "()Ljava/lang/Object;");
        M readLambda = new M("p/Controller", "lambda$get$0", "()Ljava/lang/Object;");
        M writeLambda = new M("p/Writer", "lambda$write$0", "()Ljava/lang/Object;");

        Model planted = new Model();
        planted.declared.addAll(List.of(handler, readLambda, writeLambda));
        planted.calls.put(handler, Set.of(supplierGet));
        planted.lambdaImpls.put("java/util/function/Supplier.get", new HashSet<>(Set.of(readLambda, writeLambda)));
        List<String> named = genericHoles(planted, List.of(handler, writeLambda));
        assertEquals(1, named.size(), "the planted hole is named: " + named);
        assertTrue(named.get(0).contains("java.util.function.Supplier.get") && named.get(0).contains("p.Writer"),
                named.get(0));

        Model removed = new Model();
        removed.declared.addAll(List.of(handler, readLambda));
        removed.calls.put(handler, Set.of(supplierGet));
        removed.lambdaImpls.put("java/util/function/Supplier.get", new HashSet<>(Set.of(readLambda)));
        assertEquals(List.of(), genericHoles(removed, List.of(handler, readLambda)), "one target: no hole");
    }

    /**
     * C3 ratchet (joint decision EV-M-0990, CONTRACT-REGISTER row of 2026-11-22): the recorded number of GET handlers
     * that reach a write. Lower it when a fix lands; never raise it. The accepted writes on GET (R6) are listed in the
     * register; the full redesign (option A) is its own backlog row.
     */
    static final int RECORDED_FLAGGED = 463;

    /**
     * Handlers added after the 463 was recorded (8c308cb7c) that reach a write by the same accepted R6 route as handlers
     * already counted in it; each is named with its commit and reason (EV-M-1406). They are excluded from the count,
     * not hidden: each must still be flagged, or the entry is stale and must be removed. Lower, never add silently.
     */
    static final Map<String, String> ACCEPTED_AFTER_RATCHET = Map.of(
            "org.sangam.rest.modules.config.ConfigController.provisional",
            "a0819a06f: lists pending provisional activations through JdbcConfigStore.inTx, the same read-in-transaction"
                    + " route as ConfigController.versions/history/resolve already in the 463 (config store has no read twin yet;"
                    + " option A backlog row)",
            "org.sangam.rest.web.OpsController.deployImpact",
            "9d27e62de: SD-581 impact runs the existing migration dry run per older version, the same route as"
                    + " OpsController.migration already in the 463; the dry run writes nothing durable (option A backlog row)",
            "org.sangam.rest.web.WorkspaceController.nextStep",
            "EV-M-1430/1431: after the typed SeatMapper and ReadTransactions.Work cuts its only remaining path is"
                    + " permissions.require -> SecurityPermissionBridge.allow, the real R6 permission-audit write, same"
                    + " R6 route as ConfigController.provisional / OpsController.deployImpact",
            "org.sangam.rest.web.RoleGrantController.roles",
            "scanner generic-type hole, EV-M-1462: the path JdbcRoleGrantAdapter.roles -> TxSupport.withReadConnection"
                    + " -> ReadWork.read follows the scan to ProgrammeRestAdapter.lambda$defaulters$0 ->"
                    + " AuthorizationService.require -> SecurityAuditService.denial. That write belongs to another caller:"
                    + " the role-grant read hands only its own query lambda (JdbcRoleGrantAdapter.java:47-48), while the"
                    + " denial audit is the programme defaulters read's own work (ProgrammeRestAdapter.java:392-394,"
                    + " AuthorizationService.java:95). The dispatch site is the shared ReadWork.read in"
                    + " EngineTxSupport.java:138 (one call site for every ReadWork caller), so no typed interface per"
                    + " caller can cut it without replacing the callback read with another transaction form"
                    + " (a behaviour change)",
            "org.sangam.rest.web.RoleGrantController.assignments",
            "scanner generic-type hole, EV-M-1462: the path JdbcRoleGrantAdapter.assignments -> TxSupport.withReadConnection"
                    + " -> ReadWork.read follows the scan to ProgrammeRestAdapter.lambda$defaulters$0 ->"
                    + " AuthorizationService.require -> SecurityAuditService.denial. That write belongs to another caller:"
                    + " the role-grant read hands only its own query lambda (JdbcRoleGrantAdapter.java:96-97), while the"
                    + " denial audit is the programme defaulters read's own work (ProgrammeRestAdapter.java:392-394,"
                    + " AuthorizationService.java:95). The dispatch site is the shared ReadWork.read in"
                    + " EngineTxSupport.java:138 (one call site for every ReadWork caller), so no typed interface per"
                    + " caller can cut it without replacing the callback read with another transaction form"
                    + " (a behaviour change)",
            "org.sangam.rest.web.AdminController.policyChanges",
            "EV-M-1431 (owner option A): real R6 permission-audit write via SecurityPermissionBridge.allow (intended"
                    + " audit of admin reads), same R6 route as ConfigController.provisional / OpsController.deployImpact",
            "org.sangam.rest.web.AdminController.policyChange",
            "EV-M-1431 (owner option A): real R6 permission-audit write via SecurityPermissionBridge.allow (intended"
                    + " audit of admin reads), same R6 route as ConfigController.provisional / OpsController.deployImpact");

    /** The GET handlers that reach no write; each must stay a GET handler and stay clean. */
    static final Set<String> CLEAN_HANDLERS = Set.of(
            "org.sangam.server.web.OpenApiController.openApi",
            "org.sangam.server.web.ProblemErrorController.error",
            "org.sangam.server.web.UiPluginController.list",
            "org.sangam.server.web.UiPluginController.asset",
            "org.sangam.rest.compliance.ComplianceController.jurisdiction",
            "org.sangam.rest.modules.connectorshealth.HealthHooksFallbackController.cdsDiscovery",
            "org.sangam.rest.web.InstalledModulesController.capabilities");

    static List<String> ratchetViolations(int flaggedCount, Set<String> flagged, Set<String> sources, int recorded,
            Set<String> clean) {
        List<String> out = new ArrayList<>();
        if (flaggedCount > recorded) {
            out.add(flaggedCount + " GET handlers reach a write, above the recorded " + recorded
                    + " (C3 ratchet, EV-M-0990)");
        }
        for (String c : new TreeSet<>(clean)) {
            if (!sources.contains(c)) {
                out.add("clean handler " + c + " is no longer a GET handler; update CLEAN_HANDLERS and the register");
            } else if (flagged.contains(c)) {
                out.add("clean handler " + c + " now reaches a write (C3 ratchet, EV-M-0990)");
            }
        }
        return out;
    }

    @Test
    void theRatchetFailsAboveTheRecordedCountOrWhenACleanHandlerIsFlagged() {
        Set<String> sources = Set.of("a.A.clean", "a.A.w1", "a.A.w2");
        Set<String> clean = Set.of("a.A.clean");
        assertTrue(ratchetViolations(2, Set.of("a.A.w1", "a.A.w2"), sources, 2, clean).isEmpty(), "at the count");
        assertTrue(ratchetViolations(1, Set.of("a.A.w1"), sources, 2, clean).isEmpty(), "below the count");
        assertTrue(ratchetViolations(2, Set.of("a.A.w1", "a.A.w2"), sources, 1, clean).get(0).contains("above the recorded"),
                "above the count");
        assertTrue(ratchetViolations(1, Set.of("a.A.clean"), sources, 2, clean).get(0).contains("now reaches a write"),
                "clean handler flagged");
        assertTrue(ratchetViolations(0, Set.of(), Set.of("a.A.w1"), 2, clean).get(0).contains("no longer a GET handler"),
                "clean handler gone");
    }

    // ------------------------------------------------------------------ bytecode

    private static Model load() {
        Model model = new Model();
        for (String entry : System.getProperty("java.class.path").split(java.io.File.pathSeparator)) {
            Path p = Path.of(entry);
            try {
                if (Files.isDirectory(p)) {
                    Path root = p.resolve("org/sangam");
                    if (Files.isDirectory(root)) {
                        try (Stream<Path> s = Files.walk(root)) {
                            for (Path f : (Iterable<Path>) s.filter(x -> x.toString().endsWith(".class"))::iterator) {
                                try (InputStream in = Files.newInputStream(f)) {
                                    read(model, in);
                                }
                            }
                        }
                    }
                } else if (entry.endsWith(".jar") && p.getFileName().toString().startsWith("sangam-")) {
                    try (JarFile jar = new JarFile(p.toFile())) {
                        for (JarEntry je : (Iterable<JarEntry>) jar.stream()::iterator) {
                            if (je.getName().startsWith("org/sangam/") && je.getName().endsWith(".class")) {
                                try (InputStream in = jar.getInputStream(je)) {
                                    read(model, in);
                                }
                            }
                        }
                    }
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return model;
    }

    private static void read(Model model, InputStream in) throws IOException {
        new ClassReader(in).accept(new ClassVisitor(Opcodes.ASM9) {
            String owner;

            @Override
            public void visit(int version, int access, String name, String signature, String superName,
                              String[] interfaces) {
                owner = name;
                if (superName != null) {
                    model.superOf.put(name, superName);
                    model.subtype(name, superName);
                }
                List<String> ifs = interfaces == null ? List.of() : List.of(interfaces);
                model.interfacesOf.put(name, ifs);
                ifs.forEach(i -> model.subtype(name, i));
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] ex) {
                M self = new M(owner, name, desc);
                model.declared.add(self);
                Set<M> out = model.calls.computeIfAbsent(self, k -> new HashSet<>());

                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                        if (GET_MAPPING.equals(descriptor)) {
                            model.sources.add(self);
                            return null;
                        }
                        if (!REQUEST_MAPPING.equals(descriptor)) {
                            return null;
                        }
                        Set<String> methods = new HashSet<>();
                        return new AnnotationVisitor(Opcodes.ASM9) {
                            @Override
                            public AnnotationVisitor visitArray(String n) {
                                if (!"method".equals(n)) {
                                    return null;
                                }
                                return new AnnotationVisitor(Opcodes.ASM9) {
                                    @Override
                                    public void visitEnum(String n2, String d, String value) {
                                        methods.add(value);
                                    }
                                };
                            }

                            @Override
                            public void visitEnd() {
                                if (methods.isEmpty() || methods.contains("GET") || methods.contains("HEAD")) {
                                    model.sources.add(self);
                                }
                            }
                        };
                    }

                    @Override
                    public void visitMethodInsn(int op, String o, String n, String d, boolean itf) {
                        if (JDBC_OWNERS.contains(o) && JDBC_WRITES.contains(n)) {
                            model.sinkCallers.add(self);
                            return;
                        }
                        if (!o.startsWith("[")) {
                            out.add(new M(o, n, d));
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

    private static boolean isWriteCallbackOwner(Model model, String owner) {
        if (WRITE_CALLBACK_OWNERS.contains(owner)) {
            return true;
        }
        // an implementation called directly by its own type (still the write callback)
        return model.allSupertypes(owner).stream().anyMatch(WRITE_CALLBACK_OWNERS::contains);
    }
}
