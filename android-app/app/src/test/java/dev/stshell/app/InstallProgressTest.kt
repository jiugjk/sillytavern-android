// SPDX-License-Identifier: AGPL-3.0-only
package dev.stshell.app

import dev.stshell.core.BrowserPhase
import dev.stshell.core.ServerPhase
import org.junit.Assert.*
import org.junit.Test

class InstallProgressTest {
    @Test fun everyPhaseHasItsOwnLabelAndTone() {
        val phases = ServerPhase.entries.map { it.id } + BrowserPhase.ERROR.id
        val labels = phases.map { InstallProgress.labelRes(it) }
        assertEquals(phases.size, labels.toSet().size)
        assertFalse(labels.contains(0))
        assertEquals(R.string.phase_browser_error, InstallProgress.labelRes(BrowserPhase.ERROR.id))
        assertEquals(R.string.phase_ready, InstallProgress.labelRes("ready"))
        // An unknown identifier must degrade to "idle", never to a blank label.
        assertEquals(R.string.phase_idle, InstallProgress.labelRes("something-else"))
        assertEquals(R.color.launcher_success, InstallProgress.toneRes(ServerPhase.READY.id))
        assertEquals(R.color.launcher_danger, InstallProgress.toneRes(ServerPhase.FAILED.id))
        assertEquals(R.color.launcher_danger, InstallProgress.toneRes(BrowserPhase.ERROR.id))
        assertEquals(R.color.launcher_warning, InstallProgress.toneRes(ServerPhase.DOWNLOADING.id))
    }

    @Test fun startupStepsFollowTheInstallPipeline() {
        val steps = ServerPhase.entries.filter { it.step > 0 }
        assertEquals(InstallProgress.STEP_COUNT, steps.size)
        assertEquals((1..InstallProgress.STEP_COUNT).toList(), steps.map { it.step }.sorted())
        // Ordering mirrors a first run: unpack, verify, download, install, start.
        assertTrue(ServerPhase.UNPACKING.step < ServerPhase.VERIFYING.step)
        assertTrue(ServerPhase.VERIFYING.step < ServerPhase.DOWNLOADING.step)
        assertTrue(ServerPhase.DOWNLOADING.step < ServerPhase.DEPENDENCIES.step)
        assertTrue(ServerPhase.DEPENDENCIES.step < ServerPhase.STARTING.step)
        assertTrue(ServerPhase.STARTING.step < ServerPhase.CHECKING.step)
        // Terminal phases are not steps of a startup.
        for (phase in listOf(ServerPhase.IDLE, ServerPhase.READY, ServerPhase.STOPPING,
            ServerPhase.STOPPED, ServerPhase.FAILED)) assertEquals(0, phase.step)
        assertTrue(steps.all { it.busy })
    }
}
