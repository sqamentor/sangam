// SPDX-License-Identifier: Apache-2.0
package org.sangam.rest.adapter.operaton;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.ProcessEngineConfiguration;
import org.operaton.bpm.engine.TaskService;
import org.operaton.bpm.engine.impl.cfg.StandaloneInMemProcessEngineConfiguration;
import org.operaton.bpm.engine.task.Task;
import org.operaton.bpm.engine.task.TaskQuery;
import org.sangam.rest.port.RequestContext;

/**
 * SD-649: SeatTaskListener offers a task to candidate group {@code seat:<seatId>}; the inbox must show it to the seat
 * holder (own seat or acted-for seat) and to nobody else. Bare-id candidate groups keep working.
 */
class TaskSectionsSeatPrefixTest {

    private static ProcessEngine engine;

    @BeforeAll
    static void start() {
        StandaloneInMemProcessEngineConfiguration cfg = new StandaloneInMemProcessEngineConfiguration();
        cfg.setJdbcUrl("jdbc:h2:mem:sd649-seat-prefix;DB_CLOSE_DELAY=-1");
        cfg.setDatabaseSchemaUpdate(ProcessEngineConfiguration.DB_SCHEMA_UPDATE_CREATE_DROP);
        cfg.setJobExecutorActivate(false);
        cfg.setHistory(ProcessEngineConfiguration.HISTORY_NONE);
        engine = cfg.buildProcessEngine();
        TaskService ts = engine.getTaskService();
        task(ts, "prefixed-to", "seat:TR-JPS-01.TO");
        task(ts, "bare-to", "TR-JPS-01.TO");
        task(ts, "prefixed-other", "seat:TR-JOD-01.TO");
        task(ts, "prefixed-acting", "seat:TR-JPS-01.ACC");
    }

    @AfterAll
    static void stop() {
        engine.close();
        engine = null;
    }

    private static void task(TaskService ts, String id, String group) {
        Task t = ts.newTask(id);
        t.setName(id);
        t.setTenantId("t1");
        ts.saveTask(t);
        ts.addCandidateGroup(id, group);
    }

    private static RequestContext ctx(String seat, String actingFor) {
        return new RequestContext("t1", "u1", Set.of("sangam-user"), seat, actingFor, null, null, null, "OIDC");
    }

    private static Set<String> ids(TaskQuery q) {
        return q.list().stream().map(Task::getId).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> section(RequestContext c, String section, List<String> acting) {
        TaskQuery q = engine.getTaskService().createTaskQuery().tenantIdIn("t1");
        assertTrue(TaskSections.apply(c, q, section, () -> acting));
        return ids(q);
    }

    @Test
    void holderSeesPrefixedAndBareTasksOfOwnSeatOnly() {
        RequestContext c = ctx("TR-JPS-01.TO", null);
        assertEquals(Set.of("bare-to", "prefixed-to"), section(c, "MY_SEAT", List.of()));
        assertEquals(Set.of("bare-to", "prefixed-to"), section(c, "ALL", List.of()));
    }

    @Test
    void nonHolderSeesNone() {
        RequestContext c = ctx("TR-JPS-01.CASHIER", null);
        assertEquals(Set.of(), section(c, "MY_SEAT", List.of()));
        assertEquals(Set.of(), section(c, "ALL", List.of()));
        assertEquals(Set.of(), section(ctx(null, null), "ALL", List.of()));
    }

    @Test
    void actingForSeatTasksAreShownOnlyForTheActedSeat() {
        assertEquals(Set.of("prefixed-acting"), section(ctx("TR-JPS-01.TO", null), "ACTING_FOR",
                List.of("TR-JPS-01.ACC")));
        assertEquals(Set.of("prefixed-acting"), section(ctx("TR-JPS-01.TO", "TR-JPS-01.ACC"), "MY_SEAT", List.of()));
    }

    @Test
    void seatGroupsExpandOnlyTheGivenSeats() {
        assertEquals(List.of("A", "seat:A"), TaskSections.seatGroups(List.of("A")));
        assertEquals(List.of("seat:A", "seat:A"), TaskSections.seatGroups(List.of("seat:A")));
        assertEquals(List.of(), TaskSections.seatGroups(java.util.Arrays.asList(null, " ")));
    }
}
