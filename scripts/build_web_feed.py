#!/usr/bin/env python3
"""
Générateur de flux temps réel pour la version site web FuitePulse (GitHub Pages).
Interroge uniquement les 41 sources vérifiées de app/src/main/assets/sources_catalog.json,
traduit automatiquement en français, extrait les images et fusionne avec l'encyclopédie
historique 1971 -> 2026 (y compris l'intégralité des 1 067+ fuites Have I Been Pwned).
"""
import concurrent.futures
import email.utils
import hashlib
import html
import json
import os
import re
import ssl
import time
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from datetime import datetime, timezone

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CATALOG_PATH = os.path.join(ROOT, "app", "src", "main", "assets", "sources_catalog.json")
HIST_KT_PATH = os.path.join(ROOT, "app", "src", "main", "java", "com", "fuitepulse", "android", "data", "HistoricalBreaches.kt")
OUT_PATH = os.path.join(ROOT, "docs", "data", "feed.json")
CACHE_PATH = os.path.join(ROOT, "scripts", "fr_cache.json")

CTX = ssl.create_default_context()
UA = "FuitePulseWeb/1.4 (GitHubPages; DataBreachMonitor)"

DATA_CLASS_FR = {
    "email addresses": "Adresses e-mail",
    "passwords": "Mots de passe",
    "usernames": "Identifiants",
    "phone numbers": "Numéros de téléphone",
    "physical addresses": "Adresses postales",
    "names": "Noms & Prénoms",
    "ip addresses": "Adresses IP",
    "dates of birth": "Dates de naissance",
    "credit cards": "Cartes bancaires",
    "private messages": "Messages privés",
    "geographic locations": "Localisations",
    "genders": "Genre",
    "social security numbers": "Numéros de Sécurité sociale",
    "government issued ids": "Pièces d'identité",
    "financial transactions": "Transactions financières",
    "bank account numbers": "IBAN / Comptes bancaires",
    "auth tokens": "Jetons d'authentification",
    "chat logs": "Historiques de discussion",
    "purchases": "Historiques d'achats",
    "employers": "Employeurs",
    "job titles": "Intitulés de poste",
    "device information": "Infos appareil",
    "browser user agent details": "Navigateur",
    "social media profiles": "Réseaux sociaux",
    "passport numbers": "Numéros de passeport",
    "driver's licenses": "Permis de conduire",
    "security questions and answers": "Questions de sécurité",
    "payment histories": "Historiques de paiement",
    "payment methods": "Moyens de paiement",
    "personal health data": "Données de santé",
    "health insurance information": "Assurance santé",
    "avatars": "Avatars",
    "bios": "Biographies",
    "website activity": "Activité web",
    "spoken languages": "Langues parlées",
    "time zones": "Fuseaux horaires",
    "nationalities": "Nationalités",
    "historical passwords": "Anciens mots de passe",
    "password hints": "Indices mot de passe",
    "credit card cvv": "Cryptogrammes CVV",
    "partial credit card data": "Données partielles CB",
    "sms messages": "Messages SMS",
    "email messages": "Messages e-mail",
    "mac addresses": "Adresses MAC",
    "imei numbers": "Numéros IMEI",
    "pins": "Codes PIN",
    "photos": "Photos",
    "profile photos": "Photos de profil",
}

COUNTRY_FR = {
    "FR": "France", "US": "États-Unis", "GB": "Royaume-Uni", "UK": "Royaume-Uni",
    "DE": "Allemagne", "ES": "Espagne", "IT": "Italie", "PT": "Portugal",
    "BE": "Belgique", "CH": "Suisse", "CA": "Canada", "NL": "Pays-Bas",
    "BR": "Brésil", "AU": "Australie", "JP": "Japon", "IN": "Inde",
    "PL": "Pologne", "SE": "Suède", "NO": "Norvège", "DK": "Danemark",
}

BREACH_KW = [
    "fuite", "fuites", "breach", "leak", "leaked", "ransomware", "rançongiciel",
    "pirat", "données", "compromis", "exfiltr", "stolen", "base de données",
    "database", "hack", "pwned", "exposed", "violation", "cyberattaque",
    "cyberattack", "extortion", "dark web", "stealer", "credential", "victime", "cnil"
]
STRICT_CYBER_KW = [
    "fuite", "fuites", "breach", "leak", "leaked", "ransomware", "rançongiciel",
    "cyber", "pirat", "hack", "malware", "botnet", "phishing", "hameçonnage",
    "ddos", "dark web", "darkweb", "exfiltr", "données personnelles", "personal data",
    "data protection", "protection des données", "violation de données", "rgpd", "gdpr",
    "infostealer", "stealer", "trojan", "cheval de troie", "zero-day", "0-day",
    "cve-", "vulnérabilité", "vulnerability", "faille", "intrusion", "compromis",
    "extortion", "extorsion", "credential", "mot de passe", "password", "spyware",
    "logiciel espion", "backdoor", "porte dérobée", "arnaque", "scam", "pwned",
    "base de données", "database", "sécurité informatique", "anssi", "cert-fr"
]
CRIT_KW = ["million", "milliards", "massive", "critique", "critical", "ransomware", "zero-day", "banque", "santé"]


def load_tr_cache():
    if os.path.exists(CACHE_PATH):
        try:
            with open(CACHE_PATH, "r", encoding="utf-8") as f:
                return json.load(f)
        except Exception:
            pass
    return {}


def save_tr_cache(cache):
    try:
        trimmed = dict(list(cache.items())[-1200:])
        with open(CACHE_PATH, "w", encoding="utf-8") as f:
            json.dump(trimmed, f, ensure_ascii=False)
    except Exception:
        pass


TR_CACHE = load_tr_cache()


SPONSORED_MARKERS = [
    "sponsored:", "[sponsored]", "sponsored post", "sponsored content", "sponsored by",
    "sponsorisé", "publi-rédactionnel", "publirédactionnel", "contenu partenaire",
    "partner content", "webinar:", "advertisement", "promoted"
]


def is_sponsored_item(title, desc, cats):
    tl = (title or "").lower()
    cl = " ".join(cats or []).lower()
    dl = strip_html(desc or "")[:180].lower()
    if "state-sponsored" in tl or "state sponsored" in tl:
        return False
    return any(m in tl or m in cl or dl.startswith(m) for m in SPONSORED_MARKERS)


def pre_normalize_terms(text):
    t = re.sub(r"nation[-\s]state[-\s]sponsored", "backed by a nation-state", text, flags=re.I)
    t = re.sub(r"state[-\s]sponsored", "backed by a state", t, flags=re.I)
    t = re.sub(r"government[-\s]sponsored", "backed by a government", t, flags=re.I)
    return t


def post_polish_fr(text):
    t = re.sub(r"sponsorisés?\s+par\s+(?:un\s+|l['’])État", "soutenu par un État", text, flags=re.I)
    t = re.sub(r"sponsorisées?\s+par\s+(?:un\s+|l['’])État", "soutenue par un État", t, flags=re.I)
    t = re.sub(r"parrainés?\s+par\s+(?:un\s+|l['’])État", "soutenu par un État", t, flags=re.I)
    t = re.sub(r"sponsorisation\s+étatique", "soutien étatique", t, flags=re.I)
    return t


def translate_fr(text):
    clean = pre_normalize_terms((text or "").strip())
    if len(clean) < 4:
        return clean
    key = hashlib.sha256(clean.encode("utf-8")).hexdigest()[:16]
    if key in TR_CACHE:
        return post_polish_fr(TR_CACHE[key])
    try:
        q = urllib.parse.quote(clean[:900])
        url = f"https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=fr&dt=t&q={q}"
        req = urllib.request.Request(url, headers={"User-Agent": UA})
        with urllib.request.urlopen(req, timeout=7, context=CTX) as r:
            data = json.loads(r.read().decode("utf-8", errors="replace"))
            out = "".join(seg[0] for seg in data[0] if seg and seg[0]).strip()
            if out:
                out = post_polish_fr(out)
                TR_CACHE[key] = out
                return out
    except Exception:
        pass
    return post_polish_fr(clean)


def strip_html(raw):
    if not raw:
        return ""
    s = re.sub(r"<br\s*/?>", "\n", raw, flags=re.I)
    s = re.sub(r"</p\s*>", "\n\n", s, flags=re.I)
    s = re.sub(r"<[^>]+>", " ", s)
    s = html.unescape(s)
    s = re.sub(r"[ \t]+", " ", s)
    s = re.sub(r"\n{3,}", "\n\n", s)
    return s.strip()


def parse_date_ms(raw):
    if not raw:
        return int(time.time() * 1000)
    raw = raw.strip()
    try:
        dt = email.utils.parsedate_to_datetime(raw)
        if dt.tzinfo is None:
            dt = dt.replace(tzinfo=timezone.utc)
        return int(dt.timestamp() * 1000)
    except Exception:
        pass
    for fmt in ("%Y-%m-%dT%H:%M:%SZ", "%Y-%m-%dT%H:%M:%S%z", "%Y-%m-%d %H:%M:%S", "%Y-%m-%d"):
        try:
            dt = datetime.strptime(raw[:25], fmt)
            if dt.tzinfo is None:
                dt = dt.replace(tzinfo=timezone.utc)
            return int(dt.timestamp() * 1000)
        except Exception:
            pass
    m = re.search(r"(\d{4}-\d{2}-\d{2})", raw)
    if m:
        dt = datetime.strptime(m.group(1), "%Y-%m-%d").replace(tzinfo=timezone.utc)
        return int(dt.timestamp() * 1000)
    return int(time.time() * 1000)


def extract_og_image(url):
    if not url or not url.startswith("https://"):
        return None
    try:
        req = urllib.request.Request(url, headers={"User-Agent": UA})
        with urllib.request.urlopen(req, timeout=6, context=CTX) as r:
            head = r.read(30000).decode("utf-8", errors="ignore")
            for pat in [
                r'<meta[^>]+property=["\']og:image["\'][^>]+content=["\']([^"\']+)["\']',
                r'<meta[^>]+content=["\']([^"\']+)["\'][^>]+property=["\']og:image["\']',
                r'<meta[^>]+name=["\']twitter:image["\'][^>]+content=["\']([^"\']+)["\']',
            ]:
                m = re.search(pat, head, re.I)
                if m:
                    img = html.unescape(m.group(1).strip())
                    if img.startswith("//"):
                        img = "https:" + img
                    elif img.startswith("/"):
                        img = urllib.parse.urljoin(url, img)
                    if img.startswith("https://"):
                        return img
    except Exception:
        pass
    return None


def parse_historical_kt():
    """Réutilise exactement les 29 jalons 1971-2025 rédigés dans HistoricalBreaches.kt."""
    with open(HIST_KT_PATH, "r", encoding="utf-8") as f:
        src = f.read()

    items = []
    blocks = src.split("milestone(")[1:]
    for blk in blocks:
        def grab(field):
            m = re.search(rf'{field}\s*=\s*"((?:[^"\\]|\\.)*)"', blk)
            return m.group(1).replace('\\"', '"').replace("\\n", "\n") if m else ""

        def grab_long(field):
            m = re.search(rf"{field}\s*=\s*([0-9_]+)L", blk)
            return int(m.group(1).replace("_", "")) if m else None

        def grab_list(field):
            m = re.search(rf"{field}\s*=\s*listOf\((.*?)\)", blk, re.S)
            if not m:
                return []
            return re.findall(r'"([^"]+)"', m.group(1))

        def grab_sev():
            m = re.search(r"severity\s*=\s*BreachSeverity\.(\w+)", blk)
            return m.group(1) if m else "HIGH"

        hid = grab("id")
        if not hid:
            continue
        date_iso = grab("dateIso")
        ts = parse_date_ms(date_iso)
        domain = grab("domain")
        items.append({
            "id": f"hist_{hid}",
            "title": grab("title"),
            "summary": grab("summary"),
            "fullArticle": grab("article"),
            "sourceId": "archives_histoire",
            "sourceName": "Archives Historiques FuitePulse",
            "sourceShortName": "Archives",
            "sourceTier": "A",
            "category": "HISTORY",
            "severity": grab_sev(),
            "publishedAtMillis": ts,
            "breachDateMillis": ts,
            "imageUrl": f"https://www.google.com/s2/favicons?domain={domain}&sz=128",
            "fallbackLogoUrl": f"https://www.google.com/s2/favicons?domain={domain}&sz=128",
            "isLogoImage": True,
            "affectedCount": grab_long("affectedCount"),
            "dataClasses": grab_list("dataClasses"),
            "countryOrTag": grab("country"),
            "isDirectBreach": True,
            "isVerified": True,
            "isHistoricalMilestone": True,
            "isTranslated": False,
        })
    return items


def fetch_source(source):
    url = source["url"]
    try:
        req = urllib.request.Request(url, headers={"User-Agent": UA})
        with urllib.request.urlopen(req, timeout=12, context=CTX) as r:
            max_b = 4_000_000
            raw = r.read(max_b).decode("utf-8", errors="replace")
    except Exception as e:
        return ({"sourceId": source["id"], "ok": False, "itemCount": 0, "error": str(e)[:60]}, [])

    if source["feedType"] == "HIBP_JSON":
        try:
            arr = json.loads(raw)
        except Exception as e:
            return ({"sourceId": source["id"], "ok": False, "itemCount": 0, "error": str(e)[:60]}, [])

        items = []
        for dto in arr:
            added_ms = parse_date_ms(dto.get("AddedDate") or dto.get("BreachDate"))
            breach_ms = parse_date_ms(dto.get("BreachDate")) if dto.get("BreachDate") else added_ms
            title_raw = dto.get("Title") or dto.get("Name") or "Fuite"
            desc = strip_html(dto.get("Description") or "")
            count = dto.get("PwnCount") or 0
            sev = "CRITICAL" if count >= 500_000 else ("HIGH" if count >= 50_000 else "MEDIUM")
            classes = [DATA_CLASS_FR.get(c.lower(), c) for c in (dto.get("DataClasses") or [])][:10]
            dom = dto.get("Domain") or ""
            logo = dto.get("LogoPath") if (dto.get("LogoPath") or "").startswith("https://") else None
            fav = f"https://www.google.com/s2/favicons?domain={dom}&sz=128" if dom else f"https://www.google.com/s2/favicons?domain={source['faviconDomain']}&sz=128"
            items.append({
                "id": f"hibp_{dto.get('Name') or hashlib.sha256(title_raw.encode()).hexdigest()[:10]}",
                "title": f"Fuite confirmée : {title_raw}",
                "summary": desc or "Violation de données vérifiée sur Have I Been Pwned.",
                "fullArticle": desc or "Violation de données vérifiée sur Have I Been Pwned.",
                "sourceId": source["id"],
                "sourceName": source["name"],
                "sourceShortName": source["shortName"],
                "sourceTier": source["tier"],
                "category": source["category"],
                "severity": sev,
                "publishedAtMillis": added_ms,
                "breachDateMillis": breach_ms,
                "imageUrl": logo or fav,
                "fallbackLogoUrl": fav,
                "isLogoImage": True,
                "affectedCount": count if count > 0 else None,
                "dataClasses": classes,
                "countryOrTag": dom or None,
                "isDirectBreach": True,
                "isVerified": bool(dto.get("IsVerified")),
                "isHistoricalMilestone": False,
                "needsTr": True,
                "isTranslated": False,
            })
        items.sort(key=lambda x: x["publishedAtMillis"], reverse=True)
        return ({"sourceId": source["id"], "ok": True, "itemCount": len(items)}, items)

    # RSS / Atom
    items = []
    try:
        root = ET.fromstring(raw.lstrip("\ufeff \n\r\t"))
    except Exception:
        # Fallback regex if truncated XML
        return ({"sourceId": source["id"], "ok": False, "itemCount": 0, "error": "XML partiel"}, [])

    def local_tag(tag):
        return tag.split("}", 1)[-1].lower()

    entries = [el for el in root.iter() if local_tag(el.tag) in ("item", "entry")]
    is_bonjour = "bonjourlafuite" in url.lower()
    is_ransom = "ransomware.live" in url.lower()
    is_cert_alerte = "cert.ssi.gouv.fr/alerte" in url.lower()
    limit = 35 if (is_bonjour or is_ransom) else 15

    for entry in entries[:limit]:
        title = link = desc = content = pub = guid = ""
        img = None
        cats = []
        for ch in entry:
            t = local_tag(ch.tag)
            txt = (ch.text or "").strip()
            if t == "title" and not title:
                title = txt
            elif t == "link":
                href = ch.attrib.get("href", "").strip()
                rel = ch.attrib.get("rel", "")
                if href and (not rel or rel == "alternate"):
                    link = href
                elif txt and not link:
                    link = txt
            elif t in ("description", "summary") and not desc:
                desc = txt
            elif t in ("encoded", "content") and len(txt) > len(content):
                content = txt
            elif t in ("pubdate", "published", "updated", "date") and not pub:
                pub = txt
            elif t in ("guid", "id") and not guid:
                guid = txt
            elif t == "category":
                c = ch.attrib.get("term") or txt
                if c:
                    cats.append(c.strip())
            elif t in ("enclosure", "content", "thumbnail", "image") and not img:
                u = ch.attrib.get("url") or ch.attrib.get("href") or ""
                tp = ch.attrib.get("type", "")
                if u.startswith("https://") and (tp.startswith("image/") or re.search(r"\.(png|jpe?g|webp)(\?|$)", u, re.I)):
                    img = u

        clean_title = re.sub(r"^[🟢🔴🟡🟠🏴‍☠️\s]+", "", strip_html(title).replace("\u00a0", " ")).strip()
        if not clean_title or is_sponsored_item(clean_title, desc, cats):
            continue

        if not img:
            m_img = re.search(r'<img[^>]+src=["\'](https?://[^"\']+)["\']', content or desc, re.I)
            if m_img and "gravatar" not in m_img.group(1) and "pixel" not in m_img.group(1):
                img = m_img.group(1).replace("http://", "https://", 1)

        classes = []
        if is_bonjour:
            classes = [strip_html(x) for x in re.findall(r"<li[^>]*>(.*?)</li>", desc, re.I | re.S) if strip_html(x)]

        rich = content if len(content) > len(desc) else desc
        full_text = strip_html(rich)
        full_text = re.sub(r"\[AI generated\]\s*N/A", "Nouvelle victime publiée sur un site de fuite rançongiciel.", full_text, flags=re.I)
        full_text = re.sub(r"\[AI generated\]\s*", "", full_text, flags=re.I).strip()

        if is_bonjour and classes:
            clean_summary = "Données exposées : " + " • ".join(classes)
            full_article = (
                f"Une nouvelle fuite de données touchant « {clean_title} » a été recensée par l'observatoire français Bonjour la Fuite.\n\n"
                f"Les catégories de données potentiellement exposées incluent : {', '.join(classes)}.\n\n"
                "Si vous êtes concerné, méfiez-vous des tentatives d'hameçonnage (e-mails, SMS ou faux conseillers) et renouvelez vos mots de passe."
            )
        else:
            clean_summary = full_text[:380] or f"Alerte publiée par {source['name']}."
            full_article = full_text[:2800] or clean_summary

        display_title = clean_title
        if is_bonjour:
            display_title = f"Fuite FR : {clean_title}"
        elif is_ransom:
            mr = re.match(r"^(.+?)\s+has\s+just\s+published\s+a\s+new\s+victim\s*:\s*(.+)$", clean_title, re.I)
            if mr:
                display_title = f"Rançongiciel {mr.group(1).strip()} : nouvelle victime publiée ({mr.group(2).strip()})"

        comb = f"{display_title} {clean_summary} {' '.join(cats)}".lower()
        is_pure_cyber = (
            bool(source.get("breachDedicated"))
            or source["category"] in ("THREAT_INTEL", "RANSOMWARE")
            or any(tag in source["name"].upper() for tag in ("CERT", "CISA", "CIRCL"))
        )
        if not is_pure_cyber and not any(k in comb for k in STRICT_CYBER_KW):
            continue

        is_breach = bool(source.get("breachDedicated")) or any(k in comb for k in BREACH_KW)
        if is_ransom or is_cert_alerte or any(k in comb for k in CRIT_KW):
            sev = "CRITICAL"
        elif is_bonjour or is_breach:
            sev = "HIGH"
        elif source["category"] == "OFFICIAL":
            sev = "MEDIUM"
        else:
            sev = "INFO"

        ts = parse_date_ms(pub)
        tag_raw = next((c for c in cats if 2 <= len(c) <= 16 and c.lower() != "leak"), None)
        tag_fr = COUNTRY_FR.get(tag_raw.upper(), tag_raw) if tag_raw else None
        sid = hashlib.sha256((guid or link or clean_title).encode("utf-8")).hexdigest()[:12]
        fav = f"https://www.google.com/s2/favicons?domain={source['faviconDomain']}&sz=128"

        items.append({
            "id": f"{source['id']}_{sid}",
            "title": display_title,
            "summary": clean_summary,
            "fullArticle": full_article,
            "sourceId": source["id"],
            "sourceName": source["name"],
            "sourceShortName": source["shortName"],
            "sourceTier": source["tier"],
            "category": source["category"],
            "severity": sev,
            "publishedAtMillis": ts,
            "breachDateMillis": ts,
            "imageUrl": img,
            "fallbackLogoUrl": fav,
            "isLogoImage": False,
            "affectedCount": None,
            "dataClasses": classes[:10],
            "countryOrTag": tag_fr,
            "isDirectBreach": is_breach,
            "isVerified": source["tier"] == "A",
            "isHistoricalMilestone": False,
            "_articleLink": link,
            "needsTr": source["language"] != "FR",
            "isTranslated": False,
        })

    return ({"sourceId": source["id"], "ok": True, "itemCount": len(items)}, items)


def main():
    with open(CATALOG_PATH, "r", encoding="utf-8") as f:
        sources = json.load(f)

    historical = parse_historical_kt()
    statuses = {}
    live_pool = []
    archive_pool = list(historical)

    with concurrent.futures.ThreadPoolExecutor(max_workers=12) as ex:
        futs = [ex.submit(fetch_source, s) for s in sources]
        for fut in concurrent.futures.as_completed(futs):
            st, items = fut.result()
            statuses[st["sourceId"]] = st
            src = next(x for x in sources if x["id"] == st["sourceId"])
            if src["feedType"] == "HIBP_JSON":
                live_pool.extend(items[:55])
                archive_pool.extend(items)
            else:
                live_pool.extend(items)
                archive_pool.extend(items)

    # Deduplicate
    seen_live = set()
    live_items = []
    for it in sorted(live_pool, key=lambda x: x["publishedAtMillis"], reverse=True):
        if it["id"] not in seen_live:
            seen_live.add(it["id"])
            live_items.append(it)
    live_items = live_items[:220]

    # Enrich missing images via og:image for top 35 live items
    def enrich_img(it):
        if not it.get("imageUrl") and it.get("_articleLink"):
            found = extract_og_image(it["_articleLink"])
            if found:
                it["imageUrl"] = found

    with concurrent.futures.ThreadPoolExecutor(max_workers=10) as ex:
        list(ex.map(enrich_img, [x for x in live_items[:40] if not x.get("imageUrl")]))

    # Translate top 90 non-French live items into French (cached in scripts/fr_cache.json)
    to_translate = [x for x in live_items[:95] if x.get("needsTr") and not x.get("isTranslated")]

    def tr_item(it):
        orig_t = it["title"]
        orig_s = it["summary"]
        tr_t = translate_fr(orig_t)
        tr_s = translate_fr(orig_s)
        tr_full = translate_fr(it["fullArticle"][:1200]) if it.get("fullArticle") else tr_s
        if tr_t != orig_t or tr_s != orig_s:
            it["originalTitle"] = orig_t
            it["originalSummary"] = orig_s
            it["title"] = tr_t
            it["summary"] = tr_s
            it["fullArticle"] = tr_full
            it["isTranslated"] = True
        it["needsTr"] = False

    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as ex:
        list(ex.map(tr_item, to_translate))

    save_tr_cache(TR_CACHE)

    # Sync translated live items into archive pool & strip private helper keys
    live_by_id = {x["id"]: x for x in live_items}
    seen_arch = set()
    archive_items = []
    for it in sorted(archive_pool, key=lambda x: x["breachDateMillis"], reverse=True):
        if it["id"] in seen_arch:
            continue
        seen_arch.add(it["id"])
        merged = live_by_id.get(it["id"], it)
        clean = {k: v for k, v in merged.items() if not k.startswith("_") and k != "needsTr"}
        archive_items.append(clean)

    live_clean = [{k: v for k, v in it.items() if not k.startswith("_") and k != "needsTr"} for it in live_items]

    # Add 4 reference-only portals from the user's list (clearly flagged as portails web sans RSS)
    reference_portals = [
        {
            "id": "ref_california_ag",
            "name": "California Attorney General",
            "shortName": "California AG",
            "category": "OFFICIAL",
            "language": "INTL",
            "tier": "A",
            "description": "Notifications officielles de fuites (Californie, portail légal sans flux RSS natif) — Fiabilité niveau A.",
            "webOnly": True,
        },
        {
            "id": "ref_itrc",
            "name": "Identity Theft Resource Center (ITRC)",
            "shortName": "ITRC",
            "category": "VERIFIED_BREACHES",
            "language": "INTL",
            "tier": "A",
            "description": "Base de fuites déclarées (ONG US, portail protégé sans flux RSS public) — Fiabilité niveau A.",
            "webOnly": True,
        },
        {
            "id": "ref_leaked_fyi",
            "name": "Leaked.fyi",
            "shortName": "Leaked.fyi",
            "category": "VERIFIED_BREACHES",
            "language": "INTL",
            "tier": "C",
            "description": "Suivi des fuites documentées (agrégateur secondaire sans flux RSS, à recouper) — Fiabilité niveau C.",
            "webOnly": True,
        },
        {
            "id": "ref_wasithacked",
            "name": "Was it hacked?",
            "shortName": "WasItHacked",
            "category": "VERIFIED_BREACHES",
            "language": "INTL",
            "tier": "C",
            "description": "Historique des incidents par entreprise (source commerciale secondaire sans RSS, à recouper) — Fiabilité niveau C.",
            "webOnly": True,
        },
    ]

    payload = {
        "generatedAtMillis": int(time.time() * 1000),
        "sources": sources,
        "referencePortals": reference_portals,
        "statuses": statuses,
        "liveItems": live_clean,
        "archiveItems": archive_items,
    }

    os.makedirs(os.path.dirname(OUT_PATH), exist_ok=True)
    with open(OUT_PATH, "w", encoding="utf-8") as f:
        json.dump(payload, f, ensure_ascii=False, separators=(",", ":"))

    sz_kb = os.path.getsize(OUT_PATH) / 1024
    ok_count = sum(1 for s in statuses.values() if s["ok"])
    print(f"Generated {OUT_PATH} ({sz_kb:.1f} KB): {ok_count}/{len(sources)} sources OK, {len(live_clean)} live, {len(archive_items)} archive (1971-2026)")


if __name__ == "__main__":
    main()
