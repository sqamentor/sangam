// SPDX-License-Identifier: Apache-2.0
package org.sangam.config.api;

import org.sangam.core.integration.ConnectorDescriptor;
import org.sangam.core.integration.ConnectorProfile;
import org.sangam.core.integration.ConnectorRequest;
import org.sangam.core.integration.ConnectorResult;
import org.sangam.core.integration.SangamConnector;
import org.sangam.core.layer.CapabilityClass;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Connector for the pack connector id {@code registry.party}: operations {@code payee.resolve} (query) and
 * {@code payee.register} (submit). Inputs: {@code partyId}, {@code payee} (name), {@code payeeAccount}, {@code ifsc}
 * (or any bank routing code), {@code payeeKind} (PERSON / ORGANISATION). Outputs (packs prefix them): {@code partyId},
 * {@code partyStatus}, {@code verified}, {@code multiple}, {@code matchCount}. A payee the registry does not hold is
 * refused: business failure {@value #NOT_REGISTERED} with a message (fail-closed).
 */
public final class PayeeConnector implements SangamConnector {

    /** The refusal of a payee the party registry does not hold (fail-closed, register E-26 Follow-up 2). */
    public static final String NOT_REGISTERED = "PAYEE_NOT_REGISTERED";

    /**
     * Profile settings (SD-611; generic, data only). With {@value #EXTERNAL_ENABLED} true for the tenant, the party was
     * registered and validated by an external system of record before the case, and the case carries its id:
     * {@code payee.resolve} then answers from the case data only, never from the party registry, and stores nothing.
     * The id input is {@value #EXTERNAL_ID_INPUT} (default {@code partyId}); {@value #EXTERNAL_MULTIPLE_INPUT}
     * optionally names a boolean input for "several beneficiaries" (default false). A missing or blank id is refused
     * (fail-closed); {@code payee.register} is refused (the external system registers parties). Setting off or absent:
     * the party registry path, unchanged.
     */
    public static final String EXTERNAL_ENABLED = "party.externalValidation.enabled";
    public static final String EXTERNAL_ID_INPUT = "party.externalValidation.idInput";
    public static final String EXTERNAL_MULTIPLE_INPUT = "party.externalValidation.multipleInput";
    /** The refusal of {@code payee.register} while parties are kept by the external system. */
    public static final String EXTERNAL_ONLY = "PAYEE_EXTERNALLY_MANAGED";
    /** The tenant's payee settings cannot be read, are invalid, or name a bank field as the id input. */
    public static final String SETTINGS_ERROR = "PAYEE_SETTINGS_ERROR";
    /** Fixed text: never the underlying exception's message. */
    static final String SETTINGS_ERROR_MESSAGE = "the tenant's payee validation settings cannot be used;"
            + " check the profile setting " + EXTERNAL_ID_INPUT + " and the profile's findings";

    /** Whether an input name is a bank-type field (an account, a routing code or anything bank*), never a party id. */
    static boolean bankField(String name) {
        String n = name.toLowerCase(java.util.Locale.ROOT);
        return n.contains("account") || n.contains("ifsc") || n.startsWith("bank");
    }

    /** The party status answered for an externally validated id. */
    public static final String EXTERNAL_STATUS = "EXTERNALLY_VALIDATED";

    /** The tenant's settings, read by path; null when the tenant has none. */
    @FunctionalInterface
    public interface Settings {
        Object get(String tenantId, String path);
    }

    private final PayeeDirectory directory;
    private final Settings settings;

    public PayeeConnector(PayeeDirectory directory) {
        this(directory, null);
    }

    public PayeeConnector(PayeeDirectory directory, Settings settings) {
        this.directory = directory;
        this.settings = settings;
    }

    @Override
    public ConnectorDescriptor descriptor() {
        return new ConnectorDescriptor("registry.party", "in-process", CapabilityClass.A_IDEMPOTENT_WITH_LOOKUP,
                List.of("payee.resolve", "payee.register"), ConnectorProfile.LIVE);
    }

    @Override
    public ConnectorResult invoke(ConnectorRequest r) {
        try {
            if (external(r.tenantId())) {
                return externallyValidated(r);
            }
        } catch (RuntimeException e) {
            // the tenant's settings cannot be read: no answer at all, never a guess either way (fail-closed)
            return ConnectorResult.BusinessFailure.of(SETTINGS_ERROR, SETTINGS_ERROR_MESSAGE);
        }
        try {
            PayeeDirectory.Resolution res = "payee.register".equals(r.operation())
                    ? directory.register(r.tenantId(), r.input(), r.operationId().toString(), r.str("actor"))
                    : directory.resolve(r.tenantId(), r.input());
            if (res.partyId() == null) {
                // fail-closed (register E-26, Follow-up 2 (vi), EV-M-0964): a payee the registry does not hold is
                // refused with its own reason, never passed on as a completed answer; the bill's payee check then
                // reads FAILED and the bill is rejected, the refusal audited with this code (ConnectorCallDelegate)
                return ConnectorResult.BusinessFailure.of(NOT_REGISTERED, "the party registry holds no party for this"
                        + " payee" + (r.input().get("payeeAccount") == null ? " (no account given)" : " by its account")
                        + "; register the payee, then check again");
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("partyId", res.partyId());
            // the party's status, never "status": the call step writes <prefix>Status as the call's own outcome and the
            // bill packs' payee check reads payeeStatus == 'COMPLETED' (ACTIVE there rejected every resolved payee)
            out.put("partyStatus", res.status());
            out.put("verified", res.verified());
            out.put("multiple", res.multipleBeneficiaries());
            out.put("matchCount", res.matches().size());
            return ConnectorResult.Success.of(out, res.partyId());
        } catch (RuntimeException e) {
            return ConnectorResult.BusinessFailure.of("PAYEE_DIRECTORY_ERROR", e.getMessage());
        }
    }

    /** Only the literal boolean true (or text "true") turns the setting on; anything else keeps the registry path. */
    private boolean external(String tenant) {
        if (settings == null) {
            return false;
        }
        Object v = settings.get(tenant, EXTERNAL_ENABLED);
        return Boolean.TRUE.equals(v) || "true".equals(v); // only the literal true; "TRUE", " true " stay off
    }

    private String setting(String tenant, String path, String def) {
        Object v = settings.get(tenant, path);
        return v == null || v.toString().isBlank() ? def : v.toString().trim();
    }

    private ConnectorResult externallyValidated(ConnectorRequest r) {
        if (!"payee.resolve".equals(r.operation())) {
            return ConnectorResult.BusinessFailure.of(EXTERNAL_ONLY, "parties of this tenant are registered and"
                    + " validated by the external system of record, not here");
        }
        String idInput = setting(r.tenantId(), EXTERNAL_ID_INPUT, "partyId");
        if (bankField(idInput)) {
            // the id input must name a party id, never a bank field: refused, nothing read (fail-closed)
            return ConnectorResult.BusinessFailure.of(SETTINGS_ERROR, SETTINGS_ERROR_MESSAGE);
        }
        Object id = r.input().get(idInput);
        if (id == null || id.toString().isBlank()) {
            return ConnectorResult.BusinessFailure.of(NOT_REGISTERED, "the case carries no " + idInput
                    + " of a validated party; pick the payee validated in the system of record, then check again");
        }
        String multipleInput = setting(r.tenantId(), EXTERNAL_MULTIPLE_INPUT, null);
        Object multiple = multipleInput == null ? null : r.input().get(multipleInput);
        String partyId = id.toString().trim();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("partyId", partyId);
        out.put("partyStatus", EXTERNAL_STATUS);
        out.put("verified", true);
        out.put("multiple", Boolean.TRUE.equals(multiple) || "true".equalsIgnoreCase(String.valueOf(multiple).trim()));
        out.put("matchCount", 1);
        return ConnectorResult.Success.of(out, partyId);
    }
}
