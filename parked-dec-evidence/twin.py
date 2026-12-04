import io,sys
base='sangam/'
def patch(p, old, new):
    s=io.open(p,encoding='utf-8',newline='').read()
    nl='\r\n' if '\r\n' in s else '\n'
    old=old.replace('\n',nl); new=new.replace('\n',nl)
    assert s.count(old)==1,(p,s.count(old))
    io.open(p,'w',encoding='utf-8',newline='').write(s.replace(old,new))
patch(base+'sangam-flowable-ports/src/test/java/org/sangam/ports/batch/ProductBatchServiceSkipLockedFenceH2Test.java',
"""                return tx.inTransaction(c -> work.apply(racing(c, armed, raced)));
            }
""","""                return tx.inTransaction(c -> work.apply(racing(c, armed, raced)));
            }

            @Override
            public <T> T read(org.sangam.core.api.ReadWork<T> work) {
                return tx.read(c -> work.read(racing(c, armed, raced)));
            }
""")
patch(base+'sangam-flowable-ports/src/test/java/org/sangam/ports/sla/SlaServiceSkipLockedFenceH2Test.java',
"""                return tx.inTransaction(c -> work.apply(racing(c, races, fired)));
            }
""","""                return tx.inTransaction(c -> work.apply(racing(c, races, fired)));
            }

            @Override
            public <T> T read(org.sangam.core.api.ReadWork<T> work) {
                return tx.read(c -> work.read(racing(c, races, fired)));
            }
""")
for p in ('sangam-integration/src/test/java/org/sangam/integration/connector/gov/DltDeliveryStatusPollerSkipLockedFenceH2Test.java',
          'sangam-integration/src/test/java/org/sangam/integration/reconciliation/ReconciliationEngineSkipLockedFenceH2Test.java'):
    patch(base+p,
"""                } catch (SQLException e) {
                    throw new IllegalStateException(e);
                }
            }
        };
    }
""","""                } catch (SQLException e) {
                    throw new IllegalStateException(e);
                }
            }

            @Override
            public <T> T read(org.sangam.core.api.ReadWork<T> work) {
                try (Connection c = DriverManager.getConnection(url, "sa", "")) {
                    c.setAutoCommit(false);
                    try {
                        T r = work.read(raced == null ? c : racing(c, raced, peerSql));
                        c.commit();
                        return r;
                    } catch (RuntimeException e) {
                        c.rollback();
                        throw e;
                    }
                } catch (SQLException e) {
                    throw new IllegalStateException(e);
                }
            }
        };
    }
""")
print('ok')
