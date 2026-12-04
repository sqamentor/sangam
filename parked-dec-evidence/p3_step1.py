import io


def patch(p, old, new, count=1):
    s = io.open(p, encoding='utf-8', newline='').read()
    nl = '\r\n' if '\r\n' in s else '\n'
    old = old.replace('\n', nl)
    new = new.replace('\n', nl)
    assert s.count(old) == count, (p, old[:60], s.count(old))
    io.open(p, 'w', encoding='utf-8', newline='').write(s.replace(old, new))


I = 'sangam/sangam-integration/src/main/java/org/sangam/integration/packs/'
patch(I + 'ApiReadGateway.java', '''    Optional<String> readOnlyRefusal(ConnectorRequest request);
}
''', '''    Optional<String> readOnlyRefusal(ConnectorRequest request);

    /**
     * The outcome of an earlier effect, asked by an API read (register P-3, CodeQL alert 596; the data-object record
     * operation {@code GET}): the answer of {@code ConnectorGateway.lookup}, and the operation's row is never changed.
     * Where {@code ConnectorGateway.lookup} would mark an operation of a process instance {@code RETRY_REQUESTED}
     * (outcome UNKNOWN and the external system has no record of it), this answers UNKNOWN and leaves the row as it
     * is: the process's own lookup, or reconciliation, makes that change.
     */
    ConnectorResult lookupReadOnly(String tenantId, String connector, String operationId);
}
''')
patch(I + 'IntegrationConnectorGateway.java', '''    // ------------------------------------------------------------------ lookup

    @Override
    public ConnectorResult lookup(String tenantId, String connector, String operationId) {
''', '''    // ------------------------------------------------------------------ lookup

    /** {@link ApiReadGateway}: contract only in this commit (register P-3, step 1); it still answers as lookup. */
    @Override
    public ConnectorResult lookupReadOnly(String tenantId, String connector, String operationId) {
        return lookup(tenantId, connector, operationId);
    }

    @Override
    public ConnectorResult lookup(String tenantId, String connector, String operationId) {
''')

T = 'sangam/sangam-server/src/test/java/org/sangam/server/bridge/RestBackedRecordsGatewayTest.java'
patch(T, '''        @Override
        public java.util.Optional<String> readOnlyRefusal(ConnectorRequest request) {
            throw new AssertionError("not used");
        }
    };
''', '''        @Override
        public java.util.Optional<String> readOnlyRefusal(ConnectorRequest request) {
            throw new AssertionError("not used");
        }

        @Override
        public ConnectorResult lookupReadOnly(String tenantId, String connector, String operationId) {
            readLookups.add(tenantId + " " + connector + " " + operationId);
            return answer;
        }
    };
''')
patch(T, '''    ConnectorResult answer;
''', '''    /** Outcome lookups made through the API-read entry (register P-3). */
    final List<String> readLookups = new java.util.ArrayList<>();
    ConnectorResult answer;
''')
patch(T, '''        RestBackedRecords.Outcome o = seam.lookup("t1", "erp.vendors", "op-1");
        assertEquals(List.of("t1 erp.vendors op-1"), lookups);
''', '''        RestBackedRecords.Outcome o = seam.lookup("t1", "erp.vendors", "op-1");
        // register P-3: the outcome GET is an API read; ConnectorGateway.lookup may settle RETRY_REQUESTED and is not used
        assertEquals(List.of("t1 erp.vendors op-1"), readLookups);
        assertEquals(List.of(), lookups, "the outcome of a data-object create is never read through ConnectorGateway.lookup");
''')
print('ok')
