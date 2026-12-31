#!/usr/bin/env python3
"""Draws the explaining pictures of the README: python3 tools/explain.py

One idea per picture, left "before" and right "after", or steps from left to right. Few words, large enough to read on
a phone. The drawing part is the same in the three StreamCore repositories; the pictures of this app are at the end.
"""
from html import escape
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "docs/diagrams/tour"
BG, PANEL, EDGE, CARD, MINT, TEXT, SOFT, GOLD, RED = "#0c1917", "#192c28", "#36584f", "#23463b", "#a1e8c1", "#f2faf6", "#c0d3ca", "#ffde99", "#f09a8c"
SKY = {"blue": ("#295170", "#8fd2dd", "#11384c"), "pink": ("#6b3558", "#f2b5cf", "#3d1c33"), "gold": ("#7a5626", "#f3cf8a", "#46300f"),
       "ice": ("#3b4a6b", "#d8e6f7", "#1f2942"), "green": ("#2c5f49", "#9fdcb4", "#143527"), "rust": ("#7a3d2a", "#f0a988", "#43200f")}


class Picture:
    def __init__(self, title, text, height=298, width=720):
        self.w, self.h, self.parts = width, height, []
        self.head = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{width}" height="{height}" viewBox="0 0 {width} {height}" role="img" aria-labelledby="title description">\n'
                     f'<title id="title">{escape(title)}</title>\n<desc id="description">{escape(text)}</desc>\n'
                     f'<rect width="{width}" height="{height}" rx="22" fill="{BG}"/>\n<g font-family="Arial, Liberation Sans, sans-serif">\n')

    def add(self, part):
        self.parts.append(part)
        return self

    def text(self, x, y, value, size=22, color=TEXT, bold=True, anchor="middle"):
        return self.add(f'<text x="{x:g}" y="{y:g}" font-size="{size}" fill="{color}"{" font-weight=\"700\"" if bold else ""} text-anchor="{anchor}">{escape(value)}</text>')

    def lines(self, x, y, values, size=20, color=SOFT, bold=False, anchor="middle", step=None):
        for i, value in enumerate(values):
            self.text(x, y + i * (step or size * 1.35), value, size, color, bold, anchor)
        return self

    def rect(self, x, y, w, h, r=14, fill=PANEL, stroke=EDGE, width=1, dash=False):
        return self.add(f'<rect x="{x:g}" y="{y:g}" width="{w:g}" height="{h:g}" rx="{r}" fill="{fill}" stroke="{stroke}" stroke-width="{width}"{" stroke-dasharray=\"7 6\"" if dash else ""}/>')

    def path(self, d, color=MINT, width=5, fill="none", dash=False):
        return self.add(f'<path d="{d}" fill="{fill}" stroke="{color}" stroke-width="{width}" stroke-linecap="round" stroke-linejoin="round"{" stroke-dasharray=\"2 9\"" if dash else ""}/>')

    def arrow(self, x, y, length=42, color=MINT):
        return self.path(f"M{x:g} {y:g}h{length:g}m-16 -16l16 16l-16 16", color, 6)

    def both(self, x, y, length, color=MINT, dash=False):
        self.path(f"M{x:g} {y:g}h{length:g}", color, 4, dash=dash)
        return self.path(f"M{x + 11:g} {y - 11:g}l-11 11l11 11M{x + length - 11:g} {y - 11:g}l11 11l-11 11", color, 4)

    def two(self, left, right, split=(18, 302, 395, 307), top=68, bottom=20):
        """The frame of every "before and after": two panels with an arrow between them."""
        a, aw, b, bw = split
        self.text(a + aw / 2, 48, left, 28, SOFT).text(b + bw / 2, 48, right, 28, MINT)
        self.rect(a, top, aw, self.h - top - bottom).rect(b, top, bw, self.h - top - bottom)
        gap = b - a - aw
        return self.arrow(a + aw + gap / 2 - 20, top + (self.h - top - bottom) / 2, 40)

    def poster(self, x, y, w, h, color="blue", number=None, missing=False):
        if missing:
            self.rect(x, y, w, h, 9, "none", SOFT, 2, True)
            return self.text(x + w / 2, y + h / 2 + 10, "?", 30, SOFT)
        sky, light, dark = SKY[color]
        self.add(f'<svg x="{x:g}" y="{y:g}" width="{w:g}" height="{h:g}" viewBox="0 0 100 140" preserveAspectRatio="none"><rect width="100" height="140" rx="9" fill="{sky}"/>'
                 f'<circle cx="68" cy="38" r="19" fill="{GOLD}"/><path d="M0 81L37 28L69 80L88 58L100 82V126H0Z" fill="{light}"/>'
                 f'<path d="M0 68L29 90L68 62L100 99V132Q100 140 92 140H8Q0 140 0 132Z" fill="{dark}"/></svg>')
        if number is not None:
            self.add(f'<circle cx="{x + 15:g}" cy="{y + 15:g}" r="14" fill="{BG}"/>').text(x + 15, y + 21, str(number), 17)
        return self

    def phone(self, x, y, w, h, edge=MINT):
        self.rect(x, y, w, h, 16, "#0a1311", edge, 3)
        return self.rect(x + w / 2 - 12, y + 7, 24, 4, 2, edge, "none", 0)

    def heart(self, x, y, s=1.0, color="#4be39a"):
        return self.add(f'<path transform="translate({x:g} {y:g}) scale({s:g})" d="M0 12C-22 -2 -15 -17 -6 -15C-2 -14 0 -10 0 -8C0 -10 2 -14 6 -15C15 -17 22 -2 0 12Z" fill="{color}"/>')

    def check(self, x, y, s=1.0, color=MINT):
        return self.path(f"M{x - 8 * s:g} {y:g}l{6 * s:g} {6 * s:g}l{11 * s:g} {-13 * s:g}", color, 4 * s)

    def cross(self, x, y, s=1.0, color=RED):
        return self.path(f"M{x - 6 * s:g} {y - 6 * s:g}l{12 * s:g} {12 * s:g}m0 {-12 * s:g}l{-12 * s:g} {12 * s:g}", color, 4 * s)

    def pill(self, x, y, w, value, fill=CARD, stroke=MINT, color=TEXT, size=19, h=36, dash=False):
        return self.rect(x, y, w, h, h // 2, fill, stroke, 2, dash).text(x + w / 2, y + h / 2 + size * .36, value, size, color)

    def box(self, x, y, w, h, title, values=(), own=True, dash=False, size=19):
        self.rect(x, y, w, h, 14, CARD if own else PANEL, MINT if own else EDGE, 2, dash)
        self.text(x + w / 2, y + 32, title, 22)
        return self.lines(x + w / 2, y + 62, values, size)

    def steps(self, items, top=68, bottom=20):
        """Three steps with a number, a title, a drawing (called with the middle and the top) and one line."""
        w = (self.w - 36 - 2 * 38) / 3
        for i, (title, draw, line) in enumerate(items):
            x = 18 + i * (w + 38)
            self.rect(x, top, w, self.h - top - bottom)
            self.text(x + w / 2, 46, f"{i + 1}. {title}", 24, MINT if i == 2 else SOFT)
            draw(self, x + w / 2, top + 18)
            self.lines(x + w / 2, self.h - bottom - 14 - 25 * (len(line) - 1), line, 19, TEXT, step=25)
            if i < 2:
                self.path(f"M{x + w + 11:g} {top + (self.h - top - bottom) / 2 - 11:g}l12 11l-12 11", MINT, 5)
        return self

    def save(self, name):
        OUT.mkdir(parents=True, exist_ok=True)
        (OUT / f"{name}.svg").write_text(self.head + "\n".join(self.parts) + "\n</g>\n</svg>\n", encoding="utf-8")


def start(name, title, text, a, b, c):
    """The same three steps to begin with in every app."""
    def app(p, x, y): p.phone(x - 38, y, 76, 126).path(f"M{x:g} {y + 38:g}v44m-16 -16l16 16l16 -16", MINT, 6)
    def link(p, x, y): p.phone(x - 78, y + 12, 60, 102).phone(x + 18, y + 12, 60, 102, GOLD).both(x - 14, y + 63, 28)
    def done(p, x, y): p.phone(x - 38, y, 76, 126).poster(x - 26, y + 22, 52, 72, "blue").check(x, y + 110)
    Picture(title, text, 306).steps([(a[0], app, a[1:]), (b[0], link, b[1:]), (c[0], done, c[1:])]).save(name)


def versions(name, title, text, build, signed, you):
    def test(p, x, y): p.rect(x - 60, y + 14, 120, 92, 10, BG, EDGE).lines(x - 42, y + 44, ["✓ tests", "✓ scan", "✓ e2e"], 18, MINT, anchor="start", step=25)
    def key(p, x, y): p.add(f'<circle cx="{x - 24:g}" cy="{y + 58:g}" r="24" fill="none" stroke="{GOLD}" stroke-width="8"/>').path(f"M{x:g} {y + 58:g}h52m-14 0v18m-16 -18v13", GOLD, 8)
    def get(p, x, y): p.phone(x - 38, y - 4, 76, 120).path(f"M{x:g} {y + 32:g}v44m-16 -16l16 16l16 -16", MINT, 6)
    Picture(title, text, 306).steps([(build[0], test, build[1:]), (signed[0], key, signed[1:]), (you[0], get, you[1:])]).save(name)


def film(name):
    p = Picture("From file name to film", "Left the file name from a provider. Right the same film with a poster, title, year, rating, cast and story.", 300).two("Your provider sends", "StreamCore shows")
    p.rect(34, 138, 270, 58, 8, BG, EDGE).text(169, 174, "NL | Neonrivier 2016 HD", 20)
    p.poster(412, 88, 104, 146, "pink").text(532, 112, "Neon River", 24, anchor="start").text(532, 142, "2016 · ★ 7.2", 20, GOLD, anchor="start")
    p.lines(532, 172, ["Cast and crew", "The story", "A trailer"], 19, SOFT, anchor="start", step=27).save(name)


def order(name):
    p = Picture("Two orders of one film series", "Left the order of release: winter, summer, spring, autumn. Right the order of the story: spring, summer, autumn, winter.", 300).two("By release", "By the story", (18, 318, 384, 318))
    names, col = {"w": "Winter", "s": "Summer", "l": "Spring", "a": "Autumn"}, {"w": "ice", "s": "green", "l": "pink", "a": "rust"}
    for x0, seq in ((26, "wsla"), (392, "lsaw")):
        for i, k in enumerate(seq):
            x = x0 + i * 77
            p.poster(x, 98, 68, 96, col[k], i + 1).text(x + 34, 222, names[k], 18)
    p.text(177, 256, "from TMDB", 18, SOFT, False).text(543, 256, "from our own list", 18, SOFT, False).save(name)


def books(name):
    p = Picture("From one writer to every adaptation", "Left a writer with books. Right the films and series that were made from that work.", 300).two("Choose a writer", "See what became film", (18, 250, 344, 358))
    p.add(f'<circle cx="86" cy="128" r="26" fill="{MINT}"/>').path("M46 214c0 -64 80 -64 80 0z", MINT, 2, MINT)
    for i, (c, h) in enumerate((("#8fd2dd", 118), ("#f2b5cf", 100), ("#ffde99", 128), ("#f0a988", 108))): p.rect(148 + i * 27, 222 - h, 23, h, 3, c, BG, 1)
    p.path("M144 224h112", SOFT, 3).text(143, 256, "Stephen King", 21)
    for i, c in enumerate(("blue", "rust", "ice", "pink")): p.poster(360 + i * 83, 92, 74, 106, c)
    p.text(523, 232, "best known first", 20, MINT).text(523, 258, "films and series", 19, SOFT, False).save(name)


def birthday(name):
    p = Picture("The same day, ten, twenty-five and fifty years ago", "A calendar page of 26 December points to films released on that date in 2016, 2001 and 1976.", 300).two("Today", "Out on this very day", (18, 190, 284, 418))
    p.rect(48, 94, 130, 150, 14, TEXT, TEXT).rect(48, 94, 130, 42, 14, "#d9604f", "#d9604f").rect(48, 118, 130, 20, 0, "#d9604f", "#d9604f").text(113, 124, "DEC", 22).text(113, 212, "26", 62, BG)
    for i, (y, c, n) in enumerate((("2016", "blue", "10 years"), ("2001", "green", "25 years"), ("1976", "gold", "50 years"))):
        x = 312 + i * 128
        p.poster(x, 88, 84, 116, c).text(x + 42, 232, y, 22).text(x + 42, 258, n, 19, MINT)
    p.save(name)


def trailers(name):
    p = Picture("The search stays on your device", "The app searches a downloaded list on the device. Only the trailer you choose is fetched, if you want through a proxy.", 300)
    def listed(q, x, y): [q.rect(x - 70, y + 8 + i * 34, 140, 26, 6, CARD if i == 1 else BG, MINT if i == 1 else EDGE, 2) for i in range(3)]
    def look(q, x, y): q.add(f'<circle cx="{x - 8:g}" cy="{y + 48:g}" r="32" fill="none" stroke="{MINT}" stroke-width="7"/>').path(f"M{x + 16:g} {y + 72:g}l26 26", MINT, 9)
    def play(q, x, y): q.rect(x - 74, y + 8, 148, 94, 10, BG, MINT, 3).path(f"M{x - 14:g} {y + 32:g}v46l40 -23z", MINT, 3, MINT)
    p.steps([("Fetch the list", listed, ["the same for", "everybody"]), ("Search here", look, ["on the device,", "nobody sees it"]), ("Play one", play, ["inside", "StreamCore"])]).save(name)


def privacy(name):
    p = Picture("What each side knows", "StreamCore asks with a title, kind, year and language. The Companion keeps the token and asks the service. Stream addresses, passwords and history never leave StreamCore.", 372)
    p.box(18, 66, 186, 196, "StreamCore", ["Stream addresses", "Passwords", "History", "Your decisions"], size=18).box(268, 66, 186, 196, "Companion", ["Your own token,", "encrypted", "Your choice", "of sources"], size=18).box(518, 66, 184, 196, "Services", ["TMDB", "Trailer lists", "", "off by default"], False, True, 18)
    p.both(210, 164, 52).both(460, 164, 52, GOLD)
    p.text(360, 44, "What each side knows", 25, MINT).text(236, 296, "title, kind, year, language", 19, TEXT).text(520, 296, "title or number", 19, GOLD)
    p.text(360, 344, "Never sent: stream addresses, passwords, viewing history", 20, SOFT, False).save(name)


def demo(name):
    p = Picture("Try it without an account", "The Companion holds 49 films and 15 series as demo data and answers from the device, without a network.", 306).two("No token, no internet", "Everything works", (18, 300, 382, 320))
    p.phone(122, 84, 92, 186).pill(130, 160, 76, "Demo", MINT, MINT, BG, 18, 36).path("M250 150q24 -22 48 0m-38 14q14 -12 28 0", RED, 5).path("M250 178l48 -44", RED, 5).text(68, 178, "0 kB", 24, SOFT)
    for r in range(2):
        for i in range(5): p.poster(396 + i * 59, 86 + r * 82, 50, 70, list(SKY)[(i + r * 2) % 6])
    p.text(542, 272, "49 films · 15 series", 20, MINT).save(name)


def cast(name):
    def face(q, x, y, color, s): q.add(f'<circle cx="{x:g}" cy="{y:g}" r="{17 * s:g}" fill="{color}"/>').path(f"M{x - 28 * s:g} {y + 50 * s:g}q0 -26 {28 * s:g} -26t{28 * s:g} 26z", color, 2, color)
    def faces(q, x, y): face(q, x - 56, y + 40, "#8fd2dd", .8); face(q, x + 56, y + 40, "#f2b5cf", .8); face(q, x, y + 34, GOLD, 1.1)
    def work(q, x, y):
        for i in range(6): q.poster(x - 72 + (i % 3) * 50, y + 2 + (i // 3) * 64, 42, 58, list(SKY)[i])
    def have(q, x, y):
        for i in range(3): q.poster(x - 80 + i * 56, y + 18, 48, 66, list(SKY)[i], missing=i == 2)
        q.text(x, y + 114, "2 / 3", 24, MINT)
    Picture("From a face to everything you have", "Tap somebody in the cast, see all their films and series, and how many of them your catalog has.", 306).steps([("Who is that?", faces, ["Tap the face", "under the film"]), ("All their work", work, ["Films and", "series"]), ("What you have", have, ["Counted on", "your device"])]).save(name)


def subtitles(name):
    def sources(q, x, y):
        for i in range(3): q.rect(x - 84, y + 8 + i * 38, 168, 30, 8, CARD if i == 0 else BG, MINT if i == 0 else EDGE, 2).rect(x - 72, y + 20 + i * 38, (84, 60, 72)[i], 6, 3, SOFT, "none", 0).rect(x + 44, y + 15 + i * 38, 30, 16, 8, MINT if i == 0 else PANEL, EDGE)
    def ask(q, x, y): q.rect(x - 84, y + 14, 168, 40, 10, PANEL, MINT, 2).text(x, y + 41, "title + NL", 20).rect(x - 84, y + 66, 168, 40, 10, PANEL, RED, 2).text(x + 10, y + 92, "your stream", 18, SOFT, False).cross(x - 64, y + 86)
    def screen(q, x, y): q.rect(x - 84, y + 8, 168, 108, 14, "#0a1311", MINT, 3).poster(x - 72, y + 16, 144, 62, "blue").text(x, y + 104, "Daar ben je weer.", 17)
    Picture("Subtitles that your stream does not have", "Switch on a source, the Companion asks it for a title and a language and never for your stream, and the subtitle stands under the film.", 306).steps([("Switch on", sources, ["Each source is", "your choice"]), ("Ask", ask, ["A title and a", "language, no more"]), ("Watch", screen, ["Under the film,", "also on your TV"])]).save(name)


def lists(name):
    def listing(q, x, y):
        for i in range(4): q.text(x - 64, y + 28 + i * 28, str(i + 1), 18, MINT).rect(x - 46, y + 17 + i * 28, (110, 84, 98, 72)[i], 12, 5, CARD, EDGE)
    def compare(q, x, y): q.phone(x - 38, y, 76, 126).check(x, y + 40, 1.3).check(x, y + 72, 1.3).cross(x, y + 100, 1.2)
    def have(q, x, y):
        for i in range(3): q.poster(x - 80 + i * 56, y + 18, 48, 66, list(SKY)[i], missing=i == 2)
        q.text(x, y + 114, "2 / 3", 24, MINT)
    Picture("A list, compared with what you have", "Pick a list, your device compares it with your catalog, and you see at once what you can play.", 306).steps([("Pick a list", listing, ["Popular, new,", "out on this day"]), ("Compare", compare, ["On your own", "device"]), ("Ready to play", have, ["And what is", "still missing"])]).save(name)


def ratings(name):
    def sources(q, x, y):
        for i, (who, score) in enumerate((("Source A", "7.9"), ("Source B", "8.2"))): q.rect(x - 84, y + 14 + i * 52, 168, 42, 10, CARD if i == 0 else BG, MINT if i == 0 else EDGE, 2).text(x - 70, y + 42 + i * 52, who, 18, anchor="start").text(x + 70, y + 42 + i * 52, score, 20, GOLD, anchor="end")
    def drag(q, x, y):
        for i, who in enumerate(("1  Source A", "2  Source B")): q.rect(x - 70, y + 14 + i * 52, 154, 42, 10, CARD if i == 0 else BG, MINT if i == 0 else EDGE, 2).text(x - 54, y + 42 + i * 52, who, 18, anchor="start")
        q.path(f"M{x - 90:g} {y + 96:g}v-66l-8 12m8 -12l8 12", MINT, 4)
    def card(q, x, y): q.poster(x - 40, y, 80, 92, "blue").text(x, y + 118, "★ 7.9", 24, GOLD)
    Picture("One score, from the source you trust", "Switch on the sources you want, put your favourite first, and every film shows one score.", 306).steps([("Your sources", sources, ["Switch on", "what you want"]), ("Your order", drag, ["The favourite", "on top"]), ("One score", card, ["The next one", "fills the gaps"])]).save(name)


def calendar(name):
    def season(q, x, y):
        for i in range(5): q.rect(x - 80, y + 4 + i * 24, 160, 18, 6, CARD if i < 3 else BG, MINT if i < 3 else EDGE, 2, i >= 3)
        for i in range(3): q.check(x + 64, y + 13 + i * 24, .7)
    def dates(q, x, y):
        q.rect(x - 64, y + 6, 128, 110, 12, CARD, MINT, 2).path(f"M{x - 64:g} {y + 34:g}h128", MINT, 3)
        for i in range(12): q.rect(x - 52 + (i % 4) * 28, y + 44 + (i // 4) * 22, 18, 14, 4, GOLD if i == 6 else PANEL, "none", 0)
    def ready(q, x, y): q.poster(x - 40, y + 2, 80, 108, "blue").check(x + 52, y + 24, 1.3)
    Picture("From a season to a date", "You see which episodes you have, the date of the next one, and the episode as soon as your provider has it.", 306).steps([("Your season", season, ["What you have,", "what is missing"]), ("The date", dates, ["When the next", "one comes out"]), ("There it is", ready, ["As soon as your", "provider has it"])]).save(name)


def roadmap(name):
    p = Picture("Where the Companion is going", "Now: lists, series, trailers and the demo. Next: tests on real phones. Later: looking up together with your own devices.", 270)
    for i, (head, rows) in enumerate((("Now · v0.8.1", ("Book to film", "Anniversaries", "Film series", "Trailers")), ("Next", ("Tests on", "real phones", "Richer details", "")), ("Later", ("Devices share", "the lookups", "Fewer requests", "")))):
        x = 18 + i * 234
        p.text(x + 108, 46, head, 25, (MINT, TEXT, SOFT)[i]).rect(x, 66, 216, 184, 14, CARD if i == 0 else PANEL, (MINT, EDGE, EDGE)[i], 2, i == 2).lines(x + 108, 104, rows, 19, TEXT if i < 2 else SOFT, step=32)
        if i < 2: p.path(f"M{x + 220:g} 147l9 11l-9 11", MINT, 4)
    p.save(name)


lists("lists"); ratings("ratings"); calendar("calendar")
film("film"); order("order"); books("books"); birthday("birthday"); trailers("trailers"); privacy("privacy"); demo("demo"); cast("cast"); subtitles("subtitles"); roadmap("roadmap")
start("start", "Three steps to a richer catalog", "Install the app next to StreamCore, let the two confirm each other, and open a film.", ("Install", "Next to", "StreamCore"), ("Allow", "Confirm once", "who is asking"), ("Enjoy", "Your own token", "or the demo"))
versions("versions", "How a version reaches you", "Every change is tested, then signed after the owner approves, and then offered as a download that updates the installed app.", ("Tested", "Test build", "from develop"), ("Signed", "After approval", "by the owner"), ("Yours", "Updates your", "installed app"))
