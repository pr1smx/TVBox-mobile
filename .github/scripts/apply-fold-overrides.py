"""Apply and verify foldable fork overrides after syncing upstream changes."""
import argparse
import re
from pathlib import Path


def bump_version(build_gradle: Path, repo_slug: str, bump: bool) -> tuple[int, str]:
    text = build_gradle.read_text(encoding="utf-8")

    # Enforce side-by-side foldable package ID
    text = re.sub(
        r'applicationId\s+"[^"]+"',
        'applicationId "com.fongmi.android.tv.fold"',
        text,
        count=1,
    )

    code_match = re.search(r"versionCode\s+(\d+)", text)
    name_match = re.search(r'versionName\s+"([^"]+)"', text)
    if not code_match or not name_match:
        raise SystemExit("Unable to locate versionCode/versionName in app/build.gradle")

    code = int(code_match.group(1))
    base_name = name_match.group(1).split("-fold")[0]
    if bump:
        code += 1
    new_name = f"{base_name}-fold.{code}"

    text = re.sub(r"versionCode\s+\d+", f"versionCode {code}", text, count=1)
    text = re.sub(r'versionName\s+"[^"]+"', f'versionName "{new_name}"', text, count=1)
    build_gradle.write_text(text, encoding="utf-8")

    # Ensure broken fixed-400dp sw600dp video layout stays removed
    sw600 = Path("app/src/mobile/res/layout-sw600dp/activity_video.xml")
    if sw600.exists():
        sw600.unlink()

    # Ensure Github.java points to this fork
    github_java = Path("app/src/main/java/com/fongmi/android/tv/utils/Github.java")
    if github_java.exists():
        gtext = github_java.read_text(encoding="utf-8")
        gtext = re.sub(
            r'public static final String REPO = "[^"]+";',
            f'public static final String REPO = "{repo_slug}";',
            gtext,
            count=1,
        )
        github_java.write_text(gtext, encoding="utf-8")

    return code, new_name


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", required=True)
    parser.add_argument("--bump", action="store_true")
    args = parser.parse_args()
    code, name = bump_version(Path("app/build.gradle"), args.repo, args.bump)
    print(f"VERSION_CODE={code}")
    print(f"VERSION_NAME={name}")


if __name__ == "__main__":
    main()
