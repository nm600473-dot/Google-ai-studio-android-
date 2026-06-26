package com.example

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MyApplicationTheme {
        Surface(
          modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
          color = MaterialTheme.colorScheme.background
        ) {
          AppWebView()
        }
      }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AppWebView() {
  AndroidView(
    modifier = Modifier.fillMaxSize(),
    factory = { context ->
      WebView(context).apply {
        // Configure WebView for rich HTML5 Single Page Applications
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        settings.databaseEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false

        webViewClient = object : WebViewClient() {
          override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?
          ): WebResourceResponse? {
            val url = request?.url ?: return null
            val host = url.host

            // Handle localhost assets (both HTTP and HTTPS)
            if (host == "localhost") {
              var path = url.path ?: ""
              if (path == "/" || path.isEmpty()) {
                path = "/index.html"
              }

              val assetPath = "public" + path
              try {
                val inputStream = context.assets.open(assetPath)
                val mimeType = when {
                  path.endsWith(".html") -> "text/html"
                  path.endsWith(".js") -> "application/javascript"
                  path.endsWith(".css") -> "text/css"
                  path.endsWith(".svg") -> "image/svg+xml"
                  path.endsWith(".json") -> "application/json"
                  path.endsWith(".png") -> "image/png"
                  path.endsWith(".jpg") || path.endsWith(".jpeg") -> "image/jpeg"
                  path.endsWith(".woff") -> "font/woff"
                  path.endsWith(".woff2") -> "font/woff2"
                  path.endsWith(".ttf") -> "font/ttf"
                  else -> "text/plain"
                }
                return WebResourceResponse(mimeType, "UTF-8", inputStream)
              } catch (e: Exception) {
                // SPA History API Fallback: If a client-side route is reloaded,
                // serve the main index.html file to let the router handle it
                if (!path.contains(".")) {
                  try {
                    val inputStream = context.assets.open("public/index.html")
                    return WebResourceResponse("text/html", "UTF-8", inputStream)
                  } catch (e2: Exception) {
                    e2.printStackTrace()
                  }
                }
              }
            }
            return super.shouldInterceptRequest(view, request)
          }
        }

        // Load the local Single Page App from our mock localhost origin
        loadUrl("http://localhost/")
      }
    }
  )
}
