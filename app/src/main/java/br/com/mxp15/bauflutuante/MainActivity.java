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

    private static final String PLATFORM =
        "https://bet5996b.com/?ai=11&ic=FMB8H2RPRGCY4&ch=15&ph=9bs";

    private static final String TREASURE =
        "https://fq2n98d0l.com/treasurebox?activityId=11";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        activeActivity = new WeakReference<>(this);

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

    // Abre o baú somente pelo link oficial disponibilizado dentro da sessão autenticada.
    // Não navega diretamente para outro domínio, pois isso pode perder o login/SSO.
    public static void openTreasureFromFloating(Context context) {
        MainActivity active = activeActivity.get();
        if (active == null || active.webView == null) {
            android.widget.Toast.makeText(context,
                "Abra a plataforma e entre na sua conta antes de abrir o baú.",
                android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        active.runOnUiThread(() -> {
            if (active.webView == null) return;
            active.pageStatus.setText("Procurando o acesso oficial ao baú dentro da sua sessão...");
            String js =
                "(function(){" +
                "var links=Array.from(document.querySelectorAll('a[href]'));" +
                "var link=links.find(function(a){" +
                "var h=(a.href||'').toLowerCase();" +
                "var t=(a.innerText||a.getAttribute('aria-label')||'').toLowerCase();" +
                "return h.includes('treasurebox')||h.includes('activityid=11')||" +
                "(/bau|ba[uú]|treasure|tesouro/.test(t));" +
                "});" +
                "if(!link)return false;" +
                "try{" +
                "var u=new URL(link.href,location.href);" +
                "u.searchParams.set('ai','11');" +
                "u.searchParams.set('ic','FMB8H2RPRGCY4');" +
                "u.searchParams.set('ch','15');" +
                "u.searchParams.set('ph','9bs');" +
                "if(u.pathname.toLowerCase().includes('treasurebox'))u.searchParams.set('activityId','11');" +
                "link.href=u.toString();" +
                "link.click();" +
                "return true;" +
                "}catch(e){return false;}" +
                "})();";
            active.webView.evaluateJavascript(js, value -> {
                if (active.pageStatus == null) return;
                if ("true".equals(value)) {
                    active.pageStatus.setText("Abrindo o baú pelo acesso oficial da plataforma, mantendo a sessão.");
                } else {
                    active.pageStatus.setText("Não encontrei o link oficial do baú nesta página. Sua conta foi mantida; não abri outro domínio para evitar deslogar você.");
                    android.widget.Toast.makeText(active,
                        "Não encontrei o acesso oficial ao baú na página atual. Você continua conectado.",
                        android.widget.Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private boolean isTreasurePage(String url) {
        try {
            Uri uri = Uri.parse(url);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
            String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase();
            String query = uri.getQuery() == null ? "" : uri.getQuery().toLowerCase();
            // Domínios podem alternar; identificar pelo caminho ou parâmetros da atividade.
            return path.contains("treasurebox") ||
                query.contains("activityid=11") ||
                query.contains("ai=11");
        } catch (Exception e) {
            return false;
        }
    }

    // Aguarda a interface estabilizar e identifica apenas a ação oficial de resgate.
    // O resgate é manual e a plataforma valida todos os requisitos da promoção.
    private void tryClickRealChestButton(WebView view) {
        String js =
            "(function(){" +
            "if(window.__bauChestObserverStarted)return;" +
            "window.__bauChestObserverStarted=true;" +
            "var attempt=0;" +
            "function norm(s){return (s||'').toString().toLowerCase().normalize('NFD').replace(/[\\u0300-\\u036f]/g,'').replace(/\\s+/g,' ').trim();}" +
            "function visible(e){if(!e)return false;var r=e.getBoundingClientRect();var st=getComputedStyle(e);return r.width>2&&r.height>2&&r.bottom>0&&r.right>0&&r.top<innerHeight&&r.left<innerWidth&&st.display!=='none'&&st.visibility!=='hidden';}" +
            "function scan(){" +
            "attempt++;" +
            "var body=norm(document.body?document.body.innerText:'');" +
            "var loading=/carregando|loading|por favor aguarde|please wait/.test(body);" +
            "if(document.readyState!=='complete'||loading){" +
            "if(attempt<120){setTimeout(scan,500);return;}" +
            "window.BauBridge.status('A plataforma continua carregando. Aguarde e tente novamente.');return;" +
            "}" +
            "var els=document.querySelectorAll('button,[role=button],input[type=button],input[type=submit],a,[onclick],[tabindex]');" +
            "for(var i=0;i<els.length;i++){" +
            "var e=els[i];if(!visible(e)||e.disabled||e.getAttribute('aria-disabled')==='true')continue;" +
            "var label=norm((e.innerText||e.value||e.getAttribute('aria-label')||e.title||''));" +
            "if(/^(resgatar|resgatar agora|receber recompensa|abrir bau|abrir bau agora|abrir chest|open chest|open treasure chest)$/.test(label)){" +
            "try{e.scrollIntoView({behavior:'smooth',block:'center'});}catch(x){}" +
            "window.BauBridge.status('Ação oficial encontrada: '+(e.innerText||e.value||e.title||'resgate')+'. Toque nela para solicitar; a plataforma confirmará sua elegibilidade.');return;" +
            "}" +
            "}" +
            "if(attempt<120){setTimeout(scan,500);}else{" +
            "window.BauBridge.status('Página carregada, mas nenhuma ação oficial de resgate está disponível ou visível. Confira as metas e a seção de baús; nenhum cartão foi acionado automaticamente.');}" +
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
        if (activeActivity.get() == this) activeActivity.clear();
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
