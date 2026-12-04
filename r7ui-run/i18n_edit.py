"""Line-preserving edit of the UI catalogues: python i18n_edit.py <file> <section> remove:<key>... add:<key>=<text>...
Top-level keys of the section only (4-space indent); a new key goes before the first key that sorts after it."""
import json, re, sys

path, section = sys.argv[1], sys.argv[2]
raw = open(path, encoding="utf-8", newline="").read()
nl = "\r\n" if "\r\n" in raw else "\n"
lines = raw.split(nl)
start = next(i for i, l in enumerate(lines) if re.match(r'^  "%s": \{\s*$' % re.escape(section), l))
end = next(i for i in range(start + 1, len(lines)) if re.match(r"^  \}", lines[i]))
key_re = re.compile(r'^    "([^"]+)":')
for op in sys.argv[3:]:
    kind, rest = op.split(":", 1)
    if kind == "remove":
        idx = [i for i in range(start + 1, end) if key_re.match(lines[i]) and key_re.match(lines[i]).group(1) == rest]
        assert len(idx) == 1 and lines[idx[0]].rstrip().endswith(","), "remove " + rest
        del lines[idx[0]]
        end -= 1
    elif kind == "add":
        k, v = rest.split("=", 1)
        tops = [i for i in range(start + 1, end) if key_re.match(lines[i])]
        assert all(key_re.match(lines[i]).group(1) != k for i in tops), "exists " + k
        after = [i for i in tops if key_re.match(lines[i]).group(1) > k]
        assert after, "would be last: " + k
        lines.insert(after[0], '    "%s": %s,' % (k, json.dumps(v, ensure_ascii=False)))
        end += 1
out = nl.join(lines)
json.loads(out)
open(path, "w", encoding="utf-8", newline="").write(out)
print("ok", path, section)
