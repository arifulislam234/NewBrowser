package com.newbrowser.app

import android.Manifest
import android.app.Activity
import android.app.DownloadManager
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import com.wireguard.android.backend.Tunnel
import java.util.concurrent.Executors
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import android.text.InputType
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder

class MainActivity : Activity() {
    private data class BrowserTab(val webView: WebView, val privateMode: Boolean, var title: String = "New tab")

    private lateinit var root: LinearLayout
    private lateinit var address: EditText
    private lateinit var home: LinearLayout
    private lateinit var webContainer: FrameLayout
    private lateinit var tabCount: TextView
    private val tabs = mutableListOf<BrowserTab>()
    private var activeIndex = -1
    private var showingHome = true
    private var currentSearchEngine = "Google"
    private val prefs by lazy { getSharedPreferences("new_browser", Context.MODE_PRIVATE) }
    private val navy = Color.rgb(15, 27, 52)
    private val teal = Color.rgb(22, 184, 166)
    private val pale = Color.rgb(229, 248, 245)
    private val permissionRequestCode = 71
    private val vpnPermissionRequestCode = 72
    private val configPickerRequestCode = 73

    private val vpnExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var wireGuardManager: WireGuardManager? = null
    private var vpnBusy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        currentSearchEngine = prefs.getString("search_engine", "Google") ?: "Google"
        window.statusBarColor = navy
        window.navigationBarColor = navy
        buildShell()
        showHome()
    }

    private fun buildShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(245, 247, 251))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 10, 12, 10)
            setBackgroundColor(navy)
        }
        val brand = TextView(this).apply {
            text = "N"; textSize = 22f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = circle(teal); layoutParams = LinearLayout.LayoutParams(42, 42)
        }
        val name = TextView(this).apply {
            text = "  New Browser"; textSize = 19f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        }
        val tabsButton = TextView(this).apply {
            text = "▢"; textSize = 22f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(12, 0, 12, 0)
            setOnClickListener { showTabsDialog() }
        }
        tabCount = TextView(this).apply {
            text = "0"; textSize = 12f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = circle(Color.rgb(48, 66, 96)); layoutParams = LinearLayout.LayoutParams(26, 26)
            setOnClickListener { showTabsDialog() }
        }
        val menu = TextView(this).apply {
            text = "⋮"; textSize = 28f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(12, 0, 4, 0); setOnClickListener { showMenu() }
        }
        top.addView(brand)
        top.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(tabsButton)
        top.addView(tabCount)
        top.addView(menu)

        address = EditText(this).apply {
            hint = "Search or enter website address"; textSize = 15f; setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            imeOptions = EditorInfo.IME_ACTION_GO; setPadding(16, 0, 16, 0)
            background = rounded(Color.WHITE, 28)
            setTextColor(Color.rgb(25, 35, 55)); setHintTextColor(Color.GRAY)
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_DONE) {
                    loadAddress(text.toString()); true
                } else false
            }
        }
        val searchWrap = LinearLayout(this).apply {
            setPadding(16, 12, 16, 10); setBackgroundColor(navy)
            addView(address, LinearLayout.LayoutParams(-1, 52))
        }
        webContainer = FrameLayout(this).apply { visibility = View.GONE }
        home = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(20, 24, 20, 20)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        root.addView(top)
        root.addView(searchWrap)
        root.addView(home, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(webContainer, LinearLayout.LayoutParams(-1, 0, 1f))

        val bottom = LinearLayout(this).apply {
            gravity = Gravity.CENTER; setPadding(8, 8, 8, 8); setBackgroundColor(Color.WHITE)
        }
        bottom.addView(navButton("⌂", "Home") { showHome() }, LinearLayout.LayoutParams(0, 52, 1f))
        bottom.addView(navButton("‹", "Back") { goBack() }, LinearLayout.LayoutParams(0, 52, 1f))
        bottom.addView(navButton("↻", "Reload") { if (!showingHome) activeWebView()?.reload() }, LinearLayout.LayoutParams(0, 52, 1f))
        bottom.addView(navButton("＋", "New tab") { addTab(false) }, LinearLayout.LayoutParams(0, 52, 1f))
        root.addView(bottom)
        setContentView(root)
    }

    private fun showHome() {
        showingHome = true
        webContainer.visibility = View.GONE
        home.visibility = View.VISIBLE
        address.setText("")
        home.removeAllViews()
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(20, 22, 20, 22)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(navy, Color.rgb(30, 75, 105), Color.rgb(18, 137, 132))).apply { cornerRadius = 24f }
            elevation = 3f
        }
        val eyebrow = TextView(this).apply {
            text = "YOUR EVERYDAY BROWSER"; textSize = 10f; letterSpacing = 0.16f
            typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.rgb(180, 239, 230))
        }
        val hello = TextView(this).apply {
            text = "Explore the web"; textSize = 27f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); setPadding(0, 7, 0, 4)
        }
        val sub = TextView(this).apply {
            text = "VPN & IP Tunnel  ·  Browse Freely. Connect Securely."; textSize = 13f
            setTextColor(Color.rgb(226, 239, 245))
        }
        val free = TextView(this).apply {
            text = "FREE  ·  NO PREMIUM PLAN"; textSize = 10f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE); setPadding(0, 16, 0, 0)
        }
        hero.addView(eyebrow); hero.addView(hello); hero.addView(sub); hero.addView(free)
        home.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 22 })
        val section = TextView(this).apply {
            text = "QUICK ACCESS"; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(105, 116, 137)); letterSpacing = 0.12f; setPadding(2, 8, 0, 12)
        }
        home.addView(section)
        val sites = listOf(
            Triple("f", "Facebook", "https://www.facebook.com"),
            Triple("◎", "Instagram", "https://www.instagram.com"),
            Triple("▶", "YouTube", "https://m.youtube.com"),
            Triple("G", "Google", "https://www.google.com"),
            Triple("W", "Wikipedia", "https://www.wikipedia.org"),
            Triple("✉", "Gmail", "https://mail.google.com")
        )
        val grid = GridLayout(this).apply { columnCount = 3; rowCount = 2 }
        sites.forEach { (symbol, label, url) ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                setPadding(6, 12, 6, 12); background = rounded(Color.WHITE, 18); elevation = 2f
                setOnClickListener { loadAddress(url) }
            }
            val icon = TextView(this).apply {
                text = symbol; textSize = 25f; typeface = Typeface.DEFAULT_BOLD
                setTextColor(teal); gravity = Gravity.CENTER; background = circle(pale)
                layoutParams = LinearLayout.LayoutParams(54, 54)
            }
            val txt = TextView(this).apply {
                text = label; textSize = 12f; setTextColor(navy); setPadding(0, 8, 0, 0)
            }
            tile.addView(icon); tile.addView(txt)
            val lp = GridLayout.LayoutParams().apply {
                width = 0; height = 112; columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(5, 5, 5, 5)
            }
            grid.addView(tile, lp)
        }
        home.addView(grid)
        val note = TextView(this).apply {
            text = "Your web, one tap away"; textSize = 12f
            setTextColor(Color.rgb(130, 140, 158)); gravity = Gravity.CENTER; setPadding(0, 28, 0, 0)
        }
        home.addView(note)
        tabCount.text = tabs.size.toString()
    }

    private fun addTab(privateMode: Boolean) {
        val web = createWebView(privateMode)
        tabs.add(BrowserTab(web, privateMode))
        activeIndex = tabs.lastIndex
        webContainer.addView(web, FrameLayout.LayoutParams(-1, -1))
        showActiveTab()
        showHome()
        tabCount.text = tabs.size.toString()
        if (privateMode) Toast.makeText(this, "Private tab: this app will not save its browsing history", Toast.LENGTH_LONG).show()
    }

    private fun createWebView(privateMode: Boolean): WebView {
        return WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = !privateMode
            settings.loadsImagesAutomatically = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                settings.safeBrowsingEnabled = true
            }
            settings.setSupportMultipleWindows(false)
            if (privateMode) settings.cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    if (view == activeWebView()) {
                        showingHome = false
                        address.setText(url ?: "")
                    }
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    if (view == activeWebView()) address.setText(url ?: "")
                    if (!privateMode && !url.isNullOrBlank()) saveHistory(url, view?.title ?: url)
                }
                override fun onReceivedSslError(
                    view: WebView?,
                    handler: android.webkit.SslErrorHandler?,
                    error: android.net.http.SslError?
                ) {
                    handler?.cancel()
                    if (view == activeWebView()) {
                        Toast.makeText(
                            this@MainActivity,
                            "Secure connection failed. Connection blocked.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): android.webkit.WebResourceResponse? {
                    val url = request?.url?.toString() ?: return null
                    if (prefs.getBoolean("block_ads_trackers", true) && TrackerBlocker.isBlocked(url)) {
                        return android.webkit.WebResourceResponse(
                            "text/plain",
                            "utf-8",
                            java.io.ByteArrayInputStream(ByteArray(0))
                        )
                    }
                    return null
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val target = request?.url ?: return false
                    if (target.scheme.equals("http", ignoreCase = true)) {
                        val secureUrl = target.buildUpon().scheme("https").build()
                        view?.loadUrl(secureUrl.toString())
                        return true
                    }
                    return false
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onReceivedTitle(view: WebView?, title: String?) {
                    val tab = tabs.firstOrNull { it.webView == view }
                    if (tab != null && !title.isNullOrBlank()) tab.title = title
                }
            }
            setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                startDownload(url, userAgent, contentDisposition, mimeType)
            })
        }
    }

    private fun showActiveTab() {
        webContainer.removeAllViews()
        val web = activeWebView()
        if (web != null) {
            (web.parent as? android.view.ViewGroup)?.removeView(web)
            webContainer.addView(web, FrameLayout.LayoutParams(-1, -1))
            if (!web.url.isNullOrBlank()) address.setText(web.url)
        }
        tabCount.text = tabs.size.toString()
    }

    private fun activeWebView(): WebView? = tabs.getOrNull(activeIndex)?.webView

    private fun loadAddress(raw: String) {
        val query = raw.trim()
        if (query.isEmpty()) return
        val url = when {
            query.contains(" ") -> searchUrl(query)
            query.startsWith("http://", ignoreCase = true) ->
                "https://" + query.substring(7)
            !query.contains("://") && query.contains(".") -> "https://$query"
            !query.contains("://") -> searchUrl(query)
            else -> query
        }
        if (activeWebView() == null) addTab(false)
        showingHome = false
        home.visibility = View.GONE
        webContainer.visibility = View.VISIBLE
        activeWebView()?.loadUrl(url)
        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(address.windowToken, 0)
    }

    private fun searchUrl(query: String): String {
        val encoded = Uri.encode(query)
        return when (currentSearchEngine) {
            "Bing" -> "https://www.bing.com/search?q=$encoded"
            "DuckDuckGo" -> "https://duckduckgo.com/?q=$encoded"
            "Yahoo" -> "https://search.yahoo.com/search?p=$encoded"
            "Ecosia" -> "https://www.ecosia.org/search?q=$encoded"
            else -> "https://www.google.com/search?q=$encoded"
        }
    }

    private fun showTabsDialog() {
        if (tabs.isEmpty()) {
            val options = arrayOf("New tab", "New private tab")
            android.app.AlertDialog.Builder(this).setTitle("Tabs").setItems(options) { _, which -> addTab(which == 1) }.show()
            return
        }
        val labels = tabs.mapIndexed { index, tab ->
            val marker = if (index == activeIndex) "✓ " else ""
            marker + (if (tab.privateMode) "Private · " else "") + tab.title.take(34)
        }.toTypedArray()
        android.app.AlertDialog.Builder(this).setTitle("Open tabs (${tabs.size})")
            .setItems(labels) { _, which -> activeIndex = which; showActiveTab(); home.visibility = View.GONE; webContainer.visibility = View.VISIBLE; showingHome = false }
            .setPositiveButton("New tab") { _, _ -> addTab(false) }
            .setNeutralButton("Private tab") { _, _ -> addTab(true) }
            .setNegativeButton("Close current") { _, _ -> closeCurrentTab() }.show()
    }

    private fun closeCurrentTab() {
        if (activeIndex !in tabs.indices) { showHome(); return }
        val removed = tabs.removeAt(activeIndex)
        removed.webView.stopLoading(); removed.webView.destroy()
        activeIndex = if (tabs.isEmpty()) -1 else (activeIndex - 1).coerceAtLeast(0)
        if (tabs.isEmpty()) { webContainer.removeAllViews(); showHome() }
        else { showActiveTab(); home.visibility = View.GONE; webContainer.visibility = View.VISIBLE; showingHome = false }
        tabCount.text = tabs.size.toString()
    }

    private fun showMenu() {
        val items = arrayOf("VPN & IP Tunnel", "New tab", "New private tab", "Bookmarks", "Add bookmark", "History", "Downloads", "Search engine", "Account & Sync", "Settings")
        android.app.AlertDialog.Builder(this).setTitle("New Browser").setItems(items) { _, which ->
            when (which) {
                0 -> showVpnCenter()
                1 -> addTab(false)
                2 -> addTab(true)
                3 -> showSavedItems("Bookmarks", "bookmarks")
                4 -> addBookmark()
                5 -> showSavedItems("History", "history")
                6 -> openDownloads()
                7 -> chooseSearchEngine()
                8 -> showAccount()
                9 -> showSettings()
            }
        }.show()
    }

    private fun addBookmark() {
        val web = activeWebView()
        if (web == null || web.url.isNullOrBlank()) {
            Toast.makeText(this, "Open a website before bookmarking", Toast.LENGTH_SHORT).show(); return
        }
        val url = web.url!!
        val arr = readArray("bookmarks")
        val item = JSONObject().put("url", url).put("title", web.title ?: url)
        val filtered = JSONArray()
        for (i in 0 until arr.length()) if (arr.optJSONObject(i)?.optString("url") != url) filtered.put(arr.getJSONObject(i))
        filtered.put(item)
        prefs.edit().putString("bookmarks", filtered.toString()).apply()
        Toast.makeText(this, "Bookmark saved", Toast.LENGTH_SHORT).show()
    }

    private fun saveHistory(url: String, title: String) {
        val arr = readArray("history")
        val updated = JSONArray()
        updated.put(JSONObject().put("url", url).put("title", title).put("time", System.currentTimeMillis()))
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            if (item.optString("url") != url && updated.length() < 100) updated.put(item)
        }
        prefs.edit().putString("history", updated.toString()).apply()
    }

    private fun readArray(key: String): JSONArray = try { JSONArray(prefs.getString(key, "[]")) } catch (_: Exception) { JSONArray() }

    private fun showSavedItems(title: String, key: String) {
        val arr = readArray(key)
        if (arr.length() == 0) {
            Toast.makeText(this, "No ${title.lowercase()} saved yet", Toast.LENGTH_SHORT).show(); return
        }
        val items = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        val labels = items.map { it.optString("title", it.optString("url")) }.toTypedArray()
        android.app.AlertDialog.Builder(this).setTitle(title).setItems(labels) { _, which ->
            loadAddress(items[which].optString("url"))
        }.setNegativeButton("Close", null).show()
    }

    private fun chooseSearchEngine() {
        val engines = arrayOf("Google", "Bing", "DuckDuckGo", "Yahoo", "Ecosia")
        android.app.AlertDialog.Builder(this).setTitle("Default search engine")
            .setSingleChoiceItems(engines, engines.indexOf(currentSearchEngine)) { dialog, which ->
                currentSearchEngine = engines[which]
                prefs.edit().putString("search_engine", currentSearchEngine).apply()
                dialog.dismiss(); Toast.makeText(this, "$currentSearchEngine selected", Toast.LENGTH_SHORT).show()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun showAccount() {
        val signedIn = prefs.getBoolean("account_signed_in", false)
        val syncEnabled = prefs.getBoolean("cloud_sync_enabled", false)
        val status = if (signedIn) "Signed in" else "Guest mode (recommended for now)"
        val sync = if (syncEnabled) "On" else "Off"
        val message = "Account status: $status\nCloud sync: $sync\n\nYou can use New Browser without creating an account. Bookmarks, history and settings are stored on this device.\n\nGoogle Sign-in and cross-device sync are optional features planned for a later build. They need a New Browser-owned Firebase project and OAuth configuration; the original app's private backend credentials are not copied into this project."
        android.app.AlertDialog.Builder(this)
            .setTitle("Account & Sync")
            .setMessage(message)
            .setPositiveButton("Continue as guest", null)
            .setNeutralButton("Privacy info") { _, _ ->
                android.app.AlertDialog.Builder(this)
                    .setTitle("Your data")
                    .setMessage("This build keeps bookmarks, history and preferences locally on your device. No New Browser account is required. Websites you visit may still collect data under their own privacy policies.")
                    .setPositiveButton("OK", null).show()
            }
            .show()
    }


    private fun openWireGuardConfigPicker() {
        try {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            startActivityForResult(
                Intent.createChooser(intent, "Select WireGuard configuration"),
                configPickerRequestCode
            )
        } catch (e: Exception) {
            try {
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                startActivityForResult(intent, configPickerRequestCode)
            } catch (fallbackError: Exception) {
                Toast.makeText(
                    this,
                    "Cannot open file picker: ${fallbackError.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun importWireGuardConfig(uri: Uri) {
        val manager = wireGuardManager ?: WireGuardManager(this) { state ->
            mainHandler.post {
                if (!isFinishing) {
                    val message = if (state == Tunnel.State.UP) {
                        "WireGuard connected"
                    } else {
                        "WireGuard disconnected"
                    }
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                }
            }
        }.also {
            wireGuardManager = it
        }

        vpnExecutor.execute {
            try {
                val stream = contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Cannot open configuration file")

                manager.importConfig(stream)

                mainHandler.post {
                    Toast.makeText(
                        this,
                        "WireGuard configuration imported",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } catch (e: Exception) {
                mainHandler.post {
                    Toast.makeText(
                        this,
                        "Import failed: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun requestWireGuardConnect() {
        val manager = wireGuardManager

        if (manager == null || !manager.hasConfig()) {
            Toast.makeText(
                this,
                "Import a WireGuard .conf file first",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val permissionIntent = VpnService.prepare(this)

        if (permissionIntent != null) {
            startActivityForResult(
                permissionIntent,
                vpnPermissionRequestCode
            )
        } else {
            startWireGuardTunnel()
        }
    }

    private fun startWireGuardTunnel() {
        val manager = wireGuardManager ?: return

        if (vpnBusy) return
        vpnBusy = true

        vpnExecutor.execute {
            try {
                manager.connect()
            } catch (e: Exception) {
                mainHandler.post {
                    Toast.makeText(
                        this,
                        "VPN connection failed: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                mainHandler.post {
                    vpnBusy = false
                }
            }
        }
    }

    private fun disconnectWireGuard() {
        val manager = wireGuardManager

        if (manager == null) {
            Toast.makeText(this, "No WireGuard tunnel loaded", Toast.LENGTH_SHORT).show()
            return
        }

        if (vpnBusy) return
        vpnBusy = true

        vpnExecutor.execute {
            try {
                manager.disconnect()
            } catch (e: Exception) {
                mainHandler.post {
                    Toast.makeText(
                        this,
                        "Disconnect failed: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                mainHandler.post {
                    vpnBusy = false
                }
            }
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        when (requestCode) {
            configPickerRequestCode -> {
                if (resultCode == RESULT_OK) {
                    data?.data?.let { importWireGuardConfig(it) }
                }
            }

            vpnPermissionRequestCode -> {
                if (resultCode == RESULT_OK) {
                    startWireGuardTunnel()
                } else {
                    Toast.makeText(
                        this,
                        "VPN permission was not granted",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun showVpnCenter() {
        val configStatus = if (wireGuardManager?.hasConfig() == true) {
            "Configuration: Imported"
        } else {
            "Configuration: Not imported"
        }

        android.app.AlertDialog.Builder(this)
            .setTitle("New Browser VPN & IP Tunnel")
            .setMessage(
                "$configStatus\n\n" +
                "Import a valid WireGuard .conf file before connecting."
            )
            .setPositiveButton("Import") { _, _ ->
                Toast.makeText(
                    this, "Import selected", Toast.LENGTH_SHORT
                ).show()
                openWireGuardConfigPicker()
            }
            .setNeutralButton("Connect") { _, _ ->
                requestWireGuardConnect()
            }
            .setNegativeButton("Disconnect") { _, _ ->
                disconnectWireGuard()
            }
            .show()
    }

    private fun showSettings() {
        val options = arrayOf(
            "Search engine: $currentSearchEngine",
            "Clear browsing history",
            "Clear bookmarks",
            "Clear website cookies",
            "Account & Sync information",
            "Ad & Tracker Blocker: " + if (prefs.getBoolean("block_ads_trackers", true)) "ON" else "OFF"
        )
        android.app.AlertDialog.Builder(this)
            .setTitle("Settings")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> chooseSearchEngine()
                    1 -> confirmClearData("Clear browsing history?", "history", "History cleared")
                    2 -> confirmClearData("Clear all bookmarks?", "bookmarks", "Bookmarks cleared")
                    3 -> android.app.AlertDialog.Builder(this)
                        .setTitle("Clear website cookies?")
                        .setMessage("This signs you out of many websites in this browser. It does not delete data held by websites.")
                        .setPositiveButton("Clear") { _, _ ->
                            CookieManager.getInstance().removeAllCookies {
                                CookieManager.getInstance().flush()
                                Toast.makeText(this, "Website cookies cleared", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .setNegativeButton("Cancel", null).show()
                    4 -> showAccount()
                    5 -> {
                        val enabled = prefs.getBoolean("block_ads_trackers", true)
                        prefs.edit().putBoolean("block_ads_trackers", !enabled).apply()
                        Toast.makeText(
                            this,
                            if (!enabled) "Ad & Tracker Blocker enabled" else "Ad & Tracker Blocker disabled",
                            Toast.LENGTH_SHORT
                        ).show()
                        showSettings()
                    }
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun confirmClearData(question: String, key: String, successMessage: String) {
        android.app.AlertDialog.Builder(this)
            .setTitle(question)
            .setMessage("This action cannot be undone.")
            .setPositiveButton("Clear") { _, _ ->
                prefs.edit().remove(key).apply()
                Toast.makeText(this, successMessage, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun startDownload(url: String, userAgent: String?, contentDisposition: String?, mimeType: String?) {
        if (Build.VERSION.SDK_INT <= 28 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), permissionRequestCode)
            Toast.makeText(this, "Allow storage permission, then tap the download link again", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val request = DownloadManager.Request(Uri.parse(url))
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setTitle(fileName(contentDisposition, url))
                .setDescription("Downloading with New Browser")
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName(contentDisposition, url))
            if (!userAgent.isNullOrBlank()) request.addRequestHeader("User-Agent", userAgent)
            if (!mimeType.isNullOrBlank()) request.setMimeType(mimeType)
            val cookie = CookieManager.getInstance().getCookie(url)
            if (!cookie.isNullOrBlank()) request.addRequestHeader("Cookie", cookie)
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            Toast.makeText(this, "Download started", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Could not start download: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun fileName(disposition: String?, url: String): String {
        val fromHeader = disposition?.let { Regex("filename\\*?=(?:UTF-8''|\\\")?([^;\\\"]+)", RegexOption.IGNORE_CASE).find(it)?.groupValues?.getOrNull(1) }
        val candidate = (fromHeader ?: Uri.parse(url).lastPathSegment ?: "download").substringAfterLast('/').trim()
        val decoded = try { URLDecoder.decode(candidate, "UTF-8") } catch (_: Exception) { candidate }
        return decoded.replace(Regex("[^A-Za-z0-9._ -]"), "_").take(100).ifBlank { "download" }
    }

    private fun openDownloads() {
        try { startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) }
        catch (_: Exception) { Toast.makeText(this, "Open the Downloads app to view files", Toast.LENGTH_SHORT).show() }
    }

    private fun goBack() {
        val web = activeWebView()
        if (web != null && web.canGoBack()) web.goBack() else showHome()
    }

    private fun navButton(symbol: String, label: String, action: () -> Unit): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setOnClickListener { action() }
        addView(TextView(this@MainActivity).apply { text = symbol; textSize = 22f; setTextColor(navy); gravity = Gravity.CENTER })
        addView(TextView(this@MainActivity).apply { text = label; textSize = 10f; setTextColor(Color.GRAY) })
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = radius.toFloat() }
    private fun circle(color: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() { goBack() }

    override fun onDestroy() {
        tabs.forEach { it.webView.stopLoading(); it.webView.destroy() }
        tabs.clear()
        super.onDestroy()
    }
}
