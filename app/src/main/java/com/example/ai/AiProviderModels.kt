package com.example.ai

enum class AiProviderKind(val label: String) {
    FIREBASE_GEMINI("Firebase AI Logic (Gemini)"),
    GEMINI_API_BYOK("Google Gemini API (BYOK)"),
    OPENAI_COMPATIBLE("OpenAI / Compatible API"),
    ANTHROPIC_COMPATIBLE("Anthropic Claude API")
}

enum class ProviderValidationState(val label: String) {
    NOT_VALIDATED("Not Validated"),
    VALIDATING("Validating..."),
    VERIFIED("Connected & Verified"),
    INVALID("Connection Failed")
}

data class AiProviderProfile(
    val id: String,
    val displayName: String,
    val kind: AiProviderKind,
    val baseUrl: String,
    val modelId: String,
    val apiKey: String = "",
    val enabled: Boolean = false,
    val isDefault: Boolean = false,
    val priorityOrder: Int = 0,
    val isLowCostTier: Boolean = false,
    val validationState: ProviderValidationState = ProviderValidationState.NOT_VALIDATED,
    val lastValidationMessage: String = "",
    val requiresApiKey: Boolean = kind != AiProviderKind.FIREBASE_GEMINI
) {
    val isAvailableForRouting: Boolean
        get() = enabled && (!requiresApiKey || apiKey.isNotBlank())
}

data class ProviderHealthRecord(
    val providerId: String,
    val displayName: String,
    val healthy: Boolean,
    val lastStatus: String,
    val lastLatencyMs: Long = 0L,
    val updatedAtMs: Long = System.currentTimeMillis()
)

enum class AiRouteIntent(val label: String) {
    CALCULATION("Local Calculator Engine"),
    DEVICE_CONTROL("Android Device Control"),
    BOOK_OR_MEMORY_SAVE("Local Book / Memory Save"),
    ONLINE_SEARCH("Authorized Online Search"),
    GENERAL_AI("Cloud AI Reasoning")
}

fun defaultAiProviders(): List<AiProviderProfile> = listOf(
    AiProviderProfile(
        id = "firebase_gemini",
        displayName = "Firebase AI Logic (Gemini 4 Hydrogen)",
        kind = AiProviderKind.FIREBASE_GEMINI,
        baseUrl = "firebase://ai-logic",
        modelId = "gemini-4-hydrogen",
        enabled = true,
        isDefault = true,
        priorityOrder = 0,
        isLowCostTier = false,
        validationState = ProviderValidationState.VERIFIED,
        lastValidationMessage = "Secured via Firebase App Check (primary + gemini-3.5-flash-lite failover)",
        requiresApiKey = false
    ),
    AiProviderProfile(
        id = "gemini_byok",
        displayName = "Google Gemini API (BYOK)",
        kind = AiProviderKind.GEMINI_API_BYOK,
        baseUrl = "https://generativelanguage.googleapis.com/v1beta",
        modelId = "gemini-2.5-flash",
        enabled = false,
        isDefault = false,
        priorityOrder = 1,
        isLowCostTier = true,
        validationState = ProviderValidationState.NOT_VALIDATED,
        lastValidationMessage = "Add your Google AI Studio / Gemini API key and tap Validate.",
        requiresApiKey = true
    ),
    AiProviderProfile(
        id = "openai_api",
        displayName = "OpenAI API",
        kind = AiProviderKind.OPENAI_COMPATIBLE,
        baseUrl = "https://api.openai.com/v1",
        modelId = "gpt-4o-mini",
        enabled = false,
        isDefault = false,
        priorityOrder = 2,
        isLowCostTier = true,
        validationState = ProviderValidationState.NOT_VALIDATED,
        lastValidationMessage = "Add your OpenAI API key and tap Validate.",
        requiresApiKey = true
    ),
    AiProviderProfile(
        id = "anthropic_api",
        displayName = "Anthropic Claude API",
        kind = AiProviderKind.ANTHROPIC_COMPATIBLE,
        baseUrl = "https://api.anthropic.com/v1",
        modelId = "claude-3-5-haiku-latest",
        enabled = false,
        isDefault = false,
        priorityOrder = 3,
        isLowCostTier = true,
        validationState = ProviderValidationState.NOT_VALIDATED,
        lastValidationMessage = "Add your Anthropic API key and tap Validate.",
        requiresApiKey = true
    )
)
