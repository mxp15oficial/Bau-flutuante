package br.com.mxp15.bauflutuante;

import android.app.Activity;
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
    private TextView pageStatus;

    private static final String PLATFORM =
        "https://bet5996b.com/?ai=11&ic=FMB8H2RPRGCY4&ch=15&ph=9bs";

    private static final String TREASURE =
        "https://fq2n98d0l.com/treasurebox?activityId=11";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(0xFF171717);

        Button platform = new Button(this);
        platform.setText("ABRIR PLATAFORMA");
        layout.addView(platform);

        Button treasure = new Button(this);
        treasure.setText("ENTRAR NO TREASURE BOX");
        layout.addView(treasure);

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
                if (isTreasurePage(url)) {
                    pageStatus.setText("Treasure Box carregado. Procurando o botão real de abertura...");
                    tryClickRealChestButton(view);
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

        platform.setOnClickListener(v -> webView.loadUrl(PLATFORM));
        treasure.setOnClickListener(v -> webView.loadUrl(TREASURE));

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

        if (getIntent().getBooleanExtra("open_treasure", false)) {
            webView.loadUrl(TREASURE);
        } else {
            webView.loadUrl(PLATFORM);
        }
    }

    private boolean isTreasurePage(String url) {
        try {
            Uri uri = Uri.parse(url);
            return "fq2n98d0l.com".equalsIgnoreCase(uri.getHost())
                && uri.getPath() != null && uri.getPath().contains("treasurebox");
        } catch (Exception e) {
            return false;
        }
    }

    // Tenta acionar somente um controle visível de abertura dentro de um cartão de baú.
    // A plataforma continua responsável por validar metas, elegibilidade e recompensa.
    private void tryClickRealChestButton(WebView view) {
        String js =
            "(function(){" +
            "if(window.__bauChestAutoStarted)return;" +
            "window.__bauChestAutoStarted=true;" +
            "var attempt=0;" +
            "function scan(){" +
            "attempt++;" +
            "var els=document.querySelectorAll('button,[role=button],input[type=button],input[type=submit],a');" +
            "for(var i=0;i<els.length;i++){" +
            "var e=els[i];" +
            "if(!e||e.disabled||e.getAttribute('aria-disabled')==='true')continue;" +
            "var r=e.getBoundingClientRect();" +
            "if(r.width<2||r.height<2||r.bottom<0||r.right<0||r.top>innerHeight||r.left>innerWidth)continue;" +
            "var label=(e.innerText||e.value||e.getAttribute('aria-label')||e.title||'').trim().toLowerCase();" +
            "label=label.normalize('NFD').replace(/[\\u0300-\\u036f]/g,'');" +
            "var explicit=/^(abrir bau|abrir bau agora|abrir chest|open chest|open treasure chest)$/.test(label);" +
            "var generic=/^(abrir|open)$/.test(label);" +
            "var p=e;var context='';for(var k=0;k<5&&p;k++,p=p.parentElement){context+=' '+(p.innerText||'');}" +
            "context=context.toLowerCase().normalize('NFD').replace(/[\\u0300-\\u036f]/g,'');" +
            "if(explicit||(generic&&/(bau|chest|tesouro|treasure)/.test(context))){" +
            "e.click();window.BauBridge.status('Comando de abertura acionado. A plataforma está validando o baú.');return;" +
            "}" +
            "}" +
            "if(attempt<30){setTimeout(scan,500);}else{window.BauBridge.status('Não encontrei um botão de abertura identificável. Nenhum outro botão foi acionado.');}" +
            "}" +
            "scan();" +
            "})();";
        view.evaluateJavascript(js, null);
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
            webView.loadUrl(TREASURE);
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
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
