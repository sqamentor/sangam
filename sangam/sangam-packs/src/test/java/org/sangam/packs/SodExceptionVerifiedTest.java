// SPDX-License-Identifier: Apache-2.0
package org.sangam.packs;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.operaton.bpm.engine.ProcessEngine;
import org.operaton.bpm.engine.impl.cfg.StandaloneInMemProcessEngineConfiguration;
import org.sangam.packs.port.PackRuntime;
import org.sangam.packs.spi.PackDeployer;
import org.sangam.packs.spi.PackRegistry;

/**
 * A segregation-of-duties exception is honoured only when the server holds it: a value the actor writes into the
 * {@code sodExceptionId} variable (a form field) is not an exception by itself. Without an installed lookup every
 * named exception is refused (fail closed), so a conflicting actor is still blocked with {@code 422 SOD_VIOLATION}.
 */
class SodExceptionVerifiedTest {

    static ProcessEngine engine;
    static PackDriver driver;

    @BeforeAll
    static void setUp() {
        PackRuntime.reset();
        StandaloneInMemProcessEngineConfiguration cfg = new StandaloneInMemProcessEngineConfiguration();
        cfg.setJdbcUrl("jdbc:h2:mem:sangam-sodex;DB_CLOSE_DELAY=-1");
        cfg.setDatabaseSchemaUpdate("create-drop");
        cfg.setJobExecutorActivate(false);
        cfg.setHistory("full");
        PackTestEngines.configure(cfg);
        engine = cfg.buildProcessEngine();
        new PackDeployer(engine, PackRegistry.discover()).deployAll(PackTestTenant.ID);
        driver = new PackDriver(engine);
        P3DuplicateSeatTest.engine = engine;
        P3DuplicateSeatTest.driver = driver;
    }

    @AfterAll
    static void tearDown() {
        engine.close();
        engine = null;
        driver = null;
        P3DuplicateSeatTest.engine = null;
        P3DuplicateSeatTest.driver = null;
        PackRuntime.reset();
    }

    @Test
    void aSelfTypedExceptionIdDoesNotLiftTheConflict() {
        P3DuplicateSeatTest.registerFirst("VAULT-SODEX-1");
        String bk = P3DuplicateSeatTest.start("VAULT-SODEX-1");
        FormAnswers form = new FormAnswers(engine);
        RuntimeException e = assertThrows(RuntimeException.class, () -> driver.run(bk, t -> {
            String key = t.getTaskDefinitionKey();
            if (key.equals("p3_duplicate")) {
                return form.answer(t);
            }
            if (key.equals("sc_scrutiny")) {
                Map<String, Object> vars = new HashMap<>(form.answer(t).vars());
                vars.put("sodExceptionId", "NOT-GRANTED-BY-ANYONE");
                return new PackDriver.Answer("p3.docverifier-a2", "DOCVERIFIER-A2", vars);
            }
            return null;
        }, 80), "a conflicting actor with a self-typed exception id must still be refused");
        StringBuilder messages = new StringBuilder();
        for (Throwable c = e; c != null; c = c.getCause()) {
            messages.append(c.getMessage()).append(" | ");
        }
        assertTrue(messages.toString().contains("422 SOD_VIOLATION"), messages.toString());
    }

    /** Runs the duplicate-seat holder at scrutiny with exception {@code id}; null when the completion passed. */
    static RuntimeException actWithException(String beneficiary, String id) {
        P3DuplicateSeatTest.registerFirst(beneficiary);
        String bk = P3DuplicateSeatTest.start(beneficiary);
        FormAnswers form = new FormAnswers(engine);
        java.util.List<String> done = new java.util.ArrayList<>();
        try {
            driver.run(bk, t -> {
                String key = t.getTaskDefinitionKey();
                if (key.equals("p3_duplicate")) {
                    return form.answer(t);
                }
                if (key.equals("sc_scrutiny") && !done.contains(key)) {
                    done.add(key);
                    Map<String, Object> vars = new HashMap<>(form.answer(t).vars());
                    vars.put("sodExceptionId", id);
                    return new PackDriver.Answer("p3.docverifier-a2", "DOCVERIFIER-A2", vars);
                }
                return null;
            }, 80);
            return null;
        } catch (RuntimeException e) {
            return e;
        }
    }

    @Test
    void anExceptionTheServerHoldsForThisPersonAndStepLiftsTheConflictOnce() {
        java.util.List<org.sangam.packs.port.SodExceptions.Claim> claims = new java.util.ArrayList<>();
        org.sangam.packs.port.SodExceptions.install(c -> {
            claims.add(c);
            return "EX-OK".equals(c.exceptionId()) && "p3.docverifier-a2".equals(c.person())
                    && "sc_scrutiny".equals(c.taskKey()) && c.processInstanceId() != null && c.tenant() != null;
        });
        try {
            RuntimeException e = actWithException("VAULT-SODEX-2", "EX-OK");
            assertTrue(e == null || !String.valueOf(chain(e)).contains("SOD_VIOLATION"), String.valueOf(chain(e)));
            assertTrue(claims.stream().anyMatch(c -> "EX-OK".equals(c.exceptionId())), "the lookup was asked: " + claims);
            RuntimeException wrong = actWithException("VAULT-SODEX-3", "EX-SOMEONE-ELSES");
            assertTrue(wrong != null && chain(wrong).contains("422 SOD_VIOLATION"), String.valueOf(chain(wrong)));
        } finally {
            org.sangam.packs.port.SodExceptions.reset();
        }
    }

    static String chain(Throwable e) {
        StringBuilder m = new StringBuilder();
        for (Throwable c = e; c != null; c = c.getCause()) {
            m.append(c.getMessage()).append(" | ");
        }
        return m.toString();
    }
}
