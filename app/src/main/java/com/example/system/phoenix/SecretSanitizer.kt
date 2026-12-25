package com.example.system.phoenix

/**
 * Strict Secret Sanitizer stripping API keys, VPN/WireGuard keys, tokens,
 * passwords, EINs, and private local paths before ANY export, copy, log, or API call.
 */
object SecretSanitizer {

    data class SanitizeOutcome(
        val sanitized: String,
        val redactionCount: Int,
        val matchedCategories: Set<String>,
    )

    private data class Rule(
        val category: String,
        val regex: Regex,
        val replacement: String,
        val preserveGroup1: Boolean = false,
    )

    private val rules: List<Rule> = listOf(
        Rule("Google/Gemini API Key", Regex("""\bAIza[0-9A-Za-z\-_]{20,}\b"""), "[REDACTED_API_KEY]"),
        Rule("Payment Key", Regex("""\b(?:sk|pk)_(?:live|test)_[0-9A-Za-z]{12,}\b"""), "[REDACTED_PAYMENT_KEY]"),
        Rule("Secret API Key", Regex("""\bsk-[0-9A-Za-z\-_]{16,}\b"""), "[REDACTED_SECRET_KEY]"),
        Rule("GitHub Token", Regex("""\b(?:ghp|gho|ghu|ghs|ghr)_[0-9A-Za-z]{20,}\b"""), "[REDACTED_GH_TOKEN]"),
        Rule("GitHub Fine-Grained PAT", Regex("""\bgithub_pat_[0-9A-Za-z_]{20,}\b"""), "[REDACTED_GH_TOKEN]"),
        Rule(
            "Bearer Token",
            Regex("""\bBearer\s+[A-Za-z0-9\-._~+/]+=*\b""", RegexOption.IGNORE_CASE),
            "Bearer [REDACTED_TOKEN]",
        ),
        Rule("JWT Token", Regex("""\beyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\b"""), "[REDACTED_JWT]"),
        Rule(
            "WireGuard/VPN Key",
            Regex("""(?im)^(\s*(?:PrivateKey|PresharedKey|PreSharedKey|VpnSecret|AuthKey)\s*[:=]\s*)(.+)$"""),
            "[REDACTED_VPN_KEY]",
            preserveGroup1 = true,
        ),
        Rule(
            "PEM Private Key",
            Regex("""-----BEGIN [A-Z ]*PRIVATE KEY-----[\s\S]*?-----END [A-Z ]*PRIVATE KEY-----"""),
            "[REDACTED_PRIVATE_KEY]",
        ),
        Rule(
            "EIN Labeled",
            Regex("""\b(?:EIN|FEIN|Tax\s*ID)\s*[:=#-]?\s*\d{2}-?\d{7}\b""", RegexOption.IGNORE_CASE),
            "EIN: [REDACTED_EIN]",
        ),
        Rule("EIN Format", Regex("""\b\d{2}-\d{7}\b"""), "[REDACTED_EIN]"),
        Rule("SSN Format", Regex("""\b\d{3}-\d{2}-\d{4}\b"""), "[REDACTED_TAX_ID]"),
        Rule(
            "Password/Secret Assignment",
            Regex("""(?i)\b((?:password|passwd|api[_-]?key|secret[_-]?key|access[_-]?token|private[_-]?key|token)\s*[:=]\s*)(?:"[^"]*"|'[^']*'|[^\s,;]+)"""),
            "[REDACTED_SECRET]",
            preserveGroup1 = true,
        ),
        Rule(
            "Private Android/Host Path",
            Regex("""(?:/data/user/\d+/[^\s"',;]+|/storage/emulated/\d+/[^\s"',;]+|/Users/[^\s"',;]+|/home/[^\s"',;]+)"""),
            "[REDACTED_LOCAL_PATH]",
        ),
    )

    fun sanitize(input: String, extraSecrets: List<String> = emptyList()): SanitizeOutcome {
        if (input.isEmpty()) return SanitizeOutcome("", 0, emptySet())

        var output = input
        var count = 0
        val categories = linkedSetOf<String>()

        for (secret in extraSecrets) {
            val trimmed = secret.trim()
            if (trimmed.length < 4) continue
            val regex = Regex(Regex.escape(trimmed))
            output = regex.replace(output) {
                count++
                categories += "Private Vault Secret"
                "[REDACTED_PRIVATE_SECRET]"
            }
        }

        for (rule in rules) {
            output = rule.regex.replace(output) { match ->
                if (match.value.contains("[REDACTED_")) {
                    match.value
                } else {
                    count++
                    categories += rule.category
                    if (rule.preserveGroup1 && match.groupValues.size > 1) {
                        "${match.groupValues[1]}${rule.replacement}"
                    } else {
                        rule.replacement
                    }
                }
            }
        }

        return SanitizeOutcome(output, count, categories)
    }

    fun sanitizeText(input: String, extraSecrets: List<String> = emptyList()): String =
        sanitize(input, extraSecrets).sanitized
}
