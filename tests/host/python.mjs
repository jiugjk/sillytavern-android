// SPDX-License-Identifier: AGPL-3.0-only
import os from 'node:os';

/** Resolve the interpreter name used by host regressions across platforms. */
export const pythonExecutable = process.env.PYTHON_EXECUTABLE ||
    (os.platform() === 'win32' ? 'python' : 'python3');
