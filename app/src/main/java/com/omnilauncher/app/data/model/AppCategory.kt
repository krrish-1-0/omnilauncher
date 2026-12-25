package com.omnilauncher.app.data.model

enum class AppCategory(val displayName: String) {
    SOCIAL("Social"),
    WORK("Work"),
    MEDIA("Media"),
    UTILITIES("Utilities"),
    GAMES("Games"),
    FINANCE("Finance");

    companion object {
        fun fromNameOrNull(value: String?): AppCategory? {
            if (value.isNullOrBlank()) return null
            return entries.firstOrNull {
                it.name.equals(value.trim(), ignoreCase = true) ||
                    it.displayName.equals(value.trim(), ignoreCase = true)
            }
        }
    }
}
