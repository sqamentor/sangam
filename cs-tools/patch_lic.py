import io, sys
def patch(p, edits):
    s = io.open(p, encoding="utf-8", newline="").read()
    nl = "\r\n" if "\r\n" in s else "\n"
    s = s.replace("\r\n", "\n")
    for old, new in edits:
        assert s.count(old) == 1, (p, old[:60], s.count(old))
        s = s.replace(old, new)
    io.open(p, "w", encoding="utf-8", newline="").write(s.replace("\n", nl))

root = sys.argv[1]
patch(root + "/check_licences.py", [
('''        self.pending = {e["purl"]: e for e in policy.get("pending_review", [])}
''', '''        self.pending = {e["purl"]: e for e in policy.get("pending_review", [])}
        # reviewed_licences: exact purl -> entry; the policy spells purls as an SBOM does (pkg:npm/%40scope/name@version)
        self.reviewed = {unquote(u): e for e in policy.get("reviewed_licences", []) for u in e["purls"]}
'''),
('''    @staticmethod
    def matches(purl, prefixes):
        return any(purl.startswith(x) for x in prefixes)
''', '''    @staticmethod
    def matches(purl, prefixes):
        """purl is compared unquoted, so a prefix written as in an SBOM (pkg:npm/%40bpmn-io/...) matches too."""
        purl = unquote(purl)
        return any(purl.startswith(unquote(x)) for x in prefixes)
'''),
('''        if alternatives is None:
            (self.errors if self.strict else self.warnings).append(f"NO LICENCE DATA {label}")
            return
        shown = expr or " AND ".join(ids)
''', '''        shown = expr or " AND ".join(ids)

        reviewed = self.reviewed.get(f"{base}@{ver}")
        if reviewed is not None:
            # The package metadata of this exact version names no licence (nothing, or a pointer such as
            # "SEE LICENSE IN LICENSE"); the licence was read from the package's own files and recorded. The entry
            # holds only while the metadata still says what the review saw; then the usual rules judge the recorded
            # licence (allowed, conditional for this component, forbidden ...).
            want = reviewed.get("declared")
            if (shown or None) != want:
                self.errors.append(f"REVIEWED LICENCE MISMATCH {label}: the metadata now declares {shown or 'nothing'}, "
                                   f"the review recorded {want or 'nothing'}; re-verify and update reviewed_licences")
                return
            alternatives = [[reviewed["licence"]]]
            self.notes.append(f"REVIEWED {label}: {reviewed['licence']}, metadata declares {want or 'nothing'} "
                              f"({reviewed['evidence']})")
            shown = reviewed["licence"]
        if alternatives is None:
            (self.errors if self.strict else self.warnings).append(f"NO LICENCE DATA {label}")
            return
'''),
])
patch(root + "/licence-policy.json", [
('''  "_comment_restricted":''', '''  "_comment_reviewed_licences": "Exact component versions whose package metadata names no licence: nothing at all, or a pointer to a file ('SEE LICENSE IN LICENSE'). 'licence' is the licence read from the package's own files and recorded for that version in decision-register.json (test_check_licences.py checks that the two agree); 'declared' is what the metadata said at the review (null = no licence member). The gate judges the component by 'licence' under the ordinary rules of this file, so an entry here accepts nothing by itself: LicenseRef-bpmn.io passes only through the LIC-8 conditional entry above, MIT because it is in 'allowed'. A different metadata value, or another version, fails (REVIEWED LICENCE MISMATCH, UNKNOWN LICENCE or NO LICENCE DATA) until the files are read again.",
  "reviewed_licences": [
    { "licence": "LicenseRef-bpmn.io", "declared": "SEE LICENSE IN LICENSE",
      "evidence": "LICENSE file of the package: the bpmn.io licence, MIT terms plus the watermark clause; LIC-8",
      "purls": [
        "pkg:npm/bpmn-js@17.11.1", "pkg:npm/dmn-js@16.8.2", "pkg:npm/dmn-js-shared@16.8.2", "pkg:npm/dmn-js-drd@16.8.2",
        "pkg:npm/dmn-js-decision-table@16.8.2", "pkg:npm/dmn-js-literal-expression@16.8.2",
        "pkg:npm/dmn-js-boxed-expression@16.8.2", "pkg:npm/%40bpmn-io/form-js-editor@1.12.0",
        "pkg:npm/%40bpmn-io/form-js-viewer@1.12.0"
      ] },
    { "licence": "MIT", "declared": null,
      "evidence": "package.json has no license member; component.json and Readme.md of the package say MIT",
      "purls": ["pkg:npm/component-props@1.1.1"] }
  ],
  "_comment_restricted":'''),
])
