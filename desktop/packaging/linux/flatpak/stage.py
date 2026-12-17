from datetime import datetime, timezone
from pathlib import Path
from xml.sax.saxutils import quoteattr
import os
import re
import shutil
import subprocess
import sys
import tarfile

APP_ID = 'io.github.LUC4N3X.Levyra'
VERSION_PATTERN = r'[0-9]+\.[0-9]+\.[0-9]+(?:[-.+][0-9A-Za-z.-]+)?'


def levyra_version(root: Path) -> str:
    properties = (root / 'gradle.properties').read_text(encoding='utf-8')
    match = re.search(rf'(?m)^levyraVersionName=({VERSION_PATTERN})\r?$', properties)
    if not match:
        raise ValueError('Invalid levyraVersionName in gradle.properties')
    return match[1]


def release_date(root: Path) -> str:
    epoch = os.environ.get('SOURCE_DATE_EPOCH', '').strip()
    if not epoch:
        epoch = subprocess.run(['git', '-C', str(root), 'log', '-1', '--format=%ct'],
            check=True, capture_output=True, text=True).stdout.strip()
    return datetime.fromtimestamp(int(epoch), timezone.utc).date().isoformat()


def metainfo(template: str, version: str, date: str) -> str:
    if '<releases>' in template:
        raise ValueError('Metainfo template must not contain releases')
    release = f'  <releases>\n    <release version={quoteattr(version)} date={quoteattr(date)}/>\n  </releases>\n'
    return template.replace('</component>', release + '</component>', 1)


def extract_image(archive: Path, destination: Path) -> None:
    with tarfile.open(archive, 'r:gz') as package:
        members = package.getmembers()
        if not members or any(not (member.name == 'Levyra' or member.name.startswith('Levyra/')) for member in members):
            raise RuntimeError(f'{archive.name} is not a Levyra portable image')
        package.extractall(destination, filter='tar')


def stage(root: Path, image_source: Path | None) -> Path:
    version = levyra_version(root)
    flatpak = root / 'desktop/packaging/linux/flatpak'
    staging = root / 'desktop/build/flatpak/staging'
    if staging.exists():
        shutil.rmtree(staging)
    staging.mkdir(parents=True)
    if image_source is None:
        image_source = root / f'desktop/build/linux-assets/LEVYRA-Linux-{version}-portable-x64.tar.gz'
    if image_source.is_dir():
        shutil.copytree(image_source, staging / 'Levyra', symlinks=True)
    else:
        extract_image(image_source, staging)
    if not os.access(staging / 'Levyra/bin/Levyra', os.X_OK):
        raise RuntimeError('Levyra launcher missing from the staged image')
    template = (flatpak / f'{APP_ID}.metainfo.xml').read_text(encoding='utf-8')
    (staging / f'{APP_ID}.metainfo.xml').write_text(metainfo(template, version, release_date(root)), encoding='utf-8')
    print(f'Staged Levyra {version} for Flatpak in {staging}')
    return staging


if __name__ == '__main__':
    stage(Path(__file__).resolve().parents[4], Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else None)
