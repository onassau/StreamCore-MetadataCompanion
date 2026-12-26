#!/usr/bin/env python3
"""Looks for new films in the known film series and prepares a proposal for app/src/main/resources/film-series.txt.

The place in the story is only a suggestion (after the film that was released before it); a person decides.
Needs TMDB_TOKEN in the environment. The token is sent to api.themoviedb.org only and is never printed.
"""
import argparse, datetime, json, os, pathlib, re, sys, time, urllib.error, urllib.request

FILE = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/resources/film-series.txt"
HEAD = re.compile(r"^= *([a-z0-9-]+) *\| *(.*?) *\| *([0-9, ]*?) *\| *(.*)$")
FILM = re.compile(r"^([1-9][0-9]*) ([0-9]{4})(?: ([^|]*?))? *\| *(.*)$")


def parse(lines):
    """Series with the line numbers of their films, in the order of the story."""
    found = []
    for number, line in enumerate(lines):
        if head := HEAD.match(line):
            found.append({"key": head[1], "title": head[2], "collections": [c for c in re.split(r"[, ]+", head[3]) if c], "line": number, "films": []})
        elif film := FILM.match(line):
            found[-1]["films"].append({"id": int(film[1]), "year": int(film[2]), "line": number, "title": film[4]})
        elif line.strip() and not line.startswith("#"):
            raise ValueError(f"line {number + 1} is not understood")
    return found


def propose(text, collection, today):
    """New text and a list of (series, year, title, after). `collection` maps a number to its films."""
    lines = text.splitlines()
    known = {f["id"] for s in parse(lines) for f in s["films"]}
    inserts, notes = [], []
    for series in parse(lines):
        parts = {}
        for number in series["collections"]:
            films = collection(number)
            # The same check as in the app: a collection counts only when it holds a film of this series.
            if any(p["id"] in {f["id"] for f in series["films"]} for p in films):
                parts.update({p["id"]: p for p in films})
        for part in sorted(parts.values(), key=lambda p: p.get("release_date") or ""):
            date = part.get("release_date") or ""
            if part["id"] in known or not re.fullmatch(r"\d{4}-\d\d-\d\d", date) or date > today or part.get("adult"):
                continue
            year = int(date[:4])
            earlier = [f for f in series["films"] if f["year"] <= year]
            after = max(earlier, key=lambda f: f["year"]) if earlier else None
            title = " ".join(str(part.get("title", "")).replace("|", " ").split())[:120]
            inserts.append(((after["line"] + 1) if after else series["films"][0]["line"], f"{part['id']} {year} | {title}"))
            notes.append((series["title"], year, title, after["title"] if after else None))
            known.add(part["id"])
    for at, line in sorted(inserts, key=lambda x: x[0], reverse=True):
        lines.insert(at, line)
    if inserts:
        lines = [re.sub(r"^# version (\d+)$", lambda m: f"# version {int(m[1]) + 1}", l) for l in lines]
    return "\n".join(lines) + "\n", notes


def report(notes):
    if not notes:
        return "No new films in the known series.\n"
    rows = "\n".join(f"| {s} | {t} | {y} | {('after ' + a) if a else 'at the start'} |" for s, y, t, a in notes)
    return ("New films in known series. **The place in the timeline is a suggestion**: it follows the film that came out before it. "
            "Move a line in `film-series.txt` when the story takes place earlier, and add a year as label if it is known. "
            "Merging to `main` makes the list available to installed apps.\n\n"
            "| Series | Film | Year | Suggested place |\n| --- | --- | --- | --- |\n" + rows + "\n")


def reader(token):
    def read(number):
        request = urllib.request.Request(f"https://api.themoviedb.org/3/collection/{int(number)}", headers={"Authorization": "Bearer " + token, "Accept": "application/json"})
        for _ in range(4):
            try:
                with urllib.request.urlopen(request, timeout=20) as answer:
                    return json.load(answer).get("parts", [])
            except urllib.error.HTTPError as error:
                if error.code == 404:
                    return []
                if error.code != 429:
                    raise SystemExit(f"The service answered {error.code}")
                time.sleep(min(int(error.headers.get("Retry-After") or 5), 60))
        raise SystemExit("The service stays busy")
    return read


def self_test():
    text = "# version 4\n# format 1\n\n= a | Saga | 10,11 | Note\n3 1999 1940 | Prequel\n1 1990 | First\n2 1995 | Second\n\n= b | Other | 20 | \n8 2000 | X\n9 2001 | Y\n"
    data = {"10": [{"id": 1, "release_date": "1990-01-01"}, {"id": 7, "title": "New | Film", "release_date": "2020-05-05"}, {"id": 6, "title": "Later", "release_date": "2099-01-01"}, {"id": 5, "title": "No date"}],
            "11": [{"id": 77, "title": "Stranger", "release_date": "2001-01-01"}], "20": [{"id": 8, "release_date": "2000-01-01"}, {"id": 4, "title": "Early", "release_date": "1980-01-01"}]}
    changed, notes = propose(text, data.__getitem__, "2026-01-01")
    assert changed.startswith("# version 5\n") and "3 1999 1940 | Prequel\n7 2020 | New Film\n1 1990" in changed, changed
    assert "\n4 1980 | Early\n8 2000" in changed and "Stranger" not in changed and "Later" not in changed
    assert notes == [("Saga", 2020, "New Film", "Prequel"), ("Other", 1980, "Early", None)] and "Suggested place" in report(notes)
    assert propose(text, lambda n: [], "2026-01-01") == (text, [])
    parse(FILE.read_text(encoding="utf-8").splitlines())
    print("film series check: self-test passed")


def main():
    options = argparse.ArgumentParser()
    options.add_argument("--self-test", action="store_true")
    options.add_argument("--report", type=pathlib.Path)
    chosen = options.parse_args()
    if chosen.self_test:
        return self_test()
    token = os.environ.get("TMDB_TOKEN", "").strip()
    if not token:
        sys.exit("TMDB_TOKEN is not set")
    text = FILE.read_text(encoding="utf-8")
    changed, notes = propose(text, reader(token), datetime.date.today().isoformat())
    if notes:
        FILE.write_text(changed, encoding="utf-8")
    if chosen.report:
        chosen.report.write_text(report(notes), encoding="utf-8")
    print(f"{len(notes)} new films")


if __name__ == "__main__":
    main()
