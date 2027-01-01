package com.luc4n3x.levyra.viewmodel

import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal class QueuePrefetchSlot {
    var job: Job? = null
        private set
    private var preparing = AtomicReference<Set<String>>(emptySet())

    fun launchIn(
        scope: CoroutineScope,
        prefetch: suspend CoroutineScope.(preparing: AtomicReference<Set<String>>) -> Unit
    ) {
        cancel()
        val identities = AtomicReference<Set<String>>(emptySet())
        preparing = identities
        job = scope.launch(Dispatchers.IO) { prefetch(identities) }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }

    fun cancelUnlessPreparing(identity: String?) {
        if (identity == null || identity !in preparing.get()) cancel()
    }
}
