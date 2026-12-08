#!/usr/bin/env python3
"""Générateur de visuels marketing des applis Pilmil Studio.

Lit <appli>/docs/marketing/manifest.json, compose des pages HTML/CSS (téléphone dessiné en CSS autour
des captures réelles) et les rend en PNG avec Chrome sans fenêtre. Bibliothèque standard seulement.
Voir README.md.
"""
import argparse
import html
import json
import shutil
import struct
import subprocess
import sys
import tempfile
import zlib
from pathlib import Path

CHROME = "/usr/bin/google-chrome"
LARGEUR_MIN_CAPTURE = 900   # en dessous, on refuse d'agrandir
LARGEUR_ECRAN_CSS = 724     # largeur de l'écran du téléphone de base (760 - 2 x 18)
BASE_W = 760                # largeur du téléphone de base, mis à l'échelle par transform
BASE_H = 1605               # 724 * 2340 / 1080 = 1569 d'écran + 2 x 18 de cadre


class ErreurManifeste(Exception):
    pass


# ---------------------------------------------------------------- utilitaires

def dimensions_png(chemin: Path):
    with open(chemin, "rb") as f:
        tete = f.read(24)
    if tete[:8] != b"\x89PNG\r\n\x1a\n":
        raise ErreurManifeste(f"{chemin} n'est pas un PNG")
    return struct.unpack(">II", tete[16:24])


def couleur_haut_gauche(chemin: Path) -> str:
    """Couleur du pixel (0, 0) d'un PNG 8 bits RVB/RVBA. Sur la première ligne, tous les filtres PNG
    redonnent la valeur brute du premier pixel, donc pas besoin de décoder l'image."""
    donnees = chemin.read_bytes()
    type_couleur = donnees[25]
    if donnees[24] != 8 or type_couleur not in (2, 6):
        return "#ffffff"
    pos, idat = 8, b""
    while pos < len(donnees):
        n, genre = struct.unpack(">I4s", donnees[pos:pos + 8])
        if genre == b"IDAT":
            idat += donnees[pos + 8:pos + 8 + n]
            if len(idat) > 64:
                break
        pos += 12 + n
    debut = zlib.decompressobj().decompress(idat, 8)
    return "#%02x%02x%02x" % tuple(debut[1:4])


def hex_rgb(h: str):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def luminance(rgb):
    def lin(c):
        c /= 255
        return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    r, g, b = (lin(c) for c in rgb)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def contraste(a, b):
    la, lb = luminance(a), luminance(b)
    clair, sombre = max(la, lb), min(la, lb)
    return (clair + 0.05) / (sombre + 0.05)


def lueur(brand) -> str:
    """Teinte des formes de fond : bg1 éclaircie et teintée d'un peu d'accent (10 %), jamais l'accent pur,
    pour éviter le gris sale d'un ambre posé sur du bleu. Rendue avec mix-blend-mode: screen."""
    clair = melange((255, 255, 255), hex_rgb(brand["bg1"]), brand.get("glowLight", 0.16))
    r, g, b = melange(hex_rgb(brand["accent"]), clair, 0.10)
    return f"rgba({r},{g},{b},{brand.get('glowOpacity', 0.55)})"


def melange(fg, bg, alpha):
    return tuple(round(fg[i] * alpha + bg[i] * (1 - alpha)) for i in range(3))


def verifier_contraste(brand):
    """Avertit si le texte (titre, puis sous-titre à 75 %) passe sous 4,5:1 sur l'un des fonds."""
    texte = hex_rgb(brand["onBg"])
    for nom in ("bg1", "bg2"):
        fond = hex_rgb(brand[nom])
        for libelle, couleur in (("titre", texte), ("sous-titre (75 %)", melange(texte, fond, 0.75))):
            c = contraste(couleur, fond)
            if c < 4.5:
                print(f"AVERTISSEMENT contraste : {libelle} sur {nom} = {c:.2f}:1 (< 4,5:1)", file=sys.stderr)
            else:
                print(f"  contraste {libelle} sur {nom} : {c:.1f}:1 ok")


def url(chemin: Path) -> str:
    return chemin.resolve().as_uri()


# ---------------------------------------------------------------- composants

CSS_COMMUN = """
* { box-sizing: border-box; margin: 0; padding: 0; }
html, body { width: %(W)dpx; height: %(H)dpx; overflow: hidden; }
@font-face { font-family: "Marque"; src: url("%(font_titre)s"); font-weight: 800; }
@font-face { font-family: "Marque"; src: url("%(font_corps)s"); font-weight: 400; }
@font-face { font-family: "Marque"; src: url("%(font_corps_gras)s"); font-weight: 700; }
body { position: relative; font-family: "Marque", sans-serif; color: %(onBg)s;
  background: linear-gradient(160deg, %(bg1)s 0%%, %(bg2)s 100%%); }
.blob { position: absolute; border-radius: 50%%; mix-blend-mode: screen;
  background: radial-gradient(circle at 50%% 50%%, %(lueur)s 0%%, rgba(0,0,0,0) 70%%); }
.titre { font-weight: 800; line-height: 1.05; letter-spacing: -.025em; text-wrap: balance; overflow-wrap: normal; }
.sous { font-weight: 400; line-height: 1.32; opacity: .84; text-wrap: balance; }
.accroche { font-weight: 700; line-height: 1.15; letter-spacing: -.015em; text-wrap: balance; }
.puces { display: flex; flex-wrap: wrap; gap: 12px; }
.puce { font-weight: 700; padding: .42em 1em; border-radius: 999px; background: rgba(255,255,255,.13);
  border: 1.5px solid rgba(255,255,255,.28); white-space: nowrap; }
.puce-a { background: color-mix(in srgb, %(accent)s 24%%, rgba(255,255,255,.08));
  border-color: color-mix(in srgb, %(accent)s 65%%, rgba(255,255,255,.3)); }
.tel { position: absolute; width: 760px; height: 1605px; border-radius: 92px; background: #0c0d12;
  box-shadow: 0 70px 140px rgba(0,0,0,.38), inset 0 0 0 2px rgba(255,255,255,.09); }
.tel::before, .tel::after { content: ""; position: absolute; width: 8px; border-radius: 4px; background: #1a1c25; }
.tel::before { left: -6px; top: 330px; height: 150px; box-shadow: 0 190px 0 #1a1c25; }
.tel::after { right: -6px; top: 420px; height: 200px; }
.ecran { position: absolute; inset: 18px; border-radius: 76px; overflow: hidden; background: #000;
  box-shadow: 0 0 0 1px rgba(255,255,255,.14); }
/* Les captures n'ont pas de barre d'état : on réserve 52 px en haut (couleur du bord de la capture) pour la caméra. */
.ecran img { position: absolute; left: 0; top: 52px; width: 100%%; height: calc(100%% - 52px); object-fit: cover; object-position: top; display: block; }
.ecran::after { content: ""; position: absolute; inset: 0;
  background: linear-gradient(115deg, rgba(255,255,255,.06) 0%%, rgba(255,255,255,0) 45%%); }
.cam { position: absolute; left: 50%%; top: 40px; width: 26px; height: 26px; margin-left: -13px; border-radius: 50%%;
  background: radial-gradient(circle at 40%% 40%%, #1b2030 0, #05060a 60%%); z-index: 3;
  box-shadow: 0 0 0 3px rgba(5,6,10,.85); }
.voile { position: absolute; inset: 0; border-radius: 92px; background: #000; z-index: 4; pointer-events: none; }
.tab { position: absolute; background: #111216;
  box-shadow: 0 60px 120px rgba(0,0,0,.4), inset 0 0 0 2px rgba(255,255,255,.08); }
.tab .ecran { position: relative; inset: auto; border-radius: 16px; overflow: hidden; }
.tab .ecran img { position: absolute; left: 0; width: 100%%; height: auto; object-fit: fill; }
.logo { border-radius: 22%%; box-shadow: 0 10px 30px rgba(0,0,0,.3); display: block; }
"""

# Réduit la taille de police d'un bloc jusqu'à ce qu'il tienne dans sa boîte (hauteur et largeur).
JS_AJUSTE = """
document.fonts.ready.then(function () {
  document.querySelectorAll('[data-fit]').forEach(function (el) {
    var max = parseFloat(el.dataset.fit), min = parseFloat(el.dataset.min || 20);
    var taille = parseFloat(getComputedStyle(el).fontSize);
    var lignes = parseFloat(el.dataset.lines || 0);  // nombre de lignes maximal, en plus de la hauteur
    var trop = function () {
      return el.scrollHeight > max + 1 || el.scrollWidth > el.clientWidth + 1 ||
        (lignes && el.scrollHeight > lignes * parseFloat(getComputedStyle(el).lineHeight) + 1);
    };
    while (taille > min && trop()) {
      taille -= 2; el.style.fontSize = taille + 'px';
    }
  });
  document.body.dataset.pret = '1';
});
"""


def telephone(capture: Path, cx, haut, echelle=1.0, rotation=0.0, assombri=0.0, ordre=1, defile=0):
    """Un téléphone centré horizontalement sur cx, dont le bord haut (avant rotation) est à `haut`."""
    gauche = cx - BASE_W / 2
    haut = haut - (1 - echelle) * 0.4 * BASE_H  # l'échelle se fait autour de 40 % de la hauteur : on compense
    voile = f'<div class="voile" style="opacity:{assombri:.2f}"></div>' if assombri else ""
    return (
        f'<div class="tel" style="left:{gauche:.0f}px;top:{haut:.0f}px;z-index:{ordre};'
        f'transform-origin:50% 40%;transform:rotate({rotation}deg) scale({echelle})">'
        f'<div class="ecran" style="background:{couleur_haut_gauche(capture)}"><img src="{url(capture)}" alt="" style="top:{52 - defile * LARGEUR_ECRAN_CSS / 1080:.0f}px"></div><div class="cam"></div>{voile}</div>'
    )


def tablette(capture: Path, cx, haut, largeur, rotation=0.0, rogne=(0, 0), ordre=2):
    """Une tablette (écran de `largeur` px) centrée sur cx. `rogne` : pixels de capture retirés en haut et en bas
    (barre d'état et barre de navigation des captures faites sur l'appareil)."""
    w, h = dimensions_png(capture)
    echelle = largeur / w
    haut_ecran = (h - rogne[0] - rogne[1]) * echelle
    bord = largeur * 0.034
    return (
        f'<div class="tab" style="left:{cx - largeur / 2 - bord:.0f}px;top:{haut:.0f}px;z-index:{ordre};'
        f'padding:{bord:.0f}px;border-radius:{bord * 1.8:.0f}px;'
        f'transform-origin:50% 30%;transform:rotate({rotation}deg)">'
        f'<div class="ecran" style="width:{largeur:.0f}px;height:{haut_ecran:.0f}px;border-radius:{bord * 0.6:.0f}px;background:{couleur_haut_gauche(capture)}">'
        f'<img src="{url(capture)}" alt="" style="top:{-rogne[0] * echelle:.0f}px"></div></div>'
    )


def rogne_de(ecran, lang):
    r = ecran.get("crop") or lang.get("tablet_crop") or [0, 0]
    return int(r[0]), int(r[1])


def fond(W, H, brand):
    """Deux grandes formes douces d'accent et un fin grain, par-dessus le dégradé du body."""
    if W > H:  # formats larges : les formes passent derrière les téléphones, pas derrière le texte
        formes = (
            f'<div class="blob" style="width:{H * 1.3:.0f}px;height:{H * 1.3:.0f}px;right:{-H * .2:.0f}px;top:{-H * .35:.0f}px"></div>'
            f'<div class="blob" style="width:{H * 1.1:.0f}px;height:{H * 1.1:.0f}px;left:{W * .38:.0f}px;bottom:{-H * .55:.0f}px"></div>'
        )
    else:
        g = max(W, H)
        formes = (
            f'<div class="blob" style="width:{g * .75:.0f}px;height:{g * .75:.0f}px;right:{-g * .22:.0f}px;top:{-g * .18:.0f}px"></div>'
            f'<div class="blob" style="width:{g * .95:.0f}px;height:{g * .95:.0f}px;left:{-g * .35:.0f}px;bottom:{-g * .45:.0f}px"></div>'
        )
    return formes


def puces_html(puces, taille, centre=False):
    if not puces:
        return ""
    cases = "".join(
        f'<span class="puce{" puce-a" if i == 0 else ""}" style="font-size:{taille}px">{html.escape(p)}</span>'
        for i, p in enumerate(puces)
    )
    style = ' style="justify-content:center"' if centre else ""
    return f'<div class="puces"{style}>{cases}</div>'


def page(W, H, brand, corps, racine: Path):
    police = brand["font"]
    f_titre = racine / police["file"]
    f_corps = racine / police.get("body_file", police["file"])
    f_gras = racine / police.get("bold_file", police.get("body_file", police["file"]))
    css = CSS_COMMUN % {
        "W": W, "H": H, "onBg": brand["onBg"], "bg1": brand["bg1"], "bg2": brand["bg2"], "accent": brand["accent"],
        "lueur": lueur(brand),
        "font_titre": url(f_titre), "font_corps": url(f_corps), "font_corps_gras": url(f_gras),
    }
    return (f'<!doctype html><html><head><meta charset="utf-8"><style>{css}</style></head>'
            f'<body>{fond(W, H, brand)}{corps}<script>{JS_AJUSTE}</script></body></html>')


# ---------------------------------------------------------------- mises en page

def vue_store(brand, ecran, racine):
    """1080 x 1920 : texte en haut, halo d'accent et téléphone qui déborde en bas."""
    W, H = 1080, 1920
    marge = 76
    tilt = float(ecran.get("tilt", -3))
    corps = f'<div class="blob" style="width:960px;height:960px;left:60px;top:620px"></div>'
    if ecran.get("layout") == "duo" and ecran.get("second"):
        sens = 1 if tilt < 0 else -1
        corps += telephone(racine / ecran["second"], 540 + sens * 390, 680, 0.84, -tilt * 1.5 if tilt else 5 * sens, 0.14, 1)
        corps += telephone(racine / ecran["capture"], 540 - sens * 45, 645, 0.96, tilt, 0, 2, ecran.get("scroll", 0))
    else:
        corps += telephone(racine / ecran["capture"], 540, 635, 1.04, tilt, 0, 2, ecran.get("scroll", 0))
    texte = (
        f'<div style="position:absolute;left:{marge}px;right:{marge}px;top:84px;height:520px;display:flex;'
        f'flex-direction:column;justify-content:center;align-items:center;text-align:center;gap:22px;z-index:5">'
        f'<div class="titre" data-fit="280" data-min="54" style="font-size:96px;width:100%">{html.escape(ecran["title"])}</div>'
        f'<div class="sous" data-fit="116" data-min="26" style="font-size:38px;width:100%">{html.escape(ecran["subtitle"])}</div>'
        f'{puces_html(ecran.get("chips"), 30, centre=True)}'
        '</div>'
    )
    return page(W, H, brand, corps + texte, racine), W, H


def vue_cote(brand, ecran, racine, numero):
    """1920 x 1080 : téléphone entier (~85 % de la hauteur) d'un côté, texte court et gros de l'autre."""
    W, H = 1920, 1080
    cote = ecran.get("side") or ("left" if numero % 2 else "right")
    if cote not in ("left", "right"):
        raise ErreurManifeste(f"écran {ecran.get('slug')} : side doit valoir « left » ou « right » (reçu {cote!r})")
    titre = ecran.get("side_title") or ecran["title"]
    sous = ecran.get("side_subtitle") or ecran["subtitle"]
    tilt = float(ecran.get("tilt", -3)) / 2
    echelle = 0.85 * H / BASE_H
    haut = (H - 0.85 * H) / 2
    cx_tel = 500 if cote == "left" else W - 500
    marge = 110
    x0, x1 = (1000, W - marge) if cote == "left" else (marge, W - 1000)
    corps = telephone(racine / ecran["capture"], cx_tel, haut, echelle, tilt, 0, 2, ecran.get("scroll", 0))
    texte = (
        f'<div style="position:absolute;left:{x0}px;width:{x1 - x0}px;top:90px;height:{H - 180}px;display:flex;'
        f'flex-direction:column;justify-content:space-between;z-index:5">'
        f'<div style="flex:1;display:flex;flex-direction:column;justify-content:center;gap:40px">'
        f'<div class="titre" data-fit="560" data-lines="3" data-min="64" style="font-size:172px;width:100%">{html.escape(titre)}</div>'
        f'<div class="sous" data-fit="170" data-min="28" style="font-size:52px;width:100%">{html.escape(sous)}</div>'
        f'</div>{puces_html(ecran.get("chips"), 34)}</div>'
    )
    return page(W, H, brand, corps + texte, racine), W, H


def vue_tablette(brand, lang, ecran, racine):
    """1080 x 1920 (9:16, format accepté pour les tablettes 7 et 10 pouces) : texte en haut, tablette qui déborde en bas."""
    W, H = 1080, 1920
    marge = 76
    corps = '<div class="blob" style="width:960px;height:960px;left:60px;top:620px"></div>'
    corps += tablette(racine / ecran["capture"], 540, 640, 880, float(ecran.get("tilt", 0)), rogne_de(ecran, lang))
    texte = (
        f'<div style="position:absolute;left:{marge}px;right:{marge}px;top:84px;height:500px;display:flex;'
        f'flex-direction:column;justify-content:center;align-items:center;text-align:center;gap:22px;z-index:5">'
        f'<div class="titre" data-fit="280" data-min="54" style="font-size:96px;width:100%">{html.escape(ecran["title"])}</div>'
        f'<div class="sous" data-fit="116" data-min="26" style="font-size:38px;width:100%">{html.escape(ecran["subtitle"])}</div>'
        f'{puces_html(ecran.get("chips"), 30, centre=True)}'
        '</div>'
    )
    return page(W, H, brand, corps + texte, racine), W, H


def bloc_marque(brand, racine, langue, tagline, taille_nom, taille_acc, logo, largeur, haut_max, extra="", detail=None):
    icone = racine / brand["icon"]
    detail_html = ""
    if detail and detail != tagline:
        taille_det = max(20, round(taille_acc * 0.62))
        detail_html = f'<div class="sous" data-fit="{round(haut_max * 0.7)}" data-min="18" style="font-size:{taille_det}px;opacity:.78">{html.escape(detail)}</div>'
    return (
        f'<div style="display:flex;flex-direction:column;gap:{logo * .26:.0f}px;width:{largeur}px;z-index:5">'
        f'<div style="display:flex;align-items:center;gap:{logo * .28:.0f}px">'
        f'<img class="logo" src="{url(icone)}" style="width:{logo}px;height:{logo}px" alt="">'
        f'<div class="titre" data-fit="{taille_nom * 1.3:.0f}" data-min="30" style="font-size:{taille_nom}px">{html.escape(brand["name"])}</div></div>'
        f'<div class="accroche" data-fit="{haut_max}" data-min="22" style="font-size:{taille_acc}px">{html.escape(tagline)}</div>'
        f'{detail_html}{extra}</div>'
    )


def vue_horizontale(brand, lang, racine, W, H, telephones, largeur_texte, nom, acc, logo, ligne_sup=None, detail=None):
    """Feature graphic, bannière et image de partage : marque à gauche, téléphones coupés en bas à droite."""
    marge = round(W * 0.055)
    texte = (
        f'<div style="position:absolute;left:{marge}px;top:0;height:{H}px;display:flex;align-items:center">'
        + bloc_marque(brand, racine, lang, ligne_sup or lang["tagline"], nom, acc, logo, largeur_texte, int(H * .32),
                      extra=puces_html(lang.get("chips"), max(18, round(acc * .54))) if lang.get("chips") else "",
                      detail=detail)
        + '</div>'
    )
    return page(W, H, brand, "".join(telephones) + texte, racine), W, H


def vue_feature(brand, lang, racine):
    if lang.get("feature_tablets"):
        # Une ou deux tablettes : la première au premier plan, la seconde inclinée derrière, à droite.
        ecrans = {e["capture"]: e for e in lang.get("tablet_screens", [])}
        caps = lang["feature_tablets"][:2]
        tel = []
        if len(caps) > 1:
            tel.append(tablette(racine / caps[1], 900, 58, 230, 7, rogne_de(ecrans.get(caps[1], {}), lang), 1))
        tel.append(tablette(racine / caps[0], 700, 36, 250, -4, rogne_de(ecrans.get(caps[0], {}), lang), 2))
        return vue_horizontale(brand, lang, racine, 1024, 500, tel, 450, 58, 34, 80, detail=lang.get("social_line"))
    cap = racine / (lang.get("feature_capture") or lang["screens"][0]["capture"])
    tel = [telephone(cap, 815, 42, 0.56, -4, 0, 2)]
    return vue_horizontale(brand, lang, racine, 1024, 500, tel, 530, 58, 34, 80, detail=lang.get("social_line"))


def vue_banniere(brand, lang, racine):
    caps = [racine / c for c in (lang.get("banner_captures") or [s["capture"] for s in lang["screens"][:3]])]
    caps = (caps * 3)[:3]
    cx = 1175
    tel = [
        telephone(caps[1], cx - 250, 155, 0.50, -9, 0.20, 1),
        telephone(caps[2], cx + 250, 155, 0.50, 9, 0.20, 1),
        telephone(caps[0], cx, 55, 0.65, 0, 0, 3),
    ]
    return vue_horizontale(brand, lang, racine, 1600, 720, tel, 660, 80, 44, 96, detail=lang.get("social_line"))


def vue_social(brand, lang, racine):
    caps = [racine / c for c in (lang.get("banner_captures") or [s["capture"] for s in lang["screens"][:2]])]
    caps = (caps * 2)[:2]
    tel = [
        telephone(caps[1], 1010, 150, 0.46, 5, 0.12, 1),
        telephone(caps[0], 880, 88, 0.5, -4, 0, 2),
    ]
    lg = dict(lang, chips=None)
    return vue_horizontale(brand, lg, racine, 1200, 630, tel, 560, 66, 30, 84, ligne_sup=lang["social_line"])


# ---------------------------------------------------------------- rendu

def rendre(html_txt, W, H, sortie: Path, tmp: Path):
    source = tmp / (sortie.stem + ".html")
    source.write_text(html_txt, encoding="utf-8")
    cmd = [
        CHROME, "--headless=new", f"--screenshot={sortie}", f"--window-size={W},{H}", "--hide-scrollbars",
        "--force-device-scale-factor=1", "--allow-file-access-from-files", "--disable-gpu",
        "--virtual-time-budget=4000", f"--user-data-dir={tmp / 'profil'}", source.as_uri(),
    ]
    res = subprocess.run(cmd, capture_output=True, text=True, timeout=120)
    if not sortie.exists():
        raise RuntimeError(f"Chrome n'a pas produit {sortie.name}\n{res.stderr[-600:]}")
    dims = dimensions_png(sortie)
    if dims != (W, H):
        raise RuntimeError(f"{sortie.name} : {dims[0]}x{dims[1]} au lieu de {W}x{H}")
    print(f"  {sortie.name} {W}x{H}")


def valider(manifeste, racine: Path):
    for cle in ("brand", "langs"):
        if cle not in manifeste:
            raise ErreurManifeste(f"manifeste : clé « {cle} » absente")
    brand = manifeste["brand"]
    for cle in ("name", "bg1", "bg2", "accent", "onBg", "icon", "font"):
        if cle not in brand:
            raise ErreurManifeste(f"manifeste : brand.{cle} absent")
    for chemin in (brand["icon"], brand["font"]["file"]):
        if not (racine / chemin).is_file():
            raise ErreurManifeste(f"fichier introuvable : {racine / chemin}")


def verifier_captures(lang, code, racine: Path):
    vues = set()
    for s in lang["screens"]:
        for cle in ("capture", "second"):
            if s.get(cle):
                vues.add(s[cle])
    vues.update(lang.get("banner_captures", []))
    if lang.get("feature_capture"):
        vues.add(lang["feature_capture"])
    tablettes = {s["capture"] for s in lang.get("tablet_screens", [])} | set(lang.get("feature_tablets", []))
    for rel in sorted(tablettes):
        p = racine / rel
        if not p.is_file():
            raise ErreurManifeste(f"[{code}] capture tablette introuvable : {p}")
        if dimensions_png(p)[0] < LARGEUR_MIN_CAPTURE:
            raise ErreurManifeste(f"[{code}] capture tablette trop petite : {p}")
    for rel in sorted(vues):
        p = racine / rel
        if not p.is_file():
            raise ErreurManifeste(f"[{code}] capture introuvable : {p}")
        w, h = dimensions_png(p)
        if w < LARGEUR_MIN_CAPTURE:
            raise ErreurManifeste(
                f"[{code}] capture trop petite : {p} fait {w}x{h} (minimum {LARGEUR_MIN_CAPTURE} px de large, "
                "le générateur n'agrandit jamais une capture). Régénérez-la en pleine résolution.")
        if abs(h / w - 2340 / 1080) > 0.08:
            print(f"AVERTISSEMENT [{code}] {rel} : ratio {w}x{h} différent de 1080x2340, l'image sera recadrée",
                  file=sys.stderr)


def main():
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ap.add_argument("--app-dir", required=True, type=Path, help="dépôt de l'appli (contient docs/marketing/manifest.json)")
    ap.add_argument("--lang", action="append", help="langue à produire (défaut : toutes celles du manifeste)")
    ap.add_argument("--only", help="ne produire que les fichiers dont le nom contient cette chaîne")
    ap.add_argument("--out-dir", type=Path,
                    help="dossier de sortie (défaut : <appli>/docs/marketing/out) ; un sous-dossier par langue")
    ap.add_argument("--no-side", action="store_true", help="ne pas produire les visuels côté (side_NN_*.png, 1920x1080)")
    args = ap.parse_args()

    racine = args.app_dir.resolve()
    chemin_manifeste = racine / "docs" / "marketing" / "manifest.json"
    if not chemin_manifeste.is_file():
        sys.exit(f"manifeste introuvable : {chemin_manifeste}")
    if not Path(CHROME).exists():
        sys.exit(f"Chrome introuvable : {CHROME}")
    try:
        manifeste = json.loads(chemin_manifeste.read_text(encoding="utf-8"))
        valider(manifeste, racine)
        brand = manifeste["brand"]
        print(f"{brand['name']}")
        verifier_contraste(brand)
        langues = args.lang or list(manifeste["langs"])
        for code in langues:
            if code not in manifeste["langs"]:
                raise ErreurManifeste(f"langue absente du manifeste : {code}")
            verifier_captures(manifeste["langs"][code], code, racine)
    except ErreurManifeste as e:
        sys.exit(f"ERREUR : {e}")

    with tempfile.TemporaryDirectory(prefix="pilmil-marketing-") as t:
        tmp = Path(t)
        for code in langues:
            lang = manifeste["langs"][code]
            sortie = (args.out_dir.resolve() if args.out_dir else racine / "docs" / "marketing" / "out") / code
            sortie.mkdir(parents=True, exist_ok=True)
            print(f"[{code}]")
            travaux = []
            for i, ecran in enumerate(lang["screens"], 1):
                travaux.append((f"store_{i:02d}_{ecran['slug']}.png", lambda e=ecran: vue_store(brand, e, racine)))
            for i, ecran in enumerate(lang.get("tablet_screens", []), 1):
                travaux.append((f"tablet_{i:02d}_{ecran['slug']}.png",
                                lambda e=ecran: vue_tablette(brand, lang, e, racine)))
            if not args.no_side:
                for i, ecran in enumerate(lang["screens"], 1):
                    travaux.append((f"side_{i:02d}_{ecran['slug']}.png",
                                    lambda e=ecran, n=i: vue_cote(brand, e, racine, n)))
            travaux += [
                ("feature_graphic.png", lambda: vue_feature(brand, lang, racine)),
                ("readme_banner.png", lambda: vue_banniere(brand, lang, racine)),
                ("social.png", lambda: vue_social(brand, lang, racine)),
            ]
            for nom, construire in travaux:
                if args.only and args.only not in nom:
                    continue
                contenu, W, H = construire()
                rendre(contenu, W, H, sortie / nom, tmp)
    print("Terminé.")


if __name__ == "__main__":
    main()
