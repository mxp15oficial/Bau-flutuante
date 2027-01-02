package br.com.mxp15.bauflutuante;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import java.lang.ref.WeakReference;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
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
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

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
                if (pendingTreasureOpen) {
                    pendingTreasureOpen = false;
                    openTreasureInCurrentOrigin();
                    return;
                }
                if (isTreasurePage(url)) {
                    pageStatus.setText("Treasure Box carregado.");
                    installTreasureStatusReader();
                    localizarBauParaConfirmacao(0);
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

    // Injeta a abertura da rota real no mesmo domínio e no mesmo WebView.
    // A navegação completa evita depender de referências internas do Vue Router,
    // que podem não estar expostas no bundle de produção.
    private void openTreasureInCurrentOrigin() {
        if (webView == null) return;
        pageStatus.setText("Injetando abertura do Treasure Box na sessão atual...");
        String js =
            "(function(){" +
            "try{" +
            "if(!location.origin||location.origin==='null')return 'no-origin';" +
            "var params=new URLSearchParams(location.search);" +
            "var id=params.get('activityId')||params.get('ai')||'11';" +
            "var target=new URL('/treasurebox',location.origin);" +
            "target.searchParams.set('activityId',id);" +
            "if(location.pathname.toLowerCase()==='/treasurebox'&&params.get('activityId')===id)return 'already-there';" +
            "history.pushState({}," + "''," + "target.pathname+target.search);" +
            "window.dispatchEvent(new PopStateEvent('popstate',{state:history.state}));" +
            "return 'navigating';" +
            "}catch(e){return 'error:'+String(e&&e.message||e);}" +
            "})();";
        webView.evaluateJavascript(js, value -> {
            if (pageStatus == null) return;
            if (value != null && value.contains("no-origin")) {
                pageStatus.setText("Não consegui identificar o domínio da plataforma.");
            } else if (value != null && value.contains("error:")) {
                pageStatus.setText("Falha na injeção para abrir o Baú: " + value);
            } else if (value != null && value.contains("already-there")) {
                pageStatus.setText("Você já está na página do Treasure Box. Lendo os dados...");
                installTreasureStatusReader();
                localizarBauParaConfirmacao(0);
            } else if (value != null && value.contains("navigating")) {
                pageStatus.setText("Rota do Treasure Box solicitada.");
                installTreasureStatusReader();
                localizarBauParaConfirmacao(0);
            } else {
                pageStatus.setText("A plataforma não confirmou a navegação para o Treasure Box.");
            }
        });
    }

    // Leitura silenciosa do estado exibido pela plataforma.
    // Não altera o DOM, não remove cadeados e não solicita recompensas.
    private void installTreasureStatusReader() {
        if (webView == null) return;
        String js =
            "(function(){" +
            "try{" +
            "if(window.__bauStatusReader)return 'active';" +
            "window.__bauStatusReader=true;" +
            "var last='';" +
            "var netLast='';" +
            "var inspectResponse=function(url,status,body){" +
            "try{if(!/treasure|chest|box|invite|subordinate|agent|popup/i.test(String(url)))return;" +
            "var raw=typeof body==='string'?body:JSON.stringify(body||{});" +
            "var vm=raw.match(/(?:valid(?:Count|People|Users)?|validos|valid_count|valid_people|effectiveCount|effectiveUsers)[^0-9]{0,20}(\\d+)/i);" +
            "var im=raw.match(/(?:direct(?:Subordinate|Invite)?Count|subordinateCount|inviteCount|indicados|direct_count)[^0-9]{0,20}(\\d+)/i);" +
            "var keys=[];try{var obj=typeof body==='object'?body:JSON.parse(raw);if(obj&&typeof obj==='object')keys=Object.keys(obj).slice(0,30);}catch(ignore){}" +
            "var info={url:String(url).split('?')[0],httpStatus:status,validosEncontrados:vm?Number(vm[1]):null,indicadosEncontrados:im?Number(im[1]):null,chavesJSON:keys};" +
            "var sig=JSON.stringify(info);if(sig!==netLast){netLast=sig;console.log('[BAU-FLUTUANTE][REDE] Resposta observada:',info);}" +
            "}catch(ignore){}};" +
            "if(!window.__bauFetchObserved&&window.fetch){window.__bauFetchObserved=true;var originalFetch=window.fetch;" +
            "window.fetch=function(){var args=arguments;return originalFetch.apply(this,args).then(function(response){" +
            "try{var req=args[0];var url=typeof req==='string'?req:(req&&req.url)||'';if(/treasure|chest|box|invite|subordinate|agent|popup/i.test(url)){" +
            "response.clone().text().then(function(body){inspectResponse(url,response.status,body);}).catch(function(){});}}catch(ignore){}return response;});};}" +
            "if(!window.__bauXhrObserved&&window.XMLHttpRequest){window.__bauXhrObserved=true;var originalOpen=XMLHttpRequest.prototype.open;" +
            "XMLHttpRequest.prototype.open=function(method,url){this.__bauObservedUrl=url;return originalOpen.apply(this,arguments);};" +
            "var originalSend=XMLHttpRequest.prototype.send;XMLHttpRequest.prototype.send=function(){" +
            "this.addEventListener('load',function(){try{var body=this.responseType===''||this.responseType==='text'?this.responseText:this.response;" +
            "inspectResponse(this.__bauObservedUrl||'',this.status,body);}catch(ignore){}});return originalSend.apply(this,arguments);};}" +
            "var scan=function(){" +
            "var t=(document.body&&document.body.innerText)||'';" +
            "var validMatch=t.match(/V[aá]lido\\s*(\\d+)\\s*pessoa(?:\\(s\\)|s)?/i);" +
            "var directMatch=t.match(/Meus\\s+subordinados\\s+diretos\\s*(\\d+)\\s*pessoa(?:\\(s\\)|s)?/i);" +
            "var validos=validMatch?parseInt(validMatch[1],10):null;" +
            "var indicados=directMatch?parseInt(directMatch[1],10):null;" +
            "var estado={indicados:indicados,validos:validos,temDadosValidacao:validMatch!==null,bausVisiveis:!!document.querySelector('[class*=treasure],[class*=chest]')};" +
            "var signature=JSON.stringify(estado)+'|'+(validMatch?validMatch[0]:'');" +
            "if(signature!==last){last=signature;console.log('[BAU-FLUTUANTE] Estado lido da página:',estado);}" +
            "};" +
            "scan();" +
            "window.__bauStatusObserver=new MutationObserver(scan);" +
            "if(document.body)window.__bauStatusObserver.observe(document.body,{childList:true,subtree:true,characterData:true});" +
            "return 'active';" +
            "}catch(e){console.log('[BAU-FLUTUANTE] Falha na leitura:',e);return 'error';}" +
            "})();";
        webView.evaluateJavascript(js, null);
        injectResgateBauScript();
    }

    // A Lua localiza o alvo; o clique depende de confirmação manual.
    private void localizarBauParaConfirmacao(int tentativa) {
        if (webView == null || isFinishing()) return;
        final String filtro = "53,70";
        webView.evaluateJavascript(
            "(function(){return !!(window.bauResgate&&window.bauResgate.localizar);})()",
            ready -> {
                if (!"true".equals(ready)) {
                    if (tentativa < 12) {
                        new Handler(Looper.getMainLooper()).postDelayed(
                            () -> localizarBauParaConfirmacao(tentativa + 1), 500);
                    } else if (pageStatus != null) {
                        pageStatus.setText("Lua carregada, mas o localizador do baú não ficou disponível.");
                    }
                    return;
                }
                webView.evaluateJavascript(
                    "JSON.stringify(window.bauResgate.localizar('" + filtro + "'))",
                    raw -> tratarResultadoLocalizacao(raw, filtro));
            });
    }

    private void tratarResultadoLocalizacao(String raw, String filtro) {
        try {
            Object decoded = new org.json.JSONTokener(raw).nextValue();
            org.json.JSONObject obj = new org.json.JSONObject(String.valueOf(decoded));
            int total = obj.optInt("total", 0);
            boolean pronto = obj.optBoolean("alvoPronto", false);
            String resumo = obj.optString("resumoAlvo", "Alvo sem descrição");
            if (total != 1 || !pronto) {
                if (pageStatus != null) pageStatus.setText(
                    total == 0 ? "Lua: nenhum baú habilitado encontrado com o filtro 53,70."
                               : "Lua encontrou " + total + " alvos. Não vou clicar porque o alvo não é único.");
                return;
            }
            new AlertDialog.Builder(this)
                .setTitle("Confirmar abertura do baú")
                .setMessage("A Lua encontrou este alvo:\\n\\n" + resumo
                    + "\\n\\nDeseja tentar abrir? O servidor ainda precisa validar e liberar.")
                .setNegativeButton("CANCELAR", (dialog, which) -> {
                    if (pageStatus != null) pageStatus.setText("Abertura cancelada. Nenhum clique foi enviado.");
                })
                .setPositiveButton("CONFIRMAR ABERTURA", (dialog, which) -> {
                    webView.evaluateJavascript(
                        "JSON.stringify(window.bauResgate.acionar(true,'" + filtro + "'))",
                        actionResult -> {
                            if (pageStatus != null) pageStatus.setText(
                                "Lua enviou a tentativa de clique. Aguardando a validação real da plataforma.");
                        });
                })
                .show();
        } catch (Exception e) {
            if (pageStatus != null) pageStatus.setText("Falha ao interpretar a localização do baú.");
        }
    }

    // Carrega o arquivo JavaScript original sem alterar seu conteúdo.
    private void injectResgateBauScript() {
        if (webView == null) return;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(getAssets().open("acionar-resgate-bau.js"), StandardCharsets.UTF_8))) {
            StringBuilder source = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                source.append(line).append('\n');
            }
            webView.evaluateJavascript(source.toString(), null);
        } catch (Exception e) {
            android.util.Log.e("BAU-FLUTUANTE", "Falha ao carregar acionar-resgate-bau.js", e);
        }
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
        active.runOnUiThread(() -> {
            String currentUrl = active.webView.getUrl();
            if (currentUrl == null || currentUrl.equals("about:blank")
                || active.webView.getProgress() < 100) {
                active.pendingTreasureOpen = true;
                active.pageStatus.setText("Aguardando a plataforma terminar de carregar para abrir o Treasure Box...");
            } else {
                active.openTreasureInCurrentOrigin();
            }
        });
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
