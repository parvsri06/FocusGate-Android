package com.example.focusgate

import android.content.pm.PackageManager
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.TextView
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isInvisible
import com.google.android.material.button.MaterialButton

/**
 * The gate. Shown over a blocked app; a correct answer unlocks that app for the
 * configured number of minutes.
 */
class MathOverlayActivity : AppCompatActivity() {

    private lateinit var targetPackage: String
    private lateinit var questionText: TextView
    private lateinit var answerInput: EditText
    private lateinit var feedbackText: TextView

    private var currentAnswer: String = ""
    private var wrongAttempts = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_math_overlay)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.gateRoot)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // Deliberately no back-button skip — this is the whole point.
        onBackPressedDispatcher.addCallback(this) {}

        targetPackage = intent.getStringExtra("target_package") ?: ""

        questionText = findViewById(R.id.questionText)
        answerInput = findViewById(R.id.answerInput)
        feedbackText = findViewById(R.id.feedbackText)

        val minutes = Prefs.unlockMinutes(this)
        findViewById<TextView>(R.id.gateHeadline).text = "Answer to open ${appLabel()}"
        findViewById<TextView>(R.id.gateSubhead).text = "One question stands between you and the scroll."
        findViewById<TextView>(R.id.gateFooter).text =
            "A correct answer unlocks it for $minutes ${if (minutes == 1) "minute" else "minutes"}."

        loadNextQuestion()

        val submit = findViewById<MaterialButton>(R.id.submitButton)
        submit.setOnClickListener { checkAnswer() }
        answerInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                checkAnswer()
                true
            } else {
                false
            }
        }
    }

    private fun checkAnswer() {
        // Case- and space-insensitive: "cos(x)" and "Cos (x)" are the same answer.
        val given = answerInput.text.toString().replace(" ", "").lowercase()
        val expected = currentAnswer.replace(" ", "").lowercase()

        if (given.isNotEmpty() && given == expected) {
            UnlockState.unlock(this, targetPackage, Prefs.unlockMinutes(this))
            finish()
            return
        }

        wrongAttempts++
        feedbackText.text = "Not quite — here's another one. ($wrongAttempts wrong so far)"
        feedbackText.isInvisible = false
        loadNextQuestion()
    }

    private fun loadNextQuestion() {
        val question = QuestionBank.nextQuestion(this)
        currentAnswer = question.answer.trim()
        questionText.text = question.prompt
        answerInput.text.clear()
    }

    /** Friendly name of the app being gated, falling back to its package name. */
    private fun appLabel(): String = try {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(targetPackage, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        targetPackage
    }
}
