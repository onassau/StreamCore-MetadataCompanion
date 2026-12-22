"""Produce offline CycloneDX component inventory and POM license review queue."""
import collections
import json
import os
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET
from urllib.parse import quote


def declarations(cache, group, name, version):
    poms = list((cache / group / name / version).glob("*/*.pom"))
    if len(poms) != 1 or poms[0].stat().st_size > 2_000_000:
        return []
    raw = poms[0].read_bytes()
    if b"<!DOCTYPE" in raw.upper() or b"\0" in raw:
        return []
    try:
        pom = ET.fromstring(raw)
    except ET.ParseError:
        return []
    names = {" ".join((node.text or "").split())
             for node in pom.findall("./{*}licenses/{*}license/{*}name")}
    return sorted(s for s in names if re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9 .(),+/&:-]{0,150}", s))


def inventory(lines, version, cache):
    components, rows = [], []
    for line in sorted(set(lines)):
        if not re.fullmatch(r"[A-Za-z0-9][\w.+-]*(:[A-Za-z0-9][\w.+-]*){2}", line, re.ASCII):
            raise ValueError("Invalid Maven coordinates")
        group, name, ver = line.split(":")
        ref = f"pkg:maven/{quote(group)}/{quote(name)}@{quote(ver)}"
        item = {"type": "library", "group": group, "name": name, "version": ver,
                "purl": ref, "bom-ref": ref}
        licenses = declarations(cache, group, name, ver)
        if licenses:
            item["licenses"] = [{"license": {"name": lic}} for lic in licenses]
        rows.append((line, " | ".join(licenses) or "REVIEW"))
        components.append(item)
    if not components:
        raise ValueError("Empty inventory")
    return {"bomFormat": "CycloneDX", "specVersion": "1.5", "version": 1,
            "metadata": {"component": {"type": "application", "name": "nl.streamcore.metadata.tmdb",
                                       "version": version}}, "components": components}, rows


if __name__ == "__main__":
    cache = Path(os.environ.get("GRADLE_USER_HOME") or Path.home() / ".gradle")
    bom, rows = inventory(Path("app/build/companion-runtime.txt").read_text().splitlines(),
                          sys.argv[1], cache / "caches/modules-2/files-2.1")
    out = Path("dist")
    out.mkdir(exist_ok=True)
    (out / "companion-runtime.cdx.json").write_text(json.dumps(bom, indent=2) + "\n")
    (out / "companion-licenses.tsv").write_text("Maven coordinate\tDeclared POM license\n" +
                                           "".join(f"{key}\t{lic}\n" for key, lic in rows))
    print("Companion release runtime components:", len(rows))
    for label, count in sorted(collections.Counter(lic for _, lic in rows).items()):
        print(f"POM declaration ({count}): {label}")
    for key, label in rows:
        if label == "REVIEW":
            print("Manual license review:", key)
