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
            "com.github.android", "com.google.android.apps.cloudconsole", "com.google.android.apps.tasks",
        )
        add(
            DefaultCategories.Finance,
            "com.google.android.apps.walletnfcrel", "com.samsung.android.spay",
            "com.chase.sig.android", "com.citi.citimobile", "com.barclaycardus",
            "com.konylabs.capitalone", "com.wf.wellsfargomobile", "com.schwab.mobile",
            "com.axos.udb", "com.syf.mysynchrony", "com.syf.amazonstorecard",
            "com.paypal.android.p2pmobile", "com.venmo", "com.squareup.cash",
            "com.gusto.money", "com.brighthouse.mybhn",
        )
        add(
            DefaultCategories.Communication,
            "com.android.dialer", "com.google.android.dialer", "com.samsung.android.dialer",
            "com.android.mms", "com.google.android.apps.messaging", "com.samsung.android.messaging",
            "com.android.email", "com.google.android.gm", "com.samsung.android.email",
            "com.google.android.apps.tachyon", "com.samsung.vvm",
            "com.facebook.orca", "com.facebook.katana", "com.whatsapp", "com.instagram.android",
            "org.thoughtcrime.securesms", "org.telegram.messenger", "com.reddit.frontpage",
        )
        add(
            DefaultCategories.Media,
            "com.android.gallery3d", "com.google.android.apps.photos", "com.google.android.youtube",
            "com.sec.android.gallery3d", "com.google.android.apps.youtube.music", "com.spotify.music",
            "com.samsung.android.tvplus", "com.sec.android.app.vepreload", "com.patreon.android",
        )
        add(
            DefaultCategories.Games,
            "com.samsung.android.game.gamehome", "com.playstation.remoteplay", "com.scee.psxandroid",
        )
        add(
            DefaultCategories.ShoppingAndFood,
            "com.google.android.apps.paidtasks", "com.emn8.mobilem8.nativeapp.bk",
            "com.ak.app.firehouse.activity", "com.samsung.ecomm", "com.shopify.arrive",
        )
        add(
            DefaultCategories.SmartHome,
            "com.google.android.apps.chromecast.app", "com.samsung.android.oneconnect",
            "com.samsung.android.app.watchmanager", "com.samsung.android.app.find",
            "com.att.shm", "coredevices.coreapp",
        )
        add(
            DefaultCategories.AI,
            "com.google.android.apps.bard", "com.google.android.apps.labs.whisk", "com.wispr.flowapp",
        )
        add(DefaultCategories.Health, "com.sec.android.app.shealth")
        add(
            DefaultCategories.Tools,
            "com.android.settings", "com.samsung.android.app.settings", "com.android.systemui",
            "com.android.calculator2", "com.google.android.calculator", "com.sec.android.app.popupcalculator",
            "com.android.calendar", "com.google.android.calendar", "com.samsung.android.calendar",
            "com.android.deskclock", "com.google.android.deskclock", "com.sec.android.app.clockpackage",
            "com.android.contacts", "com.google.android.contacts", "com.samsung.android.contacts",
            "com.samsung.android.app.contacts",
            "com.android.camera", "com.google.android.camera", "com.sec.android.app.camera",
            "com.android.providers.downloads.ui", "com.google.android.apps.docs", // Drive, not Docs
            "com.google.android.apps.nbu.files", "com.sec.android.app.myfiles",
            "com.google.android.apps.maps", "com.android.chrome", "com.google.android.googlequicksearchbox",
            "com.sec.android.app.sbrowser", "com.microsoft.emmx",
            "com.google.android.apps.translate", "com.google.android.keep", "com.google.android.apps.recorder",
            "com.samsung.android.app.notes", "com.samsung.android.app.reminder", "com.sec.android.app.voicenote",
            "com.sec.android.app.launcher", "com.android.vending", "com.sec.android.app.samsungapps",
            "com.samsung.android.app.routines", "com.samsung.android.bixby.agent", "com.sec.android.easyMover",
            "com.samsung.android.voc", "com.samsung.android.app.tips", "com.samsung.knox.securefolder",
            "com.google.android.inputmethod.latin", "com.google.android.apps.authenticator2",
        )
    },
    packagePrefixRules = listOf(
        "com.stonecode", "com.monroe", "com.monroestone", "net.stonehub", "dev.cmfopen",
    ).map { PackagePrefixRule(it, DefaultCategories.PersonalApps.id) } +
        listOf(
            "com.microsoft.teams", "com.slack", "com.zoom", "com.cisco.webex", "com.discord",
        ).map { PackagePrefixRule(it, DefaultCategories.Communication.id) } +
        listOf(
            "com.bankofamerica", "com.infonow.bofa", "com.chase", "com.wellsfargo", "com.wf", "com.usaa",
            "com.capitalone", "com.konylabs.capitalone", "com.citibank", "com.citi", "com.usbank", "com.ally",
            "com.discover", "com.pnc", "com.td", "com.suntrust", "com.regions", "com.fidelity", "com.schwab",
            "com.vanguard", "com.etrade", "com.axos", "com.barclaycardus", "com.americanexpress", "com.syf",
            "com.trp", "com.robinhood", "com.sofi", "com.onedebit.chime", "com.creditkarma", "com.intuit",
            "com.zellepay", "com.paypal", "com.venmo", "com.square.cash", "com.squareup.cash", "com.coinbase",
            "com.gusto", "com.geico", "com.statefarm", "com.progressive", "com.allstate", "com.brighthouse",
        ).map { PackagePrefixRule(it, DefaultCategories.Finance.id) } +
        listOf(
            "com.microsoft.office", "com.dropbox", "com.box", "com.evernote", "com.notion", "com.trello",
            "com.asana", "com.adobe.reader", "com.adobe.scan", "com.camscanner",
        ).map { PackagePrefixRule(it, DefaultCategories.WorkAndFinance.id) } +
        listOf(
            "com.netflix.ngp", "com.valvesoftware", "com.microsoft.xboxone",
        ).map { PackagePrefixRule(it, DefaultCategories.Games.id) } +
        listOf(
            "com.netflix.mediaclient", "com.disney", "com.cbs", "com.wbd", "com.hbo", "com.hulu",
            "com.amazon.avod", "com.amazon.mp3", "com.audible", "com.pandora", "com.plexapp", "au.com.shiftyjelly",
            "com.google.android.apps.podcasts",
        ).map { PackagePrefixRule(it, DefaultCategories.Media.id) } +
        listOf(
            "com.amazon.mshop", "com.ebay", "com.walmart", "com.target", "com.etsy", "com.einnovation.temu",
            "com.zzkko", "com.contextlogic", "com.bestbuy", "com.costco", "com.homedepot", "com.lowes",
            "com.instacart", "com.dd.doordash", "com.ubercab.eats", "com.grubhub", "com.chipotle",
            "com.littlecaesars", "com.subway", "com.mcdonalds", "com.starbucks", "com.dominos", "com.yum",
            "com.wendys", "com.chickfila", "com.fedex", "com.ups", "com.usps",
        ).map { PackagePrefixRule(it, DefaultCategories.ShoppingAndFood.id) } +
        listOf(
            "com.irobot", "com.narwal", "com.tuya", "com.yeelight", "com.ge.cbyge", "com.hualai",
            "com.philips.lighting", "com.signify", "com.ringapp", "com.amazon.dee", "com.nest", "com.ecobee",
            "com.august", "com.arlo", "com.tplink", "com.meross", "com.govee", "com.eufylife", "com.roborock",
            "com.dreame", "com.dellahome", "dji", "com.sonos", "com.bose", "com.google.android.apps.wear",
        ).map { PackagePrefixRule(it, DefaultCategories.SmartHome.id) } +
        listOf(
            "com.anthropic", "com.openai", "com.microsoft.copilot", "ai.perplexity", "ai.x.grok",
            "com.deepseek", "ai.character", "com.quora.poe", "ai.mistral",
        ).map { PackagePrefixRule(it, DefaultCategories.AI.id) } +
        listOf(
            "com.google.android.apps.fitness", "com.fitbit", "com.garmin", "com.strava", "com.myfitnesspal",
            "com.selectcomfort", "com.calm", "com.getsomeheadspace", "com.onepeloton",
            "com.whoop", "com.ouraring", "com.cvs", "com.walgreens", "epic.mychart", "com.teladoc",
        ).map { PackagePrefixRule(it, DefaultCategories.Health.id) } +
        listOf(
            "com.onepassword", "com.dashlane", "com.lastpass", "com.x8bit.bitwarden", "com.azure.authenticator",
            "com.authy", "net.mullvad", "com.tailscale", "com.nordvpn", "com.expressvpn", "com.wireguard",
            "com.vrem.wifianalyzer",
        ).map { PackagePrefixRule(it, DefaultCategories.Tools.id) },
    keywordRules = buildList {
        fun add(category: AppCategory, vararg keywords: String) {
            keywords.forEach { add(KeywordRule(it, category.id)) }
        }
        fun addPartial(category: AppCategory, vararg keywords: String) {
            keywords.forEach { add(KeywordRule(it, category.id, partial = true)) }
        }

        // Checked in this order; the first match decides.
        add(DefaultCategories.AI, "ai", "gpt", "chatbot", "copilot", "assistant")
        addPartial(
            DefaultCategories.Finance,
            "bank", "finance", "invest", "crypto", "insurance", "mortgage", "payroll", "brokerage",
        )
        add(
            DefaultCategories.Finance,
            "credit", "wallet", "trading", "budget", "loan", "pay", "card", "cash", "money", "tax",
        )
        addPartial(DefaultCategories.WorkAndFinance, "work", "office", "meeting", "docs")
        add(
            DefaultCategories.WorkAndFinance,
            "productivity", "collaboration", "notes", "team", "project", "calendar", "email", "drive",
        )
        addPartial(DefaultCategories.ShoppingAndFood, "shopping", "pizza", "burger", "grocery", "coupon")
        add(
            DefaultCategories.ShoppingAndFood,
            "shop", "store", "mart", "market", "deals", "food", "eats", "restaurant", "ordering", "cafe",
            "coffee", "taco", "delivery",
        )
        addPartial(DefaultCategories.SmartHome, "smarthome", "thermostat")
        add(
            DefaultCategories.SmartHome,
            "iot", "lights", "lighting", "bulb", "vacuum", "robot", "plug", "wearable", "watch", "buds", "drone",
        )
        addPartial(DefaultCategories.Health, "health", "fitness", "workout", "meditation", "pharmacy")
        add(DefaultCategories.Health, "sleep", "yoga", "nutrition", "clinic", "doctor", "medical")
        add(DefaultCategories.Communication, "chat", "messenger", "messages", "mail", "voip", "meet")
        add(
            DefaultCategories.Media,
            "music", "radio", "podcast", "podcasts", "video", "tv", "stream", "movies", "photo", "photos", "news",
        )
        add(DefaultCategories.Games, "game", "games", "puzzle", "solitaire", "chess", "poker", "casino", "arcade")
        add(DefaultCategories.Tools, "vpn", "password", "authenticator", "scanner", "calculator", "files")
    },
)
