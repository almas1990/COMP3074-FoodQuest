package com.comp3074.foodquest.ui

import android.os.Bundle
import android.view.View
import com.comp3074.foodquest.BuildConfig

class AboutFragment : ScreenFragment() {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        heading(body, "About Food Quest")
        label(body, "Version ${BuildConfig.VERSION_NAME}")
        label(body, "Discover local food through challenges, ratings, and shared recommendations.")
        heading(body, "COMP3074 - Team P23")
        label(body, "Almas Sultana - 101568934\nArcadio Vega - 101569135\nJuela Topi - 101087887")
        label(body, "Instructor: Przemyslaw Pawluk")
    }
}
