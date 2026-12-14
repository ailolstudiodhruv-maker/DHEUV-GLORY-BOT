# -*- coding: utf-8 -*-
"""Android glue: runs DHRUV main.py inside the app and wires stdout/stdin to the console UI."""
import asyncio
import builtins
import os
import queue
import shutil
import sys
import traceback
import types

_stdin = queue.Queue()


def feed_input(line):
    _stdin.put(str(line))


class _Sink:
    encoding = "utf-8"
    errors = "replace"

    def __init__(self, cb):
        self._cb = cb

    def write(self, s):
        if not isinstance(s, str):
            s = str(s)
        if s:
            try:
                self._cb.write(s)
            except Exception:
                pass
        return len(s)

    def writelines(self, lines):
        for ln in lines:
            self.write(ln)

    def flush(self):
        pass

    def isatty(self):
        return True

    def reconfigure(self, **kw):
        pass

    def fileno(self):
        raise OSError("no fileno")


def _input(prompt=""):
    if prompt:
        sys.stdout.write(str(prompt))
    line = _stdin.get()
    sys.stdout.write(str(line) + "\n")
    return line


def _system(cmd):
    if str(cmd).strip() in ("clear", "cls"):
        sys.stdout.write("\x1b[2J\x1b[H")
    return 0


def run(cb, home, autoload, answers=""):
    os.makedirs(home, exist_ok=True)
    os.environ["DHRUV_HOME"] = home
    os.chdir(home)
    while not _stdin.empty():
        try:
            _stdin.get_nowait()
        except queue.Empty:
            break

    for ln in str(answers).split("\n"):
        if ln != "":
            _stdin.put(ln)

    sink = _Sink(cb)
    sys.stdout = sink
    sys.stderr = sink
    builtins.input = _input
    os.system = _system
    shutil.get_terminal_size = lambda fallback=(64, 24): os.terminal_size((64, 24))

    # dependencies are bundled by the build, so the Termux auto-installer is not needed
    fake = types.ModuleType("auto_deps")
    fake.ensure_all_modules = lambda: None
    sys.modules["auto_deps"] = fake

    sys.argv = ["main.py"] + (["--autoload"] if autoload else [])
    try:
        import main
        asyncio.run(main.main())
    except BaseException:
        traceback.print_exc()
