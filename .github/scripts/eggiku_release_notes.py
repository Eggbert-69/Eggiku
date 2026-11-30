"""Rewrites the notes on every Eggiku GitHub release from the app's own patch notes.

Run by the "Eggiku release notes" workflow (Actions tab, Run workflow). Each release gets the
patch notes for the build it contains; releases not listed here are left alone.
"""
import json
import os
import subprocess

CHANGELOG = "app/src/main/assets/eggiku_changelog.json"

# Release (without the "build-feat-eggiku-" prefix) -> patch notes build it shipped
BUILDS = {
    "base-2": 2, "themes-3": 3, "glass-4": 4, "glass-5": 5, "glass-12": 12,
    "music-16": 16, "music-19": 19, "music-20": 20, **{f"music-{n}": n for n in range(21, 28)},
    "drop-1": 29, "drop-2": 30, "drop-3": 31, "library-1": 32, "library-2": 33,
    "cool-1": 34, "readtime-1": 35, "ranks-1": 36, "ranks-2": 37, "ranks-3": 38,
    "ranks-4": 39, "ranks-5": 40, "ranks-6": 41, "ranks-7": 42, "sync-migrate-1": 43,
}

# Build 28 came out in five steps; each release gets its own part (indexes into build 28's notes)
STATS_PARTS = {"stats-1": [2, 3], "stats-2": [4], "stats-3": [5], "stats-4": [6], "stats-5": [0, 1]}
STATS_EXTRA = {
    "stats-2": ["Fixed the music player jumping up, and library updates failing on the first download"],
    "stats-4": ["Fixed crashes from page tint and sharpening on phones that can't do them"],
}


def gh(*args):
    return subprocess.run(["gh", *args], check=True, capture_output=True, text=True).stdout


def main():
    repo = os.environ["GITHUB_REPOSITORY"]
    notes = {e["build"]: e for e in json.load(open(CHANGELOG, encoding="utf-8"))}
    releases = json.loads(gh("api", f"repos/{repo}/releases?per_page=100"))
    for release in releases:
        tag = release["tag_name"]
        key = tag.removeprefix("build-feat-eggiku-")
        short = release["target_commitish"][:9]
        branch = "feat/eggiku-" + key.rsplit("-", 1)[0]
        if key in STATS_PARTS:
            entry = notes[28]
            head = f"## What's new (part of patch notes build 28 · {entry['date']})"
            changes = [entry["changes"][i] for i in STATS_PARTS[key] if i < len(entry["changes"])]
            changes = STATS_EXTRA.get(key, changes) if key == "stats-4" else changes + STATS_EXTRA.get(key, [])
        elif key in BUILDS and BUILDS[key] in notes:
            entry = notes[BUILDS[key]]
            head = f"## What's new (patch notes build {entry['build']} · {entry['date']})"
            changes = entry["changes"]
        else:
            print(f"skip {tag}")
            continue
        body = head + "\n\n" + "\n".join(f"- {c}" for c in changes)
        body += f"\n\nBuilt from `{short}` on `{branch}`. Download the .apk below to install.\n"
        gh("api", "-X", "PATCH", f"repos/{repo}/releases/{release['id']}", "-f", f"body={body}")
        print(f"updated {tag}")


if __name__ == "__main__":
    main()
