"""Check the published pages locally, without network access or dependencies."""

from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import unquote, urlsplit

DOCS = Path(__file__).resolve().parents[2] / "docs"
BASE = "https://auda29.github.io/terraflux/"
LANDING = {"de": "index.html", "en": "en.html"}
WIKI = {"de": "wiki.html", "en": "wiki-en.html"}
CSP = ("default-src 'none'; script-src 'self'; style-src 'self'; "
       "img-src 'self'; base-uri 'none'; form-action 'none'")


class Page(HTMLParser):
    def __init__(self, path):
        super().__init__()
        self.language = None
        self.in_head = False
        self.policies = []
        self.alternates = set()
        self.switches = set()
        self.ids = set()
        self.links = []
        self.code_tags = 0
        self.feed(path.read_text(encoding="utf-8"))
        self.close()

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == "html":
            self.language = attrs.get("lang")
        elif tag == "head":
            self.in_head = True
        elif tag == "meta" and self.in_head and (attrs.get("http-equiv") or "").lower() == "content-security-policy":
            self.policies.append(attrs.get("content"))
        elif tag == "link" and self.in_head and attrs.get("rel") == "alternate":
            self.alternates.add((attrs.get("hreflang"), attrs.get("href")))
        elif tag == "a" and "data-language-link" in attrs:
            self.switches.add((attrs.get("hreflang"), attrs.get("href")))
        elif tag == "code":
            self.code_tags += 1
        if attrs.get("id"):
            self.ids.add(attrs["id"])
        for attr in ("href", "src"):
            if attr in attrs:
                self.links.append((self.getpos()[0], attrs[attr] or ""))

    def handle_endtag(self, tag):
        if tag == "head":
            self.in_head = False


pages = {path: Page(path) for path in DOCS.glob("*.html")}
errors = []
links = anchors = 0
for group in (LANDING, WIKI):
    for lang, name in group.items():
        page = pages[DOCS / name]
        if page.language != lang or page.policies != [CSP]:
            errors.append(f"{name}: wrong document language or missing/changed CSP in head")
        if group == LANDING and page.code_tags:
            errors.append(f"{name}: found {page.code_tags} <code> tags")
        if page.switches != set(group.items()):
            errors.append(f"{name}: incorrect language switch links")
        for code, target in group.items():
            url = BASE + ("" if target == "index.html" else target)
            if (code, url) not in page.alternates:
                errors.append(f"{name}: missing alternate {code} link to {url}")

for path, page in pages.items():
    for line, raw in page.links:
        url = urlsplit(raw)
        if url.scheme or url.netloc:
            continue
        links += 1
        target = (path.parent / unquote(url.path)).resolve() if url.path else path
        if target.is_dir():
            target /= "index.html"
        if not raw or not target.is_relative_to(DOCS) or not target.is_file():
            errors.append(f"{path.name}:{line}: missing local target {raw!r}")
        elif url.fragment:
            anchors += 1
            if target not in pages or unquote(url.fragment) not in pages[target].ids:
                errors.append(f"{path.name}:{line}: missing anchor {raw!r}")

if errors:
    raise SystemExit("\n".join(errors))
print(f"{len(pages)} pages, {links} local references, {anchors} anchors, "
      "0 landing page <code> tags, CSP and DE/EN links OK")
