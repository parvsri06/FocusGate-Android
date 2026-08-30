package com.example.focusgate

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.CountDownTimer
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.TextView
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isInvisible
import com.google.android.material.button.MaterialButton
import kotlin.math.ceil

/**
 * The gate. Shown over a blocked app; a correct answer unlocks that app for the
 * configured number of minutes.
 *
 * Three wrong answers — three different questions — and the gate stops accepting anything
 * for a minute. The count lives in [GateAttempts] rather than in this activity, so leaving
 * and coming back does not hand out a fresh set of tries.
 */
class MathOverlayActivity : AppCompatActivity() {

    private lateinit var targetPackage: String
    private lateinit var questionText: TextView
    private lateinit var answerInput: EditText
    private lateinit var feedbackText: TextView
    private lateinit var submitButton: MaterialButton
    private lateinit var gateFooter: TextView

    private var currentQuestion: Question? = null
    private var cooldownTimer: CountDownTimer? = null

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

        questionText = findViewById(R.id.questionText)
        answerInput = findViewById(R.id.answerInput)
        feedbackText = findViewById(R.id.feedbackText)
        submitButton = findViewById(R.id.submitButton)
        gateFooter = findViewById(R.id.gateFooter)

        submitButton.setOnClickListener { checkAnswer() }
        answerInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                checkAnswer()
                true
            } else {
                false
            }
        }

        bindTarget(intent)
    }

    /**
     * The activity is singleInstance, so gating a second app reuses this instance. Rebind
     * everything to the new target instead of leaving the previous package's question up.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        bindTarget(intent)
    }

    private fun bindTarget(intent: Intent) {
        targetPackage = intent.getStringExtra("target_package") ?: ""

        findViewById<TextView>(R.id.gateHeadline).text = "Answer to open ${appLabel()}"
        findViewById<TextView>(R.id.gateSubhead).text =
            "One question stands between you and the scroll."

        cooldownTimer?.cancel()
        cooldownTimer = null

        val remaining = GateAttempts.cooldownRemaining(this, targetPackage)
        if (remaining > 0) {
            // Returning mid-cooldown: keep the lockout running rather than restarting it.
            questionText.setText(R.string.gate_cooldown_heading)
            startCooldown(remaining)
        } else {
            // A cooldown that has run out entitles the user to a clean set of tries.
            if (GateAttempts.wrongCount(this, targetPackage) >= GateAttempts.MAX_ATTEMPTS) {
                GateAttempts.reset(this, targetPackage)
            }
            feedbackText.isInvisible = true
            loadNextQuestion()
            setAnswering(true)
        }
    }

    private fun checkAnswer() {
        val question = currentQuestion ?: return
        // Belt and braces: the button is disabled during a cooldown, the IME action isn't.
        if (GateAttempts.cooldownRemaining(this, targetPackage) > 0) return

        // Any of the question's accepted answers counts, ignoring case and spacing.
        if (question.matches(answerInput.text.toString())) {
            GateAttempts.reset(this, targetPackage)
            UnlockState.unlock(this, targetPackage, Prefs.unlockMinutes(this))
            finish()
            return
        }

        answerInput.text.clear()
        if (GateAttempts.recordWrong(this, targetPackage)) {
            questionText.setText(R.string.gate_cooldown_heading)
            startCooldown(GateAttempts.COOLDOWN_MILLIS)
            return
        }

        val left = GateAttempts.triesLeft(this, targetPackage)
        feedbackText.text = "Not quite — $left ${plural(left, "try", "tries")} left, new question."
        feedbackText.isInvisible = false
        loadNextQuestion()
    }

    /** Freezes the gate for [millis], counting down in place, then hands back a fresh set of tries. */
    private fun startCooldown(millis: Long) {
        setAnswering(false)
        hideKeyboard()

        cooldownTimer?.cancel()
        cooldownTimer = object : CountDownTimer(millis, 250L) {
            override fun onTick(millisUntilFinished: Long) {
                val seconds = ceil(millisUntilFinished / 1000.0).toInt()
                feedbackText.text = "${GateAttempts.MAX_ATTEMPTS} wrong answers. " +
                    "No more tries for $seconds ${plural(seconds, "second")}."
                feedbackText.isInvisible = false
                submitButton.text = "Locked · ${seconds}s"
            }

            override fun onFinish() {
                GateAttempts.reset(this@MathOverlayActivity, targetPackage)
                feedbackText.text = "That's the minute. Here's a fresh question."
                feedbackText.isInvisible = false
                loadNextQuestion()
                setAnswering(true)
            }
        }.start()
    }

    /** Switches the input and the button between "answer me" and "locked out". */
    private fun setAnswering(enabled: Boolean) {
        answerInput.isEnabled = enabled
        answerInput.alpha = if (enabled) 1f else 0.4f
        submitButton.isEnabled = enabled
        if (enabled) {
            submitButton.setText(R.string.action_unlock)
            val minutes = Prefs.unlockMinutes(this)
            gateFooter.text = "A correct answer unlocks it for $minutes ${plural(minutes, "minute")}. " +
                "${GateAttempts.MAX_ATTEMPTS} wrong answers and the gate pauses for a minute."
        } else {
            gateFooter.setText(R.string.gate_cooldown_footer)
        }
    }

    private fun loadNextQuestion() {
        // Skip anything already asked in this run so the three tries are three real questions.
        val question = QuestionBank.nextQuestion(this, GateAttempts.askedPrompts(this, targetPackage))
        currentQuestion = question
        GateAttempts.rememberAsked(this, targetPackage, question.prompt)
        questionText.text = question.prompt
        answerInput.text.clear()
    }

    private fun hideKeyboard() {
        getSystemService(InputMethodManager::class.java)
            ?.hideSoftInputFromWindow(answerInput.windowToken, 0)
    }

    override fun onDestroy() {
        super.onDestroy()
        cooldownTimer?.cancel()
    }

    /** Friendly name of the app being gated, falling back to its package name. */
    private fun appLabel(): String = try {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(targetPackage, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        targetPackage
    }

    private fun plural(count: Int, one: String, many: String = "${one}s") =
        if (count == 1) one else many
}
