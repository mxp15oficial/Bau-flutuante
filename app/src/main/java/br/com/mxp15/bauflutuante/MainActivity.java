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
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
            String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase();
            String query = uri.getQuery() == null ? "" : uri.getQuery().toLowerCase();
            boolean knownPlatform =
                host.equals("fq2n98d0l.com") ||
                host.equals("bet5996.org") ||
                host.equals("bet5996a.com");
            return path.contains("treasurebox") ||
                (knownPlatform && (query.contains("ai=11") || query.contains("activityid=11")));
        } catch (Exception e) {
            return false;
        }
    }

    // Procura o botão explícito ou o cartão interativo da primeira meta.
    // O site valida elegibilidade e recompensa; o app não altera metas nem saldo.
    private void tryClickRealChestButton(WebView view) {
        String js =
            "(function(){" +
            "if(window.__bauChestAutoStarted)return;" +
            "window.__bauChestAutoStarted=true;" +
            "var attempt=0;" +
            "function norm(s){return (s||'').toString().toLowerCase().normalize('NFD').replace(/[\\u0300-\\u036f]/g,'').replace(/\\s+/g,' ').trim();}" +
            "function visible(e){if(!e)return false;var r=e.getBoundingClientRect();var st=getComputedStyle(e);return r.width>2&&r.height>2&&r.bottom>0&&r.right>0&&r.top<innerHeight&&r.left<innerWidth&&st.display!=='none'&&st.visibility!=='hidden';}" +
            "function scan(){" +
            "attempt++;" +
            "var els=document.querySelectorAll('button,[role=button],input[type=button],input[type=submit],a,[onclick],[tabindex],img');" +
            "for(var i=0;i<els.length;i++){" +
            "var e=els[i];if(!visible(e)||e.disabled||e.getAttribute('aria-disabled')==='true')continue;" +
            "var label=norm((e.innerText||e.value||e.getAttribute('aria-label')||e.title||'')+' '+(e.alt||''));" +
            "if(/^(abrir bau|abrir bau agora|abrir chest|open chest|open treasure chest)$/.test(label)){" +
            "e.click();window.BauBridge.status('Botão ABRIR BAÚ encontrado. A plataforma está validando a abertura.');return;}" +
            "}" +
            "var all=document.querySelectorAll('a,button,[role=button],[onclick],[tabindex],img,div,span');" +
            "for(var j=0;j<all.length;j++){" +
            "var n=all[j];if(!visible(n))continue;" +
            "var own=norm((n.innerText||'')+' '+(n.alt||'')+' '+(n.title||''));" +
            "if(!/(1 pessoa|1 pessoas|1 person)/.test(own))continue;" +
            "var p=n,chosen=null,ctx='';" +
            "for(var k=0;k<5&&p;k++,p=p.parentElement){" +
            "ctx+=' '+(p.innerText||'');" +
            "var st=p.getAttribute('style')||'';" +
            "if(p.matches('a,button,[role=button],[onclick],[tabindex]')||/cursor\\s*:\\s*pointer/i.test(st)){chosen=p;break;}" +
            "}" +
            "var context=norm(ctx);" +
            "if(chosen&&/(53[,.]70|r\\$|bau|chest|tesouro|treasure)/.test(context)&&visible(chosen)){" +
            "chosen.click();window.BauBridge.status('Cartão interativo da meta de 1 pessoa acionado. A plataforma está validando a meta.');return;}" +
            "}" +
            "if(attempt<60){setTimeout(scan,500);}else{" +
            "window.BauBridge.status('A página abriu, mas não expôs um botão nem um cartão clicável identificável para o baú. Nenhum controle aleatório foi acionado.');}" +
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
