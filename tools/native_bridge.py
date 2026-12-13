# SPDX-License-Identifier: AGPL-3.0-only
"""Validate the JNI entry exported by the shared Android Node bridge."""
import re

JNI_ENTRY = 'Java_dev_stshell_runtime_NativeNode_start'


def check_bridge_symbols(symbols):
    if not re.search(r'GLOBAL\s+DEFAULT\s+\d+\s+' + re.escape(JNI_ENTRY) + r'(?:\s|$)', symbols):
        raise ValueError(f'Native bridge does not export the required JNI entry: {JNI_ENTRY}')
