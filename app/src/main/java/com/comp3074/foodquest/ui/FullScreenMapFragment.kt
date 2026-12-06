package com.comp3074.foodquest.ui

import android.app.Dialog
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.comp3074.foodquest.R
import com.comp3074.foodquest.data.AddressResult
import com.comp3074.foodquest.data.AndroidAddressLookup
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions

class FullScreenMapFragment : DialogFragment() {
    private var lookupController: AddressLookupController? = null
    private var mapSession = 0
    private var footerView: View? = null
    private var footerListener: View.OnLayoutChangeListener? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val context = requireContext()
        val root = FrameLayout(context)
        root.addView(FrameLayout(context).apply { id = R.id.full_map_container }, FrameLayout.LayoutParams(-1, -1))
        val close = Button(context).apply { text = "Close map"; setOnClickListener { dismiss() } }
        root.addView(close, FrameLayout.LayoutParams(-2, -2).apply { gravity = Gravity.TOP or Gravity.END })
        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.WHITE)
            val inset = (8 * resources.displayMetrics.density).toInt()
            setPadding(inset, inset, inset, inset)
        }
        val status = TextView(context).apply { id = R.id.full_map_status; text = "Finding address..." }
        footer.addView(status)
        val retry = Button(context).apply {
            text = "Retry address lookup"
            visibility = View.GONE
            setOnClickListener { lookupController?.search(requireArguments().getString("address").orEmpty()) }
        }
        footer.addView(retry)
        root.addView(footer, FrameLayout.LayoutParams(-1, -2).apply { gravity = Gravity.BOTTOM })
        return Dialog(context, android.R.style.Theme_Material_Light_NoActionBar_Fullscreen).apply { setContentView(root) }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        val currentDialog = requireDialog()
        val status = currentDialog.findViewById<TextView>(R.id.full_map_status)
        val footer = status.parent as LinearLayout
        val retry = footer.getChildAt(1) as Button
        val session = ++mapSession
        val address = requireArguments().getString("address").orEmpty()
        val place = requireArguments().getString("place").orEmpty()
        val fragment = (childFragmentManager.findFragmentByTag("fullmap") as? SupportMapFragment)
            ?: SupportMapFragment.newInstance().also {
                childFragmentManager.beginTransaction().replace(R.id.full_map_container, it, "fullmap").commitNow()
            }
        fragment.getMapAsync { map ->
            if (!isAdded || session != mapSession || dialog !== currentDialog) return@getMapAsync
            // Re-measure after the retry action changes the footer height.
            val padding = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                if (session == mapSession) map.setPadding(0, 0, 0, footer.height)
            }
            footer.addOnLayoutChangeListener(padding)
            footerView = footer
            footerListener = padding
            footer.post { if (session == mapSession) map.setPadding(0, 0, 0, footer.height) }
            lookupController = AddressLookupController(lifecycleScope, AndroidAddressLookup(requireContext()),
                onLoading = { status.text = "Finding address..."; retry.isEnabled = false },
                onResult = { result ->
                    retry.isEnabled = true
                    retry.visibility = if (result is AddressResult.Found) View.GONE else View.VISIBLE
                    when (result) {
                        is AddressResult.Found -> {
                            map.clear()
                            val point = LatLng(result.latitude, result.longitude)
                            map.addMarker(MarkerOptions().position(point).title(place))
                            map.moveCamera(CameraUpdateFactory.newLatLngZoom(point, 16f))
                            status.text = address
                        }
                        AddressResult.NoMatch -> status.text = "No matching address was found. Check the quest address, then retry."
                        AddressResult.Unavailable -> status.text = "Address lookup is unavailable. Check your connection, then retry."
                    }
                })
            val arguments = requireArguments()
            if (arguments.containsKey("latitude") && arguments.containsKey("longitude")) {
                val point = LatLng(arguments.getDouble("latitude"), arguments.getDouble("longitude"))
                map.clear()
                map.addMarker(MarkerOptions().position(point).title(place))
                map.moveCamera(CameraUpdateFactory.newLatLngZoom(point, 16f))
                status.text = address + "\nSaved map pin"
                retry.visibility = View.GONE
            } else lookupController?.search(address)
        }
    }

    override fun onStop() {
        ++mapSession
        lookupController?.close()
        lookupController = null
        footerListener?.let { footerView?.removeOnLayoutChangeListener(it) }
        footerListener = null
        footerView = null
        super.onStop()
    }

    companion object {
        fun newInstance(place: String, address: String, latitude: Double? = null, longitude: Double? = null) = FullScreenMapFragment().apply {
            arguments = bundleOf("place" to place, "address" to address)
            if (latitude != null && longitude != null) {
                requireArguments().putDouble("latitude", latitude)
                requireArguments().putDouble("longitude", longitude)
            }
        }
    }
}
