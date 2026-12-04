-- Register E-24. Read-only. PostgreSQL. NOT EXECUTED on any database by the SEAT-AUTHZ lane (no PostgreSQL at hand
-- locally; the demo host was not touched). Table and column names are from
-- sangam-persistence/src/main/resources/db/changelog/postgresql/sangam-0001-baseline.sql (AUDIT_EVENT, AUDIT_PAYLOAD,
-- SEC_POSTING, SEC_PERSON, SEC_LEAVE). The audit payload is JSON text; every event written through the REST layer
-- carries the caller as payload.actor = {principal_id, seat_id, acted_for_seat_id, ...} (RequestContext.actor(),
-- JdbcAuditAdapter.java:110, read back at :378-386).
--
-- Lists every audit event whose actor named a seat (X-Sangam-Seat) or an acted-for seat (X-Sangam-Acting-For-Seat)
-- for which that person had no posting in force at the time of the event. Before the fix the header was not checked,
-- so such rows are actions taken under a seat the actor did not hold.
--
-- Limits: (1) a regular holder on approved leave is not flagged (add the SEC_LEAVE condition below to flag those too);
-- (2) the rule "an additional-charge holder acts only while no regular holder is present" (PostingService.holdersAt)
-- is not applied; (3) payloads erased under a retention or erasure rule (erased_at) cannot be read;
-- (4) set the tenant in the first line of the WHERE clause.
SELECT e.occurred_at, e.event_type, e.chain_id, e.seq, e.event_id,
       a.person, a.seat, a.acted_for,
       p.payload::jsonb ->> 'task_id' AS task_id
FROM AUDIT_EVENT e
JOIN AUDIT_PAYLOAD p ON p.event_id = e.event_id AND p.erased_at IS NULL
CROSS JOIN LATERAL (
    SELECT p.payload::jsonb #>> '{actor,principal_id}'      AS person,
           p.payload::jsonb #>> '{actor,seat_id}'           AS seat,
           p.payload::jsonb #>> '{actor,acted_for_seat_id}' AS acted_for) a
WHERE e.tenant_id = 'GOI.FIN'
  AND (a.seat IS NOT NULL OR a.acted_for IS NOT NULL)
  AND EXISTS (
        SELECT 1
        FROM (VALUES (a.seat), (a.acted_for)) named(seat_id)
        WHERE named.seat_id IS NOT NULL
          AND NOT EXISTS (
                SELECT 1
                FROM SEC_POSTING g
                JOIN SEC_PERSON n ON n.tenant_id = g.tenant_id AND n.person_id = g.person_id
                WHERE g.tenant_id = e.tenant_id
                  AND g.seat_id = named.seat_id
                  AND (n.person_id = a.person OR n.external_subject = a.person)
                  AND g.revoked_at IS NULL
                  AND g.valid_from <= e.occurred_at
                  AND (g.valid_to IS NULL OR g.valid_to > e.occurred_at)
                  -- to also flag a holder who acted while on approved leave, add:
                  -- AND NOT EXISTS (SELECT 1 FROM SEC_LEAVE l WHERE l.tenant_id = g.tenant_id AND l.person_id = g.person_id
                  --                 AND l.status = 'APPROVED' AND l.valid_from <= e.occurred_at AND l.valid_to > e.occurred_at
                  --                 AND g.kind = 'REGULAR')
          ))
ORDER BY e.occurred_at;

-- The same through the REST API (read-only for the data; each audit read is itself recorded as AUDIT_VIEWED):
--   GET /api/v1/audit/events?type=TASK_COMPLETED&from=<ISO>&to=<ISO>&size=500   (permission to read the audit)
--     each entry: actor, seatId, actedForSeatId, occurredAt, taskId, payload
--     (asserted for the holder's completion in SeatHeaderAuthorizationAgainstServerTest.holderActs)
--   also the types TASK_CLAIMED, TASK_UNCLAIMED, TASK_RETURNED, TASK_DELEGATED, APPROVAL_RECORDED, ACTED_FOR
--   then, per (actor, seatId):  GET /api/v1/admin/assignments?personId=<actor>&seatId=<seat>&includeInactive=true
--     and compare validFrom / validTo / ended with occurredAt.
