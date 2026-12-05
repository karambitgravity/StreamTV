package com.family.streamtv

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

class MainActivity : Activity() {

    // ------------------------------------------------------------------
    // THE YOUTUBE STREAM LINK. Examples of supported links:
    //   https://www.youtube.com/watch?v=XXXXXXXXXXX
    //   https://www.youtube.com/live/XXXXXXXXXXX
    //   https://youtu.be/XXXXXXXXXXX
    //   https://www.youtube.com/channel/UCxxxx  (plays the channel's current live stream)
    // ------------------------------------------------------------------
    private val streamLink = "https://www.youtube.com/live/KMWcefrAKLg"

    private lateinit var webView: WebView
    private val handler = Handler(Looper.getMainLooper())
    private var handedOff = false

    private val channelId: String? by lazy {
        Regex("""youtube\.com/channel/(UC[\w-]{22})""").find(streamLink)?.groupValues?.get(1)
    }

    private val videoId: String by lazy {
        listOf(
            Regex("""[?&]v=([\w-]{11})"""),
            Regex("""youtu\.be/([\w-]{11})"""),
            Regex("""youtube\.com/(?:live|embed|shorts)/([\w-]{11})""")
        ).firstNotNullOfOrNull { it.find(streamLink)?.groupValues?.get(1) }
            ?: streamLink.takeIf { it.matches(Regex("""[\w-]{11}""")) }
            ?: ""
    }

    // Called from the web page if YouTube refuses to play the stream inside the app.
    inner class Bridge {
        @JavascriptInterface
        fun fallback() {
            runOnUiThread { openInYouTubeApp() }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        webView = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            isFocusable = false
            isFocusableInTouchMode = false
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            addJavascriptInterface(Bridge(), "Android")
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                // If the internet drops or loading fails, retry every 10 seconds.
                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        handler.postDelayed({ loadPlayer() }, 10_000)
                    }
                }
            }
        }
        setContentView(webView)
        loadPlayer()
    }

    private fun loadPlayer() {
        val origin = "https://example.com"
        val params = "autoplay=1&controls=0&rel=0&modestbranding=1&playsinline=1" +
            "&iv_load_policy=3&fs=0&disablekb=1&enablejsapi=1&origin=$origin"
        val src = if (channelId != null) {
            "https://www.youtube.com/embed/live_stream?channel=$channelId&$params"
        } else {
            "https://www.youtube.com/embed/$videoId?$params"
        }

        val html = """
            <!DOCTYPE html>
            <html>
              <head>
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <style>
                  html, body { margin: 0; height: 100%; background: #000; overflow: hidden; }
                  iframe { position: fixed; top: 0; left: 0; width: 100%; height: 100%; border: 0; }
                </style>
              </head>
              <body>
                <iframe id="ytplayer" src="$src"
                  allow="autoplay; encrypted-media; fullscreen; picture-in-picture"
                  allowfullscreen></iframe>
                <script>
                  var started = false, failed = false;
                  function fail() {
                    if (!failed) { failed = true; Android.fallback(); }
                  }
                  var tag = document.createElement('script');
                  tag.src = 'https://www.youtube.com/iframe_api';
                  document.head.appendChild(tag);
                  function onYouTubeIframeAPIReady() {
                    new YT.Player('ytplayer', { events: {
                      onReady: function (e) { e.target.playVideo(); },
                      onStateChange: function (e) { if (e.data === 1) { started = true; } },
                      onError: function () { fail(); }
                    }});
                  }
                  // If nothing is playing after 30 seconds, use the YouTube app instead.
                  setTimeout(function () { if (!started) { fail(); } }, 30000);
                </script>
              </body>
            </html>
        """.trimIndent()
        webView.loadDataWithBaseURL(origin, html, "text/html", "utf-8", null)
    }

    private fun openInYouTubeApp() {
        if (handedOff) return
        handedOff = true
        val url = if (channelId != null) {
            "https://www.youtube.com/channel/$channelId/live"
        } else {
            "https://www.youtube.com/watch?v=$videoId"
        }
        val uri = Uri.parse(url)
        for (pkg in listOf("com.google.android.youtube.tv", "com.google.android.youtube", null)) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (pkg != null) intent.setPackage(pkg)
                startActivity(intent)
                return
            } catch (e: ActivityNotFoundException) {
                // try the next option
            }
        }
        handedOff = false
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
    }

    override fun onResume() {
        super.onResume()
        // Coming back from the YouTube app (Back button): close this app instead of looping.
        if (handedOff) {
            finish()
            return
        }
        webView.onResume()
    }

    override fun onPause() {
        // Stops the stream (and its sound) when the app is left.
        webView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        webView.destroy()
        super.onDestroy()
    }
}
