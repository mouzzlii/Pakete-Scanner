package at.trakuna.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import at.trakuna.app.data.ParcelStore
import at.trakuna.app.ui.TrakunaApp
import at.trakuna.app.ui.TrakunaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = ParcelStore(applicationContext)
        setContent {
            TrakunaTheme {
                TrakunaApp(store = store)
            }
        }
    }
}
