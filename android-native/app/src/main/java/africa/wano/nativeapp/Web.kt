package africa.wano.nativeapp

import android.annotation.SuppressLint
import android.app.Activity
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Lets the web screens use the phone's own Google sign-in, exactly where the old app used its Capacitor plugin. */
class Bridge(private val act: Activity, private val web: () -> WebView?, private val scope: CoroutineScope) {
    @JavascriptInterface fun signIn() {
        scope.launch(Dispatchers.Main) {
            val (tok, err) = Auth.googleToken(act)
            val w = web() ?: return@launch
            if (tok != null) w.evaluateJavascript("window.__wnRes&&window.__wnRes({authentication:{idToken:" + org.json.JSONObject.quote(tok) + "}})", null)
            else w.evaluateJavascript("window.__wnRej&&window.__wnRej(new Error(" + org.json.JSONObject.quote(err ?: "cancelled") + "))", null)
        }
    }
}

private const val SHIM = "window.Capacitor=window.Capacitor||{};window.Capacitor.isNativePlatform=function(){return true};window.Capacitor.Plugins=window.Capacitor.Plugins||{};" +
    "window.Capacitor.Plugins.GoogleAuth={initialize:function(){return Promise.resolve()},signIn:function(){return new Promise(function(a,b){window.__wnRes=a;window.__wnRej=b;WanoNative.signIn()})},signOut:function(){return Promise.resolve()}};"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebScreen(url: String, title: String, bar: Boolean = true, onClose: () -> Unit) {
    val c = LocalWano.current
    val act = LocalContext.current as Activity
    val scope = rememberCoroutineScope()
    val web = remember { arrayOfNulls<WebView>(1) }
    BackHandler { val w = web[0]; if (w != null && w.canGoBack()) w.goBack() else onClose() }
    Column(Modifier.fillMaxSize().background(Color(0xFF0B1F18)).statusBarsPadding().navigationBarsPadding()) {
        if (bar) Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) { Glyph("back", c.text) }
            Text(title, style = t(17, 700, c.text), maxLines = 1)
        }
        AndroidView(modifier = Modifier.weight(1f).fillMaxWidth(), factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true; settings.domStorageEnabled = true; settings.mediaPlaybackRequiresUserGesture = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT; settings.setGeolocationEnabled(true)
                setBackgroundColor(android.graphics.Color.parseColor("#0B1F18"))
                webViewClient = WebViewClient()
                webChromeClient = object : WebChromeClient() { override fun onGeolocationPermissionsShowPrompt(o: String?, cb: GeolocationPermissions.Callback?) { cb?.invoke(o, true, false) } }
                addJavascriptInterface(Bridge(act, { web[0] }, scope), "WanoNative")
                web[0] = this
                var js = SHIM
                val sess = Auth.session
                if (sess != null) js += "try{localStorage.setItem('wano.session'," + org.json.JSONObject.quote(sess.toString()) + ")}catch(e){}"
                if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) WebViewCompat.addDocumentStartJavaScript(this, js, setOf(Cfg.SITE))
                else webViewClient = object : WebViewClient() { override fun onPageStarted(v: WebView?, u: String?, f: android.graphics.Bitmap?) { v?.evaluateJavascript(js, null) } }
                loadUrl(url)
            }
        })
    }
}
