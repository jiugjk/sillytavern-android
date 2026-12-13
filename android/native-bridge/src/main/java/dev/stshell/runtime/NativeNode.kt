// SPDX-License-Identifier: AGPL-3.0-only
package dev.stshell.runtime

internal object NativeNode {
    init { System.loadLibrary("stnodebridge") }
    external fun start(arguments: Array<String>): Int
}
