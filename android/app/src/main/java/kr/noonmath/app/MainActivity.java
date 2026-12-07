package kr.noonmath.app;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.util.Locale;

/**
 * 앱 화면은 인터넷 주소(APP_URL)에서 불러와요.
 * 웹 쪽 index.html 을 고치면 APK를 다시 설치하지 않아도 다음 실행 때 바로 반영돼요.
 * 한 번 불러온 화면은 기기에 저장해 두어서, 인터넷이 없을 때도 열려요.
 * 선생님 목소리: 휴대폰 음성 엔진(TTS)을 웹 화면에 AndroidTTS 로 연결해요.
 */
public class MainActivity extends Activity {
    private WebView web;
    private TextToSpeech tts;
    private boolean ttsReady = false;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(Color.parseColor("#1F5FD6"));

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#E6F0FF"));
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // 공부 기록(localStorage) 저장
        s.setDatabaseEnabled(true);
        s.setTextZoom(100);                    // 휴대폰 글자 크기 설정과 상관없이 학습지 칸이 깨지지 않게
        s.setMediaPlaybackRequiresUserGesture(false);
        // 인터넷이 되면 서버 설정대로 새 버전을 받고(GitHub Pages는 최대 10분), 안 되면 저장해 둔 화면을 열어요.
        s.setCacheMode(isOnline() ? WebSettings.LOAD_DEFAULT : WebSettings.LOAD_CACHE_ELSE_NETWORK);

        tts = new TextToSpeech(this, status -> {
            if (status != TextToSpeech.SUCCESS) return;
            tts.setLanguage(Locale.KOREAN);
            pickFemaleVoice();
            tts.setPitch(1.1f);
            tts.setSpeechRate(0.92f);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { done(id); }
                @Override public void onError(String id) { done(id); }
                @Override public void onStop(String id, boolean interrupted) {}
            });
            ttsReady = true;
        });
        web.addJavascriptInterface(new TtsBridge(), "AndroidTTS");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (u.toString().startsWith(BuildConfig.APP_URL)) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                return true;
            }
        });

        if (savedInstanceState != null) web.restoreState(savedInstanceState);
        else web.loadUrl(BuildConfig.APP_URL);
    }

    /** 한국어 목소리 중 여자 목소리로 보이는 것을 고르고, 없으면 기본 한국어 목소리(대부분 여자)를 써요. */
    private void pickFemaleVoice() {
        try {
            Voice best = null;
            for (Voice v : tts.getVoices()) {
                if (v.getLocale() == null || !"ko".equals(v.getLocale().getLanguage())) continue;
                if (v.isNetworkConnectionRequired()) continue;
                String n = v.getName().toLowerCase(Locale.ROOT);
                if (n.contains("female") || n.contains("ism") || n.contains("smtf") || n.contains("-f0")) { best = v; break; }
            }
            if (best != null) tts.setVoice(best);
        } catch (Exception ignored) {}
    }

    private void done(String id) {
        runOnUiThread(() -> web.evaluateJavascript("window.__ttsDone && window.__ttsDone('" + id.replace("'", "") + "')", null));
    }

    private class TtsBridge {
        @JavascriptInterface
        public boolean speak(String text, String id) {
            if (!ttsReady) return false;
            Bundle p = new Bundle();
            p.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, id);
            return tts.speak(text, TextToSpeech.QUEUE_FLUSH, p, id) == TextToSpeech.SUCCESS;
        }
        @JavascriptInterface
        public void stop() { if (tts != null) tts.stop(); }
        @JavascriptInterface
        public boolean ready() { return ttsReady; }
    }

    private boolean isOnline() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        NetworkInfo n = cm == null ? null : cm.getActiveNetworkInfo();
        return n != null && n.isConnected();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (tts != null) tts.stop();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
