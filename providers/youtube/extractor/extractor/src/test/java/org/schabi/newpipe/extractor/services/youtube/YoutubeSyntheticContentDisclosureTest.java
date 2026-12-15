package org.schabi.newpipe.extractor.services.youtube;

import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YoutubeSyntheticContentDisclosureTest {
    private static JsonObject nextResponseWithSection(final String header, final String helpUrl)
            throws JsonParserException {
        return JsonParser.object().from("{\"engagementPanels\":["
                + "{\"engagementPanelSectionListRenderer\":{\"content\":{\"structuredDescriptionContentRenderer\":"
                + "{\"items\":[{\"videoDescriptionHeaderRenderer\":{}},{\"howThisWasMadeSectionViewModel\":{"
                + "\"sectionTitle\":{\"content\":\"How this was made\"},"
                + "\"bodyHeader\":{\"content\":\"" + header + "\"},"
                + "\"bodyText\":{\"content\":\"Learn more\",\"commandRuns\":[{\"startIndex\":0,\"length\":10,"
                + "\"onTap\":{\"innertubeCommand\":{\"urlEndpoint\":{\"url\":\"" + helpUrl + "\"}}}}]}"
                + "}}]}}}}]}");
    }

    @Test
    void detectsAlteredOrSyntheticDisclosureInAnyInterfaceLanguage() throws JsonParserException {
        assertTrue(YoutubeSyntheticContentDisclosure.isDisclosed(
                nextResponseWithSection("Made with AI", "//support.google.com/youtube/answer/15447836?hl=en")));
        assertTrue(YoutubeSyntheticContentDisclosure.isDisclosed(
                nextResponseWithSection("Creato con l'AI", "//support.google.com/youtube/answer/15447836?hl=it")));
    }

    @Test
    void ignoresAutoDubbedAudioDisclosure() throws JsonParserException {
        assertFalse(YoutubeSyntheticContentDisclosure.isDisclosed(
                nextResponseWithSection("Auto-dubbed", "//support.google.com/youtube/answer/15569972?hl=en")));
    }

    @Test
    void ignoresTitlesAndDescriptionsThatOnlyMentionAi() throws JsonParserException {
        final JsonObject response = JsonParser.object().from("{\"contents\":{\"twoColumnWatchNextResults\":"
                + "{\"results\":{\"results\":{\"contents\":[{\"videoPrimaryInfoRenderer\":{\"title\":"
                + "{\"runs\":[{\"text\":\"AI (Artificial Intelligence) - Official Video\"}]}}}]}}}},"
                + "\"engagementPanels\":[{\"engagementPanelSectionListRenderer\":{\"content\":"
                + "{\"structuredDescriptionContentRenderer\":{\"items\":[{\"expandableVideoDescriptionBodyRenderer\":"
                + "{\"attributedDescriptionBodyText\":{\"content\":\"AI-generated country music artist\"}}}]}}}}]}");
        assertFalse(YoutubeSyntheticContentDisclosure.isDisclosed(response));
    }

    @Test
    void treatsMissingOrMalformedResponsesAsUndisclosed() throws JsonParserException {
        assertFalse(YoutubeSyntheticContentDisclosure.isDisclosed(null));
        assertFalse(YoutubeSyntheticContentDisclosure.isDisclosed(new JsonObject()));
        assertFalse(YoutubeSyntheticContentDisclosure.isDisclosed(
                JsonParser.object().from("{\"engagementPanels\":\"broken\"}")));
        assertFalse(YoutubeSyntheticContentDisclosure.isDisclosed(
                JsonParser.object().from("{\"engagementPanels\":[1,\"x\",null,{\"engagementPanelSectionListRenderer\":"
                        + "{\"content\":{\"structuredDescriptionContentRenderer\":{\"items\":[null,7,"
                        + "{\"howThisWasMadeSectionViewModel\":{\"bodyText\":{\"commandRuns\":[null,"
                        + "{\"onTap\":{\"innertubeCommand\":{\"urlEndpoint\":{\"url\":null}}}}]}}}]}}}}]}")));
    }
}
