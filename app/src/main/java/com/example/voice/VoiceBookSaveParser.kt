package com.example.voice

sealed interface VoiceBookSaveResult {
    data object NotABookSaveCommand : VoiceBookSaveResult
    data class Parsed(
        val bookName: String,
        val contentToSave: String,
        val isCommandEntry: Boolean
    ) : VoiceBookSaveResult
    data class Ambiguous(
        val reason: String,
        val candidateBookName: String? = null,
        val candidateContent: String? = null
    ) : VoiceBookSaveResult
}

object VoiceBookSaveParser {

    // Matches commands such as:
    // "save this in Work: Finish sprint report"
    // "save this command in Important Commands: Turn on flashlight"
    // "remember this in Personal Notes that passport expires 2030"
    // "add to Daily Tasks: Call dentist at 4 PM"
    private val EXPLICIT_IN_BOOK_PATTERNS = listOf(
        Regex(
            """^(?:please\s+)?(?:save|store|put|add|remember)\s+(?:this\s+)?(?:(command|note)\s+)?(?:in|to|into)\s+([A-Za-z0-9 _\-]{2,48}?)\s*(?::|\bthat\b|\bis\b|-)\s*(.+)$""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """^(?:please\s+)?(?:save|store|add|remember)\s+["']?(.+?)["']?\s+(?:in|to|into)\s+(?:my\s+)?(?:book\s+)?([A-Za-z0-9 _\-]{2,48})$""",
            RegexOption.IGNORE_CASE
        )
    )

    private val BARE_AMBIGUOUS_PATTERN = Regex(
        """^(?:please\s+)?(?:save|store|put|add|remember)\s+(?:this|that|it|this\s+command|this\s+note)?\s*(?:in|to|into)\s*([A-Za-z0-9 _\-]{0,48})$""",
        RegexOption.IGNORE_CASE
    )

    private val WAKE_PREFIX_REGEX = Regex("""^(?:hey\s+touch|touch)\s*[,:-]?\s+""", RegexOption.IGNORE_CASE)

    fun parse(rawInput: String): VoiceBookSaveResult {
        val cleaned = rawInput.trim().replaceFirst(WAKE_PREFIX_REGEX, "").trim()
        if (cleaned.isBlank()) return VoiceBookSaveResult.NotABookSaveCommand

        // Pattern 1: "save [command|note] in <Book>: <Content>"
        val m1 = EXPLICIT_IN_BOOK_PATTERNS[0].matchEntire(cleaned)
        if (m1 != null) {
            val typeWord = m1.groupValues[1].trim().lowercase()
            val bookName = m1.groupValues[2].trim().trim('"', '\'', ',', '.')
            val content = m1.groupValues[3].trim()
            if (bookName.equals("memory", ignoreCase = true) || bookName.equals("memory center", ignoreCase = true)) {
                return VoiceBookSaveResult.NotABookSaveCommand
            }
            if (bookName.isBlank() || content.isBlank()) {
                return VoiceBookSaveResult.Ambiguous(
                    reason = "Please tell me both which Saved Book and the exact text or command to save.",
                    candidateBookName = bookName.takeIf { it.isNotBlank() },
                    candidateContent = content.takeIf { it.isNotBlank() }
                )
            }
            return VoiceBookSaveResult.Parsed(
                bookName = bookName,
                contentToSave = content,
                isCommandEntry = typeWord == "command"
            )
        }

        // Pattern 2: "save <Content> in <Book>"
        val m2 = EXPLICIT_IN_BOOK_PATTERNS[1].matchEntire(cleaned)
        if (m2 != null) {
            val contentRaw = m2.groupValues[1].trim()
            val bookName = m2.groupValues[2].trim().trim('"', '\'', ',', '.')
            if (bookName.equals("memory", ignoreCase = true) || bookName.equals("memory center", ignoreCase = true)) {
                return VoiceBookSaveResult.NotABookSaveCommand
            }
            if (contentRaw.equals("this", ignoreCase = true) ||
                contentRaw.equals("this command", ignoreCase = true) ||
                contentRaw.equals("this note", ignoreCase = true) ||
                contentRaw.equals("it", ignoreCase = true)
            ) {
                return VoiceBookSaveResult.Ambiguous(
                    reason = "Tell me what you want to save into \"$bookName\" (or confirm using the last assistant reply).",
                    candidateBookName = bookName.takeIf { it.isNotBlank() },
                    candidateContent = null
                )
            }
            if (bookName.isBlank() || contentRaw.isBlank()) {
                return VoiceBookSaveResult.Ambiguous(
                    reason = "Please specify both the content and the destination Saved Book.",
                    candidateBookName = bookName.takeIf { it.isNotBlank() },
                    candidateContent = contentRaw.takeIf { it.isNotBlank() }
                )
            }
            val isCmd = cleaned.lowercase().contains("save this command") ||
                bookName.contains("command", ignoreCase = true)
            return VoiceBookSaveResult.Parsed(
                bookName = bookName,
                contentToSave = contentRaw,
                isCommandEntry = isCmd
            )
        }

        // Pattern 3: bare "save this in Work" without payload or book
        val m3 = BARE_AMBIGUOUS_PATTERN.matchEntire(cleaned)
        if (m3 != null) {
            val candidateBook = m3.groupValues[1].trim().takeIf { it.isNotBlank() }
            if (candidateBook != null && (candidateBook.equals("memory", true) || candidateBook.equals("memory center", true))) {
                return VoiceBookSaveResult.NotABookSaveCommand
            }
            return VoiceBookSaveResult.Ambiguous(
                reason = if (candidateBook != null) {
                    "What note or command should I save into \"$candidateBook\"?"
                } else {
                    "Which Saved Book should I save this into, and what content would you like to save?"
                },
                candidateBookName = candidateBook,
                candidateContent = null
            )
        }

        return VoiceBookSaveResult.NotABookSaveCommand
    }
}
