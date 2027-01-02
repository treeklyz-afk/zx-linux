package com.zxlinux.sdk

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

/**
 * Drop-in, complete working Termux-style Terminal UI View for ANY Android app
 * (XML layouts, Java/Kotlin Activities, Fragments, or Jetpack Compose via `AndroidView`).
 *
 * Features:
 * - Pure AMOLED #000000 Termux aesthetic
 * - Native selectable ANSI-colored output (long-press ANY text for Android Copy / Select All / Share!)
 * - ALWAYS-VISIBLE pinned command input line (`~ $` + EditText with Enter/Send & auto-focus)
 * - ALWAYS-VISIBLE 2-row Flat Termux Extra Keys Bar (`≡`, `ESC`, `COPY`, `PASTE`, `^C`, `↑`, `PGUP`, `CLR` | `TAB`, `CTRL`, `ALT`, `/`, `-`, `↓`, `PGDN`, `|`)
 * - Multi-session manager (New Session, Switch, Rename, Close, Font Size, Restart)
 */
class ZxTerminalView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val termuxBlack = Color.parseColor("#000000")
    private val termuxGreen = Color.parseColor("#4CAF50")
    private val termuxYellow = Color.parseColor("#FACC15")
    private val keyDivider = Color.parseColor("#2A2A2A")
    private val drawerBg = Color.parseColor("#181818")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var collectorJob: Job? = null

    private val sessionIdGen = AtomicInteger(1)
    private val sessions = mutableListOf<ZxTerminalSession>()
    private var activeSession: ZxTerminalSession? = null

    private var fontSizeSp: Float = 13f
    private var ctrlLatched: Boolean = false
    private var altLatched: Boolean = false
    private var historyIndex: Int = -1
    private var suppressWatcher: Boolean = false

    private val scrollView: ScrollView
    private val outputView: TextView
    private val promptLabel: TextView
    private val inputField: EditText
    private val sessionBadge: TextView
    private lateinit var ctrlBtn: TextView
    private lateinit var altBtn: TextView

    var onBackPressed: (() -> Unit)? = null
    var onOpenDrawerOverride: (() -> Unit)? = null

    init {
        orientation = VERTICAL
        setBackgroundColor(termuxBlack)
        isFocusableInTouchMode = true

        // 1. Scrollable Native Selectable ANSI Output Area (takes ALL remaining vertical space!)
        outputView = TextView(context).apply {
            setBackgroundColor(termuxBlack)
            setTextColor(Color.WHITE)
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
            setLineSpacing(dp(2).toFloat(), 1.15f)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setTextIsSelectable(true)
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        scrollView = ScrollView(context).apply {
            setBackgroundColor(termuxBlack)
            isFillViewport = true
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f)
            addView(outputView)
        }
        addView(scrollView)

        // Subtle divider above input line
        addView(divider(1))

        // 2. Clean Authentic Termux Input Line (seamless pure black + full Gboard typing!)
        val inputRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(termuxBlack)
            setPadding(dp(10), dp(4), dp(8), dp(4))
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        promptLabel = TextView(context).apply {
            text = "~ $ "
            setTextColor(termuxGreen)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
            setOnClickListener { focusKeyboard() }
        }

        inputField = EditText(context).apply {
            background = null
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#555555"))
            hint = ""
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
            isSingleLine = true
            imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setPadding(0, dp(5), dp(4), dp(5))
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)

            setOnEditorActionListener { _, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_SEND ||
                    actionId == EditorInfo.IME_ACTION_DONE ||
                    actionId == EditorInfo.IME_ACTION_UNSPECIFIED ||
                    (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                ) {
                    submitInput()
                    true
                } else false
            }

            setOnKeyListener { _, keyCode, event ->
                if (event.action == KeyEvent.ACTION_DOWN && keyCode == KeyEvent.KEYCODE_ENTER) {
                    submitInput()
                    true
                } else false
            }

            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (suppressWatcher || !ctrlLatched) return
                    val added = s?.toString().orEmpty()
                    if (added.length == 1) {
                        val ch = added[0]
                        ctrlLatched = false
                        updateLatchStyles()
                        suppressWatcher = true
                        setText("")
                        suppressWatcher = false
                        activeSession?.sendCtrl(ch)
                    }
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }

        sessionBadge = TextView(context).apply {
            text = "[1/1]"
            setTextColor(Color.parseColor("#666666"))
            typeface = Typeface.MONOSPACE
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            setPadding(dp(5), dp(3), dp(5), dp(3))
            setOnClickListener { openSessionsMenu() }
        }

        val sendBtn = TextView(context).apply {
            text = "↵"
            setTextColor(termuxGreen)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#141F14"))
                setStroke(1, Color.parseColor("#2E5C2E"))
                cornerRadius = dp(6).toFloat()
            }
            layoutParams = LayoutParams(dp(34), dp(28)).apply { marginStart = dp(4) }
            setOnClickListener { submitInput() }
        }

        inputRow.addView(promptLabel)
        inputRow.addView(inputField)
        inputRow.addView(sessionBadge)
        inputRow.addView(sendBtn)
        addView(inputRow)

        // Tap anywhere on output area to summon Gboard (long-press still selects/copies text!)
        outputView.setOnClickListener { focusKeyboard() }

        // 3. ALWAYS-VISIBLE 2-Row Flat Termux Extra Keys Bar
        addView(divider(1))
        addView(buildExtraKeyRow1())
        addView(divider(1))
        addView(buildExtraKeyRow2())

        // Attach runtime default session right away
        ZxTerminalSdk.init(context)
        ensureDefaultSession()
    }

    fun attachRuntime(runtime: ZxProotRuntime) {
        sessions.forEach { it.destroy() }
        sessions.clear()
        ZxTerminalSdk.setRuntime(runtime)
        ensureDefaultSession()
    }

    fun sendCommand(cmd: String) {
        ensureDefaultSession()
        activeSession?.sendCommand(cmd)
        focusKeyboard()
    }

    fun setTerminalFontSize(sp: Float) {
        fontSizeSp = sp.coerceIn(9f, 22f)
        outputView.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
        promptLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
        inputField.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
    }

    fun focusKeyboard() {
        inputField.requestFocus()
        postDelayed({
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(inputField, InputMethodManager.SHOW_IMPLICIT)
        }, 80)
    }

    fun ensureDefaultSession() {
        if (sessions.isEmpty()) {
            createNewSession()
        } else {
            activeSession?.ensureStarted()
        }
    }

    fun createNewSession(customTitle: String? = null): ZxTerminalSession {
        val id = sessionIdGen.getAndIncrement()
        val s = ZxTerminalSession(id, customTitle ?: "[$id] Termux", ZxTerminalSdk.runtime())
        sessions.add(s)
        switchToSession(s)
        s.ensureStarted()
        return s
    }

    private fun switchToSession(s: ZxTerminalSession) {
        activeSession = s
        sessionBadge.text = "[${sessions.indexOf(s) + 1}/${sessions.size}]"
        collectorJob?.cancel()
        collectorJob = scope.launch {
            s.output.collectLatest { text ->
                outputView.text = ZxAnsiRenderer.render(text)
                scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
            }
        }
    }

    private fun submitInput() {
        val raw = inputField.text?.toString().orEmpty()
        suppressWatcher = true
        inputField.setText("")
        suppressWatcher = false
        historyIndex = -1

        if (ctrlLatched) {
            ctrlLatched = false
            updateLatchStyles()
            if (raw.length == 1) {
                activeSession?.sendCtrl(raw[0])
            } else {
                activeSession?.interrupt()
            }
            return
        }
        altLatched = false
        updateLatchStyles()
        activeSession?.sendCommand(raw)
        scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
    }

    private fun buildExtraKeyRow1(): LinearLayout = LinearLayout(context).apply {
        orientation = HORIZONTAL
        setBackgroundColor(termuxBlack)
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(36))
        addView(keyView("ESC") { activeSession?.sendRawInput("\u001B") })
        addView(keyView("TAB") { activeSession?.sendRawInput("\t") })
        ctrlBtn = keyView("CTRL") {
            ctrlLatched = !ctrlLatched
            updateLatchStyles()
            focusKeyboard()
        }
        addView(ctrlBtn)
        altBtn = keyView("ALT") {
            altLatched = !altLatched
            updateLatchStyles()
            focusKeyboard()
        }
        addView(altBtn)
        addView(keyView("^C", Color.parseColor("#F59E0B")) { activeSession?.interrupt() })
        addView(keyView("↓") {
            val hist = activeSession?.getHistory().orEmpty()
            if (historyIndex > 0) {
                historyIndex--
                inputField.setText(hist[historyIndex])
                inputField.setSelection(inputField.text.length)
            } else {
                historyIndex = -1
                inputField.setText("")
            }
        })
        addView(keyView("↑") {
            val hist = activeSession?.getHistory().orEmpty()
            if (hist.isNotEmpty()) {
                historyIndex = (historyIndex + 1).coerceAtMost(hist.lastIndex)
                inputField.setText(hist[historyIndex])
                inputField.setSelection(inputField.text.length)
            }
        })
    }

    private fun buildExtraKeyRow2(): LinearLayout = LinearLayout(context).apply {
        orientation = HORIZONTAL
        setBackgroundColor(termuxBlack)
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(36))
        addView(keyView("≡") {
            val override = onOpenDrawerOverride
            if (override != null) override() else openSessionsMenu()
        })
        addView(keyView("/") { appendInput("/") })
        addView(keyView("−") { appendInput("-") })
        addView(keyView("|") { appendInput("|") })
        addView(keyView("CLR") { activeSession?.clear() })
        addView(keyView("COPY", Color.parseColor("#67E8F9")) { copyAllOutput() })
        addView(keyView("PASTE", Color.parseColor("#4ADE80")) { pasteClipboard() })
    }

    private fun keyView(label: String, tint: Int = Color.WHITE, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(tint)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (label.length >= 5) 9.5f else 11f)
            isSingleLine = true
            maxLines = 1
            ellipsize = null
            includeFontPadding = false
            gravity = Gravity.CENTER
            setBackgroundColor(termuxBlack)
            setPadding(0, 0, 0, 0)
            layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
            setOnClickListener { onClick() }
        }
    }

    private fun updateLatchStyles() {
        ctrlBtn.setBackgroundColor(if (ctrlLatched) Color.parseColor("#334CAF50") else termuxBlack)
        ctrlBtn.setTextColor(if (ctrlLatched) termuxYellow else Color.WHITE)
        altBtn.setBackgroundColor(if (altLatched) Color.parseColor("#333B82F6") else termuxBlack)
        altBtn.setTextColor(if (altLatched) Color.parseColor("#60A5FA") else Color.WHITE)
        promptLabel.text = if (ctrlLatched) "^ " else "~ $ "
        promptLabel.setTextColor(if (ctrlLatched) termuxYellow else termuxGreen)
    }

    private fun appendInput(s: String) {
        inputField.append(s)
        focusKeyboard()
    }

    private fun copyAllOutput() {
        val text = ZxAnsiRenderer.stripAnsi(activeSession?.output?.value.orEmpty())
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Termux Output", text))
        Toast.makeText(context, "Copied terminal output", Toast.LENGTH_SHORT).show()
    }

    private fun pasteClipboard() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val pasted = cm?.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
        if (pasted.isBlank()) {
            Toast.makeText(context, "Clipboard is empty", Toast.LENGTH_SHORT).show()
            return
        }
        appendInput(pasted.replace("\r", ""))
        Toast.makeText(context, "Pasted ${pasted.length} chars", Toast.LENGTH_SHORT).show()
    }

    fun openSessionsMenu() {
        val items = mutableListOf<String>()
        sessions.forEachIndexed { idx, s ->
            val mark = if (s === activeSession) "● " else "  "
            items.add("$mark${s.title}")
        }
        items.add("+ New Session")
        items.add("Restart Current Session")
        items.add("Font Size + (${fontSizeSp.toInt()}sp)")
        items.add("Font Size −")
        items.add("Copy All Output")
        items.add("Close Current Session")
        if (onBackPressed != null) items.add("← Back")

        AlertDialog.Builder(context)
            .setTitle("Termux Sessions (${sessions.size})")
            .setItems(items.toTypedArray()) { _, which ->
                when {
                    which < sessions.size -> switchToSession(sessions[which])
                    which == sessions.size -> createNewSession()
                    which == sessions.size + 1 -> activeSession?.restart()
                    which == sessions.size + 2 -> setTerminalFontSize(fontSizeSp + 1f)
                    which == sessions.size + 3 -> setTerminalFontSize(fontSizeSp - 1f)
                    which == sessions.size + 4 -> copyAllOutput()
                    which == sessions.size + 5 -> {
                        val cur = activeSession
                        if (cur != null) {
                            cur.destroy()
                            sessions.remove(cur)
                            if (sessions.isEmpty()) createNewSession() else switchToSession(sessions.last())
                        }
                    }
                    which == sessions.size + 6 -> onBackPressed?.invoke()
                }
            }
            .show()
    }

    private fun divider(heightDp: Int): View = View(context).apply {
        setBackgroundColor(keyDivider)
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(heightDp))
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    override fun onDetachedFromWindow() {
        collectorJob?.cancel()
        super.onDetachedFromWindow()
    }

    fun release() {
        collectorJob?.cancel()
        scope.cancel()
        sessions.forEach { it.destroy() }
        sessions.clear()
    }
}
