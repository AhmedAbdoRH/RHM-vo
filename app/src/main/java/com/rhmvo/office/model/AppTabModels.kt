package com.rhmvo.office.model

enum class AppTab(
    val title: String,
    val url: String? = null
) {
    INSTRUCTIONS(title = "التعليمات"),
    TASKS(title = "المهام"),
    VIRTUAL_OFFICE(title = "مكتب RHM"),
    TAGR_ONLINE(
        title = "تاجر أونلاين",
        url = "https://tagr-online.rehlathadaf.workers.dev/tagr-online"
    ),
    SITES_AND_APPS(
        title = "المواقع والتطبيقات",
        url = "https://rh-net.rehlathadaf.workers.dev/"
    ),
    SALES(
        title = "المبيعات",
        url = "https://rhm-sales.ai.studio/"
    );

    companion object {
        val DEFAULT_START_TAB: AppTab = TASKS
    }
}

object WebViewUrlValidator {
    private const val HTTPS_PREFIX = "https://"

    fun isAllowedHttpsUrl(rawUrl: String?): Boolean {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.length <= HTTPS_PREFIX.length) return false
        if (!trimmed.startsWith(HTTPS_PREFIX, ignoreCase = true)) return false
        val afterScheme = trimmed.substring(HTTPS_PREFIX.length)
        val authority = afterScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        return authority.isNotBlank() && !authority.any { it.isWhitespace() }
    }
}

object TabSwipeNavigator {
    fun resolveSwipeTargetPage(
        currentPage: Int,
        totalPages: Int,
        dragDeltaX: Float,
        isRtl: Boolean
    ): Int {
        if (totalPages <= 0 || dragDeltaX == 0f) return currentPage
        val moveNext = if (isRtl) dragDeltaX > 0f else dragDeltaX < 0f
        return if (moveNext) {
            (currentPage + 1).coerceAtMost(totalPages - 1)
        } else {
            (currentPage - 1).coerceAtLeast(0)
        }
    }
}
