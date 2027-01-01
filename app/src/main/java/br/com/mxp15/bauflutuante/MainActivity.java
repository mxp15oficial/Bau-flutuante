package br.com.mxp15.bauflutuante;

import android.app.Activity;
import android.content.Context;
import java.lang.ref.WeakReference;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.graphics.Color;
import android.view.Gravity;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private static final int OVERLAY_REQUEST = 501;
    private WebView webView;
    private static WeakReference<MainActivity> activeActivity = new WeakReference<>(null);
    private TextView pageStatus;
    private boolean pendingTreasureOpen = false;

    private static final String PLATFORM =
        "https://bet5996b.com/?ai=11&ic=FMB8H2RPRGCY4&ch=15&ph=9bs";

@Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        activeActivity = new WeakReference<>(this);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(0xFF171717);

Button floating = new Button(this);
        floating.setText("ATIVAR LUA FLUTUANTE");
        layout.addView(floating);

        pageStatus = new TextView(this);
        pageStatus.setTextColor(Color.WHITE);
        pageStatus.setTextSize(12);
        pageStatus.setGravity(Gravity.CENTER_VERTICAL);
        pageStatus.setPadding(dp(10), dp(5), dp(10), dp(5));
        pageStatus.setBackgroundColor(0xFF303030);
        pageStatus.setText("Preparando plataforma...");
        layout.addView(pageStatus);

        webView = new WebView(this);
        webView.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1
        ));

        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setDatabaseEnabled(true);
        webView.getSettings().setSupportMultipleWindows(false);
        webView.addJavascriptInterface(new ChestBridge(), "BauBridge");
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                pageStatus.setText("Carregando: " + url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                CookieManager.getInstance().flush();
                if (pendingTreasureOpen && !isTreasurePage(url)) {
                    pendingTreasureOpen = false;
                    openTreasureInCurrentOrigin();
                    return;
                }
                if (isTreasurePage(url)) {
                    pageStatus.setText("Baú aberto na plataforma. Verifique os cartões e metas disponíveis.");
                } else {
                    pageStatus.setText("Página carregada.");
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request.isForMainFrame()) {
                    String description = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        ? error.getDescription().toString() : "Falha de carregamento";
                    pageStatus.setText("ERRO AO ABRIR A PÁGINA: " + description
                        + " (código " + error.getErrorCode() + "). Verifique a internet e tente novamente.");
                }
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request,
                                            android.webkit.WebResourceResponse response) {
                if (request.isForMainFrame()) {
                    pageStatus.setText("ERRO DO SITE: HTTP " + response.getStatusCode()
                        + ". O servidor recusou ou não encontrou a página.");
                }
            }
        });

        cookies.setAcceptThirdPartyCookies(webView, true);
        layout.addView(webView);
        setContentView(layout);

floating.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && !Settings.canDrawOverlays(this)) {
                Intent permission = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
                );
                startActivityForResult(permission, OVERLAY_REQUEST);
            } else {
                startFloatingService();
            }
        });

        pendingTreasureOpen = getIntent().getBooleanExtra("open_treasure", false);
        webView.loadUrl(PLATFORM);
    }

    // Injeta a navegação pelo Vue Router da própria aplicação, sem trocar de origem
    // e sem recriar o WebView. Assim cookies, localStorage e sessão permanecem intactos.
    private void openTreasureInCurrentOrigin() {
        if (webView == null) return;
        pageStatus.setText("Abrindo o Baú na sessão atual...");
        String js =
            "(function(){" +
            "try{" +
            "if(!location.origin||location.origin==='null')return 'no-origin';" +
            "var app=document.querySelector('#app');" +
            "var router=null;" +
            "if(app&&app.__vue_app__&&app.__vue_app__.config&&app.__vue_app__.config.globalProperties)router=app.__vue_app__.config.globalProperties.$router;" +
            "if(!router&&app&&app.__vueParentComponent&&app.__vueParentComponent.appContext)router=app.__vueParentComponent.appContext.config.globalProperties.$router;" +
            "if(router&&typeof router.push==='function'){" +
            "var id=(new URLSearchParams(location.search)).get('ai')||(new URLSearchParams(location.search)).get('activityId')||'11';" +
            "var target='/treasurebox?activityId='+encodeURIComponent(id);" +
            "var moved=false;" +
            "router.push({path:'/treasurebox',query:{activityId:id}}).then(function(){moved=true;}).catch(function(){location.assign(target);});" +
            "setTimeout(function(){if(!moved&&!/\\/treasurebox(?:\\/|$)/i.test(location.pathname))location.assign(target);},1800);" +
            "return 'router';" +
            "}" +
            "var id=(new URLSearchParams(location.search)).get('ai')||(new URLSearchParams(location.search)).get('activityId')||'11';" +
            "location.assign('/treasurebox?activityId='+encodeURIComponent(id));" +
            "return 'navigate';" +
            "}catch(e){return 'error:'+String(e&&e.message||e);}" +
            "})();";
        webView.evaluateJavascript(js, value -> {
            if (pageStatus == null) return;
            if ("\"no-origin\"".equals(value)) {
                pageStatus.setText("Não consegui identificar a origem da plataforma. Tente abrir a plataforma novamente.");
            } else if (value != null && value.startsWith("\"error:")) {
                pageStatus.setText("Falha ao abrir o Baú: " + value);
            } else if ("\"router\"".equals(value) || "\"navigate\"".equals(value)) {
                pageStatus.setText("Solicitação enviada. Aguardando a página do Baú...");
            } else {
                pageStatus.setText("Não foi possível iniciar a navegação para o Baú.");
            }
        });
    }

    public static void openTreasureFromFloating(Context context) {
        MainActivity active = activeActivity.get();
        if (active == null || active.webView == null) {
            Intent intent = new Intent(context, MainActivity.class);
            intent.putExtra("open_treasure", true);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            context.startActivity(intent);
            return;
        }
        active.runOnUiThread(() -> active.openTreasureInCurrentOrigin());
    }

    private boolean isTreasurePage(String url) {
        try {
            Uri uri = Uri.parse(url);
            String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase();
            // ai=11 também existe na URL inicial de indicação da plataforma.
            // A rota /treasurebox foi identificada no roteamento da interface original.
            return path.equals("/treasurebox") || path.startsWith("/treasurebox/");
        } catch (Exception e) {
            return false;
        }
    }

    private class ChestBridge {
        @JavascriptInterface
        public void status(String message) {
            runOnUiThread(() -> {
                if (pageStatus != null) pageStatus.setText(message);
            });
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void startFloatingService() {
        Intent service = new Intent(this, FloatingService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(service);
        } else {
            startService(service);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getBooleanExtra("open_treasure", false)
            && webView != null) {
            pendingTreasureOpen = true;
            if (webView.getUrl() != null && !webView.getUrl().equals("about:blank")) {
                pendingTreasureOpen = false;
                openTreasureInCurrentOrigin();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == OVERLAY_REQUEST &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
             Settings.canDrawOverlays(this))) {
            startFloatingService();
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (activeActivity.get() == this) activeActivity.clear();
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
