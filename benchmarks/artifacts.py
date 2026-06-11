"""Capture C-level stdout/stderr (for libraries that print past Python's redirect)."""
from __future__ import annotations

import contextlib
import os
import sys
import tempfile


@contextlib.contextmanager
def capture_fd(fd: int):
    """Redirect the given OS-level file descriptor into a tempfile for the duration
    of the with-block. Yields a callable that returns the captured text."""
    saved = os.dup(fd)
    tmp = tempfile.TemporaryFile(mode="w+b")
    try:
        os.dup2(tmp.fileno(), fd)
        text_holder: list[str] = []
        try:
            yield lambda: (tmp.flush(), tmp.seek(0), text_holder.append(tmp.read().decode("utf-8", "replace")), text_holder[-1])[-1]
        finally:
            os.dup2(saved, fd)
    finally:
        os.close(saved)
        tmp.close()


@contextlib.contextmanager
def capture_stdio():
    """Capture both stdout (fd 1) and stderr (fd 2). Yields callable -> combined text."""
    sys.stdout.flush(); sys.stderr.flush()
    with capture_fd(1) as get_out, capture_fd(2) as get_err:
        yield lambda: (get_out() or "") + (get_err() or "")


def extract_section(text: str, header: str) -> str | None:
    """pycr's debug output is divided into sections like
    '=== optimized IR (kernel) ===' followed by IR until the next '=== ' line
    or end of text. Return the section body, or None if missing."""
    marker = f"=== {header} ==="
    i = text.find(marker)
    if i < 0:
        return None
    start = text.find("\n", i) + 1
    j = text.find("\n=== ", start)
    return text[start:j] if j >= 0 else text[start:]
