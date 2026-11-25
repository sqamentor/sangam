// SPDX-License-Identifier: Apache-2.0
package org.sangam.security.crypto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.Connection;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sangam.core.layer.Dialect;
import org.sangam.core.layer.Jdbc;
import org.sangam.core.layer.Schema;
import org.sangam.core.layer.Transactions;
import org.sangam.core.security.SangamSecurityException;
import org.sangam.core.security.SecurityIdentity;
import org.sangam.security.audit.SecurityAuditService;
import org.sangam.security.dialect.SecurityDialect;

/**
 * SD-600: the KEK re-wrap under maker-checker. Old data keys are wrapped under KEK {@code k1}; the server then runs with
 * {@code k2} active (and {@code k1} still configured). After the re-wrap every key is under {@code k2}, data written
 * before still decrypts with {@code k2} alone, and {@code k1} may be retired.
 */
class KekRewrapServiceH2Test {

    static final SecurityDialect D = SecurityDialect.H2;
    static final String K0 = b64(), K1 = b64(), K2 = b64(), K3 = b64();

    Transactions tx;

    static String b64() {
        byte[] b = new byte[32];
        new SecureRandom().nextBytes(b);
        return Base64.getEncoder().encodeToString(b);
    }

    static MasterKeyProvider kek(String current, String... idsAndKeys) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int i = 0; i < idsAndKeys.length; i += 2) {
            m.put(idsAndKeys[i], idsAndKeys[i + 1]);
        }
        return MasterKeyProvider.ofBase64(current, m);
    }

    static SecurityIdentity person(String id) {
        return new SecurityIdentity("platform", id, id, Set.of(), Set.of(), Set.of(), Set.of(), "OIDC", null, null,
                false, Map.of());
    }

    static final SecurityIdentity ALICE = person("alice"), BOB = person("bob");

    @BeforeEach
    void db() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:kek" + UUID.randomUUID() + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        try (Connection c = ds.getConnection()) {
            Schema.create(c, Dialect.POSTGRESQL);   // audit tables
        }
        tx = Transactions.of(ds);
        String h2 = Files.readString(Path.of("../sangam-persistence/src/main/resources/db/changelog/h2/sangam-0001-baseline.sql"),
                StandardCharsets.UTF_8).replace("\r\n", "\n");
        tx.inTransaction(c -> {
            for (String table : List.of("SEC_TENANT_KEY", "SEC_KEK_REWRAP")) {   // the product DDL itself
                Matcher m = Pattern.compile("(?s)\\nCREATE TABLE " + table + " \\(.*?\\n\\);").matcher(h2);
                assertTrue(m.find(), table);
                Jdbc.update(c, m.group().strip());
            }
            return null;
        });
    }

    JdbcTenantKeyStore store(MasterKeyProvider kek) {
        return new JdbcTenantKeyStore(tx, D, kek, Duration.ZERO);
    }

    KekRewrapService service(JdbcTenantKeyStore store) {
        return new KekRewrapService(tx, D, store, new SecurityAuditService(D));
    }

    /** Data of t1 (two key versions) and t2 written under k1; returns the envelopes. */
    Map<String, String> writeUnderK1() {
        AesGcmFieldEncryptor enc = new AesGcmFieldEncryptor(store(kek("k1", "k1", K1)));
        Map<String, String> env = new LinkedHashMap<>();
        env.put("t1:a", enc.encrypt("t1", "doc:a", "alpha"));
        enc.keys().rotate("t1");
        env.put("t1:b", enc.encrypt("t1", "doc:b", "beta"));
        env.put("t2:c", enc.encrypt("t2", "doc:c", "gamma"));
        return env;
    }

    List<String> auditTypes() {
        return tx.read(c -> Jdbc.query(c, "SELECT event_type FROM AUDIT_EVENT WHERE event_type LIKE 'KEK_REWRAP_%'"
                + " ORDER BY event_type", rs -> rs.getString(1)));
    }

    @Test
    void approvedRewrapMovesEveryKeyToTheActiveKekAndTheOldKekCanBeRetired() {
        Map<String, String> env = writeUnderK1();
        JdbcTenantKeyStore store = store(kek("k2", "k1", K1, "k2", K2));
        KekRewrapService s = service(store);
        assertFalse(s.retirement("k1").retirable());
        assertEquals(3, s.retirement("k1").keysUnder());

        KekRewrapService.Request r = s.request(ALICE, "KEK rotation drill");
        assertEquals("PENDING", r.status());
        assertEquals("k2", r.targetKekId());
        assertEquals(0, store.countUnder("k2"), "nothing changes before the second person approves");

        KekRewrapService.Request done = s.decide(BOB, r.id(), true, null);
        assertEquals("COMPLETED", done.status());
        assertEquals(2, done.tenantsDone());
        assertEquals(3, done.keysRewrapped());
        assertEquals(3, done.keysVerified());
        assertEquals("bob", done.decidedBy());
        assertEquals(3, store.countUnder("k2"));

        KekRewrapService.Retirement ret = s.retirement("k1");
        assertTrue(ret.retirable(), ret.reason());
        assertFalse(s.retirement("k2").retirable(), "the active KEK is never retired");

        // retired: only k2 configured, and everything written under k1 still decrypts
        AesGcmFieldEncryptor after = new AesGcmFieldEncryptor(store(kek("k2", "k2", K2)));
        assertEquals("alpha", after.decrypt("t1", "doc:a", env.get("t1:a")));
        assertEquals("beta", after.decrypt("t1", "doc:b", env.get("t1:b")));
        assertEquals("gamma", after.decrypt("t2", "doc:c", env.get("t2:c")));
        assertEquals(List.of("KEK_REWRAP_APPROVED", "KEK_REWRAP_COMPLETED", "KEK_REWRAP_REQUESTED"), auditTypes());
    }

    @Test
    void theRequesterAndSystemIdentitiesNeverDecide() {
        writeUnderK1();
        KekRewrapService s = service(store(kek("k2", "k1", K1, "k2", K2)));
        KekRewrapService.Request r = s.request(ALICE, "drill");
        assertThrows(SangamSecurityException.SodViolation.class, () -> s.decide(ALICE, r.id(), true, null));
        assertThrows(SangamSecurityException.SodViolation.class,
                () -> s.decide(SecurityIdentity.system("platform", "job"), r.id(), true, null));
        assertThrows(SangamSecurityException.SodViolation.class,
                () -> s.request(SecurityIdentity.system("platform", "job"), "drill"));
        assertEquals("PENDING", s.find(r.id()).orElseThrow().status());
        assertEquals(0, store(kek("k2", "k1", K1, "k2", K2)).countUnder("k2"));
    }

    @Test
    void oneOpenRequestAtATimeAndARejectionNeedsAReason() {
        KekRewrapService s = service(store(kek("k2", "k1", K1, "k2", K2)));
        KekRewrapService.Request r = s.request(ALICE, "drill");
        SangamSecurityException e = assertThrows(SangamSecurityException.class, () -> s.request(BOB, "again"));
        assertEquals("KEK_REWRAP_OPEN", e.code());
        assertEquals("VALIDATION_FAILED", assertThrows(SangamSecurityException.class,
                () -> s.decide(BOB, r.id(), false, " ")).code());
        assertEquals("REJECTED", s.decide(BOB, r.id(), false, "not now").status());
        assertEquals("KEK_REWRAP_NOT_PENDING", assertThrows(SangamSecurityException.class,
                () -> s.decide(BOB, r.id(), true, null)).code());
        assertEquals("PENDING", s.request(BOB, "now").status());
    }

    @Test
    void aFailedRunKeepsWhatItFinishedFailsClosedAndResumes() {
        writeUnderK1();
        // t3's key is under k0, which the server does not have: its tenant cannot be re-wrapped
        AesGcmFieldEncryptor k0 = new AesGcmFieldEncryptor(store(kek("k0", "k0", K0)));
        k0.encrypt("t3", "doc:x", "x");
        JdbcTenantKeyStore store = store(kek("k2", "k1", K1, "k2", K2));
        KekRewrapService s = service(store);
        KekRewrapService.Request r = s.request(ALICE, "drill");
        SangamSecurityException e = assertThrows(SangamSecurityException.class, () -> s.decide(BOB, r.id(), true, null));
        assertEquals("KEK_REWRAP_FAILED", e.code());
        KekRewrapService.Request failed = s.find(r.id()).orElseThrow();
        assertEquals("FAILED", failed.status());
        assertEquals(2, failed.tenantsDone(), "t1 and t2 are kept");
        assertEquals(3, failed.keysRewrapped());
        assertTrue(failed.lastError().contains("k0"), failed.lastError());
        assertEquals(1, store.countUnder("k0"), "t3 untouched");
        assertFalse(s.retirement("k1").retirable(), "not retirable while a key is outside the active KEK");
        assertFalse(s.retirement("k0").retirable());
        assertEquals("KEK_REWRAP_OPEN", assertThrows(SangamSecurityException.class, () -> s.request(BOB, "x")).code());

        // the custodian supplies k0 as well; the run resumes and skips the keys already done
        JdbcTenantKeyStore fixed = store(kek("k2", "k0", K0, "k1", K1, "k2", K2));
        KekRewrapService.Request done = service(fixed).resume(ALICE, r.id());
        assertEquals("COMPLETED", done.status());
        assertEquals(3, done.tenantsDone());
        assertEquals(4, done.keysRewrapped());
        assertEquals(4, done.keysVerified());
        assertTrue(service(fixed).retirement("k0").retirable());
        assertTrue(service(fixed).retirement("k1").retirable());
        assertTrue(auditTypes().contains("KEK_REWRAP_FAILED"));
    }

    @Test
    void aKeyThatDoesNotVerifyUnderTheTargetFailsTheRun() {
        writeUnderK1();
        JdbcTenantKeyStore store = store(kek("k2", "k1", K1, "k2", K2));
        // a row that claims k2 but was wrapped under another key: re-wrap skips it, verification must not
        tx.inTransaction(c -> Jdbc.update(c, "UPDATE SEC_TENANT_KEY SET kek_id='k2' WHERE tenant_id='t2'"));
        KekRewrapService s = service(store);
        KekRewrapService.Request r = s.request(ALICE, "drill");
        assertEquals("KEK_REWRAP_FAILED", assertThrows(SangamSecurityException.class,
                () -> s.decide(BOB, r.id(), true, null)).code());
        assertEquals("FAILED", s.find(r.id()).orElseThrow().status());
        assertFalse(s.retirement("k1").retirable());
    }

    @Test
    void aRequestForAnotherKekIsNeverRun() {
        writeUnderK1();
        KekRewrapService.Request r = service(store(kek("k2", "k1", K1, "k2", K2))).request(ALICE, "drill");
        JdbcTenantKeyStore k3 = store(kek("k3", "k1", K1, "k2", K2, "k3", K3));
        SangamSecurityException e = assertThrows(SangamSecurityException.class,
                () -> service(k3).decide(BOB, r.id(), true, null));
        assertEquals("KEK_CHANGED", e.code());
        assertEquals(0, k3.countUnder("k3"));
        assertEquals(0, k3.countUnder("k2"));
        KekRewrapService.Request after = service(k3).find(r.id()).orElseThrow();
        assertEquals("SUPERSEDED", after.status());
        assertTrue(after.lastError().startsWith("KEK_CHANGED"), after.lastError());
        assertEquals("PENDING", service(k3).request(BOB, "anew").status(), "a superseded request blocks nothing");
    }
}
