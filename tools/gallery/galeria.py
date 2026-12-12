"""Arma tu propia galería de imágenes para el salvapantallas de Ambient TV y la copia al TV.

Las imágenes NO vienen con el proyecto: cada uno elige sus colecciones en colecciones.json.
Fuentes abiertas, sin claves ni cuentas:
  - Wikimedia Commons: solo "Featured pictures" y "Quality images", con licencia libre
    (dominio público, CC0, CC BY, CC BY-SA; nunca NC/ND). Se guarda autor y licencia,
    y el salvapantallas los muestra en pantalla, como piden esas licencias.
  - NASA Image and Video Library (dominio público).
  - Cleveland Museum of Art Open Access (CC0).

Uso (desde la carpeta del proyecto):
  pip install -r tools/gallery/requirements.txt
  python tools/gallery/galeria.py descargar                 # todas las colecciones
  python tools/gallery/galeria.py descargar arte espacio    # solo algunas
  python tools/gallery/galeria.py subir 192.168.1.50        # copia al TV con adb

Salida en ./galeria (ignorada por git):
  galeria/raw/   originales descargados (se pueden borrar)
  galeria/art/   JPEG 1920x1080 + index.json (título, autor, año, fuente, colección)
  galeria/bg/    miniaturas desenfocadas
"""
import argparse
import html
import json
import re
import shutil
import subprocess
import sys
import time
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from PIL import Image, ImageEnhance, ImageFilter, ImageOps

Image.MAX_IMAGE_PIXELS = 400_000_000
HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
OUT = ROOT / "galeria"
RAW, ART, BG = OUT / "raw", OUT / "art", OUT / "bg"
PACKAGE = "io.github.ezequielpa4.ambienttv"
UA = {"User-Agent": "AmbientTV-gallery/1.0 (+https://github.com/EzequielPA4/ambient-tv)"}
W, H = 1920, 1080
MIN_LONG_SIDE = 1600
PER_TERM = 9
FP = "incategory:Featured_pictures_on_Wikimedia_Commons"
QI = "incategory:Quality_images"


# ------------------------------------------------------------------------------------ red
def get_json(url, tries=3):
    for i in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=40) as r:
                return json.load(r)
        except Exception as e:  # noqa: BLE001
            if i == tries - 1:
                print("  ! consulta", url[:90], e, flush=True)
                return None
            time.sleep(3 * (i + 1))


def download(url, dest, tries=3):
    if dest.exists() and dest.stat().st_size > 10_000:
        return True
    for i in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=90) as r:
                data = r.read()
            if len(data) < 10_000:
                return False
            dest.write_bytes(data)
            return True
        except Exception as e:  # noqa: BLE001
            if i == tries - 1:
                print("  ! descarga", url[:90], e, flush=True)
                return False
            time.sleep(3 * (i + 1))


def strip_html(s):
    return html.unescape(re.sub(r"<[^>]+>", "", s or "")).strip()


# ------------------------------------------------------------------------------- fuentes
def commons(term, quality, n):
    time.sleep(1.0)  # Wikimedia corta (429) si se le pide muy rápido
    phrase = f'"{term}"' if " " in term else term
    url = "https://commons.wikimedia.org/w/api.php?" + urllib.parse.urlencode({
        "action": "query", "format": "json", "generator": "search", "gsrnamespace": 6,
        "gsrsearch": f"{phrase} {quality} filetype:bitmap filew:>1919", "gsrlimit": n * 3,
        "prop": "imageinfo", "iiprop": "url|size|extmetadata", "iiurlwidth": 1920,
        "iiextmetadatafilter": "Artist|LicenseShortName|ObjectName|DateTimeOriginal"})
    js = get_json(url) or {}
    pages = sorted(js.get("query", {}).get("pages", {}).values(), key=lambda p: p.get("index", 0))
    out = []
    for pg in pages:
        ii = (pg.get("imageinfo") or [{}])[0]
        w, h = ii.get("width", 0), ii.get("height", 0)
        if not w or not h or w / h < 1.25 or w / h > 2.4:
            continue
        m = ii.get("extmetadata", {})
        lic = strip_html(m.get("LicenseShortName", {}).get("value", ""))
        if not re.search(r"(public domain|cc0|cc by|pd)", lic, re.I) or re.search(r"\bnc\b|\bnd\b", lic, re.I):
            continue
        title = strip_html(m.get("ObjectName", {}).get("value", "")) or pg["title"][5:].rsplit(".", 1)[0]
        year = re.search(r"\b(1[5-9]\d\d|20\d\d)\b", strip_html(m.get("DateTimeOriginal", {}).get("value", "")))
        out.append({"id": "wm" + str(pg["pageid"]), "url": ii.get("thumburl") or ii["url"],
                    "title": title[:90], "artist": strip_html(m.get("Artist", {}).get("value", ""))[:60] or "Autor desconocido",
                    "year": year.group(0) if year else "", "src": f"Wikimedia Commons · {lic}"})
    return out[:n]


def nasa(term, n):
    js = get_json("https://images-api.nasa.gov/search?media_type=image&q=" + urllib.parse.quote(term)) or {}
    out = []
    for it in js.get("collection", {}).get("items", [])[: n * 4]:
        d = (it.get("data") or [{}])[0]
        href = next((l["href"] for l in it.get("links") or [] if l.get("rel") == "preview"), None)
        title = d.get("title", "")
        if not href or (re.fullmatch(r"[A-Za-z0-9_\-. ]+", title) and re.search(r"\d{3,}", title)):
            continue  # sin imagen, o título que es solo un código
        out.append({"id": "nasa" + re.sub(r"\W", "", d.get("nasa_id", ""))[:40],
                    "url": href.replace("~thumb.jpg", "~large.jpg"), "alt": href.replace("~thumb.jpg", "~orig.jpg"),
                    "title": title[:90], "artist": "NASA", "year": (d.get("date_created") or "")[:4], "src": "NASA"})
    return out


def cleveland(term, n):
    js = get_json("https://openaccess-api.clevelandart.org/api/artworks/?cc0=1&has_image=1&type=Painting"
                  f"&q={urllib.parse.quote(term)}&limit=60") or {}
    out = []
    for a in js.get("data", []):
        img = (a.get("images") or {}).get("print") or (a.get("images") or {}).get("web")
        if not img:
            continue
        w, h = int(img.get("width") or 0), int(img.get("height") or 0)
        if not w or not h or w / h < 1.2 or w / h > 2.4 or max(w, h) < MIN_LONG_SIDE:
            continue
        cr = (a.get("creators") or [{}])[0]
        out.append({"id": f"cle{a['id']}", "url": img["url"], "title": a.get("title") or "",
                    "artist": (cr.get("description") or "Anónimo").split(" (")[0],
                    "year": a.get("creation_date") or "", "src": "Cleveland Museum of Art · CC0"})
        if len(out) >= n:
            break
    return out


def candidates(cat, spec, exclude):
    seen, out = set(), []
    need = re.compile(spec["requiere"], re.I) if spec.get("requiere") else None

    def add(lst):
        for c in lst:
            if c["id"] in seen or exclude.search(c["title"]) or (need and not need.search(c["title"])):
                continue
            seen.add(c["id"])
            c["category"] = cat
            out.append(c)

    for t in spec.get("nasa", []):
        add(nasa(t, PER_TERM))
    for t in spec.get("commons", []):
        got = commons(t, FP, PER_TERM)
        if len(got) < PER_TERM:
            got += commons(t, QI, PER_TERM - len(got))
        add(got)
    for t in spec.get("cleveland", []):
        add(cleveland(t, 6))
    return out


# --------------------------------------------------------------------------- composición
def compose(src, dest_art, dest_bg):
    """16:9 sin recortes feos: si la imagen no es 16:9 va completa sobre un fondo desenfocado de sí misma."""
    im = ImageOps.exif_transpose(Image.open(src)).convert("RGB")
    w, h = im.size
    if max(w, h) < MIN_LONG_SIDE:
        return False
    if 0.88 * W / H <= w / h <= 1.12 * W / H:
        frame = ImageOps.fit(im, (W, H), Image.LANCZOS)
    else:
        frame = ImageOps.fit(im, (W // 4, H // 4), Image.BILINEAR).filter(ImageFilter.GaussianBlur(18))
        frame = ImageEnhance.Brightness(frame.resize((W, H), Image.BICUBIC)).enhance(0.45)
        fg = ImageOps.contain(im, (W, H), Image.LANCZOS)
        frame.paste(fg, ((W - fg.width) // 2, (H - fg.height) // 2))
    frame.save(dest_art, "JPEG", quality=88, optimize=True)
    bg = ImageOps.fit(im, (480, 270), Image.BILINEAR).filter(ImageFilter.GaussianBlur(10))
    ImageEnhance.Brightness(bg).enhance(0.55).save(dest_bg, "JPEG", quality=80, optimize=True)
    return True


def process(c):
    time.sleep(0.5)
    name = f"{c['id']}.jpg"
    raw = RAW / name
    if not download(c["url"], raw) and not (c.get("alt") and download(c.pop("alt"), raw)):
        return None
    try:
        ok = compose(raw, ART / name, BG / name)
        if not ok and c.get("alt"):  # NASA: la versión "large" a veces es chica; probar el original
            raw.unlink(missing_ok=True)
            ok = download(c["alt"], raw) and compose(raw, ART / name, BG / name)
    except Exception as e:  # noqa: BLE001
        print("  ! imagen", name, e, flush=True)
        ok = False
    if not ok:
        return None
    return {"file": name, "title": c["title"].strip(), "artist": c["artist"].strip(), "year": str(c["year"]).strip(),
            "source": c["src"], "category": c["category"]}


# -------------------------------------------------------------------------------- comandos
def descargar(only):
    cfg = json.loads((HERE / "colecciones.json").read_text(encoding="utf-8"))
    exclude = re.compile(cfg.get("excluir") or r"$^", re.I)
    cols = cfg["colecciones"]
    unknown = [c for c in only if c not in cols]
    if unknown:
        sys.exit(f"No existe la colección: {', '.join(unknown)}. Disponibles: {', '.join(cols)}")
    for d in (RAW, ART, BG):
        d.mkdir(parents=True, exist_ok=True)
    idx_path = ART / "index.json"
    items = json.loads(idx_path.read_text(encoding="utf-8")) if idx_path.exists() else []
    have = {e["file"] for e in items}
    keys = {(e["title"].lower(), e["artist"].lower()) for e in items}
    for cat, spec in cols.items():
        if only and cat not in only:
            continue
        cap = spec.get("max", 100) - sum(1 for e in items if e.get("category") == cat)
        if cap <= 0:
            print(f"== {cat}: ya completa", flush=True)
            continue
        print(f"== {cat}: buscando...", flush=True)
        cands = [c for c in candidates(cat, spec, exclude) if f"{c['id']}.jpg" not in have]
        print(f"   {len(cands)} candidatas, faltan {cap}", flush=True)
        added = []
        with ThreadPoolExecutor(2) as ex:
            for res in ex.map(process, cands):
                if not res:
                    continue
                k = (res["title"].lower(), res["artist"].lower())
                if k in keys or len(added) >= cap:
                    (ART / res["file"]).unlink(missing_ok=True)
                    (BG / res["file"]).unlink(missing_ok=True)
                    continue
                keys.add(k)
                added.append(res)
        items += added
        have |= {e["file"] for e in added}
        idx_path.write_text(json.dumps(items, ensure_ascii=False, indent=1), encoding="utf-8")
        print(f"   +{len(added)} (total {len(items)})", flush=True)
    total = sum(f.stat().st_size for f in ART.glob("*.jpg"))
    print(f"LISTO: {len(items)} imágenes, {total / 1e6:.0f} MB en {ART}", flush=True)


def subir(host):
    adb = shutil.which("adb")
    if not adb:
        sys.exit("No encuentro adb. Instalá Android Platform Tools y agregalo al PATH.")
    if not (ART / "index.json").exists():
        sys.exit("Primero corré: python tools/gallery/galeria.py descargar")
    if host:
        subprocess.run([adb, "connect", host if ":" in host else host + ":5555"], check=False)
    dest = f"/sdcard/Android/data/{PACKAGE}/files"
    subprocess.run([adb, "shell", "mkdir", "-p", dest], check=True)
    for sub in ("art", "bg"):
        print(f"Copiando {sub}/ ...", flush=True)
        subprocess.run([adb, "push", "--sync", str(OUT / sub), dest + "/"], check=True)
    print("Listo. El salvapantallas usa las imágenes nuevas desde la próxima vez que arranque.")


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser(description="Galería de imágenes para Ambient TV")
    sp = ap.add_subparsers(dest="cmd", required=True)
    d = sp.add_parser("descargar", help="descarga y prepara las imágenes de colecciones.json")
    d.add_argument("colecciones", nargs="*", help="solo estas colecciones (por defecto, todas)")
    s = sp.add_parser("subir", help="copia la galería al TV con adb")
    s.add_argument("ip", nargs="?", help="IP del TV (si no está ya conectado)")
    a = ap.parse_args()
    descargar(a.colecciones) if a.cmd == "descargar" else subir(a.ip)


if __name__ == "__main__":
    main()
