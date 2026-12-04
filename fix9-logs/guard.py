p = r'D:\sgw\wt-fix9\sangam\sangam-server\src\test\java\org\sangam\server\arch\GetHandlersNeverWriteTest.java'
s = open(p, encoding='utf-8', newline='').read()
nl = '\r\n' if '\r\n' in s else '\n'
s = s.replace('\r\n', '\n')


def r(o, n):
    global s
    assert s.count(o) == 1, o
    s = s.replace(o, n)


r('''        Set<String> bad = new TreeSet<>();
        Set<String> flagged = new TreeSet<>();''', '''        Set<String> bad = new TreeSet<>();
        Set<String> flagged = new TreeSet<>();
        Map<String, List<M>> paths = new HashMap<>();''')
r('''                M m = hit;
                for (int i = 0; i < 40; i++) {
                    path.add(m.toString());''', '''                List<M> hops = new ArrayList<>();
                if (!hit.equals(src)) {
                    hops.add(src);
                }
                M m = hit;
                for (int i = 0; i < 40; i++) {
                    path.add(m.toString());
                    hops.add(m);''')
r('''                bad.add(String.join("\\n      -> ", path));''', '''                bad.add(String.join("\\n      -> ", path));
                paths.put(src.toString(), hops);''')
r('''        long counted = flagged.stream().filter(h -> !ACCEPTED_AFTER_RATCHET.containsKey(h)).count();
        violations.addAll(ratchetViolations((int) counted, flagged, sourceNames, RECORDED_FLAGGED, CLEAN_HANDLERS));''',
  '''        long counted = flagged.stream().filter(h -> !ACCEPTED_AFTER_RATCHET.containsKey(h)).count();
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
        }''')
r('''    /**
     * C3 ratchet (joint decision EV-M-0990''', '''    /**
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
     * C3 ratchet (joint decision EV-M-0990''')
open(p, 'w', encoding='utf-8', newline='').write(s.replace('\n', nl))
