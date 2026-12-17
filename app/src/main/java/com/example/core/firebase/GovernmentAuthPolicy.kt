package com.example.core.firebase

import java.util.Locale

/**
 * Enforces non-consumer (non-Gmail) agency/rescue email or domain verification for the
 * Rescue Team portal so personal consumer accounts cannot enter directly, while allowing
 * custom rescue/organization domains (e.g. name@rescue1.com, name.rescue1.com, .gov.in).
 */
object GovernmentAuthPolicy {
    private val PERSONAL_CONSUMER_DOMAINS = setOf(
        "gmail.com",
        "googlemail.com",
        "yahoo.com",
        "yahoo.co.in",
        "yahoo.in",
        "ymail.com",
        "hotmail.com",
        "outlook.com",
        "live.com",
        "msn.com",
        "icloud.com",
        "me.com",
        "mac.com",
        "protonmail.com",
        "proton.me",
        "aol.com",
        "rediffmail.com",
        "gmx.com",
        "mail.com"
    )

    private val DOMAIN_OR_HOST_REGEX = Regex("^[a-z0-9][a-z0-9._-]*\\.[a-z]{2,}$")
    private val EMAIL_REGEX = Regex("^[^@\\s]+@[a-z0-9][a-z0-9.-]*\\.[a-z]{2,}$")

    fun isOfficialRescueEmail(emailOrDomain: String?, isAdmin: Boolean): Boolean {
        if (isAdmin) return true
        val normalized = emailOrDomain?.trim()?.lowercase(Locale.US) ?: return false
        if (normalized.length < 4 || normalized.contains(' ')) return false

        val domain = if ('@' in normalized) {
            if (!EMAIL_REGEX.matches(normalized)) return false
            normalized.substringAfter('@')
        } else {
            if (!DOMAIN_OR_HOST_REGEX.matches(normalized)) return false
            normalized
        }

        if (domain in PERSONAL_CONSUMER_DOMAINS) return false
        if (PERSONAL_CONSUMER_DOMAINS.any { domain.endsWith(".$it") }) return false
        return true
    }

    fun rejectionReason(email: String?): String {
        val who = email?.takeIf { it.isNotBlank() } ?: "Current account"
        return "Personal Gmail/consumer email ('$who') cannot access the Rescue Team portal directly. Use an agency or custom rescue email/domain (e.g. name@rescue1.com, name.rescue1.com, or .gov.in)."
    }
}

