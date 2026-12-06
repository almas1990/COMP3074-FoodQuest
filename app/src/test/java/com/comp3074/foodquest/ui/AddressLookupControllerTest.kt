package com.comp3074.foodquest.ui

import com.comp3074.foodquest.data.AddressLookup
import com.comp3074.foodquest.data.AddressResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class AddressLookupControllerTest {
    @Test fun failureCanBeRetriedAndOnlyOneRequestRunsAtATime() = runBlocking {
        var requests = 0
        var loading = 0
        val gate = CompletableDeferred<Unit>()
        val results = mutableListOf<AddressResult>()
        val controller = AddressLookupController(this, AddressLookup {
            requests++
            if (requests == 1) { gate.await(); AddressResult.Unavailable }
            else AddressResult.Found(43.65, -79.37)
        }, { loading++ }, { results.add(it) })
        controller.search("Toronto")
        yield()
        controller.search("Toronto")
        assertEquals(1, requests)
        gate.complete(Unit)
        yield()
        assertEquals(listOf(AddressResult.Unavailable), results)
        controller.search("Toronto")
        yield()
        assertEquals(2, requests)
        assertEquals(2, loading)
        assertEquals(AddressResult.Found(43.65, -79.37), results.last())
        controller.close()
    }

    @Test fun closingDuringLookupSuppressesLateResultsAndFutureRequests() = runBlocking {
        val gate = CompletableDeferred<AddressResult>()
        val results = mutableListOf<AddressResult>()
        var requests = 0
        val controller = AddressLookupController(this, AddressLookup { requests++; gate.await() }, {}, { results.add(it) })
        controller.search("Toronto")
        yield()
        controller.close()
        gate.complete(AddressResult.NoMatch)
        controller.search("Toronto")
        yield()
        assertTrue(results.isEmpty())
        assertEquals(1, requests)
    }

    @Test fun unexpectedServiceFailureProducesRecoverableUnavailableState() = runBlocking {
        val results = mutableListOf<AddressResult>()
        val controller = AddressLookupController(this, AddressLookup { error("service failure") }, {}, { results.add(it) })
        controller.search("Toronto")
        yield()
        assertEquals(listOf(AddressResult.Unavailable), results)
        controller.close()
    }
}
