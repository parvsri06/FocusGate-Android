package com.example.focusgate

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.button.MaterialButton

/**
 * "Build Your QB" guide. Hands the user a ready-made prompt for their AI, explains the
 * steps, and lets them copy or save a sample file the AI can match. Nothing here writes to
 * the active question bank — the generated file is loaded afterwards from the dashboard.
 */
class BuildQbActivity : AppCompatActivity() {

    /** Lets the user save the sample as a real .json file they can attach in their AI chat. */
    private val saveSample =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) writeSample(uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_build_qb)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        findViewById<View>(R.id.backButton).setOnClickListener { finish() }

        findViewById<TextView>(R.id.promptText).text = QbTemplate.AI_PROMPT
        findViewById<TextView>(R.id.sampleText).text = QbTemplate.SAMPLE_JSON

        findViewById<MaterialButton>(R.id.copyPromptButton).setOnClickListener {
            copyToClipboard("FocusGate QB prompt", QbTemplate.AI_PROMPT)
            Toast.makeText(this, "Prompt copied. Paste it into your AI chat.", Toast.LENGTH_SHORT).show()
        }

        findViewById<MaterialButton>(R.id.copySampleButton).setOnClickListener {
            copyToClipboard("FocusGate QB sample", QbTemplate.SAMPLE_JSON)
            Toast.makeText(this, "Sample copied.", Toast.LENGTH_SHORT).show()
        }

        findViewById<MaterialButton>(R.id.saveSampleButton).setOnClickListener {
            saveSample.launch("focusgate_sample.json")
        }
    }

    private fun copyToClipboard(label: String, text: String) {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun writeSample(uri: Uri) {
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(QbTemplate.SAMPLE_JSON.toByteArray()) }
            Toast.makeText(this, "Sample file saved.", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Couldn't save the file: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
