package com.chatsaathi.translator

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlin.math.abs

class FloatingBubbleService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: View
    private lateinit var params: WindowManager.LayoutParams

    private lateinit var bubbleContainer: LinearLayout
    private lateinit var panelContainer: LinearLayout
    private lateinit var tvHindiResult: TextView
    private lateinit var etHindiReply: EditText
    private lateinit var tvEnglishResult: TextView

    private lateinit var enToHiTranslator: Translator
    private lateinit var hiToEnTranslator: Translator

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        initTranslators()
        setupFloatingWindow()
    }

    private fun startForegroundNotification() {
        val channelId = "chatsaathi_channel"
        val channel = NotificationChannel(
            channelId,
            "ChatSaathi Service",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("ChatSaathi Active")
            .setContentText("Floating translator chal raha hai")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .build()

        startForeground(1, notification)
    }

    private fun initTranslators() {
        enToHiTranslator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.HINDI)
                .build()
        )
        hiToEnTranslator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.HINDI)
                .setTargetLanguage(TranslateLanguage.ENGLISH)
                .build()
        )
    }

    private fun setupFloatingWindow() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        floatingView = LayoutInflater.from(this).inflate(R.layout.layout_floating_bubble, null)

        val layoutFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutFlag,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = 20
        params.y = 300

        windowManager.addView(floatingView, params)

        bubbleContainer = floatingView.findViewById(R.id.bubbleContainer)
        panelContainer = floatingView.findViewById(R.id.panelContainer)
        tvHindiResult = floatingView.findViewById(R.id.tvHindiResult)
        etHindiReply = floatingView.findViewById(R.id.etHindiReply)
        tvEnglishResult = floatingView.findViewById(R.id.tvEnglishResult)

        val btnClosePanel = floatingView.findViewById<Button>(R.id.btnClosePanel)
        val btnPasteAndTranslate = floatingView.findViewById<Button>(R.id.btnPasteAndTranslate)
        val btnTranslateReply = floatingView.findViewById<Button>(R.id.btnTranslateReply)
        val btnCopyEnglish = floatingView.findViewById<Button>(R.id.btnCopyEnglish)

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        bubbleContainer.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(floatingView, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val diffX = abs(event.rawX - initialTouchX)
                    val diffY = abs(event.rawY - initialTouchY)
                    if (diffX < 10 && diffY < 10) {
                        openPanel()
                    }
                    true
                }
                else -> false
            }
        }

        btnClosePanel.setOnClickListener {
            closePanel()
        }

        btnPasteAndTranslate.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()

            if (clipText.isNullOrEmpty()) {
                tvHindiResult.text = "Clipboard khaali hai! Pehle WhatsApp message Copy karein."
                return@setOnClickListener
            }

            tvHindiResult.text = "Translating..."
            enToHiTranslator.translate(clipText)
                .addOnSuccessListener { translated ->
                    tvHindiResult.text = translated
                }
                .addOnFailureListener {
                    tvHindiResult.text = "Error: Pehle app mein Offline Model download karein."
                }
        }

        btnTranslateReply.setOnClickListener {
            val hindiText = etHindiReply.text.toString().trim()
            if (hindiText.isEmpty()) {
                Toast.makeText(this, "Pehle Hindi mein reply likhein", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            tvEnglishResult.text = "Converting..."
            hiToEnTranslator.translate(hindiText)
                .addOnSuccessListener { translated ->
                    tvEnglishResult.text = translated
                }
                .addOnFailureListener {
                    tvEnglishResult.text = "Error: Offline Model ready nahi hai."
                }
        }

        btnCopyEnglish.setOnClickListener {
            val englishText = tvEnglishResult.text.toString()
            if (englishText.isNotEmpty() && !englishText.startsWith("English reply") && !englishText.startsWith("Error")) {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("ChatSaathi Reply", englishText)
                clipboard.setPrimaryClip(clip)
                Toast.makeText(this, "English Reply Copied! Ab WhatsApp mein Paste karein.", Toast.LENGTH_SHORT).show()
                closePanel()
            }
        }
    }

    private fun openPanel() {
        params.flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        bubbleContainer.visibility = View.GONE
        panelContainer.visibility = View.VISIBLE
        windowManager.updateViewLayout(floatingView, params)
    }

    private fun closePanel() {
        params.flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        panelContainer.visibility = View.GONE
        bubbleContainer.visibility = View.VISIBLE
        windowManager.updateViewLayout(floatingView, params)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::floatingView.isInitialized) {
            windowManager.removeView(floatingView)
        }
        enToHiTranslator.close()
        hiToEnTranslator.close()
    }
}
