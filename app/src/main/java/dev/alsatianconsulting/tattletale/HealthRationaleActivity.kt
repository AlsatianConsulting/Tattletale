package dev.alsatianconsulting.tattletale

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Why Tattletale asks for health data (Health Connect requires this screen). */
class HealthRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Column(Modifier.fillMaxSize().background(Palette.background).statusBarsPadding().padding(24.dp)) {
                Text("Why Tattletale asks for health data", color = Palette.text, fontSize = 22.sp)
                Text("\nTattletale reads the types you allow only to show you, on this phone, what any app with the same access would see: how many records, the latest value, and which apps wrote them. It keeps nothing, has no internet permission, and sends nothing anywhere. Remove access at any time in Health Connect.",
                    color = Palette.secondary, fontSize = 16.sp)
            }
        }
    }
}
