package br.com.mxp15.bauflutuante;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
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
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import org.json.JSONTokener;

public class MainActivity extends Activity {

    private static final int OVERLAY_REQUEST = 501;
    private static final String FILTRO_BAU = "53,70";
    private static final String PLATFORM =
        "https://bet5996b.com/?ai=11&ic=FMB8H2RPRGCY4&ch=15&ph=9bs";

    private WebView webView;
    private static WeakReference<MainActivity> activeActivity = new WeakReference<>(null);
    private TextView pageStatus;
    private boolean pendingTreasureOpen = false;
    private boolean resgateScriptLoaded = false;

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
                resgateScriptLoaded = false;
                if (pageStatus != null) {
                    pageStatus.setText("Carregando: " + url);
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                CookieManager.getInstance().flush();
                installTreasureStatusReader();
                ensureResgateBauScriptLoaded();

                if (pendingTreasureOpen) {
                    pendingTreasureOpen = false;
                    openTreasureInCurrentOrigin();
                    return;
                }

                if (isTreasurePage(url)) {
                    if (pageStatus != null) {
                        pageStatus.setText("Rota do baú carregada. Validando estado real...");
                    }
                    validarEPrepararAbertura(0);
                } else if (pageStatus != null) {
                    pageStatus.setText("Página carregada.");
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request != null && request.isForMainFrame() && pageStatus != null) {
                    String description = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        && error != null && error.getDescription() != null
                        ? error.getDescription().toString()
                        : "Falha de carregamento";
                    int code = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && error != null
                        ? error.getErrorCode() : -1;
                    pageStatus.setText("ERRO AO ABRIR A PÁGINA: " + description
                        + " (código " + code + ").");
                }
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request,
                                            android.webkit.WebResourceResponse response) {
                if (request != null && request.isForMainFrame() && pageStatus != null
                    && response != null) {
                    pageStatus.setText("ERRO DO SITE: HTTP " + response.getStatusCode() + ".");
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

    private void openTreasureInCurrentOrigin() {
        if (webView == null) return;
        try {
            String currentUrl = webView.getUrl();
            if (currentUrl == null || currentUrl.trim().isEmpty()) {
                if (pageStatus != null) pageStatus.setText("Aguardando endereço da plataforma.");
                return;
            }

            Uri current = Uri.parse(currentUrl);
            String scheme = current.getScheme();
            String authority = current.getAuthority();
            if (scheme == null || authority == null) {
                if (pageStatus != null) pageStatus.setText("Não foi possível identificar o domínio da plataforma.");
                return;
            }

            String activityId = current.getQueryParameter("activityId");
            if (activityId == null || activityId.trim().isEmpty()) {
                activityId = current.getQueryParameter("ai");
            }
            if (activityId == null || activityId.trim().isEmpty()) {
                activityId = "11";
            }

            Uri target = current.buildUpon()
                .clearQuery()
                .fragment(null)
                .encodedPath("/treasurebox")
                .appendQueryParameter("activityId", activityId)
                .build();

            String targetUrl = target.toString();
            if (pageStatus != null) {
                pageStatus.setText("Abrindo a rota real do baú: /treasurebox?activityId="
                    + activityId);
            }

            // Navegação real no mesmo WebView: mantém os cookies e a sessão autenticada.
            // Não altera elegibilidade nem solicita resgate automaticamente.
            webView.loadUrl(targetUrl);
        } catch (Exception e) {
            if (pageStatus != null) {
                pageStatus.setText("Falha ao abrir a página do baú: "
                    + String.valueOf(e.getMessage()));
            }
        }
    }

    private void installTreasureStatusReader() {
        if (webView == null) return;
        String js =
            "(function(){" +
            "try{" +
            "if(window.__bauStatusReader)return 'active';" +
            "window.__bauStatusReader=true;" +
            "window.__bauUltimaRede=null;" +
            "window.__bauUltimaRespostaResgate=null;" +
            "var last='';" +
            "var inspectResponse=function(url,status,body){" +
            "try{" +
            "if(!/treasure|chest|box|invite|subordinate|agent|popup|bonus|reward/i.test(String(url)))return;" +
            "var raw=typeof body==='string'?body:JSON.stringify(body||{});" +
            "var parsed=null;try{parsed=typeof body==='object'&&body!==null?body:JSON.parse(raw);}catch(ignore){}" +
            "var validKeys=['validcount','validpeople','validusers','validnum','validsubordinatecount','validsubordinates','validmembercount','validmembers','validinvitecount','validinvitees','validagentcount','valid_count','valid_people','valid_users','valid_num','effectivecount','effectiveusers','validos'];" +
            "var inviteKeys=['directsubordinatecount','directinvitecount','subordinatecount','invitecount','invitenum','subnum','indicados','direct_count','direct_count'];" +
            "var findNumber=function(root,keys){var found=null;var visit=function(node,depth){if(found!==null||depth>8||node===null||typeof node!=='object')return;Object.keys(node).some(function(k){var v=node[k];var norm=k.replace(/[^a-z0-9_]/gi,'').toLowerCase();if(keys.indexOf(norm)>=0&&typeof v==='number'&&isFinite(v)){found=v;return true;}if(v&&typeof v==='object')visit(v,depth+1);return found!==null;});};visit(root,0);return found;};" +
            "var vm=parsed?findNumber(parsed,validKeys):null;" +
            "var im=parsed?findNumber(parsed,inviteKeys):null;" +
            "var info={url:String(url).split('?')[0],httpStatus:status,validos:vm,indicados:im};" +
            "if(/receiveReward/i.test(String(url))){window.__bauUltimaRespostaResgate={httpStatus:status};}" +
            "window.__bauUltimaRede=info;" +
            "var sig=JSON.stringify(info);" +
            "if(sig!==last){last=sig;console.log('[BAU-FLUTUANTE][REDE]',info);}" +
            "}catch(ignore){}" +
            "};" +
            "if(!window.__bauFetchObserved&&window.fetch){" +
            "window.__bauFetchObserved=true;" +
            "var origFetch=window.fetch;" +
            "window.fetch=function(){" +
            "var args=arguments;" +
            "return origFetch.apply(this,args).then(function(response){" +
            "try{" +
            "var req=args[0];" +
            "var url=typeof req==='string'?req:(req&&req.url)||'';" +
            "if(/treasure|chest|box|invite|subordinate|agent|popup|bonus|reward/i.test(url)){" +
            "response.clone().text().then(function(body){inspectResponse(url,response.status,body);}).catch(function(){});" +
            "}" +
            "}catch(ignore){}" +
            "return response;" +
            "});" +
            "};" +
            "}" +
            "if(!window.__bauXhrObserved&&window.XMLHttpRequest){" +
            "window.__bauXhrObserved=true;" +
            "var origOpen=XMLHttpRequest.prototype.open;" +
            "XMLHttpRequest.prototype.open=function(method,url){this.__bauUrl=url;return origOpen.apply(this,arguments);};" +
            "var origSend=XMLHttpRequest.prototype.send;" +
            "XMLHttpRequest.prototype.send=function(){" +
            "this.addEventListener('load',function(){" +
            "try{" +
            "var body=(this.responseType===''||this.responseType==='text')?this.responseText:this.response;" +
            "inspectResponse(this.__bauUrl||'',this.status,body);" +
            "}catch(ignore){}" +
            "});" +
            "return origSend.apply(this,arguments);" +
            "};" +
            "}" +
            "window.__lerEstadoReal=function(){" +
            "var t=(document.body&&document.body.innerText)||'';" +
            "var validMatch=t.match(/V[aá]lido\\s*[:：-]?\\s*(\\d+)\\s*pessoa(?:\\(s\\)|s)?/i);" +
            "var directMatch=t.match(/Meus\\s+subordinados\\s+diretos\\s*[:：-]?\\s*(\\d+)\\s*pessoa(?:\\(s\\)|s)?/i);" +
            "var validosDom=validMatch?parseInt(validMatch[1],10):null;" +
            "var indicadosDom=directMatch?parseInt(directMatch[1],10):null;" +
            "var rede=window.__bauUltimaRede||{};" +
            "var validosReais=(typeof rede.validos==='number')?rede.validos:validosDom;" +
            "var indicadosReais=(typeof rede.indicados==='number')?rede.indicados:indicadosDom;" +
            "return {" +
            "indicados:indicadosReais," +
            "validos:validosReais," +
            "temValidacaoVisivel:validMatch!==null," +
            "httpStatus:rede.httpStatus||null," +
            "endpoint:rede.url||null" +
            "};" +
            "};" +
            "return 'active';" +
            "}catch(e){return 'error:'+String(e&&e.message||e);}" +
            "})();";
        webView.evaluateJavascript(js, null);
    }

    private void ensureResgateBauScriptLoaded() {
        if (webView == null || resgateScriptLoaded) return;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(getAssets().open("acionar-resgate-bau.js"), StandardCharsets.UTF_8))) {
            StringBuilder source = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                source.append(line).append('\n');
            }
            webView.evaluateJavascript(source.toString(), result -> resgateScriptLoaded = true);
        } catch (Exception e) {
            android.util.Log.e("BAU-FLUTUANTE", "Falha ao carregar acionar-resgate-bau.js", e);
        }
    }

    private void validarEPrepararAbertura(int tentativa) {
        if (webView == null || isFinishing()) return;
        String checkJs =
            "(function(){" +
            "if(!window.__lerEstadoReal||!window.bauResgate||!window.bauResgate.localizar){" +
            "return JSON.stringify({ready:false});" +
            "}" +
            "var estado=window.__lerEstadoReal();" +
            "var loc=window.bauResgate.localizar('" + FILTRO_BAU + "');" +
            "return JSON.stringify({ready:true,estado:estado,loc:loc});" +
            "})();";

        webView.evaluateJavascript(checkJs, raw -> {
            if (isFinishing() || pageStatus == null) return;
            try {
                Object decoded = new JSONTokener(raw).nextValue();
                JSONObject root = new JSONObject(String.valueOf(decoded));
                boolean ready = root.optBoolean("ready", false);
                if (!ready) {
                    if (tentativa < 12) {
                        new Handler(Looper.getMainLooper()).postDelayed(
                            () -> validarEPrepararAbertura(tentativa + 1), 500);
                    } else {
                        pageStatus.setText("Scripts de validação não ficaram prontos na página.");
                    }
                    return;
                }

                JSONObject estado = root.optJSONObject("estado");
                JSONObject loc = root.optJSONObject("loc");
                boolean validosIdentificados = estado != null
                    && estado.has("validos") && !estado.isNull("validos");
                boolean indicadosIdentificados = estado != null
                    && estado.has("indicados") && !estado.isNull("indicados");
                int validos = validosIdentificados ? estado.optInt("validos") : -1;
                int indicados = indicadosIdentificados ? estado.optInt("indicados") : -1;
                int totalAlvos = loc != null ? loc.optInt("total", 0) : 0;
                boolean alvoPronto = loc != null && loc.optBoolean("alvoPronto", false);
                String resumo = loc != null ? loc.optString("resumoAlvo", "Alvo sem descrição") : "Alvo sem descrição";

                if (!validosIdentificados) {
                    pageStatus.setText("Não foi possível identificar a quantidade de pessoas válidas. "
                        + "A página/API não apresentou esse dado; nenhum zero foi presumido. "
                        + (indicadosIdentificados
                            ? "Indicados detectados: " + indicados + "."
                            : "Quantidade de indicados não identificada.")
                        + " Atualize a página e tente novamente.");
                    return;
                }

                if (validos < 1) {
                    pageStatus.setText("A plataforma informa Válido " + validos
                        + (indicadosIdentificados ? " de " + indicados + " indicado(s)." :
                            "; total de indicados não identificado.")
                        + " Não vou bloquear a tentativa no aplicativo: somente a resposta do servidor pode aprovar ou negar o prêmio.");
                }

                if (totalAlvos != 1 || !alvoPronto) {
                    pageStatus.setText("Alvo inválido ou não único (encontrados: " + totalAlvos + ").");
                    return;
                }

                new AlertDialog.Builder(this)
                    .setTitle("Confirmar abertura do baú")
                    .setMessage("Subordinados válidos detectados: " + validos
                        + "\nAlvo: " + resumo
                        + "\n\nDeseja enviar o clique real para abrir?")
                    .setNegativeButton("CANCELAR", (dialog, which) -> {
                        if (pageStatus != null) {
                            pageStatus.setText("Abertura cancelada pelo usuário.");
                        }
                    })
                    .setPositiveButton("CONFIRMAR ABERTURA", (dialog, which) -> {
                        dispararEVerificarRetornoReal();
                    })
                    .show();
            } catch (Exception e) {
                pageStatus.setText("Falha ao ler validação real da página.");
            }
        });
    }

    private void dispararEVerificarRetornoReal() {
        if (webView == null) return;
        if (pageStatus != null) {
            pageStatus.setText("Enviando clique real e aguardando resposta da plataforma...");
        }
        webView.evaluateJavascript(
            "window.__bauUltimaRespostaResgate=null;JSON.stringify(window.bauResgate.acionar(true,'" + FILTRO_BAU + "'))",
            actionRaw -> {
                try {
                    Object actionDecoded = new JSONTokener(actionRaw).nextValue();
                    JSONObject action = new JSONObject(String.valueOf(actionDecoded));
                    if (!action.optBoolean("acionado", false)) {
                        if (pageStatus != null) {
                            pageStatus.setText("A plataforma não recebeu a tentativa: "
                                + action.optString("motivo", "alvo não disponível") + ".");
                        }
                        return;
                    }
                    if (pageStatus != null) {
                        pageStatus.setText("Tentativa enviada ao botão da plataforma. Aguardando decisão do servidor...");
                    }
                } catch (Exception e) {
                    if (pageStatus != null) {
                        pageStatus.setText("Não foi possível confirmar o envio ao botão da plataforma.");
                    }
                    return;
                }

                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (webView == null || isFinishing() || pageStatus == null) return;
                    webView.evaluateJavascript(
                        "JSON.stringify({estado:window.__lerEstadoReal?window.__lerEstadoReal():null,resgate:window.__bauUltimaRespostaResgate||null})",
                        postRaw -> {
                            try {
                                Object decoded = new JSONTokener(postRaw).nextValue();
                                JSONObject post = new JSONObject(String.valueOf(decoded));
                                JSONObject resgate = post.optJSONObject("resgate");
                                int statusHttp = resgate != null ? resgate.optInt("httpStatus", 0) : 0;
                                JSONObject est = post.optJSONObject("estado");
                                Object validosDepois = est != null && est.has("validos")
                                    ? est.opt("validos") : "não identificado";
                                pageStatus.setText("Clique enviado | Resposta do endpoint de resgate: "
                                    + (statusHttp > 0 ? "HTTP " + statusHttp : "não detectada")
                                    + " | Válidos: " + validosDepois
                                    + ". HTTP 200, sozinho, não confirma aprovação nem crédito do prêmio.");
                            } catch (Exception e) {
                                pageStatus.setText("Tentativa enviada. A aprovação do prêmio ainda depende da confirmação exibida pela plataforma.");
                            }
                        });
                }, 1500);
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
        active.runOnUiThread(() -> {
            String currentUrl = active.webView.getUrl();
            if (currentUrl == null || currentUrl.equals("about:blank")
                || active.webView.getProgress() < 100) {
                active.pendingTreasureOpen = true;
                if (active.pageStatus != null) {
                    active.pageStatus.setText("Aguardando carregamento da plataforma...");
                }
            } else {
                active.openTreasureInCurrentOrigin();
            }
        });
    }

    private boolean isTreasurePage(String url) {
        try {
            if (url == null) return false;
            Uri uri = Uri.parse(url);
            String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase();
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
            if (webView.getUrl() != null && !"about:blank".equals(webView.getUrl())) {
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
