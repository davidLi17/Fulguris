#!/usr/bin/env python3
"""Run only the fullscreen transfer tests in an isolated JVM (no APK, adb or lint).

Requires JDK 17+, Android SDK, and the repository's existing Gradle wrapper.
The application still builds only slionsFullFdroidRelease. Robolectric 4.17 is
isolated here because the legacy app test suite pins Robolectric 4.4.
"""
from __future__ import annotations

import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tempfile


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--out', type=Path, help='Workspace outside the source tree')
    parser.add_argument('--gradle', help='Optional installed Gradle executable')
    args = parser.parse_args()
    repo = Path(__file__).resolve().parents[2]
    out = (args.out or Path(tempfile.mkdtemp(prefix='fulguris-fullscreen-'))).resolve()
    if out == repo or repo in out.parents:
        parser.error('--out must be outside the repository')
    out.mkdir(parents=True, exist_ok=True)
    fixture = Path(__file__).with_name('fullscreen_jvm')
    shutil.copyfile(fixture / 'build.gradle', out / 'build.gradle')
    (out / 'settings.gradle').write_text("rootProject.name = 'fullscreen-repro'\n", encoding='utf-8')
    for name in ('FullscreenToolbarController.kt', 'ImmediateViewTransfer.kt'):
        target = out / 'src/main/kotlin/fulguris/view' / name
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(repo / 'app/src/main/java/fulguris/view' / name, target)
    target = out / 'src/test/java/fulguris/view/FullscreenToolbarControllerTest.java'
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(fixture / target.name, target)
    # Only dimension lookup is substituted; controller, ViewGroup and LayoutTransition are real.
    target = out / 'src/main/java/fulguris/R.java'
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text('package fulguris; public final class R { public static final class dimen { '
                      'public static final int fullscreen_button_margin = android.R.dimen.app_icon_size; } }',
                      encoding='utf-8')
    if args.gradle:
        gradle = args.gradle
    elif os.name == 'nt':
        gradle = str(repo / 'gradlew.bat')
    else:
        # A Windows checkout can have CRLF; keep normalization out of the source tree.
        wrapper = out / 'gradlew'
        wrapper.write_text((repo / 'gradlew').read_text(encoding='utf-8'), encoding='utf-8', newline='\n')
        wrapper.chmod(0o755)
        shutil.copytree(repo / 'gradle/wrapper', out / 'gradle/wrapper', dirs_exist_ok=True)
        gradle = str(wrapper)
    print(f'Fullscreen test workspace: {out}', flush=True)
    return subprocess.run([gradle, '-p', str(out), 'test', '--console=plain'],
                          cwd=out, timeout=240, check=False).returncode


if __name__ == '__main__':
    raise SystemExit(main())
