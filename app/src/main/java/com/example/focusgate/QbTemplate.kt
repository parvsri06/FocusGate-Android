package com.example.focusgate

/**
 * The one fixed format FocusGate accepts for a question bank, plus the ready-made prompt
 * that gets an AI to produce exactly that. Kept in one place so the Build-Your-QB screen,
 * the saved sample file, and the importer never drift apart.
 */
object QbTemplate {

    /** The canonical sample — this is precisely the shape [QuestionBank.parse] expects. */
    const val SAMPLE_JSON = """[
  { "prompt": "What is 17 * 23?", "answers": ["391"] },
  { "prompt": "Solve for x: 2x + 7 = 25", "answers": ["9", "x = 9"] },
  { "prompt": "What is the derivative of sin(x)?", "answers": ["cos(x)", "cosx", "cosine of x"] },
  { "prompt": "Convert binary 1011 to decimal", "answers": ["11", "eleven"] },
  { "prompt": "Time complexity of binary search?", "answers": ["O(log n)", "log n", "logarithmic"] },
  { "prompt": "Which SQL clause filters grouped rows?", "answers": ["HAVING", "having clause"] }
]"""

    /** The prompt the user copies and hands to their AI, with their material pasted at the end. */
    const val AI_PROMPT = """You are building a "question bank" file for a focus app called FocusGate.
FocusGate shows me ONE question before it lets me open a distracting app, and I unlock the
app only by typing a correct answer. I will give you my study material below — turn it
into a question bank.

Follow these rules EXACTLY:
1. Output ONLY a JSON array. No explanations, no commentary, no markdown, no code fences.
2. Each item is an object with exactly two fields: "prompt" (a string) and "answers"
   (an ARRAY of strings). Always use the plural "answers", and always an array — even
   when there is only one way to write the answer.
3. "prompt" is the question shown on screen. Any string in "answers" unlocks the app.
4. List EVERY reasonable way I might type the right answer — 2 to 4 entries is a good
   target. Put the cleanest, most canonical form first. For example:
   - a number and its word: "11", "eleven"
   - with and without the variable: "9", "x = 9"
   - notation and plain words: "O(log n)", "log n", "logarithmic"
   - a term with and without its qualifier: "mitochondria", "the mitochondria"
   - common synonyms and accepted abbreviations: "United States", "USA", "US"
   Do NOT list wrong answers, and do NOT list near-misses that would let me through
   without actually knowing the material.
5. Keep every answer SHORT — a single word, a number, or a short phrase. Never a sentence.
6. Matching ignores capitalisation and ALL spaces, so "Cos (X)" and "cos(x)" already count
   as the same answer. Do not waste entries on case or spacing variants; spend them on
   genuinely different wordings.
7. Base every question strictly on the material I provide. Do not invent facts.
8. Make 30 questions unless I say otherwise.

The output must match this format exactly:
[
  { "prompt": "What is 17 * 23?", "answers": ["391"] },
  { "prompt": "What is the derivative of sin(x)?", "answers": ["cos(x)", "cosx", "cosine of x"] }
]

My study material / topics:
<PASTE YOUR NOTES, TOPICS, OR TEXTBOOK CONTENT HERE>"""
}
