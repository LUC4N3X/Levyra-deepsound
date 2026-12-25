import json
import os
from pathlib import Path
import plistlib
import subprocess
import sys
import tempfile
import time
import wave


APP = Path('/Applications/Levyra.app')
LAUNCHER = APP / 'Contents/MacOS/Levyra'
DATA = Path.home() / 'Library/Application Support/Levyra'
EVIDENCE = Path('desktop/build/macos-smoke')


def run(*command, **options):
    return subprocess.run(command, check=True, text=True, capture_output=True, timeout=120, **options).stdout.strip()


def osascript(script):
    return run('osascript', '-e', script)


def running():
    return subprocess.run(['pgrep', '-f', str(LAUNCHER)], capture_output=True).returncode == 0


def wait_for(predicate, label, seconds=60):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        try:
            if predicate():
                print(f'PASS: {label}', flush=True)
                return
        except subprocess.SubprocessError:
            pass
        time.sleep(0.5)
    raise AssertionError(f'Timeout during {label}')


def install(dmg):
    if APP.exists():
        raise AssertionError(f'{APP} already exists')
    environment = dict(os.environ, PAGER='cat')
    with tempfile.TemporaryDirectory(prefix='levyra-dmg-') as mount:
        run('hdiutil', 'attach', str(dmg), '-nobrowse', '-readonly', '-mountpoint', mount, input='Y\n', env=environment)
        try:
            run('ditto', f'{mount}/Levyra.app', str(APP))
        finally:
            run('hdiutil', 'detach', mount, '-force')
    run('codesign', '--verify', '--deep', '--strict', str(APP))
    assert run('lipo', '-archs', str(LAUNCHER)) == os.uname().machine, 'Launcher architecture does not match this Mac'
    with (APP / 'Contents/Info.plist').open('rb') as source:
        print(f"PASS: installed {plistlib.load(source)['CFBundleShortVersionString']} for {os.uname().machine}", flush=True)


def launch():
    log = EVIDENCE / 'levyra.log'
    run('open', str(APP), '--stdout', str(log.resolve()), '--stderr', str(log.resolve()))
    wait_for(lambda: osascript('tell application "System Events" to count windows of process "Levyra"') != '0', 'window opened')


def quit_app():
    osascript('tell application "Levyra" to quit')
    wait_for(lambda: not running(), 'quit from the macOS menu', 30)


def main(dmg):
    if DATA.exists():
        raise AssertionError(f'{DATA} already exists; run the smoke test on a clean account')
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    install(dmg)
    with tempfile.TemporaryDirectory(prefix='levyra-audio-') as temporary:
        audio = Path(temporary) / 'città हिन्दी.wav'
        with wave.open(str(audio), 'wb') as fixture:
            fixture.setnchannels(1)
            fixture.setsampwidth(2)
            fixture.setframerate(8000)
            fixture.writeframes(bytes(8000 * 2 * 120))
        track = {'id': 'local:macos-0', 'title': 'macOS native fixture', 'artist': 'Fixture', 'videoUrl': '',
                 'offlinePath': str(audio), 'durationMs': 120_000}
        DATA.mkdir(parents=True)
        (DATA / 'settings.json').write_text(json.dumps({'termsAcceptedVersion': 1, 'onboardingCompleted': True,
            'resumeOnStartup': True, 'sponsorBlock': False, 'preloadNextTrack': False, 'autoplayRadio': False}))
        session = DATA / 'session.json'
        session.write_text(json.dumps({'queue': [track], 'index': 0, 'positionMs': 0}))
        try:
            launch()
            time.sleep(5)
            osascript('tell application "Levyra" to activate')
            osascript('tell application "System Events" to key code 49')
            time.sleep(8)
            run('screencapture', '-x', str(EVIDENCE / 'playing.png'))
            quit_app()
            position = json.loads(session.read_text())['positionMs']
            assert position >= 2_000, f'Playback reached {position} ms before quit'
            print(f'PASS: playback advanced and quit saved the session at {position} ms', flush=True)
            launch()
            quit_app()
        finally:
            subprocess.run(['pkill', '-f', str(LAUNCHER)])


if __name__ == '__main__':
    main(Path(sys.argv[1]))
