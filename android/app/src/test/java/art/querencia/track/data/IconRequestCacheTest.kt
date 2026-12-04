package art.querencia.track.data

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IconRequestCacheTest {
    private data class IconResult(val image: String?)

    @Test(timeout = 5_000) fun missingThemedLayerIsCached() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val cache = IconRequestCache<String, IconResult>(2, scope)
            val calls = AtomicInteger()
            repeat(3) {
                assertNull(cache.get("without-themed-layer") {
                    calls.incrementAndGet()
                    IconResult(null)
                }.image)
            }
            assertEquals(1, calls.get())
        } finally { scope.cancel() }
    }

    @Test(timeout = 5_000) fun cellsShareLoadingAndOneCancelledWaiterDoesNotCancelTheOther() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val cache = IconRequestCache<String, IconResult>(2, scope)
            val started = CompletableDeferred<Unit>()
            val finish = CompletableDeferred<Unit>()
            val calls = AtomicInteger()
            val first = async {
                cache.get("same-app") {
                    calls.incrementAndGet()
                    started.complete(Unit)
                    finish.await()
                    IconResult("bitmap")
                }
            }
            started.await()
            val second = async(start = CoroutineStart.UNDISPATCHED) {
                cache.get("same-app") { error("The second cell must share the first request") }
            }
            first.cancelAndJoin()
            finish.complete(Unit)
            assertEquals(IconResult("bitmap"), second.await())
            assertEquals(1, calls.get())
        } finally { scope.cancel() }
    }

    @Test(timeout = 5_000) fun cacheEvictsTheLeastRecentlyUsedEntry() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val cache = IconRequestCache<String, IconResult>(2, scope)
            cache.get("a") { IconResult("a") }
            cache.get("b") { IconResult("b") }
            assertEquals(IconResult("a"), cache.peek("a"))
            cache.get("c") { IconResult("c") }
            assertNull(cache.peek("b"))
            assertEquals(IconResult("a"), cache.peek("a"))
            assertEquals(IconResult("c"), cache.peek("c"))
        } finally { scope.cancel() }
    }

    @Test(timeout = 5_000) fun packageInvalidationPreventsAnOldRequestFromRefillingTheCache() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val cache = IconRequestCache<String, IconResult>(2, scope)
            val started = CompletableDeferred<Unit>()
            val finish = CompletableDeferred<Unit>()
            val old = async {
                cache.get("updated-app") {
                    started.complete(Unit)
                    finish.await()
                    IconResult("old")
                }
            }
            started.await()
            cache.clear()
            assertEquals(IconResult("new"), cache.get("updated-app") { IconResult("new") })
            finish.complete(Unit)
            assertEquals(IconResult("old"), old.await())
            assertEquals(IconResult("new"), cache.peek("updated-app"))
        } finally { scope.cancel() }
    }
}
