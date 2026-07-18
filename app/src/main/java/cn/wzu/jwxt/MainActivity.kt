package cn.wzu.jwxt

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import cn.wzu.jwxt.ui.AppNav
import cn.wzu.jwxt.ui.theme.WzuJwxtTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as JwxtApp
        setContent {
            WzuJwxtTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNav(
                        api = app.api,
                        sessionStore = app.sessionStore,
                        webDavConfigStore = app.webDavConfigStore,
                        webDavClient = app.webDavClient,
                    )
                }
            }
        }
    }
}
