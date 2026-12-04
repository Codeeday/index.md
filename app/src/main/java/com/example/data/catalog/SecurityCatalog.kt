package com.example.data.catalog

import android.provider.Settings
import com.example.data.DeviceCheckStatus
import com.example.data.DevicePostureSnapshot
import com.example.ui.theme.AppThemeSpec

enum class CheckupCategory(val label: String) {
    DEVICE("Device Lock"),
    PRIVACY("Privacy"),
    ACCOUNTS("Accounts"),
    NETWORK("Network")
}

data class WalkthroughStep(
    val title: String,
    val instruction: String,
    val actionLabel: String? = null
)

data class DailyCheckupItem(
    val id: String,
    val title: String,
    val description: String,
    val actionHint: String,
    val points: Int,
    val category: CheckupCategory,
    val settingsAction: String,
    val proTip: String,
    val steps: List<WalkthroughStep>,
    val statusEvaluator: (DevicePostureSnapshot) -> Pair<DeviceCheckStatus, String>
)

data class QuickShortcutItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val settingsAction: String,
    val iconKey: String,
    val isStorageShortcut: Boolean = false
)

data class SecurityTip(
    val id: String,
    val title: String,
    val body: String,
    val category: String,
    val linkedShortcutAction: String? = null,
    val actionLabel: String? = null
)

data class SecurityQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val bonusPoints: Int = 15
)

data class StreakMilestone(
    val days: Long,
    val bonusPoints: Int,
    val title: String
)

data class SecurityArticle(
    val id: String,
    val title: String,
    val summary: String,
    val body: String,
    val source: String,
    val publishedLabel: String,
    val readMinutes: Int,
    val bonusPoints: Int,
    val category: String,
    val url: String
)

enum class RewardCategory(val label: String) {
    DISCOUNT("Tool Discount"),
    COUPON("Partner Coupon"),
    THEME("Custom Theme"),
    STREAK_PERK("Streak Perk")
}

data class RewardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val partnerName: String,
    val category: RewardCategory,
    val costPoints: Int,
    val codePrefix: String,
    val themeSpec: AppThemeSpec? = null
)

data class ConsistencyBadge(
    val id: String,
    val title: String,
    val description: String,
    val requirementLabel: String,
    val iconKey: String,
    val isEarned: (streak: Long, checkups: Long, articles: Long, lifetimePoints: Long, redemptions: Int, proUnlocked: Boolean) -> Boolean
)

data class RankCardStyleSpec(
    val id: String,
    val title: String,
    val requiresPro: Boolean
)

object SecurityCatalog {

    const val DAILY_SWEEP_BONUS_POINTS = 40
    const val MAX_STREAK_FREEZES = 3L
    const val CUSTOM_CHECKUP_POINTS = 20

    val rankCardStyles: List<RankCardStyleSpec> = listOf(
        RankCardStyleSpec(id = "classic", title = "Classic", requiresPro = false),
        RankCardStyleSpec(id = "cyber_grid", title = "Cyber Grid", requiresPro = true),
        RankCardStyleSpec(id = "gold_apex", title = "Apex Gold", requiresPro = true)
    )

    val customCheckupPresets: List<Pair<String, String>> = listOf(
        "Check Home Router Firmware" to "Network",
        "Verify Encrypted Cloud Backups" to "Accounts",
        "Prune Browser Extensions" to "Privacy",
        "Verify Offline Recovery Codes" to "Accounts"
    )

    val streakMilestones: List<StreakMilestone> = listOf(
        StreakMilestone(days = 3L, bonusPoints = 25, title = "3-Day Momentum Bonus"),
        StreakMilestone(days = 7L, bonusPoints = 50, title = "7-Day Sentinel Drop"),
        StreakMilestone(days = 14L, bonusPoints = 100, title = "14-Day Cipher Drop"),
        StreakMilestone(days = 30L, bonusPoints = 150, title = "30-Day Apex Drop")
    )

    val quickShortcuts: List<QuickShortcutItem> = listOf(
        QuickShortcutItem(
            id = "shortcut_lock",
            title = "Screen Lock",
            subtitle = "PIN & timeout",
            settingsAction = Settings.ACTION_SECURITY_SETTINGS,
            iconKey = "lock"
        ),
        QuickShortcutItem(
            id = "shortcut_privacy",
            title = "Privacy",
            subtitle = "Sensor access",
            settingsAction = Settings.ACTION_PRIVACY_SETTINGS,
            iconKey = "privacy"
        ),
        QuickShortcutItem(
            id = "shortcut_apps",
            title = "App Perms",
            subtitle = "Review apps",
            settingsAction = Settings.ACTION_APPLICATION_SETTINGS,
            iconKey = "apps"
        ),
        QuickShortcutItem(
            id = "shortcut_network",
            title = "Private DNS",
            subtitle = "Wi-Fi & VPN",
            settingsAction = Settings.ACTION_WIRELESS_SETTINGS,
            iconKey = "dns"
        ),
        QuickShortcutItem(
            id = "shortcut_storage",
            title = "Storage",
            subtitle = "System cache",
            settingsAction = Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
            iconKey = "storage",
            isStorageShortcut = true
        ),
        QuickShortcutItem(
            id = "shortcut_updates",
            title = "OS Updates",
            subtitle = "Patch level",
            settingsAction = Settings.ACTION_DEVICE_INFO_SETTINGS,
            iconKey = "update"
        )
    )

    val securityTips: List<SecurityTip> = listOf(
        SecurityTip(
            id = "tip_private_dns",
            title = "Encrypt DNS Lookups Everywhere",
            body = "Enabling Private DNS (DNS-over-TLS) stops coffee-shop Wi-Fi routers from observing or tampering with the domains your phone contacts.",
            category = "Network",
            linkedShortcutAction = Settings.ACTION_WIRELESS_SETTINGS,
            actionLabel = "Open Network & DNS"
        ),
        SecurityTip(
            id = "tip_lock_timeout",
            title = "Keep Screen Auto-Lock Under 30 Seconds",
            body = "Short idle lock timeouts protect open banking and messaging sessions if you step away or set your phone down in public.",
            category = "Device Lock",
            linkedShortcutAction = Settings.ACTION_SECURITY_SETTINGS,
            actionLabel = "Check Screen Lock"
        ),
        SecurityTip(
            id = "tip_background_loc",
            title = "Prune 'Allow All the Time' Location",
            body = "Only maps or trusted safety tools ever need continuous location. Switch all other apps to 'While using the app' in Privacy Dashboard.",
            category = "Privacy",
            linkedShortcutAction = Settings.ACTION_PRIVACY_SETTINGS,
            actionLabel = "Open Privacy Dashboard"
        ),
        SecurityTip(
            id = "tip_passkeys",
            title = "Swap SMS Codes for Passkeys or TOTP",
            body = "SIM-swap attacks can intercept text-message codes. FIDO2 passkeys and hardware-backed authenticators bind logins to real domains.",
            category = "Accounts",
            linkedShortcutAction = Settings.ACTION_SYNC_SETTINGS,
            actionLabel = "Review Accounts"
        ),
        SecurityTip(
            id = "tip_usb_guard",
            title = "Keep USB Debugging Off When Traveling",
            body = "Developer ADB bridges allow deep device commands over USB. Disable USB debugging unless actively developing on a trusted machine.",
            category = "Device Guard",
            linkedShortcutAction = Settings.ACTION_DEVICE_INFO_SETTINGS,
            actionLabel = "Inspect System"
        ),
        SecurityTip(
            id = "tip_cache_hygiene",
            title = "Clear Unused App Caches Weekly",
            body = "Clearing temporary app caches reclaims storage and removes stale session thumbnails without deleting your saved accounts.",
            category = "Storage Hygiene",
            linkedShortcutAction = Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
            actionLabel = "Open Storage Manager"
        )
    )

    val dailyCheckups: List<DailyCheckupItem> = listOf(
        DailyCheckupItem(
            id = "screen_lock_check",
            title = "Verify Screen Lock & Auto-Timeout",
            description = "Ensure a strong PIN, pattern, or password protects your device and locks quickly when idle.",
            actionHint = "Review Android Security Lock",
            points = 30,
            category = CheckupCategory.DEVICE,
            settingsAction = Settings.ACTION_SECURITY_SETTINGS,
            proTip = "Avoid 4-digit PINs based on birth years and set screen timeout to 30 seconds or less.",
            steps = listOf(
                WalkthroughStep(
                    title = "Confirm strong lock method",
                    instruction = "Open Security & Lock Screen and verify an alphanumeric password or 6+ digit PIN is active.",
                    actionLabel = "Open Security Settings"
                ),
                WalkthroughStep(
                    title = "Verify idle lock timeout",
                    instruction = "Confirm 'Lock after screen timeout' triggers within 5 to 30 seconds and power-button lock is enabled."
                ),
                WalkthroughStep(
                    title = "Lock-screen privacy check",
                    instruction = "Hide sensitive notification previews while the device is locked to block shoulder-surfing."
                )
            ),
            statusEvaluator = { posture ->
                if (posture.hasSecureScreenLock) {
                    DeviceCheckStatus.VERIFIED_SECURE to "Device lock active"
                } else {
                    DeviceCheckStatus.NEEDS_REVIEW to "No screen lock detected"
                }
            }
        ),
        DailyCheckupItem(
            id = "biometric_vault_check",
            title = "Confirm Biometric Hardware Lock",
            description = "Use Class-3 fingerprint or face unlock for password managers and banking apps.",
            actionHint = "Open Security & Biometrics",
            points = 25,
            category = CheckupCategory.DEVICE,
            settingsAction = Settings.ACTION_SECURITY_SETTINGS,
            proTip = "Pair biometric unlock with strong vault auto-lock so stolen unlocked phones still block credential access.",
            steps = listOf(
                WalkthroughStep(
                    title = "Inspect enrolled fingerprints",
                    instruction = "Open Device Unlock / Biometrics and confirm only your own fingerprints or face profile are registered.",
                    actionLabel = "Open Biometric Settings"
                ),
                WalkthroughStep(
                    title = "Require biometric on sensitive apps",
                    instruction = "Verify your password manager and banking apps require biometric re-authentication."
                )
            ),
            statusEvaluator = { posture ->
                if (posture.biometricsEnrolled) {
                    DeviceCheckStatus.VERIFIED_SECURE to "Biometrics enrolled"
                } else {
                    DeviceCheckStatus.NEEDS_REVIEW to "Biometrics not configured"
                }
            }
        ),
        DailyCheckupItem(
            id = "privacy_permissions_audit",
            title = "Audit Location, Camera & Mic Permissions",
            description = "Revoke background location or unused microphone access in Privacy Dashboard.",
            actionHint = "Open Privacy Dashboard",
            points = 35,
            category = CheckupCategory.PRIVACY,
            settingsAction = Settings.ACTION_PRIVACY_SETTINGS,
            proTip = "Check the 24-hour Privacy Dashboard timeline to catch apps silently polling location overnight.",
            steps = listOf(
                WalkthroughStep(
                    title = "Inspect 24h sensor timeline",
                    instruction = "Open Privacy Dashboard and inspect which apps accessed Location, Camera, or Microphone recently.",
                    actionLabel = "Open Privacy Dashboard"
                ),
                WalkthroughStep(
                    title = "Downgrade background grants",
                    instruction = "Switch any unexpected app from 'Allow all the time' to 'While using' or 'Don't allow'."
                ),
                WalkthroughStep(
                    title = "Verify clipboard alerts",
                    instruction = "Ensure 'Show clipboard access' notifications are switched on so silent reads are visible."
                )
            ),
            statusEvaluator = {
                DeviceCheckStatus.MANUAL_CHECK to "Daily privacy review"
            }
        ),
        DailyCheckupItem(
            id = "usb_debugging_guard",
            title = "Check USB Debugging & Developer Exposure",
            description = "Keep ADB debugging disabled during daily travel to prevent unauthorized USB data access.",
            actionHint = "Inspect System Settings",
            points = 25,
            category = CheckupCategory.DEVICE,
            settingsAction = Settings.ACTION_DEVICE_INFO_SETTINGS,
            proTip = "Public charging stations can attempt USB data handshakes; disable ADB debugging when not actively coding.",
            steps = listOf(
                WalkthroughStep(
                    title = "Check Developer Options status",
                    instruction = "Verify USB Debugging / Wireless Debugging are turned off unless you are actively debugging.",
                    actionLabel = "Open System Info"
                ),
                WalkthroughStep(
                    title = "Verify default USB mode",
                    instruction = "Confirm plugged-in USB cables default to 'Charging only' rather than File Transfer."
                )
            ),
            statusEvaluator = { posture ->
                if (posture.adbDisabled) {
                    DeviceCheckStatus.VERIFIED_SECURE to "USB debugging off"
                } else {
                    DeviceCheckStatus.NEEDS_REVIEW to "ADB debugging enabled"
                }
            }
        ),
        DailyCheckupItem(
            id = "mfa_passkey_check",
            title = "2FA & Passkey Session Hygiene",
            description = "Confirm hardware keys or authenticator TOTP protect primary email, cloud, and finance accounts.",
            actionHint = "Open Accounts Settings",
            points = 35,
            category = CheckupCategory.ACCOUNTS,
            settingsAction = Settings.ACTION_SYNC_SETTINGS,
            proTip = "Store offline backup recovery codes inside an encrypted vault—never in plain unencrypted screenshots.",
            steps = listOf(
                WalkthroughStep(
                    title = "Review signed-in device accounts",
                    instruction = "Open Accounts & Passwords and remove stale or unrecognized sessions from your Google or email accounts.",
                    actionLabel = "Open Accounts"
                ),
                WalkthroughStep(
                    title = "Confirm phishing-resistant 2FA",
                    instruction = "Verify your primary email uses a Passkey, security key, or authenticator app instead of SMS fallback."
                )
            ),
            statusEvaluator = {
                DeviceCheckStatus.MANUAL_CHECK to "Daily account check"
            }
        ),
        DailyCheckupItem(
            id = "dns_network_shield",
            title = "Private DNS & Public Wi-Fi Check",
            description = "Verify encrypted Private DNS (DoT) and disable auto-join on open public Wi-Fi networks.",
            actionHint = "Open Network & DNS",
            points = 30,
            category = CheckupCategory.NETWORK,
            settingsAction = Settings.ACTION_WIRELESS_SETTINGS,
            proTip = "Pairing Private DNS with a trusted VPN protects both DNS lookups and app traffic on hotel or airport Wi-Fi.",
            steps = listOf(
                WalkthroughStep(
                    title = "Confirm Private DNS mode",
                    instruction = "Open Network & Internet -> Private DNS and confirm 'Automatic' or a trusted DoT hostname is enabled.",
                    actionLabel = "Open Network Settings"
                ),
                WalkthroughStep(
                    title = "Forget open public hotspots",
                    instruction = "Review saved Wi-Fi networks and remove open captive portals or disable 'Auto-reconnect' on public SSIDs."
                )
            ),
            statusEvaluator = { posture ->
                DeviceCheckStatus.MANUAL_CHECK to "OS patch: ${posture.securityPatchLevel}"
            }
        )
    )

    val rewards: List<RewardItem> = listOf(
        RewardItem(
            id = "streak_freeze_shield",
            title = "Streak Freeze Shield",
            subtitle = "Automatically protects your daily checkup streak if you miss a day (holds up to 3)",
            partnerName = "ShieldPulse Defense",
            category = RewardCategory.STREAK_PERK,
            costPoints = 120,
            codePrefix = "FREEZE"
        ),
        RewardItem(
            id = "theme_solaris_amber",
            title = "Solaris Amber Theme",
            subtitle = "Warm obsidian forged with solar gold & copper accents",
            partnerName = "ShieldPulse Studio",
            category = RewardCategory.THEME,
            costPoints = 150,
            codePrefix = "THEME-SOL",
            themeSpec = AppThemeSpec.SOLARIS_AMBER
        ),
        RewardItem(
            id = "theme_emerald_matrix",
            title = "Emerald Matrix Theme",
            subtitle = "Encrypted forest obsidian with neon mint telemetry",
            partnerName = "ShieldPulse Studio",
            category = RewardCategory.THEME,
            costPoints = 300,
            codePrefix = "THEME-MTX",
            themeSpec = AppThemeSpec.EMERALD_MATRIX
        ),
        RewardItem(
            id = "theme_nordic_glacier",
            title = "Nordic Glacier Theme",
            subtitle = "Crisp daylight frost & high-contrast cobalt palette",
            partnerName = "ShieldPulse Studio",
            category = RewardCategory.THEME,
            costPoints = 500,
            codePrefix = "THEME-ICE",
            themeSpec = AppThemeSpec.NORDIC_GLACIER
        ),
        RewardItem(
            id = "theme_crimson_velvet",
            title = "Crimson Velvet Theme",
            subtitle = "Deep burgundy obsidian with rose coral prestige",
            partnerName = "ShieldPulse Studio",
            category = RewardCategory.THEME,
            costPoints = 750,
            codePrefix = "THEME-CRM",
            themeSpec = AppThemeSpec.CRIMSON_VELVET
        ),
        RewardItem(
            id = "discount_proton_vpn",
            title = "25% Off Encrypted VPN Annual",
            subtitle = "Partner discount voucher for privacy-first VPN protection",
            partnerName = "Proton Privacy",
            category = RewardCategory.DISCOUNT,
            costPoints = 200,
            codePrefix = "PVPN25"
        ),
        RewardItem(
            id = "coupon_bitwarden_pro",
            title = "30% Off Password Vault Pro",
            subtitle = "Annual coupon for cross-device passkeys & TOTP authenticator",
            partnerName = "VaultKeep",
            category = RewardCategory.COUPON,
            costPoints = 180,
            codePrefix = "VAULT30"
        ),
        RewardItem(
            id = "discount_yubikey_hardware",
            title = "$15 Off FIDO2 Hardware Key",
            subtitle = "Discount code toward a USB-C / NFC hardware security key",
            partnerName = "KeyForge Hardware",
            category = RewardCategory.DISCOUNT,
            costPoints = 350,
            codePrefix = "FIDO15"
        ),
        RewardItem(
            id = "coupon_nextdns_shield",
            title = "3 Months Encrypted DNS Pro",
            subtitle = "Redeemable partner coupon for tracker & malware DNS filtering",
            partnerName = "CipherDNS",
            category = RewardCategory.COUPON,
            costPoints = 240,
            codePrefix = "CDNS3M"
        )
    )

    val badges: List<ConsistencyBadge> = listOf(
        ConsistencyBadge(
            id = "first_shield",
            title = "First Shield",
            description = "Completed your very first security or privacy checkup.",
            requirementLabel = "1 checkup completed",
            iconKey = "shield",
            isEarned = { _, checkups, _, _, _, _ -> checkups >= 1 }
        ),
        ConsistencyBadge(
            id = "streak_3",
            title = "3-Day Vigilance",
            description = "Maintained daily security checkups for 3 consecutive days.",
            requirementLabel = "3-day streak",
            iconKey = "flame",
            isEarned = { streak, _, _, _, _, _ -> streak >= 3 }
        ),
        ConsistencyBadge(
            id = "streak_7",
            title = "Weekly Sentinel",
            description = "Seven straight days of active device & privacy hygiene.",
            requirementLabel = "7-day streak",
            iconKey = "verified",
            isEarned = { streak, _, _, _, _, _ -> streak >= 7 }
        ),
        ConsistencyBadge(
            id = "streak_14",
            title = "Fortnight Cipher",
            description = "Unbroken 14-day security discipline.",
            requirementLabel = "14-day streak",
            iconKey = "diamond",
            isEarned = { streak, _, _, _, _, _ -> streak >= 14 }
        ),
        ConsistencyBadge(
            id = "news_analyst",
            title = "Threat Analyst",
            description = "Read 3 security news briefings or threat advisories.",
            requirementLabel = "3 articles read",
            iconKey = "article",
            isEarned = { _, _, articles, _, _, _ -> articles >= 3 }
        ),
        ConsistencyBadge(
            id = "deep_researcher",
            title = "Intel Specialist",
            description = "Read 10 security news articles to stay ahead of threats.",
            requirementLabel = "10 articles read",
            iconKey = "radar",
            isEarned = { _, _, articles, _, _, _ -> articles >= 10 }
        ),
        ConsistencyBadge(
            id = "checkup_master",
            title = "Zero-Trust Pro",
            description = "Completed 25 total security & privacy setting checks.",
            requirementLabel = "25 checkups",
            iconKey = "lock",
            isEarned = { _, checkups, _, _, _, _ -> checkups >= 25 }
        ),
        ConsistencyBadge(
            id = "vault_collector",
            title = "Vault Collector",
            description = "Earned 500 lifetime points and redeemed your first reward.",
            requirementLabel = "500 pts & 1 reward",
            iconKey = "trophy",
            isEarned = { _, _, _, lifetimePoints, redemptions, _ -> lifetimePoints >= 500 && redemptions >= 1 }
        ),
        ConsistencyBadge(
            id = "pro_supporter",
            title = "Pro Supporter",
            description = "Unlocked the ShieldPulse Pro lifetime security toolkit.",
            requirementLabel = "ShieldPulse Pro",
            iconKey = "pro",
            isEarned = { _, _, _, _, _, proUnlocked -> proUnlocked }
        )
    )

    val fallbackBriefings: List<SecurityArticle> = listOf(
        SecurityArticle(
            id = "guide_passkeys_2026",
            title = "Why Passkeys Eliminate Phishing Risk Across Mobile Accounts",
            summary = "FIDO2 cryptographic credentials bind to exact app and domain origins, stopping credential-stuffing and lookalike login traps.",
            body = "Traditional passwords and SMS codes can be intercepted via reverse-proxy phishing kits. Passkeys rely on asymmetric public-key cryptography stored inside your device's hardware keystore. When you sign in, the authenticator signs a server challenge strictly scoped to the verified domain—meaning a spoofed website never receives a valid signature.\n\nActionable takeaway: Enable passkeys on your primary email, password manager, and banking portals, and remove legacy SMS fallback where hardware or authenticator TOTP is supported.",
            source = "ShieldPulse Advisory",
            publishedLabel = "Featured Briefing",
            readMinutes = 3,
            bonusPoints = 30,
            category = "Authentication",
            url = "https://www.cisa.gov/secure-our-world/use-strong-passwords"
        ),
        SecurityArticle(
            id = "guide_private_dns",
            title = "Hardening Mobile Traffic With Encrypted Private DNS",
            summary = "DNS-over-TLS prevents local Wi-Fi eavesdropping and blocks malicious command-and-control domains before a connection opens.",
            body = "Every app launch and link tap begins with a DNS lookup. On unencrypted networks, plaintext UDP port 53 queries reveal every domain your phone contacts and can be tampered with on captive portals. Android's Private DNS setting wraps lookups in TLS (DoT), authenticating the resolver and blocking third-party spoofing.\n\nActionable takeaway: Open Network & Internet settings, enable Private DNS, and choose a trusted privacy-respecting resolver that strips adware and phishing domains.",
            source = "ShieldPulse Advisory",
            publishedLabel = "Privacy Guide",
            readMinutes = 2,
            bonusPoints = 25,
            category = "Network",
            url = "https://www.cisa.gov/resources-tools/resources/protective-dns"
        ),
        SecurityArticle(
            id = "guide_permission_hygiene",
            title = "Monthly Permission Pruning: Limiting Background Sensor Access",
            summary = "Reviewing 'Allow all the time' location and clipboard prompts reduces silent SDK telemetry across installed apps.",
            body = "Over time, utility and shopping apps accumulate permissions they only needed once—such as precise location, nearby Wi-Fi scanning, or microphone access. Modern Android automatically hibernates unused apps, yet actively opened apps keep broad grants.\n\nActionable takeaway: Visit Privacy Dashboard weekly to spot apps polling location in the background and switch non-navigation apps to 'While using the app' or 'Ask every time'.",
            source = "ShieldPulse Advisory",
            publishedLabel = "Device Hygiene",
            readMinutes = 3,
            bonusPoints = 30,
            category = "Privacy",
            url = "https://source.android.com/docs/security/features/privacy"
        ),
        SecurityArticle(
            id = "guide_smishing_defense",
            title = "Spotting AI-Crafted Delivery & Account-Lock Smishing Links",
            summary = "Attackers pair urgency cues with shortened URLs to harvest MFA tokens; learn the 10-second verification habit.",
            body = "Modern SMS phishing campaigns use clean grammar and realistic courier or bank branding to pressure users into tapping a link within minutes. Once opened, fake portals relay credentials and one-time codes in real time.\n\nActionable takeaway: Never tap verification links inside unexpected texts or emails. Open the official app directly or type the bookmark yourself to confirm account alerts.",
            source = "ShieldPulse Advisory",
            publishedLabel = "Threat Intel",
            readMinutes = 2,
            bonusPoints = 25,
            category = "Threat Intel",
            url = "https://www.cisa.gov/news-events/news/avoiding-social-engineering-and-phishing-attacks"
        )
    )

    fun quizForArticle(article: SecurityArticle): SecurityQuizQuestion {
        return when (article.id) {
            "guide_passkeys_2026" -> SecurityQuizQuestion(
                question = "Why do passkeys block lookalike phishing websites automatically?",
                options = listOf(
                    "Cryptographic signatures bind strictly to the verified domain origin",
                    "They shorten the password to 4 digits for faster entry",
                    "They send your private key via SMS each time"
                ),
                correctIndex = 0,
                explanation = "Passkeys sign server challenges only for the authentic domain, so spoofed sites never get a valid signature."
            )
            "guide_private_dns" -> SecurityQuizQuestion(
                question = "What does Android Private DNS (DNS-over-TLS) protect against?",
                options = listOf(
                    "Plaintext DNS snooping and tampering on untrusted Wi-Fi",
                    "Screen brightness drain in daylight",
                    "Missing system fonts on web pages"
                ),
                correctIndex = 0,
                explanation = "Private DNS encrypts and authenticates domain lookups over TLS so local networks cannot hijack queries."
            )
            "guide_permission_hygiene" -> SecurityQuizQuestion(
                question = "Which location permission setting is safest for everyday utility apps?",
                options = listOf(
                    "Allow all the time for every app",
                    "While using the app or Ask every time",
                    "Disable Wi-Fi permanently"
                ),
                correctIndex = 1,
                explanation = "Scoping location access to foreground usage prevents silent background tracking."
            )
            "guide_smishing_defense" -> SecurityQuizQuestion(
                question = "What is the safest response to an urgent account-lock text message?",
                options = listOf(
                    "Tap the shortened link immediately to verify",
                    "Forward the code inside the text",
                    "Open the official app or bookmarked website directly"
                ),
                correctIndex = 2,
                explanation = "Navigating directly via your official app or trusted bookmark bypasses reverse-proxy phishing links."
            )
            else -> {
                when (article.category.lowercase()) {
                    "network" -> SecurityQuizQuestion(
                        question = "Which practice best protects mobile network traffic on public Wi-Fi?",
                        options = listOf(
                            "Enable Private DNS and use a trusted encrypted VPN",
                            "Disable screen lock while connected",
                            "Auto-join open captive hotspots"
                        ),
                        correctIndex = 0,
                        explanation = "Encrypted DNS and VPN tunnels shield traffic from local router interception."
                    )
                    "authentication" -> SecurityQuizQuestion(
                        question = "Which multi-factor method resists phishing proxies best?",
                        options = listOf(
                            "Hardware-backed Passkey / FIDO2 security key",
                            "Reused security questions",
                            "Plaintext password hints"
                        ),
                        correctIndex = 0,
                        explanation = "FIDO2 passkeys verify domain origin cryptographically before authenticating."
                    )
                    else -> SecurityQuizQuestion(
                        question = "What is the top daily defensive takeaway from this advisory?",
                        options = listOf(
                            "Apply security updates promptly, verify links directly, and keep least-privilege settings",
                            "Ignore OS patches until next year",
                            "Leave USB debugging enabled on public chargers"
                        ),
                        correctIndex = 0,
                        explanation = "Timely patching, link verification, and minimal permissions close the majority of attack paths."
                    )
                }
            }
        }
    }
}
