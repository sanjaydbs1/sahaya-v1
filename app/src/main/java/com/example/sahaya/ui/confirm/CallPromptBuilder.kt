package com.example.sahaya.ui.confirm

enum class PromptLanguage(
    val code: String,
    val localeTag: String,
    val displayName: String
) {
    EN(code = "EN", localeTag = "en-IN", displayName = "English"),
    KN(code = "KN", localeTag = "kn-IN", displayName = "ಕನ್ನಡ"),
    HI(code = "HI", localeTag = "hi-IN", displayName = "हिन्दी");

    companion object {
        fun fromCode(code: String?): PromptLanguage {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
        }
    }
}

data class ConfirmationCopy(
    val promptText: String,
    val speakableText: String,
    val readAloudLabel: String,
    val yesCallLabel: String,
    val cancelLabel: String,
    val emergencyBadge: String
)

object CallPromptBuilder {

    fun build(
        contactName: String,
        language: PromptLanguage,
        isEmergency: Boolean = false
    ): ConfirmationCopy {
        val safeName = contactName.trim().ifEmpty {
            when (language) {
                PromptLanguage.EN -> if (isEmergency) "Emergency" else "this contact"
                PromptLanguage.KN -> if (isEmergency) "ತುರ್ತು ಸಹಾಯ" else "ಈ ಸಂಪರ್ಕ"
                PromptLanguage.HI -> if (isEmergency) "आपातकाल" else "इस संपर्क"
            }
        }

        val promptText = buildCallPrompt(safeName, language, isEmergency)
        val speakableText = buildSpeakablePrompt(safeName, language, isEmergency)

        return when (language) {
            PromptLanguage.EN -> ConfirmationCopy(
                promptText = promptText,
                speakableText = speakableText,
                readAloudLabel = "Read Aloud",
                yesCallLabel = if (isEmergency) "YES — CALL SOS" else "YES — CALL",
                cancelLabel = "CANCEL",
                emergencyBadge = "EMERGENCY SOS"
            )

            PromptLanguage.KN -> ConfirmationCopy(
                promptText = promptText,
                speakableText = speakableText,
                readAloudLabel = "ಜೋರಾಗಿ ಓದಿ",
                yesCallLabel = if (isEmergency) "ಹೌದು — SOS ಕರೆ" else "ಹೌದು — ಕರೆ ಮಾಡಿ",
                cancelLabel = "ರದ್ದುಮಾಡಿ",
                emergencyBadge = "ತುರ್ತು SOS"
            )

            PromptLanguage.HI -> ConfirmationCopy(
                promptText = promptText,
                speakableText = speakableText,
                readAloudLabel = "ज़ोर से सुनें",
                yesCallLabel = if (isEmergency) "हाँ — SOS कॉल" else "हाँ — कॉल करें",
                cancelLabel = "रद्द करें",
                emergencyBadge = "आपातकालीन SOS"
            )
        }
    }

    fun buildCallPrompt(
        contactName: String,
        language: PromptLanguage,
        isEmergency: Boolean = false
    ): String {
        val name = contactName.trim()
        return when (language) {
            PromptLanguage.EN -> {
                if (isEmergency) "Emergency call to $name?" else "Call $name?"
            }

            PromptLanguage.KN -> {
                if (isEmergency) "ತುರ್ತು ಕರೆ: $name ಅವರಿಗೆ ಕರೆ ಮಾಡಬೇಕೇ?"
                else "$name ಅವರಿಗೆ ಕರೆ ಮಾಡಬೇಕೇ?"
            }

            PromptLanguage.HI -> {
                if (isEmergency) "आपातकालीन कॉल: क्या $name को कॉल करें?"
                else "क्या $name को कॉल करें?"
            }
        }
    }

    fun buildSpeakablePrompt(
        contactName: String,
        language: PromptLanguage,
        isEmergency: Boolean = false
    ): String {
        val name = contactName.trim()
        return when (language) {
            PromptLanguage.EN -> {
                if (isEmergency) {
                    "Emergency call. Do you want to call $name?"
                } else {
                    "Call $name? Tap yes to call, or cancel to go back."
                }
            }

            PromptLanguage.KN -> {
                if (isEmergency) {
                    "ತುರ್ತು ಕರೆ. ನೀವು $name ಅವರಿಗೆ ಕರೆ ಮಾಡಲು ಬಯಸುವಿರಾ?"
                } else {
                    "$name ಅವರಿಗೆ ಕರೆ ಮಾಡಬೇಕೇ? ಕರೆ ಮಾಡಲು ಹೌದು ಒತ್ತಿ, ಅಥವಾ ರದ್ದುಮಾಡಿ."
                }
            }

            PromptLanguage.HI -> {
                if (isEmergency) {
                    "आपातकालीन कॉल। क्या आप $name को कॉल करना चाहते हैं?"
                } else {
                    "क्या $name को कॉल करें? कॉल करने के लिए हाँ दबाएँ, या रद्द करें।"
                }
            }
        }
    }
}
