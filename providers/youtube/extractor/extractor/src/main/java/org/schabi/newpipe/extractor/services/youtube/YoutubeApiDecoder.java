package org.schabi.newpipe.extractor.services.youtube;

import com.grack.nanojson.JsonArray;
import com.grack.nanojson.JsonObject;
import com.grack.nanojson.JsonParser;
import com.grack.nanojson.JsonParserException;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.exceptions.ParsingException;
import org.schabi.newpipe.extractor.localization.Localization;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;

/**
 * Decoder for YouTube signature and throttling parameters using the PipePipe API.
 *
 * <p>
 * This class replaces the local JavaScript-based decoding with API calls to
 * https://api.pipepipe.dev/decoder/decode
 * </p>
 */
public final class YoutubeApiDecoder {

    private static final String API_BASE_URL = "https://api.pipepipe.dev/decoder/decode";
    private static final String USER_AGENT = "PipePipe/4.9.0";

    private static final int DECODE_CACHE_MAX_ENTRIES = 512;

    @Nonnull
    private static final Map<String, String> DECODE_CACHE =
            Collections.synchronizedMap(new BoundedDecodeCache());

    @Nullable
    private static volatile YoutubeJavaScriptDecoder localDecoder;

    private YoutubeApiDecoder() {
    }

    /**
     * Decode a signature parameter using the PipePipe API.
     *
     * @param playerId  the YouTube player ID (8-character hash)
     * @param signature the obfuscated signature to decode
     * @return the deobfuscated signature
     * @throws ParsingException if the API call fails or returns invalid data
     */
    @Nonnull
    static String decodeSignature(@Nonnull final String playerId,
                                  @Nonnull final String signature) throws ParsingException {
        return decode(playerId, "sig", signature);
    }

    /**
     * Decode a throttling parameter (n parameter) using the PipePipe API.
     *
     * @param playerId          the YouTube player ID (8-character hash)
     * @param nParameter        the obfuscated n parameter to decode
     * @return the deobfuscated n parameter
     * @throws ParsingException if the API call fails or returns invalid data
     */
    @Nonnull
    static String decodeThrottlingParameter(@Nonnull final String playerId,
                                            @Nonnull final String nParameter)
            throws ParsingException {
        return decode(playerId, "n", nParameter);
    }

    /**
     * Generic decode method that calls the PipePipe API.
     *
     * @param playerId   the YouTube player ID (8-character hash)
     * @param paramType  the parameter type ("sig" or "n")
     * @param value      the obfuscated value to decode
     * @return the deobfuscated value
     * @throws ParsingException if the API call fails or returns invalid data
     */
    @Nonnull
    private static String decode(@Nonnull final String playerId,
                                 @Nonnull final String paramType,
                                 @Nonnull final String value) throws ParsingException {
        final String cacheKey = playerId + ":" + paramType + ":" + value;
        final String cachedResult = DECODE_CACHE.get(cacheKey);
        if (cachedResult != null) {
            return cachedResult;
        }

        ParsingException localFailure = null;
        final YoutubeJavaScriptDecoder decoder = localDecoder;
        if (decoder != null) {
            try {
                final BatchDecodeResult result = decoder.decodeBatch(playerId,
                        "sig".equals(paramType) ? Collections.singletonList(value) : null,
                        "n".equals(paramType) ? Collections.singletonList(value) : null);
                final String decodedValue = "sig".equals(paramType)
                        ? result.getSignatures().get(value) : result.getNParameters().get(value);
                requireTransformed(value, decodedValue, "Local decoder", paramType);
                cacheIfCurrent(decoder, () -> DECODE_CACHE.put(cacheKey, decodedValue));
                return decodedValue;
            } catch (final CancellationException error) {
                throw error;
            } catch (final Exception error) {
                localFailure = error instanceof ParsingException
                        ? (ParsingException) error
                        : new ParsingException("Local decoder failed", error);
            }
        }

        try {
            final String encodedValue = URLEncoder.encode(value, StandardCharsets.UTF_8.name());
            final String url = API_BASE_URL + "?player=" + playerId + "&" + paramType + "=" + encodedValue;

            final Map<String, java.util.List<String>> headers = new HashMap<>();
            headers.put("User-Agent", Collections.singletonList(USER_AGENT));

            final Response response = NewPipe.getDownloader().get(url, headers, Localization.DEFAULT);
            final String responseBody = response.responseBody();
            final JsonObject jsonResponse = JsonParser.object().from(responseBody);

            if (!"result".equals(jsonResponse.getString("type"))) {
                throw new ParsingException("API returned unexpected type: " + jsonResponse.getString("type"));
            }

            final JsonObject firstResponse = jsonResponse.getArray("responses").getObject(0);
            if (!"result".equals(firstResponse.getString("type"))) {
                throw new ParsingException("API response item has unexpected type: " + firstResponse.getString("type"));
            }

            final JsonObject data = firstResponse.getObject("data");
            final String decodedValue = data.getString(value);

            requireTransformed(value, decodedValue, "API", paramType);

            DECODE_CACHE.put(cacheKey, decodedValue);
            return decodedValue;
        } catch (final CancellationException error) {
            throw error;
        } catch (final Exception error) {
            final ParsingException failure = error instanceof ParsingException
                    ? (ParsingException) error
                    : new ParsingException("Remote decoder failed", error);
            if (localFailure != null) {
                failure.addSuppressed(localFailure);
            }
            throw failure;
        }
    }

    static void clearCache() {
        DECODE_CACHE.clear();
    }

    public static void setLocalDecoder(@Nullable final YoutubeJavaScriptDecoder decoder) {
        synchronized (DECODE_CACHE) {
            localDecoder = decoder;
            clearCache();
        }
        YoutubeJavaScriptPlayerManager.clearPlayerMetadataCache();
    }

    private static void cacheIfCurrent(@Nonnull final YoutubeJavaScriptDecoder decoder,
                                       @Nonnull final Runnable cacheWrite) {
        synchronized (DECODE_CACHE) {
            if (localDecoder == decoder) {
                cacheWrite.run();
            }
        }
    }

    @Nullable
    static YoutubeJavaScriptDecoder getLocalDecoder() {
        return localDecoder;
    }

    static int getCacheSize() {
        return DECODE_CACHE.size();
    }

    /**
     * Batch decode multiple signatures and throttling parameters in a single API call.
     *
     * @param playerId        the YouTube player ID (8-character hash)
     * @param signatureParams list of obfuscated signatures to decode (can be null or empty)
     * @param nParams         list of obfuscated n parameters to decode (can be null or empty)
     * @return a BatchDecodeResult containing the decoded values
     * @throws ParsingException if the API call fails or returns invalid data
     */
    @Nonnull
    static BatchDecodeResult decodeBatch(@Nonnull final String playerId,
                                         @Nullable final List<String> signatureParams,
                                         @Nullable final List<String> nParams)
            throws ParsingException {
        final List<String> signatures = signatureParams == null ? null
                : new java.util.ArrayList<>(new LinkedHashSet<>(signatureParams));
        final List<String> nParameters = nParams == null ? null
                : new java.util.ArrayList<>(new LinkedHashSet<>(nParams));
        ParsingException localFailure = null;
        final YoutubeJavaScriptDecoder decoder = localDecoder;
        if (decoder != null) {
            try {
                final BatchDecodeResult local = decoder.decodeBatch(
                        playerId, signatures, nParameters);
                cacheIfCurrent(decoder,
                        () -> cacheBatchResult(playerId, local, signatures, nParameters));
                requireComplete(local.getSignatures(), signatures, "signature");
                requireComplete(local.getNParameters(), nParameters, "n parameter");
                return local;
            } catch (final CancellationException error) {
                throw error;
            } catch (final Exception error) {
                localFailure = error instanceof ParsingException
                        ? (ParsingException) error
                        : new ParsingException("Local batch decoder failed", error);
            }
        }

        try {
            return decodeBatchRemote(playerId, signatures, nParameters);
        } catch (final ParsingException remoteFailure) {
            if (localFailure != null) {
                remoteFailure.addSuppressed(localFailure);
            }
            throw remoteFailure;
        }
    }

    private static void requireComplete(@Nonnull final Map<String, String> decoded,
                                        @Nullable final List<String> requested,
                                        @Nonnull final String label) throws ParsingException {
        if (requested == null) {
            return;
        }
        for (final String value : requested) {
            final String result = decoded.get(value);
            if (result == null || result.isEmpty()) {
                throw new ParsingException(
                        "Local decoder returned no " + label + " for: " + value);
            }
            if (value.equals(result)) {
                throw new ParsingException(
                        "Local decoder returned unchanged " + label + " for: " + value);
            }
        }
    }

    private static void cacheBatchResult(@Nonnull final String playerId,
                                         @Nonnull final BatchDecodeResult result,
                                         @Nullable final List<String> requestedSignatures,
                                         @Nullable final List<String> requestedNParameters) {
        cacheRequestedValues(playerId, "sig", result.getSignatures(), requestedSignatures);
        cacheRequestedValues(playerId, "n", result.getNParameters(), requestedNParameters);
    }

    private static void cacheRequestedValues(@Nonnull final String playerId,
                                             @Nonnull final String type,
                                             @Nonnull final Map<String, String> decoded,
                                             @Nullable final List<String> requested) {
        if (requested == null) {
            return;
        }
        for (final String value : requested) {
            final String result = decoded.get(value);
            if (result != null && !result.isEmpty() && !value.equals(result)) {
                DECODE_CACHE.put(playerId + ':' + type + ':' + value, result);
            }
        }
    }

    @Nonnull
    public static BatchDecodeResult decodeBatchRemote(@Nonnull final String playerId,
                                                      @Nullable final List<String> signatureParams,
                                                      @Nullable final List<String> nParams)
            throws ParsingException {
        final boolean hasSigs = signatureParams != null && !signatureParams.isEmpty();
        final boolean hasNs = nParams != null && !nParams.isEmpty();

        if (!hasSigs && !hasNs) {
            return new BatchDecodeResult(new HashMap<>(), new HashMap<>());
        }

        final Map<String, String> sigResults = new HashMap<>();
        final Map<String, String> nResults = new HashMap<>();
        final List<String> uncachedSigs = new java.util.ArrayList<>();
        final List<String> uncachedNs = new java.util.ArrayList<>();

        if (hasSigs) {
            for (final String sig : signatureParams) {
                final String cachedResult = DECODE_CACHE.get(playerId + ":sig:" + sig);
                if (cachedResult != null) {
                    sigResults.put(sig, cachedResult);
                } else {
                    uncachedSigs.add(sig);
                }
            }
        }

        if (hasNs) {
            for (final String n : nParams) {
                final String cachedResult = DECODE_CACHE.get(playerId + ":n:" + n);
                if (cachedResult != null) {
                    nResults.put(n, cachedResult);
                } else {
                    uncachedNs.add(n);
                }
            }
        }

        if (uncachedSigs.isEmpty() && uncachedNs.isEmpty()) {
            return new BatchDecodeResult(sigResults, nResults);
        }

        try {
            final StringBuilder urlBuilder = new StringBuilder(API_BASE_URL);
            urlBuilder.append("?player=").append(playerId);

            if (!uncachedNs.isEmpty()) {
                urlBuilder.append("&n=");
                for (int i = 0; i < uncachedNs.size(); i++) {
                    if (i > 0) {
                        urlBuilder.append(',');
                    }
                    urlBuilder.append(URLEncoder.encode(uncachedNs.get(i), StandardCharsets.UTF_8.name()));
                }
            }

            if (!uncachedSigs.isEmpty()) {
                urlBuilder.append("&sig=");
                for (int i = 0; i < uncachedSigs.size(); i++) {
                    if (i > 0) {
                        urlBuilder.append(',');
                    }
                    urlBuilder.append(URLEncoder.encode(uncachedSigs.get(i), StandardCharsets.UTF_8.name()));
                }
            }

            final Map<String, java.util.List<String>> headers = new HashMap<>();
            headers.put("User-Agent", Collections.singletonList(USER_AGENT));

            final Response response = NewPipe.getDownloader().get(urlBuilder.toString(), headers, Localization.DEFAULT);
            final String responseBody = response.responseBody();
            final JsonObject jsonResponse = JsonParser.object().from(responseBody);

            if (!"result".equals(jsonResponse.getString("type"))) {
                throw new ParsingException("API returned unexpected type: " + jsonResponse.getString("type"));
            }

            final JsonArray responses = jsonResponse.getArray("responses");

            int responseIndex = 0;
            if (!uncachedNs.isEmpty()) {
                final JsonObject nResponse = responses.getObject(responseIndex++);
                if (!"result".equals(nResponse.getString("type"))) {
                    throw new ParsingException("N parameter response has unexpected type: " + nResponse.getString("type"));
                }

                final JsonObject nData = nResponse.getObject("data");
                for (final String nParam : uncachedNs) {
                    final String decodedValue = nData.getString(nParam);
                    requireTransformed(nParam, decodedValue, "API", "n parameter");
                    nResults.put(nParam, decodedValue);
                    DECODE_CACHE.put(playerId + ":n:" + nParam, decodedValue);
                }
            }

            if (!uncachedSigs.isEmpty()) {
                final JsonObject sigResponse = responses.getObject(responseIndex);
                if (!"result".equals(sigResponse.getString("type"))) {
                    throw new ParsingException("Signature response has unexpected type: " + sigResponse.getString("type"));
                }

                final JsonObject sigData = sigResponse.getObject("data");
                for (final String sig : uncachedSigs) {
                    final String decodedValue = sigData.getString(sig);
                    requireTransformed(sig, decodedValue, "API", "signature");
                    sigResults.put(sig, decodedValue);
                    DECODE_CACHE.put(playerId + ":sig:" + sig, decodedValue);
                }
            }

            return new BatchDecodeResult(sigResults, nResults);
        } catch (final IOException e) {
            throw new ParsingException("Failed to call batch decode API", e);
        } catch (final JsonParserException e) {
            throw new ParsingException("Failed to parse batch API response", e);
        } catch (final CancellationException e) {
            throw e;
        } catch (final Exception e) {
            throw e instanceof ParsingException
                    ? (ParsingException) e
                    : new ParsingException("Unexpected error during batch decoding", e);
        }
    }

    private static void requireTransformed(@Nonnull final String input,
                                           @Nullable final String output,
                                           @Nonnull final String source,
                                           @Nonnull final String label) throws ParsingException {
        if (output == null || output.isEmpty()) {
            throw new ParsingException(source + " returned empty " + label + " for: " + input);
        }
        if (input.equals(output)) {
            throw new ParsingException(source + " returned unchanged " + label + " for: " + input);
        }
    }

    private static final class BoundedDecodeCache extends LinkedHashMap<String, String> {
        private static final long serialVersionUID = 1L;

        private BoundedDecodeCache() {
            super(64, 0.75f, true);
        }

        @Override
        protected boolean removeEldestEntry(final Map.Entry<String, String> eldest) {
            return size() > DECODE_CACHE_MAX_ENTRIES;
        }
    }

    /**
     * Result class for batch decode operations.
     */
    public static class BatchDecodeResult {
        private final Map<String, String> signatures;
        private final Map<String, String> nParameters;

        public BatchDecodeResult(@Nonnull final Map<String, String> signatures,
                                 @Nonnull final Map<String, String> nParameters) {
            this.signatures = signatures;
            this.nParameters = nParameters;
        }

        @Nonnull
        public Map<String, String> getSignatures() {
            return signatures;
        }

        @Nonnull
        public Map<String, String> getNParameters() {
            return nParameters;
        }
    }
}
