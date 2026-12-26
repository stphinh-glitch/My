package com.example.privacy

data class TrackerRule(
    val domain: String,
    val category: String
)

object TrackerBlocklist {
    val rules: List<TrackerRule> = listOf(
        // Analytics & Telemetry
        TrackerRule("google-analytics.com", "Analytics"),
        TrackerRule("analytics.google.com", "Analytics"),
        TrackerRule("googletagmanager.com", "Analytics"),
        TrackerRule("googletagservices.com", "Analytics"),
        TrackerRule("hotjar.com", "Analytics"),
        TrackerRule("mixpanel.com", "Analytics"),
        TrackerRule("segment.io", "Analytics"),
        TrackerRule("segment.com", "Analytics"),
        TrackerRule("amplitude.com", "Analytics"),
        TrackerRule("fullstory.com", "Analytics"),
        TrackerRule("heap.io", "Analytics"),
        TrackerRule("clarity.ms", "Analytics"),
        TrackerRule("matomo.cloud", "Analytics"),
        TrackerRule("chartbeat.com", "Analytics"),
        TrackerRule("newrelic.com", "Telemetry"),
        TrackerRule("nr-data.net", "Telemetry"),
        TrackerRule("sentry.io", "Telemetry"),
        TrackerRule("bugsnag.com", "Telemetry"),
        TrackerRule("datadoghq.com", "Telemetry"),
        TrackerRule("scorecardresearch.com", "Analytics"),
        TrackerRule("quantserve.com", "Analytics"),

        // Advertising & Retargeting
        TrackerRule("doubleclick.net", "Advertising"),
        TrackerRule("googlesyndication.com", "Advertising"),
        TrackerRule("googleadservices.com", "Advertising"),
        TrackerRule("adservice.google.com", "Advertising"),
        TrackerRule("adsrvr.org", "Advertising"),
        TrackerRule("adnxs.com", "Advertising"),
        TrackerRule("criteo.com", "Advertising"),
        TrackerRule("criteo.net", "Advertising"),
        TrackerRule("taboola.com", "Advertising"),
        TrackerRule("outbrain.com", "Advertising"),
        TrackerRule("pubmatic.com", "Advertising"),
        TrackerRule("rubiconproject.com", "Advertising"),
        TrackerRule("openx.net", "Advertising"),
        TrackerRule("casalemedia.com", "Advertising"),
        TrackerRule("amazon-adsystem.com", "Advertising"),
        TrackerRule("bing.com/bat", "Advertising"),
        TrackerRule("bat.bing.com", "Advertising"),

        // Social & Cross-Site Pixels
        TrackerRule("connect.facebook.net", "Social Pixel"),
        TrackerRule("pixel.facebook.com", "Social Pixel"),
        TrackerRule("analytics.tiktok.com", "Social Pixel"),
        TrackerRule("ads.linkedin.com", "Social Pixel"),
        TrackerRule("snap.licdn.com", "Social Pixel"),
        TrackerRule("static.ads-twitter.com", "Social Pixel"),
        TrackerRule("analytics.twitter.com", "Social Pixel"),
        TrackerRule("sc-static.net", "Social Pixel"),
        TrackerRule("ct.pinterest.com", "Social Pixel")
    )

    private val domainToCategory: Map<String, String> = rules.associate { it.domain to it.category }

    val totalRules: Int
        get() = rules.size

    fun matchHost(rawHost: String?): String? {
        if (rawHost.isNullOrBlank()) return null
        val host = rawHost.lowercase().trimEnd('.')
        domainToCategory[host]?.let { return it }

        var dotIndex = host.indexOf('.')
        while (dotIndex != -1 && dotIndex < host.length - 1) {
            val suffix = host.substring(dotIndex + 1)
            domainToCategory[suffix]?.let { return it }
            dotIndex = host.indexOf('.', dotIndex + 1)
        }
        return null
    }
}
