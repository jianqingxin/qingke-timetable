package com.qingke.timetable

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Lightweight fallback crash viewer so if any OEM-specific runtime exception ever occurs,
 * the user can immediately inspect/copy the exact stack trace instead of a silent exit.
 */
class CrashGuardActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val trace = intent.getStringExtra(EXTRA_TRACE) ?: "未知异常"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 80, 40, 48)
        }
        val title = TextView(this).apply {
            text = "轻刻课表检测到异常"
            textSize = 19f
        }
        val copyBtn = Button(this).apply {
            text = "复制错误日志"
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("QingKe Crash", trace))
                Toast.makeText(this@CrashGuardActivity, "已复制错误日志", Toast.LENGTH_SHORT).show()
            }
        }
        val scroll = ScrollView(this)
        val body = TextView(this).apply {
            text = trace
            textSize = 11f
            setTextIsSelectable(true)
        }
        scroll.addView(body)
        root.addView(title)
        root.addView(copyBtn)
        root.addView(scroll)
        setContentView(root)
    }

    companion object {
        const val EXTRA_TRACE = "extra_trace"

        fun install(context: Context) {
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val intent = Intent(context, CrashGuardActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        putExtra(EXTRA_TRACE, throwable.stackTraceToString().take(6000))
                    }
                    context.startActivity(intent)
                    Thread.sleep(300)
                }
                previous?.uncaughtException(thread, throwable)
            }
        }
    }
}
