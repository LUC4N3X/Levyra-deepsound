package com.luc4n3x.levyra.data

import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.EventListener
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.luc4n3x.levyra.R
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ArtworkDispatchDeviceTest {
    @Test
    fun mapsArtworkUriOffMainAndDeliversResultOnMain() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val mainThread = Looper.getMainLooper().thread
        val mappingThread = AtomicReference<Thread>()
        val deliveryThread = AtomicReference<Thread>()
        val loader = SingletonImageLoader.get(context).newBuilder()
            .memoryCache(null)
            .diskCache(null)
            .eventListener(object : EventListener() {
                override fun mapStart(request: ImageRequest, input: Any) {
                    mappingThread.set(Thread.currentThread())
                }

                override fun onSuccess(request: ImageRequest, result: SuccessResult) {
                    deliveryThread.set(Thread.currentThread())
                }
            })
            .build()
        try {
            val request = ImageRequest.Builder(context)
                .data("android.resource://${context.packageName}/${R.drawable.levyra_logo}")
                .size(64)
                .build()
            val result = withContext(Dispatchers.Main.immediate) { loader.execute(request) }

            assertTrue(result.toString(), result is SuccessResult)
            assertNotNull(mappingThread.get())
            assertNotSame(mainThread, mappingThread.get())
            assertSame(mainThread, deliveryThread.get())
        } finally {
            loader.shutdown()
        }
    }
}
