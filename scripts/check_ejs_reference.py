from __future__ import annotations

import hashlib
from pathlib import Path
import subprocess
import tempfile
import urllib.request

VERSION = "0.8.0"
ASSETS = {
    "yt.solver.lib.min.js": (151561, "c55987fe697e5b9ee18830163f7af85327e9bb5c3e674b969d38c8d205eaa577"),
    "yt.solver.core.min.js": (6945, "18da6ce0758b416e7ae645084f4f8801f9f9d59d6c477c05eaa0ff94ebd8cc00"),
}
RUNNER = Path(__file__).with_name("check_ejs_reference.mjs")


def verified_asset(name: str, directory: Path) -> Path:
    size, expected = ASSETS[name]
    url = f"https://github.com/yt-dlp/ejs/releases/download/{VERSION}/{name}"
    with urllib.request.urlopen(url, timeout=30) as response:
        data = response.read(size + 1)
    if len(data) != size or hashlib.sha256(data).hexdigest() != expected:
        raise ValueError(f"EJS asset integrity check failed: {name}")
    target = directory / name
    target.write_bytes(data)
    return target


def main() -> None:
    with tempfile.TemporaryDirectory(prefix="levyra-ejs-") as directory:
        files = [verified_asset(name, Path(directory)) for name in ASSETS]
        subprocess.run(
            ["node", str(RUNNER), *(str(file) for file in files)],
            check=True,
            timeout=30,
        )


if __name__ == "__main__":
    main()
