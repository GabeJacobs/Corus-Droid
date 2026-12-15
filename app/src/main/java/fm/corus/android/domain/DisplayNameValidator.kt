package fm.corus.android.domain

object DisplayNameValidator {
    // Keep in sync with validDisplayName in firestore.rules.
    private val visibleBase = Regex("""[^\p{C}\p{M}\p{Z}\u115F\u1160\u2800\u3164\uFFA0]""")

    fun hasVisibleCharacter(input: String): Boolean = visibleBase.containsMatchIn(input)

    fun resolved(name: String?, username: String): String =
        name?.takeIf(::hasVisibleCharacter) ?: username
}
