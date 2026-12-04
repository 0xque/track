package art.querencia.track.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * A bounded, shared cache for icon requests. Values may describe a missing icon;
 * that is a useful result, not a reason to repeat a PackageManager call.
 * Cancelling a cell's waiter does not cancel a request shared with another cell.
 */
internal class IconRequestCache<K, V : Any>(
    private val maxEntries: Int,
    private val scope: CoroutineScope,
) {
    init { require(maxEntries > 0) }

    private val lock = Any()
    private val values = LinkedHashMap<K, V>(16, 0.75f, true)
    private val requests = mutableMapOf<K, Deferred<V>>()
    private var generation = 0

    fun peek(key: K): V? = synchronized(lock) { values[key] }

    fun clear() = synchronized(lock) {
        generation++
        values.clear()
        requests.clear()
    }

    suspend fun get(key: K, load: suspend () -> V): V {
        val request = synchronized(lock) {
            values[key]?.let { return it }
            requests[key] ?: run {
                val startedGeneration = generation
                scope.async(start = CoroutineStart.LAZY) {
                    try {
                        val result = load()
                        synchronized(lock) {
                            if (generation == startedGeneration) {
                                values[key] = result
                                while (values.size > maxEntries) {
                                    val oldest = values.entries.iterator()
                                    oldest.next()
                                    oldest.remove()
                                }
                            }
                        }
                        result
                    } finally {
                        synchronized(lock) {
                            if (generation == startedGeneration) requests.remove(key)
                        }
                    }
                }.also { requests[key] = it }
            }
        }
        request.start()
        return request.await()
    }
}
