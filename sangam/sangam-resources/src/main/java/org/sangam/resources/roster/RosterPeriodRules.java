// SPDX-License-Identifier: Apache-2.0
package org.sangam.resources.roster;

import java.time.LocalDate;

import org.sangam.resources.support.ResourcesException;

/**
 * Input rules for a new roster period, split out of {@link RosterService} (M-098 class-size ceiling). SD-645: a period
 * needs a unit, because the RES_ROSTER permission is checked on the new row's scope {@code unit:<unit>} inside the
 * command transaction (a grant on the unit scope or module-wide allows it; anything else rolls the insert back).
 */
final class RosterPeriodRules {

    private RosterPeriodRules() {
    }

    static void validate(String unitId, LocalDate firstDay, LocalDate lastDay) {
        if (unitId == null || unitId.isBlank()) {
            throw ResourcesException.invalid("UNIT_REQUIRED", "a roster period needs a unit");
        }
        if (lastDay.isBefore(firstDay)) {
            throw ResourcesException.invalid("INVALID_RANGE", "lastDay is before firstDay");
        }
    }
}
