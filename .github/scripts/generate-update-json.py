"""Generate mobile.json and leanback.json for in-app OTA auto-updates."""
import argparse
import json
import re
import subprocess
from pathlib import Path


def read_gradle_version(build_gradle: Path) -> tuple[int, str]:
    text = build_gradle.read_text(encoding="utf-8")
    code = int(re.search(r"versionCode\s+(\d+)", text).group(1))
    name = re.search(r'versionName\s+"([^"]+)"', text).group(1)
    return code, name


def recent_changelog() -> str:
    try:
        out = subprocess.check_output(
            ["git", "log", "-n", "5", "--pretty=format:- %s"],
            text=True,
            encoding="utf-8",
            errors="replace",
        ).strip()
        if out:
            return out
    except Exception:
        pass
    return "同步上游更新并包含折叠屏悬停模式适配"


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output-dir", required=True)
    parser.add_argument("--tag", default="")
    args = parser.parse_args()

    code, name = read_gradle_version(Path("app/build.gradle"))
    desc = recent_changelog()
    out_dir = Path(args.output_dir)
    out_dir.mkdir(parents=True, exist_ok=True)

    payload = {
        "code": code,
        "name": name,
        "tag": args.tag or f"v{name}",
        "desc": desc,
    }
    for flavor in ("mobile", "leanback"):
        (out_dir / f"{flavor}.json").write_text(
            json.dumps(payload, ensure_ascii=False, indent=2) + "\n",
            encoding="utf-8",
        )
    print(f"Generated update metadata: code={code}, name={name}")


if __name__ == "__main__":
    main()
