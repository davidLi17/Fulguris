#!/usr/bin/env python3
"""Resolve the personal release dependencies without building or using a device."""
import os
import subprocess
from pathlib import Path

root = Path(__file__).resolve().parents[2]
wrapper = root / ("gradlew.bat" if os.name == "nt" else "gradlew")
raise SystemExit(subprocess.run([
    str(wrapper), ":app:dependencies", "--configuration",
    "slionsFullFdroidReleaseRuntimeClasspath", "--no-daemon", "--max-workers=4",
    "--console=plain", "--warning-mode=summary",
], cwd=root).returncode)
