import builtins
import ctypes
import os
import sys
import traceback


class _BridgeStream:
    def __init__(self, emit_fn):
        self._emit = emit_fn
        self.encoding = "utf-8"

    def write(self, data):
        if data:
            self._emit(str(data))
        return len(data) if data else 0

    def writelines(self, lines):
        for line in lines:
            self.write(line)

    def flush(self):
        pass

    def isatty(self):
        return True


def interrupt_python_thread(ident: int):
    try:
        res = ctypes.pythonapi.PyThreadState_SetAsyncExc(
            ctypes.c_ulong(ident),
            ctypes.py_object(KeyboardInterrupt),
        )
        if res > 1:
            ctypes.pythonapi.PyThreadState_SetAsyncExc(ctypes.c_ulong(ident), None)
    except Exception:
        pass


def _purge_project_modules(project_dir: str):
    norm_root = os.path.realpath(project_dir)
    to_delete = []
    for mod_name, mod in list(sys.modules.items()):
        mod_file = getattr(mod, "__file__", None)
        if mod_file:
            try:
                if os.path.realpath(mod_file).startswith(norm_root):
                    to_delete.append(mod_name)
            except Exception:
                pass
    for mod_name in to_delete:
        sys.modules.pop(mod_name, None)


def run_script(entry_file_path: str, project_dir: str, bridge):
    """
    Executes a Python 3 script completely offline inside the Chaquopy runtime.
    Returns (exit_code: int, error_line: int, error_message: str)
    """
    old_stdout = sys.stdout
    old_stderr = sys.stderr
    old_input = builtins.input
    old_argv = list(sys.argv)
    old_path = list(sys.path)
    try:
        old_cwd = os.getcwd()
    except Exception:
        old_cwd = project_dir

    stdout_stream = _BridgeStream(bridge.onStdout)
    stderr_stream = _BridgeStream(bridge.onStderr)

    def _interactive_input(prompt=""):
        if bridge.isStopRequested():
            raise KeyboardInterrupt("Execution stopped by user.")
        if prompt:
            stdout_stream.write(str(prompt))
        line = bridge.readInput(str(prompt) if prompt else "")
        if line is None:
            raise KeyboardInterrupt("Execution stopped by user.")
        return str(line)

    exit_code = 0
    error_line = -1
    error_message = ""
    error_file = ""

    try:
        bridge.onThreadStarted(os.getpid())
        sys.stdout = stdout_stream
        sys.stderr = stderr_stream
        builtins.input = _interactive_input

        norm_project = os.path.realpath(project_dir)
        norm_entry = os.path.realpath(entry_file_path)
        entry_dir = os.path.dirname(norm_entry)

        _purge_project_modules(norm_project)

        for p in (norm_project, entry_dir):
            if p and p not in sys.path:
                sys.path.insert(0, p)

        if os.path.isdir(norm_project):
            os.chdir(norm_project)

        sys.argv = [norm_entry]

        with open(norm_entry, "r", encoding="utf-8") as f:
            source = f.read()

        code_obj = compile(source, norm_entry, "exec")
        exec_globals = {
            "__name__": "__main__",
            "__file__": norm_entry,
            "__package__": None,
            "__builtins__": builtins,
        }
        exec(code_obj, exec_globals)
    except KeyboardInterrupt:
        exit_code = 130
        error_message = "Execution interrupted."
        stderr_stream.write("\nKeyboardInterrupt: Execution stopped by user.\n")
    except SystemExit as exc:
        code = exc.code
        if code is None:
            exit_code = 0
        elif isinstance(code, int):
            exit_code = code
        else:
            stderr_stream.write(str(code) + "\n")
            exit_code = 1
    except SyntaxError as exc:
        exit_code = 1
        error_line = exc.lineno or 1
        error_message = f"SyntaxError: {exc.msg}" if exc.msg else "SyntaxError"
        try:
            err_path = os.path.realpath(exc.filename) if exc.filename else ""
            proj_root = os.path.realpath(project_dir)
            if err_path and err_path.startswith(proj_root):
                error_file = os.path.relpath(err_path, proj_root).replace("\\", "/")
        except Exception:
            error_file = ""
        stderr_stream.write(traceback.format_exc())
        stderr_stream.write(f"Error on Line {error_line}: {error_message}\n")
    except BaseException as exc:
        exit_code = 1
        error_message = f"{type(exc).__name__}: {exc}"
        tb = sys.exc_info()[2]
        last_line = -1
        last_file = ""
        proj_root = os.path.realpath(project_dir)
        entry_real = os.path.realpath(entry_file_path)
        while tb is not None:
            frame_file = os.path.realpath(tb.tb_frame.f_code.co_filename)
            if frame_file == entry_real or (
                frame_file.startswith(proj_root) and not frame_file.endswith("codex_runner.py")
            ):
                last_line = tb.tb_lineno
                try:
                    last_file = os.path.relpath(frame_file, proj_root).replace("\\", "/")
                except Exception:
                    last_file = os.path.basename(frame_file)
            tb = tb.tb_next
        error_line = last_line
        error_file = last_file
        stderr_stream.write(traceback.format_exc())
        if error_line > 0:
            stderr_stream.write(f"Error on Line {error_line}: {error_message}\n")
        else:
            stderr_stream.write(f"{error_message}\n")
    finally:
        sys.stdout = old_stdout
        sys.stderr = old_stderr
        builtins.input = old_input
        sys.argv = old_argv
        sys.path = old_path
        try:
            if os.path.isdir(old_cwd):
                os.chdir(old_cwd)
        except Exception:
            pass

    return [exit_code, error_line, error_message, error_file]
