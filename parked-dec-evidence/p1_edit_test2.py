import sys
p = sys.argv[1] + '/sangam-server/src/test/java/org/sangam/server/config/ComplianceReportIsAPostH2Test.java'
s = open(p, encoding='utf-8', newline='').read()
nl = '\r\n' if '\r\n' in s else '\n'
s = s.replace('\r\n', '\n')
a = '''        r.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> AcceptanceIdp.get().jwksUri());
    }
'''
b = '''        r.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> AcceptanceIdp.get().jwksUri());
        // a report needs the tenant's jurisdiction (409 JURISDICTION_NOT_SET without one): the India pack, as the
        // compose file sets it; the log archive is kept out of the module directory
        r.add("sangam.compliance.jurisdictions", () -> "IN");
        r.add("sangam.compliance.organisation-name", () -> "Register P-1 test");
        r.add("sangam.compliance.log-archive.country", () -> "IN");
        r.add("sangam.compliance.log-archive.root", () -> ARCHIVE.toString());
    }

    static final Path ARCHIVE = archive();

    static Path archive() {
        try {
            return Files.createTempDirectory("p1-compliance-logs");
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
'''
assert s.count(a) == 1
s = s.replace(a, b)
a = '''import java.nio.charset.StandardCharsets;
'''
b = '''import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
'''
assert s.count(a) == 1
s = s.replace(a, b)
open(p, 'w', encoding='utf-8', newline='').write(s.replace('\n', nl))
print('ok')
