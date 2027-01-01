import ctypes
import json
import os
from pathlib import Path
import plistlib
import re
import subprocess
import sys
import tempfile
import time
import wave


APP = Path('/Applications/Levyra.app')
LAUNCHER = APP / 'Contents/MacOS/Levyra'
DATA = Path.home() / 'Library/Application Support/Levyra'
EVIDENCE = Path('desktop/build/macos-smoke')
ARTWORK = Path('desktop/app/src/main/resources/icons/levyra.png')
VERSION = re.search(r'^levyraVersionName=(\S+)', Path('gradle.properties').read_text(), re.M).group(1)
WINDOW = 'window 1 of process "Levyra"'
TITLE_BAR_CENTER = 20
AUTOSAVE_SECONDS = 15
COLD_STARTS = 20
MOUSE_DOWN, MOUSE_UP, MOUSE_MOVED, MOUSE_DRAGGED = 1, 2, 5, 6
CLICK_COUNT_FIELD = 1
SYSTEM_DEFINED_EVENT = 14
MEDIA_KEY_SUBTYPE = 8
PLAY_KEY = 16
KEY_DOWN, KEY_UP = 0xA, 0xB


class Point(ctypes.Structure):
    _fields_ = [('x', ctypes.c_double), ('y', ctypes.c_double)]


GRAPHICS = ctypes.CDLL('/System/Library/Frameworks/CoreGraphics.framework/CoreGraphics')
GRAPHICS.CGEventCreateMouseEvent.restype = ctypes.c_void_p
GRAPHICS.CGEventCreateMouseEvent.argtypes = [ctypes.c_void_p, ctypes.c_uint32, Point, ctypes.c_uint32]
GRAPHICS.CGEventSetIntegerValueField.argtypes = [ctypes.c_void_p, ctypes.c_uint32, ctypes.c_int64]
GRAPHICS.CGEventPost.argtypes = [ctypes.c_uint32, ctypes.c_void_p]
ctypes.CDLL('/System/Library/Frameworks/AppKit.framework/AppKit')
OBJC = ctypes.CDLL('/usr/lib/libobjc.dylib')
OBJC.objc_getClass.restype = OBJC.sel_registerName.restype = ctypes.c_void_p


def objc_send(target, selector, *arguments, types=()):
    signature = ctypes.CFUNCTYPE(ctypes.c_void_p, ctypes.c_void_p, ctypes.c_void_p, *types)
    return signature(('objc_msgSend', OBJC))(target, OBJC.sel_registerName(selector.encode()), *arguments)


def press_play_key():
    for state in (KEY_DOWN, KEY_UP):
        event = objc_send(
            OBJC.objc_getClass(b'NSEvent'),
            'otherEventWithType:location:modifierFlags:timestamp:windowNumber:context:subtype:data1:data2:',
            SYSTEM_DEFINED_EVENT, Point(0, 0), state << 8, 0, 0, None, MEDIA_KEY_SUBTYPE, PLAY_KEY << 16 | state << 8, -1,
            types=(ctypes.c_ulong, Point, ctypes.c_ulong, ctypes.c_double, ctypes.c_long, ctypes.c_void_p,
                   ctypes.c_short, ctypes.c_long, ctypes.c_long))
        GRAPHICS.CGEventPost(0, objc_send(event, 'CGEvent'))
        time.sleep(0.05)


def run(*command, **options):
    return subprocess.run(command, check=True, text=True, capture_output=True, timeout=120, **options).stdout.strip()


def osascript(script):
    return run('osascript', '-e', script)


def system_events(command):
    return osascript(f'tell application "System Events" to {command}')


def frame():
    return [int(value) for value in system_events(f'get {{position, size}} of {WINDOW}').split(', ')]


def mouse(kind, x, y, clicks=1):
    event = GRAPHICS.CGEventCreateMouseEvent(None, kind, Point(x, y), 0)
    GRAPHICS.CGEventSetIntegerValueField(event, CLICK_COUNT_FIELD, clicks)
    GRAPHICS.CGEventPost(0, event)
    time.sleep(0.05)


def click(x, y, times=1):
    mouse(MOUSE_MOVED, x, y)
    for count in range(1, times + 1):
        mouse(MOUSE_DOWN, x, y, count)
        mouse(MOUSE_UP, x, y, count)


def drag(x, y, dx, dy):
    mouse(MOUSE_MOVED, x, y)
    mouse(MOUSE_DOWN, x, y)
    time.sleep(0.5)
    for step in range(1, 11):
        mouse(MOUSE_DRAGGED, x + dx * step / 10, y + dy * step / 10)
    mouse(MOUSE_UP, x + dx, y + dy)


def screenshot(name):
    time.sleep(2)
    run('screencapture', '-x', str(EVIDENCE / f'{name}.png'))


def check_window():
    x, y, width, height = frame()
    empty = width - 150
    drag(x + empty, y + TITLE_BAR_CENTER, 24, 16)
    wait_for(lambda: frame() == [x + 24, y + 16, width, height], 'title bar drag moved the window', 10)
    drag(x + 24 + empty, y + 16 + TITLE_BAR_CENTER, -24, -16)
    wait_for(lambda: frame() == [x, y, width, height], 'title bar drag moved the window back', 10)
    drag(x + empty, y + TITLE_BAR_CENTER, 24, 16)
    drag(x + 24 + empty, y + 16 + TITLE_BAR_CENTER, -24, -16)
    time.sleep(2)
    wait_for(lambda: frame()[2:] == [width, height], 'two quick title bar drags kept the window size', 10)
    x, y = frame()[:2]
    click(x + empty, y + TITLE_BAR_CENTER, times=2)
    wait_for(lambda: frame()[2:] != [width, height], 'title bar double click zoomed the window', 10)
    screenshot('zoomed')
    zoomed = frame()
    click(zoomed[0] + zoomed[2] - 150, zoomed[1] + TITLE_BAR_CENTER, times=2)
    wait_for(lambda: frame() == [x, y, width, height], 'second double click restored the window', 10)
    click(x + width // 2, y + TITLE_BAR_CENTER)
    screenshot('search')
    system_events(f'set value of attribute "AXFullScreen" of {WINDOW} to true')
    wait_for(lambda: frame()[0] == 0 and frame()[3] > height, 'entered full screen', 15)
    screenshot('fullscreen')
    system_events(f'set value of attribute "AXFullScreen" of {WINDOW} to false')
    wait_for(lambda: frame() == [x, y, width, height], 'left full screen', 15)
    screenshot('restored')
    return [x, y, width, height]


def check_reopen(placed):
    process = run('pgrep', '-f', str(LAUNCHER))
    for target, name in {str(APP): 'reopened', 'levyra://search?q=levyra': 'link'}.items():
        system_events(f'click (first button of {WINDOW} whose subrole is "AXCloseButton")')
        wait_for(lambda: system_events('count windows of process "Levyra"') == '0', 'close button hid the window', 10)
        run('open', target)
        wait_for(lambda: frame() == placed, f'opening {target} restored the window', 15)
        assert run('pgrep', '-f', str(LAUNCHER)) == process, f'Opening {target} started another process'
        screenshot(name)


def wait_for_autosave(session, label):
    saved = session.stat().st_mtime_ns
    wait_for(lambda: session.stat().st_mtime_ns != saved, label, 2 * AUTOSAVE_SECONDS)


def position(session):
    return json.loads(session.read_text())['positionMs']


def show_now_playing():
    control_center = 'process "ControlCenter"'
    try:
        system_events(f'click (first menu bar item of menu bar 1 of {control_center} whose description is "Control Center")')
        screenshot('now-playing')
        system_events('key code 53')
    except subprocess.SubprocessError as error:
        print(f'Control Center screenshot unavailable: {error.stderr}', flush=True)


def check_media_key(session):
    show_now_playing()
    playing_at = position(session)
    press_play_key()
    time.sleep(3)
    screenshot('play-key')
    paused = session.stat().st_mtime_ns
    time.sleep(AUTOSAVE_SECONDS + 3)
    assert session.stat().st_mtime_ns == paused, 'The play key left playback running'
    paused_at = position(session)
    assert paused_at >= playing_at > 0, f'The play key moved playback from {playing_at} ms to {paused_at} ms'
    print('PASS: play key paused playback', flush=True)
    press_play_key()
    wait_for_autosave(session, 'play key resumed playback')
    assert position(session) >= paused_at, f'Playback resumed before the paused {paused_at} ms'


def check_quit_save(session):
    wait_for_autosave(session, 'playback kept saving after the window came back')
    autosaved = session.stat().st_mtime
    before = position(session)
    time.sleep(5)
    quit_app()
    assert time.time() - autosaved < AUTOSAVE_SECONDS, 'Quit was too slow to rule out another autosave'
    after = position(session)
    assert after >= before + 3_000, f'Quit left the session at {after} ms after the {before} ms autosave'
    print(f'PASS: quit saved {after} ms, past the {before} ms autosave', flush=True)


def relaunch(settings, placed, name, **changes):
    settings.write_text(json.dumps(json.loads(settings.read_text()) | changes))
    launch()
    wait_for(lambda: frame() == placed, f'{name} relaunch restored the window', 20)
    time.sleep(6)
    screenshot(name)
    quit_app()


def check_cold_starts(placed):
    for start in range(1, COLD_STARTS + 1):
        launch()
        wait_for(lambda: frame() == placed, f'cold start {start} restored the window', 20)
        time.sleep(1)
        assert frame() == placed, f'Cold start {start} changed the window to {frame()}'
        run('pkill', '-f', str(LAUNCHER))
        wait_for(lambda: not running(), f'cold start {start} closed', 20)


def check_update(dmg, placed):
    launch()
    wait_for(lambda: frame() == placed, 'window opened before the update', 20)
    installed = APP.stat().st_ino
    process = run('pgrep', '-f', str(LAUNCHER))
    updater = Path('desktop/app/src/main/resources/updates/install-macos-update.sh')
    with (EVIDENCE / 'updater.log').open('w') as log:
        command = ['/bin/sh', str(updater), process, str(dmg.resolve()), str(APP)]
        update = subprocess.Popen(command, stdout=log, stderr=subprocess.STDOUT)
        time.sleep(2)
        assert subprocess.run(command, stdout=log, stderr=subprocess.STDOUT, timeout=30).returncode == 75, 'Two updaters ran at the same time'
    osascript('tell application "Levyra" to quit')
    assert update.wait(180) == 0, 'The updater failed'
    assert APP.stat().st_ino != installed, 'The updater left the old app in place'
    assert not list(APP.parent.glob('Levyra.app.*')), 'The updater left temporary copies behind'
    run('codesign', '--verify', '--deep', '--strict', str(APP))
    wait_for(lambda: frame() == placed, 'the updated app reopened', 60)
    screenshot('updated')
    quit_app()


def save_diagnostics():
    commands = {
        'failure': ['screencapture', '-x', str(EVIDENCE / 'failure.png')],
        'frame': ['osascript', '-e', f'tell application "System Events" to get {{position, size}} of {WINDOW}']
    }
    for process in subprocess.run(['pgrep', '-f', str(LAUNCHER)], capture_output=True, text=True).stdout.split():
        commands[f'threads-{process}'] = ['jstack', '-l', process]
        commands[f'native-{process}'] = ['sample', process, '3']
    for name, command in commands.items():
        with (EVIDENCE / f'{name}.txt').open('w') as output:
            try:
                subprocess.run(command, stdout=output, stderr=subprocess.STDOUT, timeout=60)
            except (OSError, subprocess.SubprocessError) as error:
                print(f'Diagnostic {name} unavailable: {error}', flush=True)


def running():
    return subprocess.run(['pgrep', '-f', str(LAUNCHER)], capture_output=True).returncode == 0


def wait_for(predicate, label, seconds=60):
    deadline = time.monotonic() + seconds
    attempts = 0
    while attempts < 3 or time.monotonic() < deadline:
        attempts += 1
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
    assert (APP / 'Contents/app/resources/liblevyrajs.dylib').is_file(), 'The local decoder library is missing'
    assert re.search(rb'<key>CFBundleIdentifier</key>\s*<string>io\.github\.LUC4N3X\.Levyra</string>', (APP / 'Contents/Info.plist').read_bytes()), 'The updater would not recognize this app'
    with (APP / 'Contents/Info.plist').open('rb') as source:
        print(f"PASS: installed {plistlib.load(source)['CFBundleShortVersionString']} for {os.uname().machine}", flush=True)


def launch():
    log = EVIDENCE / 'levyra.log'
    run('open', str(APP), '--stdout', str(log.resolve()), '--stderr', str(log.resolve()))
    wait_for(lambda: system_events('count windows of process "Levyra"') != '0', 'window opened')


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
            fixture.writeframes(bytes(8000 * 2 * 300))
        track = {'id': 'local:macos-0', 'title': 'macOS native fixture', 'artist': 'Fixture', 'videoUrl': '',
                 'offlinePath': str(audio), 'durationMs': 300_000, 'artworkUrl': ARTWORK.resolve().as_uri()}
        DATA.mkdir(parents=True)
        settings = DATA / 'settings.json'
        settings.write_text(json.dumps({'termsAcceptedVersion': 1, 'onboardingCompleted': True,
            'resumeOnStartup': True, 'sponsorBlock': False, 'preloadNextTrack': False, 'autoplayRadio': False, 'donationPromptVersion': VERSION}))
        (DATA / 'window.json').write_text(json.dumps({'width': 960, 'height': 640, 'x': 30, 'y': 50}))
        session = DATA / 'session.json'
        session.write_text(json.dumps({'queue': [track], 'index': 0, 'positionMs': 0}))
        try:
            launch()
            time.sleep(5)
            osascript('tell application "Levyra" to activate')
            system_events('key code 49')
            time.sleep(6)
            screenshot('playing')
            wait_for_autosave(session, 'space started playback')
            assert 'Local decoder library unavailable' not in (EVIDENCE / 'levyra.log').read_text(errors='replace'), 'The local decoder library did not load'
            placed = check_window()
            check_reopen(placed)
            check_media_key(session)
            check_quit_save(session)
            relaunch(settings, placed, 'light', themeMode='LIGHT')
            relaunch(settings, placed, 'ocean-icon', appIcon='ocean')
            check_cold_starts(placed)
            check_update(dmg, placed)
        except Exception:
            save_diagnostics()
            raise
        finally:
            subprocess.run(['pkill', '-f', str(LAUNCHER)])


if __name__ == '__main__':
    main(Path(sys.argv[1]))
