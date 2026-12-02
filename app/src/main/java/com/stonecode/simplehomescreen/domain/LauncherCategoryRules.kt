package com.stonecode.simplehomescreen.domain

/** Local package rules for apps that don't provide a usable Android category. */
internal val launcherCategoryRules = CategoryRuleSet(
    exactPackageRules = buildMap {
        fun add(category: AppCategory, vararg packages: String) {
            packages.forEach { put(it, category.id) }
        }

        add(
            DefaultCategories.WorkAndFinance,
            "com.google.android.apps.docs.editors.docs",
            "com.google.android.apps.docs.editors.sheets",
            "com.google.android.apps.docs.editors.slides",
            "com.linkedin.android",
        )
        add(
            DefaultCategories.Communication,
            "com.android.dialer", "com.google.android.dialer", "com.samsung.android.dialer",
            "com.android.mms", "com.google.android.apps.messaging", "com.samsung.android.messaging",
            "com.android.email", "com.google.android.gm", "com.samsung.android.email",
        )
        add(
            DefaultCategories.Media,
            "com.android.gallery3d", "com.google.android.apps.photos", "com.google.android.youtube",
        )
        add(
            DefaultCategories.Tools,
            "com.android.settings", "com.samsung.android.app.settings", "com.android.systemui",
            "com.android.calculator2", "com.google.android.calculator",
            "com.android.calendar", "com.google.android.calendar", "com.samsung.android.calendar",
            "com.android.deskclock", "com.google.android.deskclock",
            "com.android.contacts", "com.google.android.contacts", "com.samsung.android.contacts",
            "com.android.camera", "com.google.android.camera",
            "com.android.providers.downloads.ui", "com.google.android.apps.docs", // Drive, not Docs
            "com.google.android.apps.maps", "com.android.chrome", "com.google.android.googlequicksearchbox",
            "com.google.android.apps.translate", "com.google.android.keep", "com.google.android.apps.recorder",
            "com.sec.android.app.launcher",
        )
    },
    packagePrefixRules = listOf(PackagePrefixRule("com.stonecode", DefaultCategories.PersonalApps.id)) +
        listOf(
            "com.microsoft.teams", "com.slack", "com.zoom", "com.cisco.webex",
        ).map { PackagePrefixRule(it, DefaultCategories.Communication.id) } +
        listOf(
            "com.bankofamerica", "com.chase", "com.wellsfargo", "com.usaa", "com.capitalone",
            "com.citibank", "com.usbank", "com.ally", "com.discover", "com.pnc", "com.td",
            "com.suntrust", "com.regions", "com.fidelity", "com.schwab", "com.vanguard", "com.etrade",
            "com.paypal", "com.venmo", "com.square.cash", "com.coinbase", "com.microsoft.office",
            "com.dropbox", "com.box", "com.evernote", "com.notion", "com.trello", "com.asana",
            "com.adobe.reader", "com.adobe.scan", "com.camscanner",
        ).map { PackagePrefixRule(it, DefaultCategories.WorkAndFinance.id) },
)
