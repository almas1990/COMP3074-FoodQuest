package com.comp3074.foodquest.ui

import android.Manifest
import android.app.AlertDialog
import android.text.InputType
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Button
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
import java.util.Locale

class MapFragment : ScreenFragment() {
    private var googleMap: GoogleMap? = null
    private var lookupController: AddressLookupController? = null
    private var locationStatus: TextView? = null
    private var locationDialog: AlertDialog? = null
    private var locationSave: Button? = null
    private val permission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        updateLocation(showFeedback = true)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        back(body)
        heading(body, "Map and directions")
        val information = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        body.addView(information)
        val loading = label(information, "Loading quest...")
        // A restored child SupportMapFragment needs its container before Room
        // finishes loading the quest in a recreated activity.
        val container = FrameLayout(requireContext()).apply {
            id = R.id.map_container
            visibility = View.GONE
        }
        body.addView(container, LinearLayout.LayoutParams(-1, (320 * resources.displayMetrics.density).toInt()))
        val controls = LinearLayout(requireContext()).apply { orientation = LinearLayout.VERTICAL }
        body.addView(controls)
        var rendered = false
        model.busy.observe(viewLifecycleOwner) { busy ->
            locationSave?.isEnabled = !busy
            if (busy || rendered) return@observe
            rendered = true
            loading.visibility = View.GONE
            showQuestMap(information, container, controls)
        }
    }

    private fun showQuestMap(information: LinearLayout, container: FrameLayout, controls: LinearLayout) {
        val quest = model.quests.value.orEmpty().find { it.id == requireArguments().getLong("questId") }
        if (quest == null) { label(information, "Quest is no longer available."); return }
        label(information, quest.place)
        label(information, quest.address)
        action(information, "Get directions") {
            val target = model.quests.value.orEmpty().find { it.id == quest.id } ?: quest
            ExternalActions.directions(requireContext(), target.address, target.latitude, target.longitude)
        }
        if (!BuildConfig.MAPS_CONFIGURED) {
            label(information, "Map unavailable. Directions can still be opened.")
            return
        }
        action(information, "Full-screen map") {
            val latest = model.quests.value.orEmpty().find { it.id == quest.id } ?: return@action
            FullScreenMapFragment.newInstance(latest.place, latest.address, latest.latitude, latest.longitude)
                .show(childFragmentManager, "fullscreen")
        }
        val choose = action(information, "Set quest location") { }
        choose.isEnabled = false
        container.visibility = View.VISIBLE
        val status = label(controls, "Finding address...")
        val retry = action(controls, "Retry address lookup") { lookupController?.search(quest.address) }
        retry.visibility = View.GONE
        locationStatus = label(controls, "Location access is optional. The quest map works without it.")
        val location = action(controls, "Show my location") {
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
            map.uiSettings.isZoomControlsEnabled = true
            fun showPoint(point: LatLng) {
                map.clear()
                map.addMarker(MarkerOptions().position(point).title(quest.place))
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(point, 16f))
            }
            fun selectPoint(point: LatLng) {
                val form = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.VERTICAL
                    val padding = (16 * resources.displayMetrics.density).toInt()
                    setPadding(padding, padding, padding, padding)
                }
                label(form, "Confirm the coordinates of this quest. You can also zoom and long-press the map to choose a point.")
                val numberType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
                val latitude = field(form, "Latitude (-90 to 90)", String.format(Locale.US, "%.6f", point.latitude), R.id.location_latitude, numberType)
                val longitude = field(form, "Longitude (-180 to 180)", String.format(Locale.US, "%.6f", point.longitude), R.id.location_longitude, numberType)
                val dialog = AlertDialog.Builder(requireContext()).setTitle("Quest location").setView(form)
                    .setNegativeButton("Cancel", null).setPositiveButton("Save location", null).create()
                locationDialog?.dismiss()
                locationDialog = dialog
                dialog.setOnShowListener {
                    val save = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    locationSave = save
                    save.isEnabled = model.busy.value != true
                    save.setOnClickListener {
                        val lat = latitude.text.toString().trim().toDoubleOrNull()
                        val lng = longitude.text.toString().trim().toDoubleOrNull()
                        latitude.error = if (lat == null || !lat.isFinite() || lat !in -90.0..90.0) "Enter -90 to 90" else null
                        longitude.error = if (lng == null || !lng.isFinite() || lng !in -180.0..180.0) "Enter -180 to 180" else null
                        if (latitude.error == null && longitude.error == null) {
                            model.saveLocation(quest.id, lat!!, lng!!) {
                                if (owner.lifecycle.currentState != Lifecycle.State.DESTROYED) {
                                    lookupController?.close()
                                    showPoint(LatLng(lat, lng))
                                    status.text = quest.address + "\nSaved map pin"
                                    retry.visibility = View.GONE
                                    dialog.dismiss()
                                }
                            }
                        }
                    }
                }
                dialog.setOnDismissListener { if (locationDialog === dialog) { locationDialog = null; locationSave = null } }
                dialog.show()
            }
            choose.isEnabled = true
            choose.setOnClickListener { selectPoint(map.cameraPosition.target) }
            map.setOnMapLongClickListener { selectPoint(it) }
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
                            val point = LatLng(result.latitude, result.longitude)
                            showPoint(point)
                            status.text = quest.address
                            model.saveLocation(quest.id, result.latitude, result.longitude) { }
                        }
                        AddressResult.NoMatch -> status.text = "No matching address was found. Check the address, retry, or use Set quest location."
                        AddressResult.Unavailable -> status.text = "Address lookup is unavailable. Retry or use Set quest location. Directions can still be opened."
                    }
                })
            if (quest.latitude != null && quest.longitude != null) {
                showPoint(LatLng(quest.latitude, quest.longitude))
                status.text = quest.address + "\nSaved map pin"
            } else lookupController?.search(quest.address)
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
        locationDialog?.dismiss()
        locationDialog = null
        locationSave = null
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
