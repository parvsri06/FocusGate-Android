package com.example.focusgate

/**
 * The one fixed format FocusGate accepts for a question bank, plus the ready-made prompt
 * that gets an AI to produce exactly that. Kept in one place so the Build-Your-QB screen,
 * the saved sample file, and the importer never drift apart.
 */
object QbTemplate {

    /** The canonical sample — this is precisely the shape [QuestionBank.parse] expects. */
    const val SAMPLE_JSON = """[
  { "prompt": "What is 17 * 23?", "answer": "391" },
  { "prompt": "Solve for x: 2x + 7 = 25", "answer": "9" },
  { "prompt": "What is the derivative of sin(x)?", "answer": "cos(x)" },
  { "prompt": "Convert binary 1011 to decimal", "answer": "11" },
  { "prompt": "Time complexity of binary search?", "answer": "O(log n)" },
  { "prompt": "Which SQL clause filters grouped rows?", "answer": "HAVING" }
]"""

    /** The prompt the user copies and hands to their AI, with their material pasted at the end. */
    const val AI_PROMPT = """You are building a "question bank" file for a focus app called FocusGate.
FocusGate shows me ONE question before it lets me open a distracting app, and I unlock the
app only by typing the correct answer. I will give you my study material below — turn it
into a question bank.

Follow these rules EXACTLY:
1. Output ONLY a JSON array. No explanations, no commentary, no markdown, no code fences.
2. Each item is an object with exactly two string fields: "prompt" and "answer".
3. "prompt" is the question shown on screen. "answer" is the exact text I must type.
4. Keep every answer SHORT and unambiguous — a single word, number, or short phrase.
   Avoid answers that could reasonably be written more than one way.
5. Answers are checked case-insensitively and with spaces ignored, so "Cos (x)" and
   "cos(x)" both count as correct. Do not rely on capitalisation or spacing.
6. Base every question strictly on the material I provide. Do not invent facts.
7. Make 30 questions unless I say otherwise.

The output must match this format exactly:
[
  { "prompt": "What is 17 * 23?", "answer": "391" },
  { "prompt": "What is the derivative of sin(x)?", "answer": "cos(x)" }
]

My study material / topics:
<PASTE YOUR NOTES, TOPICS, OR TEXTBOOK CONTENT HERE>"""
}
