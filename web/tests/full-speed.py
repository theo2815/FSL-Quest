"""Takes the processes named by their ids out of Windows' power saving, until they end (camera-feed-stall).
Windows slows a program that has no window in front, as a test's Chrome, by up to 5 times whenever it likes; a learner's
Chrome is in front. Used by camera-fps.spec.ts, on Windows only. Exits 1 when Windows refuses one."""
import ctypes, sys
from ctypes import wintypes

SET_INFORMATION, POWER_THROTTLING = 0x0200, 4  # PROCESS_SET_INFORMATION, ProcessPowerThrottling
NO_SUCH_PROCESS = 87  # ERROR_INVALID_PARAMETER: it ended since Chrome listed it, so there is nothing to slow
kernel = ctypes.WinDLL('kernel32', use_last_error=True)
kernel.OpenProcess.restype = wintypes.HANDLE
for pid in sys.argv[1:]:
    handle = kernel.OpenProcess(SET_INFORMATION, False, int(pid))
    if not handle and ctypes.get_last_error() == NO_SUCH_PROCESS:
        continue
    # Version 1, control the execution speed, and state 0: never slowed.
    if not handle or not kernel.SetProcessInformation(wintypes.HANDLE(handle), POWER_THROTTLING, (wintypes.ULONG * 3)(1, 1, 0), 12):
        sys.exit(f'process {pid}: Windows error {ctypes.get_last_error()}')
