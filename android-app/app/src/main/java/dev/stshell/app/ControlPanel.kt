// SPDX-License-Identifier: AGPL-3.0-only
package dev.stshell.app

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import dev.stshell.core.LauncherUiState

interface ControlPanelListener {
    fun closeControls()
    fun notice(text: String)
    fun onStartSession()
    fun onReopenPage()
    fun onRestartSession()
    fun onStopSession()
    fun onCheckUpdates()
    fun onRedownloadSources()
    fun onToggleProtection()
    fun onOpenBatterySettings()
    fun onCopyDiagnostics()
    fun onOpenStartupLog()
    fun onOpenAbout()
}

/** Renders launcher status and turns panel controls into explicit host actions. */
internal class ControlPanel(
    private val context: Context,
    private val listener: ControlPanelListener,
) {
    private class Views(
        val root: ScrollView,
        val phase: TextView,
        val detail: TextView,
        val measure: TextView,
        val step: TextView,
        val progress: ProgressBar,
        val protection: TextView,
        val observer: TextView,
        val reopen: View,
    )

    private var renderedState: LauncherUiState? = null
    private val views = build()

    val root: ScrollView get() = views.root

    private fun dp(value: Int) = LauncherStyle.dp(context, value.toFloat())

    private fun build(): Views {
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(20))
        }
        column.addView(LauncherStyle.grabber(context), LinearLayout.LayoutParams(dp(38), dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(12)
        })
        val heading = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        heading.addView(LauncherStyle.title(context, R.string.launcher_panel_title),
            LinearLayout.LayoutParams(0, -2, 1f))
        heading.addView(LauncherStyle.textAction(context, R.string.launcher_panel_close, listener::closeControls))
        column.addView(heading)

        val card = LauncherStyle.card(context)
        val phaseRow = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        val phase = LauncherStyle.phaseLabel(context).apply { id = R.id.launcher_panel_phase }
        val step = LauncherStyle.body(context, 12f).apply { id = R.id.launcher_panel_step }
        phaseRow.addView(phase, LinearLayout.LayoutParams(0, -2, 1f))
        phaseRow.addView(step)
        card.addView(phaseRow)
        val detail = LauncherStyle.body(context, 13f).apply {
            id = R.id.launcher_panel_status
            maxLines = 3
        }
        card.addView(detail, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        val progress = LauncherStyle.progressBar(context).apply { id = R.id.launcher_panel_progress }
        card.addView(progress, LinearLayout.LayoutParams(-1, dp(8)).apply { topMargin = dp(10) })
        val measure = LauncherStyle.body(context, 12f).apply { id = R.id.launcher_panel_percent }
        card.addView(measure, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        val chips = LinearLayout(context).apply {
            id = R.id.launcher_panel_chips
            orientation = LinearLayout.HORIZONTAL
        }
        val protection = LauncherStyle.chip(context, "", context.getColor(R.color.launcher_text_secondary))
        val observer = LauncherStyle.chip(context, "", context.getColor(R.color.launcher_text_secondary))
        chips.addView(protection)
        chips.addView(observer, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        card.addView(chips, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(12) })
        column.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        fun action(
            labelRes: Int,
            kind: LauncherStyle.ButtonKind = LauncherStyle.ButtonKind.SECONDARY,
            callback: () -> Unit,
        ) = LauncherStyle.button(context, labelRes, kind) {
            listener.closeControls()
            try {
                callback()
            } catch (error: Exception) {
                listener.notice(error.message ?: context.getString(R.string.action_failed))
            }
        }

        fun section(titleRes: Int, vararg rows: View) {
            column.addView(LauncherStyle.sectionTitle(context, titleRes))
            val group = LauncherStyle.card(context)
            for ((index, row) in rows.withIndex()) {
                group.addView(row, LinearLayout.LayoutParams(-1, -2).apply {
                    if (index > 0) topMargin = dp(8)
                })
            }
            column.addView(group, LinearLayout.LayoutParams(-1, -2))
        }

        val reopen = LauncherStyle.actionRow(context,
            action(R.string.action_reopen_page) { listener.onReopenPage() }
                .apply { id = R.id.launcher_action_reopen_page })
            .apply { visibility = View.GONE }
        section(R.string.section_service,
            LauncherStyle.actionRow(context,
                action(R.string.action_start, LauncherStyle.ButtonKind.PRIMARY) { listener.onStartSession() }),
            reopen,
            LauncherStyle.actionRow(context,
                action(R.string.action_restart) { listener.onRestartSession() },
                action(R.string.action_stop, LauncherStyle.ButtonKind.DANGER) { listener.onStopSession() }))
        section(R.string.section_update,
            LauncherStyle.actionRow(context,
                action(R.string.action_check_update, LauncherStyle.ButtonKind.TONAL) { listener.onCheckUpdates() }),
            LauncherStyle.actionRow(context,
                action(R.string.action_redownload) { listener.onRedownloadSources() }))
        section(R.string.section_system,
            LauncherStyle.actionRow(context,
                action(R.string.action_background_protection) { listener.onToggleProtection() },
                action(R.string.action_battery_settings) { listener.onOpenBatterySettings() }))
        section(R.string.section_diagnostics,
            LauncherStyle.actionRow(context,
                action(R.string.action_diagnostics) { listener.onCopyDiagnostics() },
                action(R.string.action_startup_log) { listener.onOpenStartupLog() }),
            LauncherStyle.actionRow(context,
                action(R.string.action_about) { listener.onOpenAbout() }))

        val sheet = ScrollView(context).apply {
            id = R.id.launcher_controls_sheet
            background = LauncherStyle.sheetBackground(context)
            addView(column)
            isVerticalScrollBarEnabled = false
            clipToOutline = true
            accessibilityPaneTitle = context.getString(R.string.launcher_panel_title)
            isFocusableInTouchMode = true
        }
        return Views(sheet, phase, detail, measure, step, progress, protection, observer, reopen)
    }

    fun update(state: LauncherUiState) {
        if (state == renderedState) return
        renderedState = state
        val phase = state.displayPhase
        views.phase.text = context.getString(InstallProgress.labelRes(phase))
        LauncherStyle.applyDot(views.phase, context.getColor(InstallProgress.toneRes(phase)))
        views.step.text = if (state.step > 0) {
            context.getString(R.string.progress_step, state.step, InstallProgress.STEP_COUNT)
        } else ""
        views.step.visibility = if (state.step > 0) View.VISIBLE else View.GONE
        views.detail.text = state.displayDetail.ifEmpty { context.getString(R.string.progress_detail_empty) }
        val measure = InstallProgress.measure(context, state.progress)
        val busy = state.session.serverPhase.busy
        views.progress.visibility = if (busy) View.VISIBLE else View.GONE
        views.measure.visibility = if (busy) View.VISIBLE else View.GONE
        views.measure.text = measure.ifEmpty { context.getString(R.string.progress_working) }
        val percent = state.progress.percent
        views.progress.isIndeterminate = percent == null
        if (percent != null) {
            views.progress.max = 100
            views.progress.progress = percent
        }
        chip(views.protection, context.getString(when {
            state.protection.enabled && state.protection.wakeHeld -> R.string.chip_wake_held
            state.protection.enabled -> R.string.chip_protection_on
            else -> R.string.chip_protection_off
        }), if (state.protection.enabled) R.color.launcher_success else R.color.launcher_text_secondary)
        chip(views.observer,
            context.getString(if (state.observer.observerReady) R.string.chip_observer_ready else R.string.chip_observer_waiting),
            if (state.observer.observerReady) R.color.launcher_success else R.color.launcher_warning)
        views.reopen.visibility = if (state.canReopenBrowser) View.VISIBLE else View.GONE
    }

    private fun chip(view: TextView, text: String, colorRes: Int) {
        if (view.text != text) view.text = text
        LauncherStyle.applyDot(view, context.getColor(colorRes))
    }
}
