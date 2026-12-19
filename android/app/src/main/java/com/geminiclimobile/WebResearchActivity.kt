package com.geminiclimobile

import android.graphics.Color
import android.os.Bundle
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.ArrayDeque

class WebResearchActivity : ComponentActivity() {
    companion object {
        const val EXTRA_QUERY = "web_research_query"
        const val EXTRA_RESEARCH_CONTEXT = "web_research_context"
        const val EXTRA_SOURCE_COUNT = "web_research_source_count"
    }

    private enum class Stage { IDLE, SEARCH_RESULTS, READING_SOURCE }

    private data class SearchResult(val title: String, val url: String)

    private lateinit var browser: WebView
    private lateinit var queryField: EditText
    private lateinit var statusText: TextView
    private lateinit var progress: ProgressBar
    private lateinit var useButton: Button

    private var stage = Stage.IDLE
    private var currentResult: SearchResult? = null
    private val pendingResults = ArrayDeque<SearchResult>()
    private val collectedSources = mutableListOf<SearchResultContent>()
    private var searchPageText: String = ""

    private data class SearchResultContent(
        val title: String,
        val url: String,
        val text: String
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiPreferences.applyTo(this)
        buildBrowserUi()
        val initialQuery = intent.getStringExtra(EXTRA_QUERY).orEmpty()
        queryField.setText(initialQuery)
        if (initialQuery.isNotBlank()) {
            queryField.post { startResearch(initialQuery) }
        }
    }

    private fun buildBrowserUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(dp(12), dp(8), dp(12), dp(12))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        queryField = EditText(this).apply {
            hint = "Pesquisar na Web..."
            setSingleLine(true)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            textSize = 16f
            setPadding(dp(14), 0, dp(10), 0)
            setBackgroundColor(Color.rgb(32, 33, 36))
        }
        val searchButton = Button(this).apply {
            text = "🔎 Buscar"
            isAllCaps = false
            setOnClickListener { startResearch(queryField.text.toString()) }
        }
        header.addView(
            queryField,
            LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(8) }
        )
        header.addView(searchButton, LinearLayout.LayoutParams(dp(112), dp(52)))
        root.addView(header)

        statusText = TextView(this).apply {
            text = "🌐 Navegador pronto. Pesquisas serão usadas pelo modelo selecionado no chat."
            setTextColor(Color.LTGRAY)
            textSize = 13f
            setPadding(dp(4), dp(8), dp(4), dp(6))
        }
        root.addView(statusText)

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            visibility = View.GONE
            isIndeterminate = true
        }
        root.addView(progress, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)))

        browser = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                settings.safeBrowsingEnabled = true
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView,
                    request: WebResourceRequest
                ): Boolean {
                    val uri = request.url
                    return uri.scheme != "https"
                }

                @Suppress("DEPRECATION")
                override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                    return !url.startsWith("https://", ignoreCase = true)
                }

                override fun onPageFinished(view: WebView, url: String) {
                    when (stage) {
                        Stage.SEARCH_RESULTS -> view.postDelayed({ extractSearchResults() }, 900)
                        Stage.READING_SOURCE -> view.postDelayed({ extractCurrentSource() }, 650)
                        Stage.IDLE -> Unit
                    }
                }
            }
        }
        root.addView(
            browser,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = dp(8)
                bottomMargin = dp(8)
            }
        )

        useButton = Button(this).apply {
            text = "📨 Usar pesquisa no chat"
            isAllCaps = false
            isEnabled = false
            setOnClickListener { finishWithResearchContext() }
        }
        root.addView(useButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)))
        setContentView(root)
    }

    private fun startResearch(query: String) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) {
            statusText.text = "Digite o assunto que deseja pesquisar."
            return
        }
        queryField.setText(cleanQuery)
        stage = Stage.SEARCH_RESULTS
        currentResult = null
        pendingResults.clear()
        collectedSources.clear()
        searchPageText = ""
        useButton.isEnabled = false
        progress.visibility = View.VISIBLE
        statusText.text = "🔎 Pesquisando: $cleanQuery"
        browser.loadUrl("https://www.google.com/search?q=${Uri.encode(cleanQuery)}&num=6")
    }

    private fun extractSearchResults() {
        if (stage != Stage.SEARCH_RESULTS) return
        val script = """
            (function() {
              const values = [];
              const seen = new Set();
              for (const a of Array.from(document.querySelectorAll('a'))) {
                let url = a.href || '';
                try {
                  const parsed = new URL(url, location.href);
                  if (parsed.hostname.endsWith('google.com') && parsed.pathname === '/url') {
                    url = parsed.searchParams.get('q') || parsed.searchParams.get('url') || '';
                  }
                } catch (_) {}
                if (!url.startsWith('https://')) continue;
                let host = '';
                try { host = new URL(url).hostname.toLowerCase(); } catch (_) { continue; }
                if (!host || host.endsWith('google.com') || host.endsWith('gstatic.com') ||
                    host.endsWith('googleusercontent.com') || host.endsWith('googleapis.com')) continue;
                if (seen.has(url)) continue;
                const title = (a.innerText || a.getAttribute('aria-label') || '').trim();
                if (title.length < 5) continue;
                seen.add(url);
                values.push({title: title.slice(0, 180), url: url});
                if (values.length >= 5) break;
              }
              return JSON.stringify(values);
            })();
        """.trimIndent()
        browser.evaluateJavascript(script) { encoded ->
            val raw = decodeJsString(encoded)
            val results = runCatching { JSONArray(raw) }.getOrNull()
            if (results != null) {
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val url = item.optString("url")
                    val title = item.optString("title").ifBlank { url }
                    if (isAllowedUrl(url) && pendingResults.none { it.url == url } &&
                        collectedSources.none { it.url == url }
                    ) {
                        pendingResults.add(SearchResult(title, url))
                    }
                }
            }
            if (pendingResults.isEmpty()) {
                captureSearchPageAsFallback()
            } else {
                loadNextResult()
            }
        }
    }

    private fun captureSearchPageAsFallback() {
        val script = """
            (function() {
              return JSON.stringify({
                title: document.title,
                url: location.href,
                text: (document.body ? document.body.innerText : '').slice(0, 12000)
              });
            })();
        """.trimIndent()
        browser.evaluateJavascript(script) { encoded ->
            val raw = decodeJsString(encoded)
            val page = runCatching { JSONObject(raw) }.getOrNull()
            val text = page?.optString("text").orEmpty().trim()
            if (text.isNotBlank()) {
                collectedSources += SearchResultContent(
                    title = "Resultados da Pesquisa Google",
                    url = page?.optString("url").orEmpty(),
                    text = text.take(8000)
                )
            }
            finishCollection()
        }
    }

    private fun loadNextResult() {
        val next = pendingResults.removeFirstOrNull()
        if (next == null || collectedSources.size >= 5) {
            finishCollection()
            return
        }
        currentResult = next
        stage = Stage.READING_SOURCE
        statusText.text = "📖 Lendo fonte ${collectedSources.size + 1} de até 5: ${next.title}"
        browser.loadUrl(next.url)
    }

    private fun extractCurrentSource() {
        if (stage != Stage.READING_SOURCE) return
        val expected = currentResult ?: return
        val script = """
            (function() {
              const root = document.querySelector('main') || document.querySelector('article') || document.body;
              return JSON.stringify({
                title: document.title,
                url: location.href,
                text: (root ? root.innerText : '').slice(0, 9000)
              });
            })();
        """.trimIndent()
        browser.evaluateJavascript(script) { encoded ->
            val raw = decodeJsString(encoded)
            val page = runCatching { JSONObject(raw) }.getOrNull()
            val text = page?.optString("text").orEmpty().trim()
            val finalUrl = page?.optString("url").orEmpty().ifBlank { expected.url }
            if (text.length > 80 && isAllowedUrl(finalUrl)) {
                collectedSources += SearchResultContent(
                    title = page?.optString("title").orEmpty().ifBlank { expected.title },
                    url = finalUrl,
                    text = text.take(6500)
                )
            }
            loadNextResult()
        }
    }

    private fun finishCollection() {
        stage = Stage.IDLE
        progress.visibility = View.GONE
        useButton.isEnabled = collectedSources.isNotEmpty()
        statusText.text = if (collectedSources.isEmpty()) {
            "Não consegui extrair conteúdo das páginas. Tente outra pesquisa ou abra um resultado manualmente."
        } else {
            "✅ ${collectedSources.size} fonte(s) coletada(s). O conteúdo será enviado ao mesmo Gemini escolhido no chat."
        }
    }

    private fun finishWithResearchContext() {
        val context = buildString {
            append("Pesquisa feita pelo navegador WebView do aplicativo. Use as páginas como fontes de contexto e cite os links quando responder.\n\n")
            collectedSources.forEachIndexed { index, source ->
                append("FONTE ${index + 1}: ${source.title}\n")
                append("URL: ${source.url}\n")
                append(source.text)
                append("\n\n")
            }
        }.trim().take(28_000)

        setResult(
            RESULT_OK,
            android.content.Intent()
                .putExtra(EXTRA_RESEARCH_CONTEXT, context)
                .putExtra(EXTRA_SOURCE_COUNT, collectedSources.size)
        )
        finish()
    }

    private fun isAllowedUrl(url: String): Boolean =
        runCatching { Uri.parse(url).scheme == "https" && !Uri.parse(url).host.isNullOrBlank() }.getOrDefault(false)

    private fun decodeJsString(value: String?): String {
        if (value.isNullOrBlank() || value == "null") return ""
        return runCatching { JSONTokener(value).nextValue() as? String ?: "" }.getOrDefault("")
    }

    override fun onResume() {
        super.onResume()
        UiPreferences.applyTo(this)
        browser.onResume()
    }

    override fun onPause() {
        browser.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        browser.stopLoading()
        browser.loadUrl("about:blank")
        browser.destroy()
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
