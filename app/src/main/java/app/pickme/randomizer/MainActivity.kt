package app.pickme.randomizer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.pickme.randomizer.ui.PickMeApp
import app.pickme.randomizer.ui.PickMeTheme

class MainActivity : ComponentActivity() {
    private val vm: PickMeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PickMeTheme {
                PickMeApp(vm)
            }
        }
    }
}
