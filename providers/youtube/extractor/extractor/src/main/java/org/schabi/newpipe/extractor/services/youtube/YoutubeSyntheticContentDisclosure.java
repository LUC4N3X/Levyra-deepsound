package org.schabi.newpipe.extractor.services.youtube;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;

import javax.annotation.Nullable;

public final class YoutubeSyntheticContentDisclosure {
    private static final String ALTERED_OR_SYNTHETIC_HELP_ARTICLE = "/answer/15447836";

    private YoutubeSyntheticContentDisclosure() {
    }

    public static boolean isDisclosed(@Nullable final JsonObject nextResponse) {
        if (nextResponse == null) {
            return false;
        }
        for (final Object panel : nextResponse.getArray("engagementPanels")) {
            if (!(panel instanceof JsonObject)) {
                continue;
            }
            final JsonArray items = ((JsonObject) panel)
                    .getObject("engagementPanelSectionListRenderer")
                    .getObject("content")
                    .getObject("structuredDescriptionContentRenderer")
                    .getArray("items");
            for (final Object item : items) {
                if (item instanceof JsonObject
                        && isAlteredOrSyntheticSection(
                                ((JsonObject) item).getObject("howThisWasMadeSectionViewModel"))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isAlteredOrSyntheticSection(final JsonObject section) {
        for (final Object run : section.getObject("bodyText").getArray("commandRuns")) {
            if (!(run instanceof JsonObject)) {
                continue;
            }
            final String url = ((JsonObject) run)
                    .getObject("onTap")
                    .getObject("innertubeCommand")
                    .getObject("urlEndpoint")
                    .getString("url", "");
            if (url != null && url.contains(ALTERED_OR_SYNTHETIC_HELP_ARTICLE)) {
                return true;
            }
        }
        return false;
    }
}
