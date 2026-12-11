package app.balise

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.balise.core.ui.Balise
import app.balise.core.ui.BaliseTheme
import app.balise.core.ui.BaliseType

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BaliseTheme {
                Box(Modifier.fillMaxSize().background(Balise.Ground), contentAlignment = Alignment.Center) { Text("BALISE", style = BaliseType.num(40)) }
            }
        }
    }
}
