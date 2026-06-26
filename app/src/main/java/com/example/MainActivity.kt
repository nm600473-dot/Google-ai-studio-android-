package com.example

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import com.example.ui.theme.MyApplicationTheme
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

class MainActivity : ComponentActivity() {

  companion object {
    private const val REQUEST_CODE_PERMISSIONS = 1001
    private const val REQUEST_CODE_FILE_PICKER = 1002
  }

  private var pendingPermissionCallback: GeckoSession.PermissionDelegate.Callback? = null
  private var pendingFilePrompt: GeckoSession.PromptDelegate.FilePrompt? = null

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
          AppWebView(this)
        }
      }
    }
  }

  fun requestAndroidPermissions(permissions: Array<out String>?, callback: GeckoSession.PermissionDelegate.Callback) {
    if (permissions == null) {
      callback.reject()
      return
    }
    pendingPermissionCallback = callback
    val permsArray = permissions.map { it }.toTypedArray()
    ActivityCompat.requestPermissions(this, permsArray, REQUEST_CODE_PERMISSIONS)
  }

  fun requestFilePrompt(prompt: GeckoSession.PromptDelegate.FilePrompt) {
    pendingFilePrompt = prompt
    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
      type = "*/*"
      addCategory(Intent.CATEGORY_OPENABLE)
      putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
    }
    startActivityForResult(Intent.createChooser(intent, "Select File"), REQUEST_CODE_FILE_PICKER)
  }

  override fun onRequestPermissionsResult(
    requestCode: Int,
    permissions: Array<String>,
    grantResults: IntArray
  ) {
    super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    if (requestCode == REQUEST_CODE_PERMISSIONS) {
      val callback = pendingPermissionCallback ?: return
      pendingPermissionCallback = null
      
      val granted = grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
      if (granted) {
        callback.grant()
      } else {
        callback.reject()
      }
    }
  }

  override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
    super.onActivityResult(requestCode, resultCode, data)
    if (requestCode == REQUEST_CODE_FILE_PICKER) {
      val prompt = pendingFilePrompt ?: return
      pendingFilePrompt = null

      if (resultCode == RESULT_OK && data != null) {
        val clipData = data.clipData
        val uri = data.data

        if (clipData != null) {
          val uris = Array(clipData.itemCount) { i -> clipData.getItemAt(i).uri }
          prompt.confirm(this, uris)
        } else if (uri != null) {
          prompt.confirm(this, uri)
        } else {
          prompt.dismiss()
        }
      } else {
        prompt.dismiss()
      }
    }
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AppWebView(activity: MainActivity) {
  val context = LocalContext.current

  val runtime = remember { GeckoRuntime.create(context) }
  val session = remember {
    GeckoSession().apply {
      // Basic runtime configurations
      settings.useTrackingProtection = true
      settings.allowJavascript = true

      // Setup delegates for comprehensive support
      navigationDelegate = object : GeckoSession.NavigationDelegate {
        override fun onLoadRequest(
          session: GeckoSession,
          request: GeckoSession.NavigationDelegate.LoadRequest
        ): GeckoResult<AllowOrDeny>? {
          val uri = request.uri
          // SPA History Routing Fallback
          if (uri.startsWith("resource://android/assets/public/") && !uri.substringAfterLast("/").contains(".")) {
            session.loadUri("resource://android/assets/public/index.html")
            return GeckoResult.fromValue(AllowOrDeny.DENY)
          }
          return GeckoResult.fromValue(AllowOrDeny.ALLOW)
        }
      }

      permissionDelegate = object : GeckoSession.PermissionDelegate {
        override fun onAndroidPermissionsRequest(
          session: GeckoSession,
          permissions: Array<out String>?,
          callback: GeckoSession.PermissionDelegate.Callback
        ) {
          activity.requestAndroidPermissions(permissions, callback)
        }

        override fun onContentPermissionRequest(
          session: GeckoSession,
          permission: GeckoSession.PermissionDelegate.ContentPermission
        ): GeckoResult<Int>? {
          return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW)
        }
      }

      promptDelegate = object : GeckoSession.PromptDelegate {
        override fun onFilePrompt(
          session: GeckoSession,
          prompt: GeckoSession.PromptDelegate.FilePrompt
        ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
          activity.requestFilePrompt(prompt)
          return GeckoResult()
        }
      }
    }
  }

  AndroidView(
    modifier = Modifier.fillMaxSize(),
    factory = { ctx ->
      GeckoView(ctx).apply {
        setSession(session)
        session.open(runtime)
        session.loadUri("resource://android/assets/public/index.html")
      }
    },
    update = { _ -> }
  )
}
