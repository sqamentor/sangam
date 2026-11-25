// SPDX-License-Identifier: Apache-2.0
package org.sangam.server.bridge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.sangam.core.layer.Transactions;
import org.sangam.core.security.SangamSecurityException;
import org.sangam.persistence.SangamSchema;
import org.sangam.rest.port.ApiProblem;
import org.sangam.rest.port.KekRewrapPort;
import org.sangam.rest.port.RequestContext;
import org.sangam.rest.adapter.memory.GroupPermissionAdapter;
import org.sangam.rest.support.Permissions;
import org.sangam.rest.web.KekRewrapController;
import org.sangam.security.audit.SecurityAuditService;
import org.sangam.security.crypto.AesGcmFieldEncryptor;
import org.sangam.security.crypto.JdbcTenantKeyStore;
import org.sangam.security.crypto.KekRewrapService;
import org.sangam.security.crypto.MasterKeyProvider;
import org.sangam.security.dialect.SecurityDialect;
import org.springframework.beans.factory.support.StaticListableBeanFactory;

/**
 * SD-600: {@code /api/v1/admin/kek-rewraps} on the generated H2 changelog (0053-01 SEC_KEK_REWRAP): platform-only,
 * four-eyes, the re-wrap and the retirement check end to end, and 501 without the tenant-key encryptor.
 */
class KekRewrapApiH2Test {

    static final String K1 = key(), K2 = key();

    static String key() {
        byte[] b = new byte[32];
        new SecureRandom().nextBytes(b);
        return Base64.getEncoder().encodeToString(b);
    }

    private final SecurityPermissionBridge permissions = new SecurityPermissionBridge(null, null, new GroupPermissionAdapter());
    private Transactions tx;

    static RequestContext ctx(String principal, String... groups) {
        return new RequestContext("platform", principal, Set.of(groups), null, null, null, null, null, "OIDC");
    }

    static final RequestContext ALICE = ctx("alice", Permissions.GROUP_PLATFORM, Permissions.GROUP_ADMIN);
    static final RequestContext BOB = ctx("bob", Permissions.GROUP_PLATFORM, Permissions.GROUP_ADMIN);

    @BeforeEach
    void schema() {
        JdbcDataSource h2 = new JdbcDataSource();
        h2.setURL("jdbc:h2:mem:kr" + UUID.randomUUID().toString().replace("-", "") + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1");
        SangamSchema.apply(h2);
        tx = Transactions.of(h2);
    }

    JdbcTenantKeyStore store(String current, Map<String, String> keys) {
        return new JdbcTenantKeyStore(tx, SecurityDialect.H2, MasterKeyProvider.ofBase64(current, keys), Duration.ZERO);
    }

    KekRewrapController controller(KekRewrapPort port) {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        if (port != null) {
            beans.addBean("kek", port);
        }
        return new KekRewrapController(beans.getBeanProvider(KekRewrapPort.class), permissions);
    }

    @Test
    void onlyThePlatformAdministratorHoldsIt() {
        String p = Permissions.KEK_ADMIN;
        assertTrue(permissions.has(ALICE, p));
        for (RequestContext refused : new RequestContext[] {ctx("x", Permissions.GROUP_ADMIN),
                ctx("x", Permissions.GROUP_TENANT_ADMIN), ctx("x", Permissions.GROUP_PLATFORM, Permissions.GROUP_OPERATOR),
                ctx("x", Permissions.GROUP_PLATFORM, Permissions.GROUP_SYSTEM, Permissions.GROUP_ADMIN)}) {
            assertFalse(permissions.has(refused, p), refused.groups().toString());
        }
        assertFalse(SecurityPermissionBridge.MAP.containsKey(p), "never a tenant-scoped grant");
        Permissions.DEFAULT_GROUP_PERMISSIONS.forEach((group, perms) -> assertFalse(perms.contains(p), group));
        assertTrue(permissions.mayReplay(ALICE, "kek.rewrap.decide", "r-1"));
        assertFalse(permissions.mayReplay(ctx("x", Permissions.GROUP_TENANT_ADMIN), "kek.rewrap.decide", "r-1"));
    }

    @Test
    void requestApproveByASecondAdministratorThenRetireTheOldKek() {
        AesGcmFieldEncryptor old = new AesGcmFieldEncryptor(store("k1", Map.of("k1", K1)));
        String a = old.encrypt("t-a", "doc:1", "alpha");
        String b = old.encrypt("t-b", "doc:2", "beta");
        JdbcTenantKeyStore store = store("k2", Map.of("k1", K1, "k2", K2));
        KekRewrapController api = controller(new KekRewrapBridge(new KekRewrapService(tx, SecurityDialect.H2, store,
                new SecurityAuditService(SecurityDialect.H2))));

        ApiProblem denied = assertThrows(ApiProblem.class,
                () -> api.request(ctx("t", Permissions.GROUP_TENANT_ADMIN), new KekRewrapController.RewrapRequest("x")));
        assertEquals(403, denied.status());

        KekRewrapPort.Rewrap r = api.request(ALICE, new KekRewrapController.RewrapRequest("rotation")).getBody();
        assertEquals("PENDING", r.status());
        assertThrows(SangamSecurityException.SodViolation.class,
                () -> api.decide(ALICE, r.id(), new KekRewrapController.DecisionRequest("APPROVE", null)));
        assertFalse(api.retirement(ALICE, "k1").retirable());

        KekRewrapPort.Rewrap done = api.decide(BOB, r.id(), new KekRewrapController.DecisionRequest("APPROVE", "ok"));
        assertEquals("COMPLETED", done.status());
        assertEquals(2, done.keysRewrapped());
        assertEquals(2, done.keysVerified());
        assertEquals(done, api.get(BOB, r.id()));
        assertTrue(api.retirement(ALICE, "k1").retirable());

        AesGcmFieldEncryptor after = new AesGcmFieldEncryptor(store("k2", Map.of("k2", K2)));
        assertEquals("alpha", after.decrypt("t-a", "doc:1", a));
        assertEquals("beta", after.decrypt("t-b", "doc:2", b));

        assertEquals(400, assertThrows(ApiProblem.class, () -> api.retirement(ALICE, "k1/../x")).status());
        assertEquals(400, assertThrows(ApiProblem.class,
                () -> api.decide(BOB, r.id(), new KekRewrapController.DecisionRequest("MAYBE", null))).status());
    }

    @Test
    void withoutTheTenantKeyEncryptorTheRoutesAnswer501AfterThePermission() {
        KekRewrapController api = controller(null);
        assertEquals(501, assertThrows(ApiProblem.class,
                () -> api.request(ALICE, new KekRewrapController.RewrapRequest("x"))).status());
        assertEquals(403, assertThrows(ApiProblem.class,
                () -> api.request(ctx("t", Permissions.GROUP_TENANT_ADMIN), new KekRewrapController.RewrapRequest("x")))
                .status());
    }
}
