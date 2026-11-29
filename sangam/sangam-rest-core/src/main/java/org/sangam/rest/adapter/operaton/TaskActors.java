// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.adapter.operaton;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** The actor list of a case ({@code sangamActors}), split out of {@link OperatonTaskAdapter} (M-098 size gate). */
final class TaskActors {

    private TaskActors() {
    }

    /** The existing actors (a collection, else none) with {@code actor} appended once. */
    static List<String> append(Object existing, String actor) {
        List<String> list = new ArrayList<>();
        if (existing instanceof Collection<?> c) {
            c.forEach(x -> list.add(String.valueOf(x)));
        }
        if (!list.contains(actor)) {
            list.add(actor);
        }
        return list;
    }
}
