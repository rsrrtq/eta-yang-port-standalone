"""Validate the API-27 Eta target and inventory Yang layers without applying them."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest().upper()


def inspect(workspace):
    acceptance = workspace / "acceptance"
    target = acceptance / "eta-source-tree"
    yang = workspace / "阳家修改版3.3.0" / "补丁包"
    nexo = workspace / "三难修改版" / "Nexo-1.0.0"
    errors = []
    gradle = (target / "app/build.gradle.kts").read_text(encoding="utf-8-sig")
    for name, expected in (("minSdk", "27"), ("compileSdk", "37"), ("targetSdk", "37"),
                           ("applicationId", '"io.github.mangi.eta"'),
                           ("namespace", '"io.github.mangi.eta"')):
        match = re.search(r"^\s*" + name + r"\s*=\s*(\S+)", gradle, re.M)
        if not match or match.group(1) != expected:
            errors.append(f"Target {name} must remain {expected}")
    manifest = ET.parse(target / "app/src/main/AndroidManifest.xml").getroot()
    sdk = manifest.find("uses-sdk")
    required = {"com.itos.coui", "com.itos.coui.icons", "top.yukonga.miuix.kmp.blur"}
    actual = set((sdk.get("{http://schemas.android.com/tools}overrideLibrary", "") if sdk is not None else "").split(","))
    if not required <= actual:
        errors.append("Target Manifest lost existing compatibility overrides")
    catalog = (target / "gradle/libs.versions.toml").read_text(encoding="utf-8-sig")
    if "libs.miuix.icons" in gradle and not re.search(r"^miuix-icons\s*=", catalog, re.M):
        errors.append("libs.miuix.icons is referenced but missing from the target version catalog")

    layers = []
    owners = {}
    for patch in sorted(yang.glob("[0-9][0-9]-*.patch")):
        number = int(patch.name[:2])
        text = patch.read_text(encoding="utf-8-sig")
        paths = sorted(set(re.findall(r"^diff --git a/(.*?) b/.*$", text, re.M)))
        layers.append({"number": number, "file": patch.name, "sha256": sha256(patch), "paths": paths})
        for relative in paths:
            owners.setdefault(relative, []).append(number)
    if [layer["number"] for layer in layers] != list(range(1, 32)):
        errors.append("Yang inventory must contain exactly one layer for each of 01 through 31")

    def authority_set(path, app_id):
        root = ET.parse(path).getroot()
        android = "{http://schemas.android.com/apk/res/android}"
        return {value.replace("${applicationId}", app_id)
                for provider in root.findall("./application/provider")
                for value in provider.get(android + "authorities", "").split(";") if value}

    eta_auth = authority_set(target / "app/src/main/AndroidManifest.xml", "io.github.mangi.eta")
    nexo_auth = authority_set(nexo / "app/src/main/AndroidManifest.xml", "io.github.zhh_lgtm.nexo")
    if eta_auth & nexo_auth:
        errors.append("Eta/Nexo provider authority collision")
    nexo_gradle = (nexo / "app/build.gradle.kts").read_text(encoding="utf-8-sig")
    if not re.search(r'applicationId\s*=\s*"io.github.zhh_lgtm.nexo"', nexo_gradle):
        errors.append("Nexo must retain its separate applicationId")
    selected_ports = [
        {"layer": 3, "status": "ported-subset", "scope": "actionable context-overflow message suggests compacting context or starting a new conversation; no automatic downgrade/trimming imported"},
        {"layer": 4, "status": "privacy-safe-subset", "scope": "bounded private crash records; stack and environment only; no exception message or logcat"},
        {"layer": 5, "status": "ported-subset", "scope": "runtime attach replay omits rendered text deltas; newest attachment takes over live events; original run keeps terminal result delivery; mutating tools serialize behind AgentToolGate while read-only, waiting, network and subagent orchestration calls stay concurrent"},
        {"layer": 6, "status": "ported-subset", "scope": "feature self-check page in Settings > About covering permissions, data/storage and confirmed built-in features; recent-session capsule list not imported"},
        {"layer": 8, "status": "ported-subset", "scope": "crash records expire after seven days in addition to the ten-file cap; no notifications or task retry imported"},
        {"layer": 9, "status": "ported-subset", "scope": "memory auto-compact setting and UI toggle wired to the memory compaction policy; no tool-profile or context-policy changes imported"},
        {"layer": 17, "status": "metadata-only", "scope": "chunk reference header parse/count; no truncation or cleanup"},
        {"layer": 19, "status": "ported", "scope": "corrupt transcript preservation and safe diagnostics"},
        {"layer": 22, "status": "ported-subset", "scope": "per-conversation chat input drafts persist in private SharedPreferences with bounded 500-entry retention; no Room schema change"},
        {"layer": 23, "status": "ported-subset", "scope": "draft restoration on conversation entry/new/roleplay starts; submission and conversation deletion clear the draft"},
        {"layer": 26, "status": "ported", "scope": "malformed interrupted tool-call recovery"},
        {"layer": 27, "status": "ported-subset", "scope": "private MEMORY-ARCHIVE.md cold zone and bounded hot-zone compaction; no Room change"},
        {"layer": 28, "status": "ported-subset", "scope": "prefix compaction, lowered section threshold and startup convergence using the original archive format"},
        {"layer": 29, "status": "ported-subset", "scope": "lower hot/target thresholds, short archive sentinel, legacy-sentinel normalization and oldest-section sinking; protected headings keep a summary"},
        {"layer": 30, "status": "ported", "scope": "capsule long-press and panel action open Eta"},
    ]
    return {"passed": not errors, "errors": errors,
            "target": "official Eta 3.4.4 + API27 fixes + selected Yang behavior ports",
            "yangLayersApplied": False, "allYangFeaturesPorted": False,
            "selectedYangBehaviorPorts": selected_ports,
            "yangApplicationOrder": [item["number"] for item in layers], "yangLayers": layers,
            "repeatedPaths": {p: ids for p, ids in sorted(owners.items()) if len(ids) > 1},
            "mergePolicy": {"buildAndIdentity": "target wins", "manifest": "merge per implemented feature; never replace",
                            "database": "preserve existing schema and add tested migrations",
                            "snapshots": "reference only; do not overwrite target", "nexo": "separate app; semantic ports only"},
            "etaAuthorities": sorted(eta_auth), "nexoAuthorities": sorted(nexo_auth)}


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--workspace", type=Path, default=Path(__file__).resolve().parent.parent)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    report = inspect(args.workspace.resolve())
    if args.output:
        args.output.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({"passed": report["passed"], "errors": report["errors"],
                      "yangLayers": len(report["yangLayers"]), "yangLayersApplied": False,
                      "providerAuthorityCollisions": sorted(set(report["etaAuthorities"]) & set(report["nexoAuthorities"]))},
                     ensure_ascii=True))
    sys.exit(0 if report["passed"] else 1)
