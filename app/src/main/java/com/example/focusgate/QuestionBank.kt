package com.example.focusgate

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * One gate question and every spelling of its answer that counts as correct.
 *
 * A question may accept several answers ("O(log n)", "log n", "logarithmic") so a right
 * answer worded differently still opens the app. Matching is case-insensitive and ignores
 * whitespace — see [matches].
 */
data class Question(val prompt: String, val answers: List<String>) {

    /** True when [given] equals any accepted answer, ignoring case and all whitespace. */
    fun matches(given: String): Boolean {
        val normalised = normalise(given)
        if (normalised.isEmpty()) return false
        return answers.any { normalise(it) == normalised }
    }

    companion object {
        /** Lower-cases and strips every space/tab/newline so "Cos (X)" == "cos(x)". */
        fun normalise(text: String): String =
            text.lowercase(Locale.ROOT).filterNot { it.isWhitespace() }
    }
}

/**
 * Holds the active question bank and hands out shuffled questions.
 *
 * The bank is whatever JSON file the user loaded on the settings screen, copied into
 * internal storage so it survives the source file being moved or deleted. Until they
 * load one, the small bundled sample in assets/questions.json is used.
 *
 * Expected format: a JSON array of objects with a "prompt" and either a single "answer"
 * string or an "answers" array of accepted strings.
 */
object QuestionBank {
    private const val IMPORTED_FILE = "question_bank.json"
    private const val BUNDLED_ASSET = "questions.json"

    private var questions: List<Question> = emptyList()
    private var index = 0

    private fun importedFile(context: Context) = File(context.applicationContext.filesDir, IMPORTED_FILE)

    fun hasImportedBank(context: Context): Boolean = importedFile(context).exists()

    /**
     * Reads a bank out of raw JSON text.
     * @throws IllegalArgumentException with a message worth showing the user.
     */
    fun parse(json: String): List<Question> {
        val array = try {
            JSONArray(json)
        } catch (e: Exception) {
            throw IllegalArgumentException("This isn't a JSON array. The file should start with [ and hold a list of questions.")
        }
        val parsed = ArrayList<Question>(array.length())
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val prompt = obj.optString("prompt").trim()
            val answers = readAnswers(obj)
            if (prompt.isNotEmpty() && answers.isNotEmpty()) parsed.add(Question(prompt, answers))
        }
        if (parsed.isEmpty()) {
            throw IllegalArgumentException(
                "No usable questions found — each entry needs a \"prompt\" plus an \"answer\" " +
                    "or an \"answers\" list."
            )
        }
        return parsed
    }

    /**
     * Collects the accepted answers for one entry. Both key names are honoured and both
     * accept either a bare string or an array, so every shape an AI is likely to emit —
     * "answer": "9", "answers": ["9", "nine"] — imports without hand-editing.
     * Duplicates that differ only in case or spacing are folded together.
     */
    private fun readAnswers(obj: JSONObject): List<String> {
        val collected = ArrayList<String>()
        for (key in arrayOf("answer", "answers")) {
            when (val value = obj.opt(key)) {
                is JSONArray -> for (i in 0 until value.length()) collected.add(value.optString(i))
                // A missing key, or an explicit JSON null — which opt() hands back as a
                // stand-in object whose toString is the word "null".
                null, JSONObject.NULL -> {}
                // Anything else, including a bare number an AI wrote without quotes.
                else -> collected.add(value.toString())
            }
        }
        val seen = HashSet<String>()
        return collected.map { it.trim() }
            .filter { it.isNotEmpty() && seen.add(Question.normalise(it)) }
    }

    /** Validates and installs a new bank, replacing any previous one. Returns the question count. */
    fun install(context: Context, json: String): Int {
        val parsed = parse(json)
        importedFile(context).writeText(json)
        questions = parsed.shuffled()
        index = 0
        return parsed.size
    }

    private fun ensureLoaded(context: Context) {
        if (questions.isNotEmpty()) return
        val file = importedFile(context)
        val json = if (file.exists()) {
            file.readText()
        } else {
            context.assets.open(BUNDLED_ASSET).bufferedReader().use { it.readText() }
        }
        val loaded = try {
            parse(json)
        } catch (e: IllegalArgumentException) {
            // Never leave the gate unanswerable — fall back to something solvable.
            listOf(Question("Question bank could not be read. Type: ok", listOf("ok")))
        }
        questions = loaded.shuffled()
        index = 0
    }

    fun questionCount(context: Context): Int {
        ensureLoaded(context)
        return questions.size
    }

    /**
     * The next question, avoiding any prompt in [exclude] so the three tries of one gate
     * attempt are three different questions. Falls back to a repeat only when the bank is
     * too small to offer anything new.
     */
    fun nextQuestion(context: Context, exclude: Set<String> = emptySet()): Question {
        ensureLoaded(context)
        // At most one full pass — after that every remaining question is excluded.
        repeat(questions.size) {
            val candidate = advance()
            if (candidate.prompt !in exclude) return candidate
        }
        return advance()
    }

    private fun advance(): Question {
        if (index >= questions.size) {
            questions = questions.shuffled()
            index = 0
        }
        return questions[index++]
    }
}
