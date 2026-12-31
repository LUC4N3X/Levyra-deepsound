package org.schabi.newpipe.extractor.services.youtube.extractors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ListExtractor.InfoItemsPage;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.Page;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.downloader.CancellableCall;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.AntiBotException;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.localization.ContentCountry;
import org.schabi.newpipe.extractor.localization.Localization;
import org.schabi.newpipe.extractor.search.filter.FilterItem;
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper;
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory;

import javax.annotation.Nonnull;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class YoutubeMusicSearchRefusalTest {
    private static final String MUSIC_HOST = "music.youtube.com";
    private static final String FALLBACK_HOST = "youtubei.googleapis.com";

    private Downloader previousDownloader;
    private Localization previousLocalization;
    private ContentCountry previousCountry;

    @BeforeEach
    void setUp() {
        previousDownloader = NewPipe.getDownloader();
        previousLocalization = NewPipe.getPreferredLocalization();
        previousCountry = NewPipe.getPreferredContentCountry();
        YoutubeParsingHelper.resetClientVersion();
    }

    @AfterEach
    void tearDown() {
        YoutubeParsingHelper.resetClientVersion();
        NewPipe.init(previousDownloader, previousLocalization, previousCountry);
    }

    @Test
    void aSearchRefusedByTheMusicHostIsAnsweredByTheFallbackHost() throws Exception {
        final RefusingDownloader downloader = start(Map.of(MUSIC_HOST, 403));
        final YoutubeMusicSearchExtractor extractor = extractor();

        extractor.fetchPage();

        assertEquals("https://music.youtube.com/watch?v=vid11111111",
                extractor.getInitialPage().getItems().get(0).getUrl());
        assertEquals(List.of(MUSIC_HOST, FALLBACK_HOST), downloader.searchHosts());
        assertArrayEquals(downloader.searches.get(0).dataToSend(),
                downloader.searches.get(1).dataToSend());
    }

    @Test
    void theNextPageAlsoReachesTheFallbackHost() throws Exception {
        final RefusingDownloader downloader = start(Map.of(MUSIC_HOST, 403));

        final InfoItemsPage<InfoItem> page = extractor().getPageInternal(new Page(
                "https://music.youtube.com/youtubei/v1/search?ctoken=next&continuation=next"));

        assertEquals("https://music.youtube.com/watch?v=vid22222222",
                page.getItems().get(0).getUrl());
        assertEquals("https://youtubei.googleapis.com/youtubei/v1/search"
                + "?ctoken=next&continuation=next", downloader.searches.get(1).url());
    }

    @Test
    void aSearchRefusedEverywhereIsReportedAsARefusal() {
        final RefusingDownloader downloader = start(
                Map.of(MUSIC_HOST, 403, FALLBACK_HOST, 403));

        assertThrows(AntiBotException.class, () -> extractor().fetchPage());

        assertEquals(List.of(MUSIC_HOST, FALLBACK_HOST), downloader.searchHosts());
    }

    @Test
    void aFailedFallbackIsNotMistakenForTheLastPage() {
        start(Map.of(MUSIC_HOST, 403, FALLBACK_HOST, 500));

        assertThrows(ParsingException.class, () -> extractor().getPageInternal(new Page(
                "https://music.youtube.com/youtubei/v1/search?ctoken=next&continuation=next")));
    }

    @Test
    void anAcceptedSearchIsSentOnce() throws Exception {
        final RefusingDownloader downloader = start(Map.of());

        extractor().fetchPage();

        assertEquals(List.of(MUSIC_HOST), downloader.searchHosts());
    }

    @Nonnull
    private static RefusingDownloader start(final Map<String, Integer> failingHosts) {
        final RefusingDownloader downloader = new RefusingDownloader(failingHosts);
        NewPipe.init(downloader, Localization.DEFAULT, ContentCountry.DEFAULT);
        return downloader;
    }

    @Nonnull
    private static YoutubeMusicSearchExtractor extractor() throws Exception {
        final FilterItem songs = Arrays.stream(ServiceList.YouTube.getSearchQHFactory()
                        .getAvailableContentFilter().getFilterGroups())
                .flatMap(group -> Arrays.stream(group.filterItems))
                .filter(item -> item.getName()
                        .equals(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS))
                .findFirst().orElseThrow();
        return (YoutubeMusicSearchExtractor) ServiceList.YouTube.getSearchExtractor(
                ServiceList.YouTube.getSearchQHFactory().fromQuery("query",
                        List.of(songs), Collections.emptyList()));
    }

    @Nonnull
    private static String songs(final String videoId) {
        return "\"contents\":[{\"musicResponsiveListItemRenderer\":{\"playlistItemData\":"
                + "{\"videoId\":\"" + videoId + "\"},\"flexColumns\":["
                + "{\"musicResponsiveListItemFlexColumnRenderer\":"
                + "{\"text\":{\"runs\":[{\"text\":\"Song\"}]}}},"
                + "{\"musicResponsiveListItemFlexColumnRenderer\":"
                + "{\"text\":{\"runs\":[{\"text\":\"Artist\"}]}}}]}}]";
    }

    private static final class RefusingDownloader extends Downloader {
        private final Map<String, Integer> failingHosts;
        private final List<Request> searches = new ArrayList<>();

        private RefusingDownloader(final Map<String, Integer> failingHosts) {
            this.failingHosts = failingHosts;
        }

        private List<String> searchHosts() {
            final List<String> hosts = new ArrayList<>();
            searches.forEach(request -> hosts.add(URI.create(request.url()).getHost()));
            return hosts;
        }

        @Override
        public Response execute(@Nonnull final Request request) {
            final boolean search = request.url().contains("/youtubei/v1/search");
            if (search) {
                searches.add(request);
            }
            final int status = failingHosts.getOrDefault(
                    URI.create(request.url()).getHost(), 200);
            if (status == 403) {
                return new Response(status, "Forbidden",
                        Map.of("Content-Type", List.of("text/html; charset=UTF-8")),
                        "<html><head><title>Sorry...</title></head><body>automated queries",
                        null, request.url());
            }
            if (status != 200) {
                return new Response(status, "Error",
                        Map.of("Content-Type", List.of("application/json")),
                        "{\"error\":{\"code\":" + status
                                + ",\"message\":\"Internal error encountered.\"}}",
                        null, request.url());
            }
            if (!search) {
                return new Response(200, "OK", Collections.emptyMap(),
                        "x".repeat(501), null, request.url());
            }
            final String body = request.url().contains("ctoken=")
                    ? "{\"continuationContents\":{\"musicShelfContinuation\":{"
                            + songs("vid22222222") + "}}}"
                    : "{\"contents\":{\"tabbedSearchResultsRenderer\":{\"tabs\":[{\"tabRenderer\":"
                            + "{\"content\":{\"sectionListRenderer\":{\"contents\":["
                            + "{\"musicShelfRenderer\":{" + songs("vid11111111") + "}}]}}}}]}}}";
            return new Response(200, "OK", Map.of("Content-Type", List.of("application/json")),
                    body, null, request.url());
        }

        @Override
        public CancellableCall executeAsync(@Nonnull final Request request,
                                            final AsyncCallback callback) {
            throw new UnsupportedOperationException();
        }
    }
}
