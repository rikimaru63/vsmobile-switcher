package jp.local.vsmobileswitcher

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import jp.local.vsmobileswitcher.data.ProfileRepository
import jp.local.vsmobileswitcher.data.SecureCredentialStore
import jp.local.vsmobileswitcher.ui.AppController
import jp.local.vsmobileswitcher.ui.MainScreen
import jp.local.vsmobileswitcher.ui.VSMobileSwitcherTheme
import jp.local.vsmobileswitcher.webview.MultiProfileWebViewController

class MainActivity : ComponentActivity() {
    private lateinit var webViewController: MultiProfileWebViewController
    private lateinit var appController: AppController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = ProfileRepository(applicationContext)
        val credentialStore = SecureCredentialStore(applicationContext)
        webViewController = MultiProfileWebViewController()
        appController = AppController(repository, credentialStore, webViewController)

        setContent {
            VSMobileSwitcherTheme {
                MainScreen(controller = appController)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        webViewController.flushActiveCookies()
    }

    override fun onDestroy() {
        webViewController.destroyActiveWebView()
        super.onDestroy()
    }
}
