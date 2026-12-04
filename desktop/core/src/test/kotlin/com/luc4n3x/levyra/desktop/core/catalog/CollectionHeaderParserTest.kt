package com.luc4n3x.levyra.desktop.core.catalog

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CollectionHeaderParserTest {
    @Test
    fun readsLocalizedTitleMetadataAndDescription() {
        val root = JSONObject(
            """
            {"contents":{"twoColumnBrowseResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[
              {"musicResponsiveHeaderRenderer":{
                "title":{"runs":[{"text":"Top 100 Songs Italy"}]},
                "subtitle":{"runs":[{"text":"Chart"},{"text":" • "},{"text":"2026"}]},
                "secondSubtitle":{"runs":[{"text":"100 songs"},{"text":" • "},{"text":"5 hours, 44 minutes"}]},
                "description":{"musicDescriptionShelfRenderer":{"description":{"runs":[{"text":"This week's ranking."}]}}}
              }}
            ]}}}}]}}}
            """
        )
        val header = CollectionHeaderParser.parse(root)!!
        assertEquals("Top 100 Songs Italy", header.title)
        assertEquals("Chart • 2026", header.subtitle)
        assertEquals("100 songs • 5 hours, 44 minutes", header.metadata)
        assertEquals("This week's ranking.", header.description)
    }

    @Test
    fun returnsNullWithoutHeader() {
        assertNull(CollectionHeaderParser.parse(JSONObject("""{"contents":{}}""")))
    }
}
