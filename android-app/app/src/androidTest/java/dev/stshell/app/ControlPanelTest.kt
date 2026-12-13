// SPDX-License-Identifier: AGPL-3.0-only
package dev.stshell.app

import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.stshell.core.BrowserPhase
import dev.stshell.core.LauncherUiState
import dev.stshell.core.ObserverSnapshot
import dev.stshell.core.Progress
import dev.stshell.core.ProgressUnit
import dev.stshell.core.ProtectionSnapshot
import dev.stshell.core.ServerPhase
import dev.stshell.core.SessionState
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ControlPanelTest {
    private class Listener : ControlPanelListener {
        val calls = mutableListOf<String>()
        override fun closeControls() { calls.add("close") }
        override fun notice(text: String) { calls.add(text) }
        override fun onStartSession() { calls.add("start") }
        override fun onReopenPage() { calls.add("reopen") }
        override fun onRestartSession() { calls.add("restart") }
        override fun onStopSession() { calls.add("stop") }
        override fun onCheckUpdates() { calls.add("updates") }
        override fun onRedownloadSources() { calls.add("redownload") }
        override fun onToggleProtection() { calls.add("protection") }
        override fun onOpenBatterySettings() { calls.add("battery") }
        override fun onCopyDiagnostics() { calls.add("diagnostics") }
        override fun onOpenStartupLog() { calls.add("log") }
        override fun onOpenAbout() { calls.add("about") }
    }

    @Test fun statusRenderingFollowsImmutableSnapshots() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = instrumentation.targetContext
            val panel = ControlPanel(context, Listener())
            val root = panel.root
            val progress = root.findViewById<ProgressBar>(R.id.launcher_panel_progress)
            val measure = root.findViewById<TextView>(R.id.launcher_panel_percent)
            val step = root.findViewById<TextView>(R.id.launcher_panel_step)
            val reopen = root.findViewById<View>(R.id.launcher_action_reopen_page)
            val chips = root.findViewById<ViewGroup>(R.id.launcher_panel_chips)
            panel.update(LauncherUiState(
                session = SessionState(serverPhase = ServerPhase.DOWNLOADING,
                    serverDetail = "Downloading", progress = Progress(1024, 4096, ProgressUnit.BYTES)),
                step = 6,
            ))
            assertEquals(View.VISIBLE, progress.visibility)
            assertFalse(progress.isIndeterminate)
            assertEquals(25, progress.progress)
            assertEquals("Downloading", root.findViewById<TextView>(R.id.launcher_panel_status).text.toString())
            assertEquals(context.getString(R.string.progress_step, 6, InstallProgress.STEP_COUNT), step.text.toString())
            assertEquals(context.getString(R.string.progress_percent, 25) + " · 1 KB / 4 KB", measure.text.toString())
            panel.update(LauncherUiState(session = SessionState(serverPhase = ServerPhase.DOWNLOADING)))
            assertTrue(progress.isIndeterminate)
            assertEquals(context.getString(R.string.progress_working), measure.text.toString())
            val ready = LauncherUiState(
                session = SessionState(serverPhase = ServerPhase.READY, browserPhase = BrowserPhase.ERROR,
                    browserDetail = "Renderer exited"),
                observer = ObserverSnapshot(observerReady = true),
                protection = ProtectionSnapshot(enabled = true, wakeHeld = true),
                canReopenBrowser = true,
            )
            panel.update(ready)
            assertEquals(View.GONE, progress.visibility)
            assertEquals(View.GONE, step.visibility)
            assertEquals(View.GONE, measure.visibility)
            assertEquals(View.VISIBLE, (reopen.parent as View).visibility)
            assertEquals("Renderer exited", root.findViewById<TextView>(R.id.launcher_panel_status).text.toString())
            assertEquals(context.getString(R.string.chip_wake_held), (chips.getChildAt(0) as TextView).text.toString())
            assertEquals(context.getString(R.string.chip_observer_ready), (chips.getChildAt(1) as TextView).text.toString())
            panel.update(ready)
            assertSame(root, panel.root)
            panel.update(LauncherUiState())
            assertEquals(View.GONE, (reopen.parent as View).visibility)
        }
    }

    @Test fun recoveryActionClosesControlsBeforeCallingTheHost() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val listener = Listener()
            val panel = ControlPanel(instrumentation.targetContext, listener)
            panel.update(LauncherUiState(canReopenBrowser = true))
            panel.root.findViewById<View>(R.id.launcher_action_reopen_page).performClick()
            assertEquals(listOf("close", "reopen"), listener.calls)
        }
    }
}
