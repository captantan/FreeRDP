#!/usr/bin/env python3
# SPDX-License-Identifier: Apache-2.0
#
# captantan fork: the translation check of the compile check (roadmap 8.2), run by
# .github/workflows/captantan-android.yml before the build. It reads the resource XML only, so
# it can also be run by hand from the repository root before pushing:
#
#     python3 .github/captantan/check_translations.py
#
# A shipped language is one with freeRDPCore/src/main/res/values-<lang>/captantan_strings.xml.
# For each shipped language it asserts that:
# - every translatable name of the English files (the fork's values/captantan_strings.xml,
#   upstream's values/strings.xml, the app module's values/strings.xml) has a translation, with
#   the same format arguments (number, order of positions, type, %%), arrays with the same number
#   of items, plurals with the language's quantity classes; arrays whose items are all @string
#   references need none (they resolve to the translated strings);
# - no name is defined twice, no fork translation names a string English no longer has (two files of one folder fail the resource merge; a name in both
#   modules would shadow one of them), no stored value (translatable="false", the *_values
#   arrays) is translated in a fork file, and no apostrophe or quote is left unescaped;
# and that aFreeRDP's res/xml/captantan_locales_config.xml lists exactly English plus the shipped
# languages, and the app manifest names it. CAPTANTAN.md, "Translations (package 8.2)", says
# how to add a string or a language.

import glob
import os
import re
import sys
import xml.etree.ElementTree as ET

STUDIO = "client/Android/Studio"
CORE = f"{STUDIO}/freeRDPCore/src/main/res"
APP = f"{STUDIO}/aFreeRDP/src/main/res"
LOCALES_CONFIG = f"{APP}/xml/captantan_locales_config.xml"
MANIFEST = f"{STUDIO}/aFreeRDP/src/main/AndroidManifest.xml"
ANDROID = "{http://schemas.android.com/apk/res/android}"
HOWTO = 'see CAPTANTAN.md, "Translations (package 8.2)"'

# Where a translation of each English file goes (the upstream translation files are never edited).
ENGLISH = [
    (f"{CORE}/values/captantan_strings.xml", "fork", "{core}/values-{q}/captantan_strings.xml"),
    (f"{CORE}/values/strings.xml", "upstream", "{core}/values-{q}/captantan_upstream_strings.xml"),
    (f"{APP}/values/strings.xml", "app", "{app}/values-{q}/captantan_strings.xml"),
]
# The plural quantity classes Android (CLDR) uses for integers in each language; "other" for
# any language not listed. Add a line when adding a language.
QUANTITIES = {
    "it": {"one", "many", "other"},
    "es": {"one", "many", "other"},
    "fr": {"one", "many", "other"},
    "pt-rBR": {"one", "many", "other"},
    "de": {"one", "other"},
}
FORMAT = re.compile(r"%(?:\d+\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z%]")

errors = []


def error(message):
    errors.append(message)
    print(f"::error::{message}")


def load(path):
    """name -> (kind, value, translatable); value is a str, a list of items or a dict of quantities."""
    out = {}
    root = ET.parse(path).getroot()
    for e in root:
        name = e.get("name")
        translatable = e.get("translatable") != "false"
        if e.tag == "string":
            out[name] = ("string", "".join(e.itertext()), translatable)
        elif e.tag in ("string-array", "array"):
            out[name] = ("array", ["".join(i.itertext()) for i in e.findall("item")], translatable)
        elif e.tag == "plurals":
            out[name] = ("plurals", {i.get("quantity"): "".join(i.itertext()) for i in e.findall("item")}, translatable)
    return out


def check_escapes(path):
    raw = open(path, encoding="utf-8").read()
    raw = re.sub(r"<!--.*?-->", "", raw, flags=re.S)
    for m in re.finditer(r"<(string|item)(?=[\s>])[^>]*>(.*?)</\1>", raw, flags=re.S):
        inner = m.group(2)
        if len(inner) >= 2 and inner.startswith('"') and inner.endswith('"'):
            continue
        if re.search(r"(?<!\\)'", inner):
            error(f"{path}: unescaped apostrophe in {inner[:60]!r}: write \\' (aapt rejects or drops it)")
        if re.search(r'(?<!\\)"', inner):
            error(f"{path}: unescaped quote in {inner[:60]!r}: write \\\" (aapt drops a bare quote)")


def specs(text):
    return FORMAT.findall(text)


def locale_tag(qualifier):
    """A values-<qualifier> folder's language as a BCP 47 tag: it, pt-rBR -> pt-BR, b+es+419 -> es-419."""
    if qualifier.startswith("b+"):
        return "-".join(qualifier[2:].split("+"))
    return re.sub(r"-r([A-Z]{2})$", r"-\1", qualifier)


english = {}  # name -> (kind, value, translatable, origin, target pattern)
for path, origin, target in ENGLISH:
    for name, (kind, value, translatable) in load(path).items():
        if name in english and origin != "app":
            error(f"{name} is defined in two English files ({english[name][3]} and {origin})")
        # The app module overrides some upstream names; its definition is the one shipped.
        english[name] = (kind, value, translatable, origin, target)

shipped = sorted(os.path.basename(os.path.dirname(p))[len("values-"):]
                 for p in glob.glob(f"{CORE}/values-*/captantan_strings.xml"))
print(f"shipped languages: {' '.join(shipped) or 'none'}")

for q in shipped:
    found = {}  # name -> list of (module, path)
    for module, res in (("core", CORE), ("app", APP)):
        for path in sorted(glob.glob(f"{res}/values-{q}/*.xml")):
            fork_file = os.path.basename(path).startswith("captantan_")
            if fork_file:
                check_escapes(path)
            for name, (kind, value, translatable) in load(path).items():
                found.setdefault(name, []).append((module, path, kind, value, fork_file))
                en = english.get(name)
                if fork_file and en is None:
                    error(f"{path}: {name} is not in any English file (renamed or removed upstream or in the fork?): remove it or rename it")
                if fork_file and en is not None and not en[2]:
                    error(f"{path}: {name} is a stored value (translatable=\"false\" in English) and must not be translated: remove it")
    for name, places in found.items():
        if len(places) > 1:
            error(f"values-{q}: {name} is defined {len(places)} times ({', '.join(p[1] for p in places)}): keep one. "
                  f"If upstream's own values-{q}/strings.xml now has it, delete it from the fork's file")
    present = 0
    for name, (kind, value, translatable, origin, target) in sorted(english.items()):
        if not translatable:
            continue
        if kind == "array" and all(item.startswith("@string/") for item in value):
            continue
        where = target.format(core=CORE, app=APP, q=q)
        if name not in found:
            error(f"values-{q}: the {origin} {kind} {name} has no translation: add it to {where} ({HOWTO})")
            continue
        present += 1
        module, path, tkind, tvalue, _ = found[name][0]
        if origin == "app" and module != "app":
            error(f"{path}: {name} is overridden by the app module; its translation goes in {where}, or the library's would win")
        if tkind != kind:
            error(f"{path}: {name} is a {tkind}, in English a {kind}")
            continue
        if kind == "string":
            if specs(tvalue) != specs(value):
                error(f"{path}: {name} has the format arguments {specs(tvalue)}, English has {specs(value)}: keep them in number, position and type (%% for a literal % only where English has %%)")
            if not tvalue.strip():
                error(f"{path}: {name} is empty")
        elif kind == "array":
            if len(tvalue) != len(value):
                error(f"{path}: the array {name} has {len(tvalue)} items, English has {len(value)}: same items in the same order as its *_values array")
            for i, (t, e) in enumerate(zip(tvalue, value)):
                if not e.startswith("@") and specs(t) != specs(e):
                    error(f"{path}: item {i + 1} of {name} has the format arguments {specs(t)}, English has {specs(e)}")
        else:
            want = QUANTITIES.get(q, {"other"})
            have = set(tvalue)
            if not want <= have:
                error(f"{path}: the plurals {name} lack the quantities {sorted(want - have)} that {q} uses")
            for quantity, t in tvalue.items():
                if specs(t) != specs(value.get("other", "")):
                    error(f"{path}: {name} ({quantity}) has the format arguments {specs(t)}, English 'other' has {specs(value.get('other', ''))}")
    print(f"values-{q}: {present} names translated, {len(found)} defined in all")

try:
    listed = sorted(e.get(f"{ANDROID}name") for e in ET.parse(LOCALES_CONFIG).getroot().findall("locale"))
except (OSError, ET.ParseError) as e:
    listed = None
    error(f"cannot read {LOCALES_CONFIG}: {e}")
if listed is not None:
    want = sorted(["en"] + [locale_tag(q) for q in shipped])
    if listed != want:
        error(f"{LOCALES_CONFIG} lists {listed}, the shipped languages are {want}: list English and exactly the "
              f"languages with freeRDPCore/src/main/res/values-<lang>/captantan_strings.xml, and no partial one")
if 'android:localeConfig="@xml/captantan_locales_config"' not in open(MANIFEST, encoding="utf-8").read():
    error(f"{MANIFEST} no longer names @xml/captantan_locales_config in android:localeConfig (the per-app language setting)")

if errors:
    print(f"{len(errors)} translation problem(s); {HOWTO}")
    sys.exit(1)
print("translations: every shipped language is complete, and the locale config lists exactly them")
