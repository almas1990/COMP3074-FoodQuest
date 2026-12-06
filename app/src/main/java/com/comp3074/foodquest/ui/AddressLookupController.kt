package com.comp3074.foodquest.ui

import com.comp3074.foodquest.data.AddressLookup
import com.comp3074.foodquest.data.AddressResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/** A screen owns one controller and cancels it when its map is removed. */
class AddressLookupController(
    private val scope: CoroutineScope,
    private val lookup: AddressLookup,
    private val onLoading: () -> Unit,
    private val onResult: (AddressResult) -> Unit
) {
    private var job: Job? = null
    private var closed = false

    fun search(address: String) {
        if (closed || job?.isActive == true) return
        job = scope.launch {
            onLoading()
            val result = try {
                lookup.find(address)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                AddressResult.Unavailable
            }
            ensureActive()
            if (!closed) onResult(result)
        }
    }

    fun close() {
        closed = true
        job?.cancel()
        job = null
    }
}
