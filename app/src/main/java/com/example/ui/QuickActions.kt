package com.example.ui

import com.example.domain.model.QuickActionChip

object OmniQuickActions {
    val defaultChips: List<QuickActionChip> = listOf(
        QuickActionChip(
            id = "termux_ssh",
            label = "Termux Auto-Backup Script",
            category = "Termux",
            prompt = "Write a hardened Termux bash script that backs up ~/projects to a timestamped .tar.gz archive with error handling and Android notification via termux-notification.",
        ),
        QuickActionChip(
            id = "adb_kotlin",
            label = "Kotlin Coroutines Debug",
            category = "Android",
            prompt = "Audit this Android pattern and show the cleanest lifecycle-safe Jetpack Compose ViewModel + StateFlow pattern using SharingStarted.WhileSubscribed(5000) and proper coroutine cancellation.",
        ),
        QuickActionChip(
            id = "debug_stacktrace",
            label = "Debug Crash / Stacktrace",
            category = "Debug",
            prompt = "Help me diagnose an Android/Kotlin runtime exception. Ask me for the stacktrace or common causes of IllegalStateException / NetworkOnMainThreadException and provide a concrete fix.",
        ),
        QuickActionChip(
            id = "gig_proposal",
            label = "Freelance Gig Proposal",
            category = "Gig Copy",
            prompt = "Draft a punchy, high-converting freelance proposal for building a custom Android Kotlin/Compose automation utility or API integration. Keep it under 180 words with clear deliverables.",
        ),
        QuickActionChip(
            id = "termux_node",
            label = "Termux Node + Python Setup",
            category = "Termux",
            prompt = "Give me a one-shot Termux setup script to update packages, install git, python, nodejs-lts, curl, and jq, plus verify versions cleanly.",
        ),
    )
}
