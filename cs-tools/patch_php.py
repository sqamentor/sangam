import io, sys
p = sys.argv[1]
s = io.open(p, encoding="utf-8", newline="").read()
nl = "\r\n" if "\r\n" in s else "\n"
s = s.replace("\r\n", "\n")
def rep(old, new, count=1):
    global s
    assert s.count(old) == count, (old, s.count(old))
    s = s.replace(old, new)

rep('''def pq(s: str) -> str:''', '''PHP_VARIABLE = re.compile(r"[A-Za-z_][A-Za-z0-9_]*\\Z")


def prop_names(m: Model) -> dict[str, str]:
    """PHP property name of every wire name of a model. A wire name that is a PHP variable name is the property name
    (unchanged surface). Any other ("$ref", the SCIM extension URN "urn:...:User") cannot follow a "$" in PHP source:
    it gets the camel-case identifier the Java surface uses (ref, urnSangamParamsScimSchemasExtension20User); the wire
    name stays the JSON key in fromArray and jsonSerialize. "this" is refused by PHP as a promoted parameter."""
    def plain(w: str) -> bool:
        return bool(PHP_VARIABLE.match(w)) and w != "this"
    taken = {p.wire for p in m.props if plain(p.wire)}
    if m.extras is not None:
        taken.add("additionalProperties")
    names: dict[str, str] = {}
    for p in m.props:
        if plain(p.wire):
            names[p.wire] = p.wire
            continue
        i = camel(p.wire)
        if not plain(i):
            i += "Value"
        while i in taken:
            i += "_"
        taken.add(i)
        names[p.wire] = i
    return names


def pq(s: str) -> str:''')
rep('''    out.append(" *")
    for p in m.props:
        d = pdoc(p.description.replace("\\n", " ")) + (f" One of: {', '.join(p.type.enum)}." if p.type.enum else "")
        out.append(f" * @property-read {phpdoc(p.type)}|null ${p.wire}{' (required)' if p.required else ''}"
                   + (f" {d}" if d.strip() else ""))''', '''    out.append(" *")
    names = prop_names(m)
    for p in m.props:
        d = pdoc(p.description.replace("\\n", " ")) + (f" One of: {', '.join(p.type.enum)}." if p.type.enum else "")
        w = "" if names[p.wire] == p.wire else pdoc(f" (wire name {p.wire})")
        out.append(f" * @property-read {phpdoc(p.type)}|null ${names[p.wire]}{w}{' (required)' if p.required else ''}"
                   + (f" {d}" if d.strip() else ""))''')
rep('''        out.append(f"     * @param {phpdoc(p.type)}|null ${p.wire}")''', '''        out.append(f"     * @param {phpdoc(p.type)}|null ${names[p.wire]}")''')
rep('''        out.append(f"        public readonly {native(p.type)} ${p.wire} = null,")''', '''        out.append(f"        public readonly {native(p.type)} ${names[p.wire]} = null,")''')
rep('''        out.append(f"        if ($this->{p.wire} !== null) {{")
        out.append(f"            $out[{pq(p.wire)}] = $this->{p.wire};")''', '''        out.append(f"        if ($this->{names[p.wire]} !== null) {{")
        out.append(f"            $out[{pq(p.wire)}] = $this->{names[p.wire]};")''')
rep('''(fromArray / jsonSerialize, wire
names as property names)''', '''(fromArray / jsonSerialize, wire
names as property names; a wire name that is no PHP variable name gets a camel-case one, see prop_names)''')
io.open(p, "w", encoding="utf-8", newline="").write(s.replace("\n", nl))
