package com.luc4n3x.levyra.extraction.youtube

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class YoutubeChallengeRuntimeTest {
    @Test fun resolvesNumericDispatchArgumentsInPooledFactories() = runBlocking {
        for (pair in listOf(false, true)) {
            val parameters = if (pair) "k,l,a,b,c" else "k,a,b,c"
            val key = if (pair) "k^l" else "k"
            val probe = if (pair) "F(3,3,a,b,c)" else "F(0,a,b,c)"
            val source = fixture().replace("function F(a,b,c){", "var P='set|alr|yes'.split('|');function F($parameters){var key=$key;if(false)$probe;")
                .replace("u.set(\"alr\",\"yes\")", "u[P[key^0]](P[key^1],P[key^2])")
            val runtime = YoutubeChallengeRuntime.create(source)
            try { assertEquals("fedcba", runtime.decodeBatch(listOf("abcdef"), emptyList()).signatures["abcdef"]) }
            finally { runtime.close() }
        }
    }

    @Test fun throwingFactoryDoesNotHideAWorkingFactory() = runBlocking {
        val source = fixture().replace("})(_yt_player)", "function Bad(a,b,c){var u=new Missing(a,true);u.set(\"alr\",\"yes\");return u;} })(_yt_player)")
        val runtime = YoutubeChallengeRuntime.create(source)
        try { assertEquals("fedcba", runtime.decodeBatch(listOf("abcdef"), emptyList()).signatures["abcdef"]) }
        finally { runtime.close() }
    }

    @Test fun discoversFactoriesWithPooledPropertyNames() = runBlocking {
        val source = fixture().replace("function F(a,b,c)", "var P='set|alr|yes'.split('|');function F(a,b,c)")
            .replace("u.set(\"alr\",\"yes\")", "u[P[0]](P[1],P[2])")
        val runtime = YoutubeChallengeRuntime.create(source)
        try { assertEquals("fedcba", runtime.decodeBatch(listOf("abcdef"), emptyList()).signatures["abcdef"]) }
        finally { runtime.close() }
    }

    @Test fun cacheEvictionKeepsHitsRequestedInTheCurrentBatch() = runBlocking {
        val runtime = YoutubeChallengeRuntime.create(fixture(), "INPUT+'x'", "INPUT+'x'")
        try {
            repeat(4) { batch -> runtime.decodeBatch((0 until 64).map { "input${batch * 64 + it}" }, emptyList()) }
            val result = runtime.decodeBatch(listOf("input0", "newInput"), emptyList())
            assertEquals("input0x", result.signatures["input0"])
            assertEquals("newInputx", result.signatures["newInput"])
        } finally { runtime.close() }
    }

    @Test fun keepsNestedComputedDependencyAssignments() = runBlocking {
        val source = fixture().replace("U.prototype.set=function", "var keys=['prototype','set'];U[keys[0]][keys[1]]=function")
        val runtime = YoutubeChallengeRuntime.create(source)
        try { assertEquals("fedcba", runtime.decodeBatch(listOf("abcdef"), emptyList()).signatures["abcdef"]) }
        finally { runtime.close() }
    }

    @Test fun discoversDeclarationFactoryAndKeepsDependencies() = runBlocking {
        val runtime = YoutubeChallengeRuntime.create(fixture())
        try {
            val result = runtime.decodeBatch(listOf("abcdef"), listOf("123456"))
            assertEquals("fedcba", result.signatures["abcdef"])
            assertEquals("654321", result.nParameters["123456"])
        } finally { runtime.close() }
    }

    @Test fun semanticExpressionsSurviveAliasAndStartupCallsAreRemoved() = runBlocking {
        val runtime = YoutubeChallengeRuntime.create(
            fixture().replace("function F(a,b,c)", "function original(a,b,c)")
                .replace("})(_yt_player)", "var F=original;crashAtStartup();})(_yt_player)"),
            "F(INPUT,'s',encodeURIComponent(INPUT)).get('s')", "INPUT.split('').reverse().join('')"
        )
        try { assertEquals("fedcba", runtime.decodeBatch(listOf("abcdef"), emptyList()).signatures["abcdef"]) }
        finally { runtime.close() }
    }

    @Test fun concurrentMissesExecuteEachChallengeOnce() = runBlocking {
        val runtime = YoutubeChallengeRuntime.create(fixture(), "String(++counter)+INPUT", "INPUT+'x'")
        try {
            val values = (1..12).map { async(Dispatchers.Default) {
                runtime.decodeBatch(listOf("abcdef"), emptyList()).signatures["abcdef"]
            } }.awaitAll()
            assertEquals(listOf("1abcdef"), values.distinct())
        } finally { runtime.close() }
    }

    @Test fun noHostCapabilitiesAreExposed() = runBlocking {
        val runtime = YoutubeChallengeRuntime.create(fixture(),
            "['std','os','fetch','XMLHttpRequest','require','Java','Packages'].map(k=>typeof globalThis[k]).join('_')", "INPUT+'x'")
        try {
            val result = runtime.decodeBatch(listOf("probe"), emptyList()).signatures["probe"]
            assertEquals("undefined_undefined_undefined_object_undefined_undefined_undefined", result)
        } finally { runtime.close() }
    }

    @Test fun interruptsInfiniteLoopAndReleasesRuntime() = runBlocking {
        val runtime = YoutubeChallengeRuntime.create(fixture(), "(function(){while(true){}})()", "INPUT+'x'", timeoutMillis = 50)
        try {
            try { runtime.decodeBatch(listOf("abcdef"), emptyList()); fail("Expected timeout") }
            catch (error: YoutubeChallengeException) { assertEquals(YoutubeChallengeFailure.TIMEOUT, error.failure) }
            assertTrue(runtime.isDead)
        } finally { runtime.close() }
    }

    @Test fun cancellationInterruptsBusyJavaScript() = runBlocking {
        val runtime = YoutubeChallengeRuntime.create(fixture(), "(function(){while(true){}})()", "INPUT+'x'")
        try {
            val job = launch(Dispatchers.Default) { runtime.decodeBatch(listOf("abcdef"), emptyList()) }
            delay(50)
            withTimeout(1000) { job.cancelAndJoin() }
            assertTrue(job.isCancelled)
            assertTrue(runtime.isDead)
        } finally { runtime.close() }
    }

    @Test fun allocationBombCannotExceedNativeBudget() = runBlocking {
        val runtime = YoutubeChallengeRuntime.create(fixture(), "new Array(100000000).fill(INPUT).join('')", "INPUT+'x'", memoryLimitBytes = 8L * 1024 * 1024)
        try {
            try { runtime.decodeBatch(listOf("abcdef"), emptyList()); fail("Expected memory rejection") }
            catch (error: YoutubeChallengeException) { assertEquals(YoutubeChallengeFailure.MEMORY_LIMIT, error.failure) }
        } finally { runtime.close() }
    }

    @Test fun malformedScriptIsAnalysisFailure() = runBlocking {
        try { YoutubeChallengeRuntime.create("var invalid={"); fail("Expected analysis rejection") }
        catch (error: YoutubeChallengeException) { assertEquals(YoutubeChallengeFailure.ANALYSIS, error.failure) }
    }

    @Test fun rejectsUnchangedAndErrorSentinelResults() = runBlocking {
        for (expression in listOf("INPUT", "'enhanced_except_bad'", "''")) {
            val runtime = YoutubeChallengeRuntime.create(fixture(), "INPUT+'x'", expression)
            try {
                try { runtime.decodeBatch(emptyList(), listOf("abcdef")); fail("Expected invalid transform") }
                catch (error: YoutubeChallengeException) { assertEquals(YoutubeChallengeFailure.INVALID_RESULT, error.failure) }
            } finally { runtime.close() }
        }
    }

    companion object {
        fun fixture(): String = requireNotNull(YoutubeChallengeRuntimeTest::class.java.getResourceAsStream("/youtube-challenges/declaration.js"))
            .bufferedReader().use { it.readText() }
    }
}
