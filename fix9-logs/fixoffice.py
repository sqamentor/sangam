import re
src = r'D:\sgw\fix9-logs\office.bad'
dst = r'D:\sgw\wt-fix9\sangam\sangam-server\src\test\java\org\sangam\server\deploy\OfficeSeatFailClosedAgainstServerTest.java'
s = open(src, encoding='utf-8', newline='').read().replace('\r\n', '\n').replace('\r', '\n')
start = s.index('            String body = "--" + boundary + "')
end = s.index('            HttpRequest req = HttpRequest.newBuilder(URI.create(api + "/deployments')
new = ('            String crlf = "\\r\\n";\n'
       '            String body = "--" + boundary + crlf + "Content-Disposition: form-data; name=\\"files\\"; filename=\\"" + file + "\\"" + crlf\n'
       '                    + "Content-Type: application/xml" + crlf + crlf + content + crlf + "--" + boundary + "--" + crlf;\n')
s = s[:start] + new + s[end:]
open(dst, 'w', encoding='utf-8', newline='').write(s.replace('\n', '\r\n'))
