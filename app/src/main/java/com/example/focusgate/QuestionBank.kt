package com.example.focusgate

import android.content.Context
import org.json.JSONArray
import java.io.File

data class Question(val prompt: String, val answer: String)

/**
 * Holds the active question bank and hands out shuffled questions.
 *
 * The bank is whatever JSON file the user loaded on the settings screen, copied into
 * internal storage so it survives the source file being moved or deleted. Until they
 * load one, the small bundled sample in assets/questions.json is used.
 *
 * Expected format: a JSON array of {"prompt": "...", "answer": "..."} objects.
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
            val answer = obj.optString("answer").trim()
            if (prompt.isNotEmpty() && answer.isNotEmpty()) parsed.add(Question(prompt, answer))
        }
        if (parsed.isEmpty()) {
            throw IllegalArgumentException("No usable questions found — each entry needs a \"prompt\" and an \"answer\".")
        }
        return parsed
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
            listOf(Question("Question bank could not be read. Type: ok", "ok"))
        }
        questions = loaded.shuffled()
        index = 0
    }

    fun questionCount(context: Context): Int {
        ensureLoaded(context)
        return questions.size
    }

    fun nextQuestion(context: Context): Question {
        ensureLoaded(context)
        if (index >= questions.size) {
            questions = questions.shuffled()
            index = 0
        }
        return questions[index++]
    }
}
