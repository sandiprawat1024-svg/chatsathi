package com.chatsaathi.translator

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions

class MainActivity : AppCompatActivity() {

    private lateinit var tvModelStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvModelStatus = findViewById(R.id.tvModelStatus)
        val btnDownloadModel = findViewById<Button>(R.id.btnDownloadModel)
        val btnPermission = findViewById<Button>(R.id.btnPermission)
        val btnStartService = findViewById<Button>(R.id.btnStartService)
        val btnStopService = findViewById<Button>(R.id.btnStopService)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    101
                )
            }
        }

        btnDownloadModel.setOnClickListener {
            downloadTranslationModels()
        }

        btnPermission.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(this, "Floating Bubble permission pehle se ON hai!", Toast.LENGTH_SHORT).show()
            }
        }

        btnStartService.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Pehle Step 2 (Floating Permission) ON karein!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val intent = Intent(this, FloatingBubbleService::class.java)
            ContextCompat.startForegroundService(this, intent)
            moveTaskToBack(true)
        }

        btnStopService.setOnClickListener {
            stopService(Intent(this, FloatingBubbleService::class.java))
            Toast.makeText(this, "ChatSaathi Bubble band ho gaya.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun downloadTranslationModels() {
        tvModelStatus.text = "Model Status: Downloading (Internet ON rakhein)..."
        val conditions = DownloadConditions.Builder().build()

        val enToHi = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.ENGLISH)
                .setTargetLanguage(TranslateLanguage.HINDI)
                .build()
        )
        val hiToEn = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.HINDI)
                .setTargetLanguage(TranslateLanguage.ENGLISH)
                .build()
        )

        enToHi.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                hiToEn.downloadModelIfNeeded(conditions)
                    .addOnSuccessListener {
                        tvModelStatus.text = "Model Status: Ready (Offline Mode ON)"
                        Toast.makeText(this, "Dono models download ho gaye!", Toast.LENGTH_SHORT).show()
                    }
                    .addOnFailureListener { e ->
                        tvModelStatus.text = "Error (Hi->En): ${e.localizedMessage}"
                    }
            }
            .addOnFailureListener { e ->
                tvModelStatus.text = "Error (En->Hi): ${e.localizedMessage}"
            }
    }
}
