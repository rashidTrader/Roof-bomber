package com.rashidtrader.roofbomber;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.util.Log;
import java.io.PrintWriter;
import java.io.StringWriter;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.os.CancellationSignal;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.webkit.WebViewAssetLoader;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import org.json.JSONObject;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final String START = "https://" + HOST + "/assets/www/index.html";
    private WebView web;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        installCrashCatcher();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        web = new WebView(this);
        setContentView(web);
        hideBars();

        // Serve the bundled game over https://appassets.androidplatform.net so
        // localStorage, fetch() of the voice files and audio all work offline.
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .setDomain(HOST)
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setTextZoom(100);

        web.addJavascriptInterface(new NativeBridge(), "RBNative");
        web.setBackgroundColor(0xFF1A1030);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (HOST.equals(u.getHost())) return false;
                // Links to other sites (share links etc.) open in the phone's browser
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                return true;
            }
        });

        if (b != null) web.restoreState(b); else web.loadUrl(START);
        showLastCrash();
    }

    private static String trace(Throwable t) { StringWriter w = new StringWriter(); t.printStackTrace(new PrintWriter(w)); return w.toString(); }

    private void installCrashCatcher() {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        final SharedPreferences sp = getSharedPreferences("crash", MODE_PRIVATE);
        Thread.setDefaultUncaughtExceptionHandler((th, e) -> {
            try { sp.edit().putString("last", trace(e)).commit(); } catch (Throwable ignored) {}
            if (prev != null) prev.uncaughtException(th, e);
        });
    }

    private void showLastCrash() {
        final SharedPreferences sp = getSharedPreferences("crash", MODE_PRIVATE);
        final String last = sp.getString("last", null);
        if (last == null) return;
        sp.edit().remove("last").apply();
        showError("Roof Bomber crashed last time", last);
    }

    private void showError(String title, final String text) {
        runOnUiThread(() -> {
            try {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(title)
                        .setMessage(text.length() > 3000 ? text.substring(0, 3000) : text)
                        .setPositiveButton("Copy", (d, w) -> {
                            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("error", text));
                        })
                        .setNegativeButton("OK", null)
                        .show();
            } catch (Throwable ignored) {}
        });
    }

    private void hideBars() {
        View d = getWindow().getDecorView();
        d.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        if (Build.VERSION.SDK_INT >= 28) {
            getWindow().getAttributes().layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
    }

    /** Called from the game: RBNative.googleSignIn(webClientId). Answers via window.__rbNativeLogin(ok, tokenOrError). */
    private class NativeBridge {
        @JavascriptInterface
        public void googleSignIn(final String webClientId) {
            runOnUiThread(() -> { try {
                GetSignInWithGoogleOption opt = new GetSignInWithGoogleOption.Builder(webClientId).build();
                GetCredentialRequest req = new GetCredentialRequest.Builder().addCredentialOption(opt).build();
                CredentialManager.create(MainActivity.this).getCredentialAsync(MainActivity.this, req,
                        new CancellationSignal(), Executors.newSingleThreadExecutor(),
                        new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                            @Override public void onResult(GetCredentialResponse r) {
                                Credential c = r.getCredential();
                                if (c instanceof CustomCredential && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
                                    try {
                                        String tok = GoogleIdTokenCredential.createFrom(c.getData()).getIdToken();
                                        answer(true, tok);
                                    } catch (Exception e) { answer(false, "bad credential"); }
                                } else answer(false, "unexpected credential");
                            }
                            @Override public void onError(GetCredentialException e) {
                                String m = e.getClass().getSimpleName() + ": " + e.getMessage();
                                if (!(e instanceof androidx.credentials.exceptions.GetCredentialCancellationException)) showError("Google sign-in error", m);
                                answer(false, m);
                            }
                        });
            } catch (Throwable t) {
                Log.e("RoofBomber", "sign-in", t);
                showError("Google sign-in error", trace(t));
                answer(false, t.toString());
            } });
        }
    }

    private void answer(boolean ok, String v) {
        final String js = "window.__rbNativeLogin&&window.__rbNativeLogin(" + ok + "," + JSONObject.quote(v) + ")";
        runOnUiThread(() -> web.evaluateJavascript(js, null));
    }

    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) hideBars(); }
    @Override protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); web.saveState(o); }
    @Override protected void onPause() { super.onPause(); web.onPause(); web.evaluateJavascript("try{if(typeof pauseGame==='function')pauseGame()}catch(e){}", null); }
    @Override protected void onResume() { super.onResume(); web.onResume(); hideBars(); }
    @Override protected void onDestroy() { if (web != null) { web.destroy(); } super.onDestroy(); }

    @Override
    public void onBackPressed() {
        // Let the game handle Back (closes panels / pauses); fall back to leaving the app.
        web.evaluateJavascript("(function(){try{if(typeof state!=='undefined'&&state==='play'&&typeof pauseGame==='function'){pauseGame();return 'ok'}var x=document.getElementById('xClose');if(x&&x.offsetParent!==null){x.click();return 'ok'}}catch(e){}return 'no'})()",
                v -> { if (!"\"ok\"".equals(v)) MainActivity.super.onBackPressed(); });
    }
}
