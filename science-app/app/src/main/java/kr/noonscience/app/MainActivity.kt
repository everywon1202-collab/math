package kr.noonscience.app

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/**
 * 오늘의 과학 — claude.ai에 올린 오늘의 과학 화면만 띄우는 앱.
 *
 * - 아이 모드(기본): 오늘의 과학 화면과 claude.ai 로그인 화면만 열린다. 다른 주소로 가면 오늘의 과학으로 되돌린다.
 * - 보호자 모드(보호자 비밀번호, 5분): claude.ai 로그인처럼 다른 화면이 필요할 때만 잠깐 연다.
 *   비밀번호는 처음 실행할 때 보호자가 직접 만든다(기본 비밀번호 없음). 5번 틀리면 1분부터 잠긴다.
 * - 오늘의 과학 내용은 claude.ai에서 불러오므로, 문제나 기능이 바뀌어도 새 APK가 필요 없다.
 */
class MainActivity : Activity() {

    companion object {
        /** claude.ai에 게시한 오늘의 과학 주소 */
        const val HOME_URL = "https://claude.ai/artifact/CvQKGnDNRm2KjFU932tDxo"
        const val LOGIN_URL = "https://claude.ai/login"

        /** 같은 오늘의 과학을 가리키는 식별자(다른 형태의 주소로 열려도 허용) */
        val ARTIFACT_IDS = listOf("CvQKGnDNRm2KjFU932tDxo", "6089503f-a353-45da-bed3-aa44e59a481c")

        /** 아이 모드에서도 열어 두는 claude.ai 경로(로그인이 풀렸을 때 다시 로그인) */
        val LOGIN_PREFIXES = listOf("/login", "/magic-link", "/cdn-cgi/")

        const val PARENT_MINUTES = 5
        const val REQ_FILE = 1001
        const val PREFS = "science"
        const val PIN_TRIES = 5
        const val LOCK_MS = 60_000L
        const val LOCK_MAX_MS = 30 * 60_000L
        const val COLOR_CHILD = "#1E4A36"
        const val COLOR_PARENT = "#B5452B"
    }

    private lateinit var web: WebView
    private lateinit var bar: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var parentBtn: Button

    private val handler = Handler(Looper.getMainLooper())
    private var parentUntil = 0L
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private val bounces = ArrayDeque<Long>()

    /** 보호자 모드 남은 시간을 1초마다 표시하고, 끝나면 아이 모드로 돌아간다 */
    private val ticker = object : Runnable {
        override fun run() {
            updateBar()
            if (isParentMode()) handler.postDelayed(this, 1000)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor(COLOR_CHILD)

        // ── 화면: 위쪽 얇은 막대(제목 + 보호자 버튼) + 웹 화면 ──
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(2), dp(4), dp(2))
            setBackgroundColor(Color.parseColor(COLOR_CHILD))
        }
        titleView = TextView(this).apply {
            text = getString(R.string.app_name)
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
        }
        parentBtn = Button(this, null, android.R.attr.borderlessButtonStyle).apply {
            text = "보호자"
            setTextColor(Color.WHITE)
            isAllCaps = false
            setOnClickListener { onParentButton() }
        }
        bar.addView(titleView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(parentBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)))

        web = WebView(this)
        root.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        // ── 웹 화면 설정 ──
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true // 오늘의 과학 기록(기기 내 저장)
            setSupportMultipleWindows(false) // 새 창 링크도 이 화면에서 열려 아래 검사를 거친다
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            textZoom = 100
            allowFileAccess = false
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val r = request ?: return false
                if (!r.isForMainFrame) return false // 오늘의 과학 화면 속의 내용(iframe)은 그대로 둔다
                return guard(r.url)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                // 서버가 다른 주소로 보낸 경우(리디렉션)도 확인한다
                if (url != null && !isAllowed(Uri.parse(url))) {
                    view?.stopLoading()
                    if (isParentMode()) toast("이 앱에서는 claude.ai 화면만 열 수 있어요.") else bounceHome()
                }
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                // 페이지를 새로 읽지 않고 주소만 바뀌는 이동(claude.ai 안의 화면 전환)도 막는다
                if (url != null && !isParentMode() && !isAllowed(Uri.parse(url))) bounceHome()
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    toast("인터넷 연결을 확인한 뒤 '보호자 → 새로 고침'을 눌러 주세요.")
                }
            }
        }

        // 보호자 화면의 백업 불러오기(파일 고르기)
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = filePathCallback
                val intent = fileChooserParams?.createIntent()
                if (intent == null) {
                    fileCallback = null
                    return false
                }
                return try {
                    startActivityForResult(intent, REQ_FILE)
                    true
                } catch (e: Exception) {
                    fileCallback = null
                    toast("파일을 고를 수 없어요.")
                    false
                }
            }
        }

        // 보호자 화면의 백업 내보내기(파일 저장)
        web.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            if (url.startsWith("https://")) {
                try {
                    val req = DownloadManager.Request(Uri.parse(url))
                    req.setMimeType(mimeType)
                    req.addRequestHeader("cookie", CookieManager.getInstance().getCookie(url))
                    req.addRequestHeader("User-Agent", userAgent)
                    req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    req.setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_DOWNLOADS,
                        URLUtil.guessFileName(url, contentDisposition, mimeType)
                    )
                    (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                    toast("다운로드 폴더에 저장하고 있어요.")
                } catch (e: Exception) {
                    toast("파일을 저장할 수 없어요. 백업은 '백업 텍스트 복사'로 해 주세요.")
                }
            } else {
                toast("이 화면에서는 파일 저장이 안 돼요. 백업은 '백업 텍스트 복사'로 해 주세요.")
            }
        }

        web.loadUrl(HOME_URL)

        // 이전 버전에서 바꿔 둔 PIN이 있으면 그대로 옮긴다(기본값 0000은 옮기지 않는다)
        val old = prefs().getString("pin", null)
        if (old != null) {
            if (old != "0000" && !hasPin()) savePin(old)
            prefs().edit().remove("pin").apply()
        }
        if (!hasPin()) handler.postDelayed({ createPin { } }, 600)
    }

    // ═════════ 주소 검사 ═════════

    private fun isParentMode() = System.currentTimeMillis() < parentUntil

    private fun isAllowed(uri: Uri): Boolean {
        val scheme = uri.scheme ?: return false
        if (scheme == "about") return true
        if (scheme != "https") return false
        val host = uri.host ?: return false
        val path = uri.path ?: ""
        val onClaude = host == "claude.ai" || host.endsWith(".claude.ai")
        if (isParentMode()) {
            // 로그인에 필요한 화면만: claude.ai, Anthropic, Apple 로그인
            return onClaude || host == "anthropic.com" || host.endsWith(".anthropic.com") || host == "appleid.apple.com"
        }
        if (!onClaude) return false
        if (ARTIFACT_IDS.any { path.contains(it) }) return true
        return LOGIN_PREFIXES.any { path.startsWith(it) }
    }

    /** true를 돌려주면 이동을 막는다 */
    private fun guard(uri: Uri): Boolean {
        if (isAllowed(uri)) return false
        val host = uri.host ?: ""
        if (host == "accounts.google.com" || host.endsWith(".google.com")) {
            toast("구글 로그인은 앱 안 화면에서 막혀 있어요. 이메일로 로그인해 주세요.")
            return true
        }
        if (isParentMode()) {
            toast("이 앱에서는 claude.ai 화면만 열 수 있어요.")
            return true
        }
        toast("오늘의 과학 밖으로는 나갈 수 없어요.")
        bounceHome()
        return true
    }

    /** 오늘의 과학 화면으로 되돌린다. 짧은 시간에 계속 되돌리게 되면 멈추고 알려 준다. */
    private fun bounceHome() {
        val now = System.currentTimeMillis()
        bounces.addLast(now)
        while (bounces.isNotEmpty() && now - bounces.first() > 15_000) bounces.removeFirst()
        if (bounces.size > 4) {
            toast("오늘의 과학을 열 수 없어요. '보호자 → 지금 주소 보기'로 확인해 주세요.")
            return
        }
        handler.post { web.loadUrl(HOME_URL) }
    }

    // ═════════ 보호자 메뉴 ═════════

    private fun onParentButton() {
        when {
            isParentMode() -> showParentMenu()
            !hasPin() -> createPin { showParentMenu() }
            else -> askPin { showParentMenu() }
        }
    }

    private fun showParentMenu() {
        val items = mutableListOf<Pair<String, () -> Unit>>()
        if (isParentMode()) {
            items += "아이 모드로 돌아가기" to { endParentMode() }
        } else {
            items += "claude.ai 로그인 (보호자 모드 ${PARENT_MINUTES}분)" to {
                startParentMode()
                web.loadUrl(LOGIN_URL)
            }
        }
        items += "로그인 링크 붙여넣기" to { pasteLoginLink() }
        items += "오늘의 과학 처음 화면으로" to { web.loadUrl(HOME_URL) }
        items += "새로 고침" to { web.reload() }
        items += "지금 주소 보기" to { showCurrentUrl() }
        items += "보호자 비밀번호 바꾸기" to { createPin(change = true) { } }
        AlertDialog.Builder(this)
            .setTitle("보호자 메뉴")
            .setItems(items.map { it.first }.toTypedArray()) { _, which -> items[which].second() }
            .setNegativeButton("닫기", null)
            .show()
    }

    private fun startParentMode() {
        parentUntil = System.currentTimeMillis() + PARENT_MINUTES * 60_000L
        bounces.clear()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    private fun endParentMode() {
        parentUntil = 0L
        handler.removeCallbacks(ticker)
        updateBar()
        web.loadUrl(HOME_URL)
    }

    private fun updateBar() {
        if (isParentMode()) {
            val left = ((parentUntil - System.currentTimeMillis()) / 1000).coerceAtLeast(0)
            titleView.text = "보호자 모드 ${left / 60}:${(left % 60).toString().padStart(2, '0')}"
            bar.setBackgroundColor(Color.parseColor(COLOR_PARENT))
            window.statusBarColor = Color.parseColor(COLOR_PARENT)
            parentBtn.text = "메뉴"
        } else {
            titleView.text = getString(R.string.app_name)
            bar.setBackgroundColor(Color.parseColor(COLOR_CHILD))
            window.statusBarColor = Color.parseColor(COLOR_CHILD)
            parentBtn.text = "보호자"
            // 보호자 모드가 끝났는데 바깥 화면에 있으면 오늘의 과학으로 돌아간다
            val cur = web.url
            if (cur != null && !isAllowed(Uri.parse(cur))) {
                bounces.clear()
                web.loadUrl(HOME_URL)
            }
        }
    }

    // ═════════ 보호자 비밀번호 ═════════

    private fun prefs() = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 비밀번호는 그대로 저장하지 않고, 기기마다 다른 값(salt)을 섞어 SHA-256으로 바꿔 저장한다 */
    private fun hashPin(p: String): String {
        var salt = prefs().getString("salt", null)
        if (salt == null) {
            salt = java.util.UUID.randomUUID().toString()
            prefs().edit().putString("salt", salt).apply()
        }
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest("$salt:$p".toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun hasPin() = prefs().getString("pinHash", null) != null

    private fun savePin(p: String) {
        prefs().edit().putString("pinHash", hashPin(p)).putInt("fails", 0).putInt("locks", 0).putLong("lockUntil", 0L).apply()
    }

    private fun pinField(hintText: String) = EditText(this).apply {
        inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        hint = hintText
    }

    /** 보호자가 비밀번호를 만든다(처음 실행할 때, 또는 바꿀 때) */
    private fun createPin(change: Boolean = false, onDone: () -> Unit) {
        val p1 = pinField("새 비밀번호 (숫자 4~8자리)")
        val p2 = pinField("한 번 더")
        AlertDialog.Builder(this)
            .setTitle(if (change) "보호자 비밀번호 바꾸기" else "보호자 비밀번호 만들기")
            .setMessage(
                if (change) "새 비밀번호를 두 번 넣어 주세요."
                else "보호자 버튼은 이 비밀번호로만 열려요. 아이가 모르는 숫자로 보호자가 직접 정해 주세요.\n\n잊으면 설정 → 애플리케이션 → 오늘의 과학 → 저장공간 → 데이터 삭제로만 처음 상태가 되고, 그때 로그인과 오늘의 과학 기록도 지워져요."
            )
            .setView(wrap(p1, p2))
            .setPositiveButton("저장") { _, _ ->
                val a = p1.text.toString()
                val b = p2.text.toString()
                when {
                    !Regex("^\\d{4,8}$").matches(a) -> {
                        toast("숫자 4~8자리로 정해 주세요.")
                        createPin(change, onDone)
                    }
                    a != b -> {
                        toast("두 번 넣은 비밀번호가 달라요.")
                        createPin(change, onDone)
                    }
                    else -> {
                        savePin(a)
                        toast(if (change) "보호자 비밀번호를 바꿨어요." else "보호자 비밀번호를 만들었어요.")
                        onDone()
                    }
                }
            }
            .setNegativeButton("나중에", null)
            .show()
    }

    /** 보호자 비밀번호 확인. 5번 틀리면 1분, 그다음은 2배씩(최대 30분) 잠긴다. */
    private fun askPin(onOk: () -> Unit) {
        val left = prefs().getLong("lockUntil", 0L) - System.currentTimeMillis()
        if (left > 0) {
            toast("비밀번호를 여러 번 틀려서 잠겼어요. ${(left + 999) / 1000}초 뒤에 다시 해 주세요.")
            return
        }
        val input = pinField("보호자 비밀번호")
        AlertDialog.Builder(this)
            .setTitle("보호자 확인")
            .setView(wrap(input))
            .setPositiveButton("확인") { _, _ ->
                if (prefs().getString("pinHash", null) == hashPin(input.text.toString())) {
                    prefs().edit().putInt("fails", 0).putInt("locks", 0).putLong("lockUntil", 0L).apply()
                    onOk()
                } else {
                    val fails = prefs().getInt("fails", 0) + 1
                    if (fails >= PIN_TRIES) {
                        val locks = prefs().getInt("locks", 0)
                        val ms = minOf(LOCK_MAX_MS, LOCK_MS shl minOf(locks, 5))
                        prefs().edit().putInt("fails", 0).putInt("locks", locks + 1)
                            .putLong("lockUntil", System.currentTimeMillis() + ms).apply()
                        toast("비밀번호를 여러 번 틀려서 ${ms / 60_000}분 동안 잠겼어요.")
                    } else {
                        prefs().edit().putInt("fails", fails).apply()
                        toast("비밀번호가 맞지 않아요. ($fails/$PIN_TRIES)")
                    }
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    /** 이메일로 받은 로그인 링크를 이 앱 안에서 열 때 쓴다 */
    private fun pasteLoginLink() {
        val input = EditText(this).apply { hint = "https://claude.ai/..." }
        val clip = (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).coerceToText(this)?.toString() ?: ""
            if (text.startsWith("https://")) input.setText(text)
        }
        AlertDialog.Builder(this)
            .setTitle("로그인 링크 붙여넣기")
            .setMessage("이메일로 받은 claude.ai 로그인 링크를 길게 눌러 복사한 뒤 여기에 붙여 넣으세요.")
            .setView(wrap(input))
            .setPositiveButton("열기") { _, _ ->
                val uri = Uri.parse(input.text.toString().trim())
                val host = uri.host ?: ""
                if (uri.scheme == "https" && (host == "claude.ai" || host.endsWith(".claude.ai"))) {
                    startParentMode()
                    web.loadUrl(uri.toString())
                } else {
                    toast("claude.ai 주소만 열 수 있어요.")
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun showCurrentUrl() {
        AlertDialog.Builder(this)
            .setTitle("지금 주소")
            .setMessage(web.url ?: "(없음)")
            .setPositiveButton("닫기", null)
            .show()
    }

    // ═════════ 그 밖 ═════════

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQ_FILE) {
            fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
            fileCallback = null
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
        updateBar()
    }

    override fun onPause() {
        CookieManager.getInstance().flush() // 로그인 상태를 저장
        web.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        web.destroy()
        super.onDestroy()
    }

    private fun wrap(vararg views: View): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(8), dp(20), 0)
        views.forEach { addView(it, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
