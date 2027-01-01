package com.luc4n3x.levyra.desktop.core.catalog

import com.luc4n3x.levyra.desktop.core.model.SearchFilter
import java.util.concurrent.ConcurrentHashMap
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.search.filter.FilterItem

object SearchFilterCatalog {
    private val cache = ConcurrentHashMap<String, FilterItem>()

    fun contentFilters(service: StreamingService, filter: SearchFilter): List<FilterItem> =
        contentFilters(service, filter.contentFilter)

    fun contentFilters(service: StreamingService, filterName: String): List<FilterItem> {
        val key = "${service.serviceId}:$filterName"
        val cached = cache[key]
        if (cached != null) return listOf(cached)
        val resolved = service.searchQHFactory
            .availableContentFilter
            .filterGroups
            .asSequence()
            .flatMap { group -> group.filterItems.asSequence() }
            .firstOrNull { item -> item.name == filterName }
            ?: return emptyList()
        cache[key] = resolved
        return listOf(resolved)
    }
}
