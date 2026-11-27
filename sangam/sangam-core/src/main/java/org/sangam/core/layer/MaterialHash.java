// SPDX-License-Identifier: Apache-2.0
package org.sangam.core.layer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * The one definition of the material payload hash of a case (VI.4 rule 5, K4; SD-669 F1). The REST task read
 * (GET /tasks/{id} payloadHash), the REST completion check and the pack approval binding all call this class, so the
 * hash a screen is shown is the hash the engine compares.
 *
 * <p>Material fields: the process variable {@value #FIELDS} (comma-separated, pack form), else {@value #FIELDS_REST}
 * (a list or comma-separated), else every variable whose name does not start with {@code sangam}. Values: text,
 * booleans, int and long as is; other numbers as plain decimal text without trailing zeros; dates as ISO instants;
 * bytes as {@code sha256:<hex>}; anything else as its text. The hash is the hex SHA-256 of the canonical JSON of
 * {@code {field: value}}.
 */
public final class MaterialHash {

    public static final String FIELDS = "materialFields";
    public static final String FIELDS_REST = "sangamMaterialFields";

    private MaterialHash() {
    }

    /** The material field names of a case whose variables are {@code lookup} with names {@code names}. */
    public static List<String> fields(Function<String, Object> lookup, Collection<String> names) {
        Object declared = lookup.apply(FIELDS);
        if (declared == null || declared.toString().isBlank()) {
            declared = lookup.apply(FIELDS_REST);
        }
        if (declared instanceof Collection<?> c) {
            List<String> out = new ArrayList<>();
            c.forEach(x -> out.add(String.valueOf(x).trim()));
            return out;
        }
        if (declared != null && !declared.toString().isBlank()) {
            return new ArrayList<>(Arrays.stream(declared.toString().split(",")).map(String::trim)
                    .filter(x -> !x.isEmpty()).toList());
        }
        TreeSet<String> all = new TreeSet<>();
        if (names != null) {
            names.stream().filter(k -> !k.startsWith("sangam")).forEach(all::add);
        }
        return new ArrayList<>(all);
    }

    public static Map<String, Object> payload(Function<String, Object> lookup, Collection<String> names) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String f : fields(lookup, names)) {
            m.put(f, canonical(lookup.apply(f)));
        }
        return m;
    }

    public static String hash(Function<String, Object> lookup, Collection<String> names) {
        return Hashes.hex(Hashes.sha256(CanonicalJson.write(payload(lookup, names))));
    }

    public static String hash(Map<String, ?> vars) {
        Map<String, ?> v = vars == null ? Map.of() : vars;
        return hash(v::get, v.keySet());
    }

    public static Object canonical(Object v) {
        if (v == null || v instanceof String || v instanceof Boolean || v instanceof Integer || v instanceof Long) {
            return v;
        }
        if (v instanceof Number) {
            return new BigDecimal(v.toString()).stripTrailingZeros().toPlainString();
        }
        if (v instanceof Date d) {
            return d.toInstant().toString();
        }
        if (v instanceof byte[] b) {
            return "sha256:" + Hashes.hex(Hashes.sha256(b));
        }
        return v.toString();
    }
}
