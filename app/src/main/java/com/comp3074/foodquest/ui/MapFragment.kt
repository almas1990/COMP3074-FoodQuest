package com.comp3074.foodquest.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.comp3074.foodquest.BuildConfig
import com.comp3074.foodquest.R
import com.comp3074.foodquest.data.AddressResult
import com.comp3074.foodquest.data.AndroidAddressLookup
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions

class MapFragment : ScreenFragment() {
    private var googleMap: GoogleMap? = null
    private var lookupController: AddressLookupController? = null
    private var locationStatus: TextView? = null
    private val permission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        updateLocation(showFeedback = true)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        back(body)
        heading(body, "Map and directions")
        val quest = model.quests.value.orEmpty().find { it.id == requireArguments().getLong("questId") }
        if (quest == null) { label(body, "Quest is no longer available."); return }
        label(body, quest.place)
        label(body, quest.address)
        action(body, "Get directions") { ExternalActions.directions(requireContext(), quest.address) }
        if (!BuildConfig.MAPS_CONFIGURED) {
            label(body, "Map unavailable. Directions can still be opened.")
            return
        }
        action(body, "Full-screen map") {
            FullScreenMapFragment.newInstance(quest.place, quest.address).show(childFragmentManager, "fullscreen")
        }
        val container = FrameLayout(requireContext()).apply { id = R.id.map_container }
        body.addView(container, android.widget.LinearLayout.LayoutParams(-1, (320 * resources.displayMetrics.density).toInt()))
        val status = label(body, "Finding address...")
        val retry = action(body, "Retry address lookup") { lookupController?.search(quest.address) }
        retry.visibility = View.GONE
        locationStatus = label(body, "Location access is optional. The quest map works without it.")
        val location = action(body, "Show my location") {
            if (hasLocationPermission()) updateLocation(showFeedback = true)
            else permission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
        location.isEnabled = false
        val owner = viewLifecycleOwner
        val mapFragment = (childFragmentManager.findFragmentByTag("map") as? SupportMapFragment)
            ?: SupportMapFragment.newInstance().also {
                childFragmentManager.beginTransaction().replace(R.id.map_container, it, "map").commitNow()
            }
        mapFragment.getMapAsync { map ->
            if (!isAdded || owner.lifecycle.currentState == Lifecycle.State.DESTROYED) return@getMapAsync
            googleMap = map
            location.isEnabled = true
            updateLocation(showFeedback = false)
            lookupController = AddressLookupController(owner.lifecycleScope, AndroidAddressLookup(requireContext()),
                onLoading = {
                    status.text = "Finding address..."
                    retry.isEnabled = false
                },
                onResult = { result ->
                    retry.isEnabled = true
                    retry.visibility = if (result is AddressResult.Found) View.GONE else View.VISIBLE
                    when (result) {
                        is AddressResult.Found -> {
                            map.clear()
                            val point = LatLng(result.latitude, result.longitude)
                            map.addMarker(MarkerOptions().position(point).title(quest.place))
                            map.moveCamera(CameraUpdateFactory.newLatLngZoom(point, 16f))
                            status.text = quest.address
                        }
                        AddressResult.NoMatch -> status.text = "No matching address was found. Check the quest address, then retry."
                        AddressResult.Unavailable -> status.text = "Address lookup is unavailable. Check your connection, then retry. Directions can still be opened."
                    }
                })
            lookupController?.search(quest.address)
        }
    }

    private fun hasLocationPermission(): Boolean {
        val context = context ?: return false
        return listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    }

    private fun updateLocation(showFeedback: Boolean) {
        val map = googleMap ?: return
        try {
            val granted = hasLocationPermission()
            @Suppress("MissingPermission")
            map.isMyLocationEnabled = granted
            if (showFeedback) locationStatus?.text = if (granted)
                "Location enabled. Use the map's location button to center on your position."
            else "Location access was not granted. The quest map and directions are still available. You can change access in Android Settings."
        } catch (_: SecurityException) {
            locationStatus?.text = "Location access changed. The quest map remains available."
        }
    }

    override fun onDestroyView() {
        lookupController?.close()
        lookupController = null
        googleMap = null
        locationStatus = null
        super.onDestroyView()
    }

    companion object {
        fun newInstance(id: Long) = MapFragment().apply { arguments = bundleOf("questId" to id) }
    }
}
