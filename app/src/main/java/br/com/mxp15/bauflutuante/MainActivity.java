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
import android.text.TextUtils;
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
        pageStatus.setTextSize(11);
        pageStatus.setGravity(Gravity.CENTER_VERTICAL);
        pageStatus.setSingleLine(true);
        pageStatus.setMaxLines(1);
        pageStatus.setEllipsize(TextUtils.TruncateAt.END);
        pageStatus.setPadding(dp(10), dp(4), dp(10), dp(4));
        pageStatus.setBackgroundColor(0xFF303030);
        pageStatus.setText("Preparando plataforma...");
        layout.addView(pageStatus, new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(34)
        ));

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
                    pageStatus.setText("Carregando plataforma...");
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
                        pageStatus.setText("Treasure Box pronto · escolha um baú e toque nele.");
                    }
                    // Não reabre a rota nem dispara cliques ao terminar o carregamento.
                    // A interação com o baú fica exclusivamente sob controle do usuário.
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
                pageStatus.setText("Abrindo Treasure Box · atividade " + activityId);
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
            "var KEY='__bau_hist_v2';" +
            "var history=[];try{history=JSON.parse(sessionStorage.getItem(KEY)||'[]');if(!Array.isArray(history))history=[];}catch(ignore){}" +
            "window.__bauHistoricoRede=history;" +
            "window.__bauUltimaRede=null;" +
            "window.__bauUltimaRespostaResgate=null;" +
            "var safePath=function(raw){try{var u=new URL(String(raw||''),location.href);return u.origin+u.pathname;}catch(e){return String(raw||'').split('?')[0].slice(0,180);}};" +
            "var relevant=function(raw){return /treasure|chest|box|invite|subordinate|agent|popup|bonus|reward/i.test(String(raw||''));};" +
            "var publish=function(){try{sessionStorage.setItem(KEY,JSON.stringify(window.__bauHistoricoRede.slice(-20)));}catch(ignore){}" +
            "var last=window.__bauHistoricoRede.length?window.__bauHistoricoRede[window.__bauHistoricoRede.length-1]:null;" +
            "if(window.BauBridge&&window.BauBridge.status&&last){var label=last.method==='USER_TAP'?'último toque em '+String(last.url||'').replace(/^https?:\\/\\/[^/]+/,'').slice(0,42):( /receivereward/i.test(last.url||'')?'resposta do resgate': 'atividade de rede');var detail=last.httpStatus?' · HTTP '+last.httpStatus:'';if(last.code!==null&&last.code!==undefined)detail+=' · código '+String(last.code).slice(0,18);window.BauBridge.status('Monitor ativo · '+label+detail);}};" +
            "var add=function(item){window.__bauHistoricoRede.push(item);if(window.__bauHistoricoRede.length>20)window.__bauHistoricoRede.shift();publish();};" +
            "var parseResponse=function(body){var parsed=null;try{parsed=typeof body==='object'&&body!==null?body:JSON.parse(String(body||''));}catch(ignore){}" +
            "var code=parsed&&parsed.code!==undefined?parsed.code:(parsed&&parsed.errCode!==undefined?parsed.errCode:null);" +
            "var msg=parsed&&(parsed.message||parsed.msg||parsed.error||parsed.errMsg)||'';" +
            "return {code:code,message:String(msg).replace(/<[^>]*>/g,' ').replace(/\\s+/g,' ').slice(0,120)};};" +
            "var begin=function(method,url){if(!relevant(url))return null;var item={id:String(Date.now())+'_'+Math.random().toString(36).slice(2,7),method:String(method||'GET').toUpperCase().slice(0,12),url:safePath(url),stage:'ENVIADA',httpStatus:null,code:null,message:'',time:Date.now()};add(item);return item.id;};" +
            "var finish=function(id,status,body,stage){if(!id)return;var info=parseResponse(body);var item=window.__bauHistoricoRede.find(function(x){return x.id===id;});if(!item)return;item.stage=stage||'RESPOSTA';item.httpStatus=status||0;item.code=info.code;item.message=info.message;window.__bauUltimaRede=item;if(/receivereward/i.test(item.url))window.__bauUltimaRespostaResgate=item;publish();};" +
            "if(!window.__bauFetchObserved&&window.fetch){" +
            "window.__bauFetchObserved=true;var origFetch=window.fetch;" +
            "window.fetch=function(input,init){var raw=typeof input==='string'?input:(input&&input.url)||'';var method=(init&&init.method)||(input&&input.method)||'GET';var id=begin(method,raw);var p=origFetch.apply(this,arguments);" +
            "if(id){p.then(function(response){try{response.clone().text().then(function(body){finish(id,response.status,body,'RESPOSTA');}).catch(function(){finish(id,response.status,'','RESPOSTA (corpo indisponível)');});}catch(e){finish(id,response.status,'','RESPOSTA');}}).catch(function(err){finish(id,0,String(err&&err.message||err),'FALHA DE REDE');});}return p;};}" +
            "if(!window.__bauXhrObserved&&window.XMLHttpRequest){" +
            "window.__bauXhrObserved=true;var origOpen=XMLHttpRequest.prototype.open;var origSend=XMLHttpRequest.prototype.send;" +
            "XMLHttpRequest.prototype.open=function(method,url){this.__bauMethod=method;this.__bauRawUrl=url;return origOpen.apply(this,arguments);};" +
            "XMLHttpRequest.prototype.send=function(){var xhr=this;var id=begin(xhr.__bauMethod,xhr.__bauRawUrl);" +
            "if(id){xhr.addEventListener('load',function(){var body='';try{body=(xhr.responseType===''||xhr.responseType==='text')?xhr.responseText:xhr.response;}catch(ignore){}finish(id,xhr.status,body,'RESPOSTA');});" +
            "xhr.addEventListener('error',function(){finish(id,0,'Erro de rede','FALHA DE REDE');});" +
            "xhr.addEventListener('timeout',function(){finish(id,0,'Tempo esgotado','TIMEOUT');});" +
            "xhr.addEventListener('abort',function(){finish(id,0,'Requisição cancelada','CANCELADA');});}" +
            "return origSend.apply(this,arguments);};}" +
            "if(!window.__bauTrustedPointerObserved){" +
            "window.__bauTrustedPointerObserved=true;window.__bauLastPointerLog=null;" +
            "var describeNode=function(n){if(!n||n.nodeType!==1)return null;var tag=String(n.tagName||'').toLowerCase();var id=n.id?'#'+String(n.id).slice(0,40):'';var cls='';try{cls=String(n.className&&n.className.baseVal!==undefined?n.className.baseVal:n.className||'').trim().split(/\\s+/).filter(Boolean).slice(0,4).join('.');}catch(ignore){}" +
            "var role=n.getAttribute&&n.getAttribute('role')||'';var aria=n.getAttribute&&n.getAttribute('aria-label')||'';var data=[];try{for(var i=0;i<n.attributes.length;i++){var a=n.attributes[i];if(/^data-(id|type|name|key|index|status)$/i.test(a.name))data.push(a.name+'='+String(a.value).slice(0,35));}}catch(ignore){}" +
            "var txt=String(aria||n.innerText||n.textContent||'').replace(/\\s+/g,' ').trim().slice(0,55);var rect=null;try{var b=n.getBoundingClientRect();rect={x:Math.round(b.x),y:Math.round(b.y),w:Math.round(b.width),h:Math.round(b.height)};}catch(ignore){}" +
            "return {node:tag+id+(cls?'.'+cls:''),role:role,aria:aria.slice(0,50),text:txt,data:data,rect:rect};};" +
            "var recordTouch=function(ev,source){if(!ev||!ev.isTrusted)return;var now=Date.now();var x=Number(ev.clientX)||0;var y=Number(ev.clientY)||0;var prev=window.__bauLastPointerLog;" +
            "if(source==='click'&&prev&&now-prev.time<900&&Math.abs(x-prev.x)<8&&Math.abs(y-prev.y)<8)return;" +
            "var nodes=[];try{var p=typeof ev.composedPath==='function'?ev.composedPath():[];if(!p.length){var n=ev.target;while(n&&n.nodeType===1&&nodes.length<6){nodes.push(describeNode(n));n=n.parentElement;}}else{for(var j=0;j<p.length&&nodes.length<6;j++){var item=describeNode(p[j]);if(item)nodes.push(item);}}}catch(ignore){}" +
            "var entry={id:'tap_'+now+'_'+source,method:'USER_TAP',url:safePath(location.href),stage:'TOQUE MANUAL ('+source+')',httpStatus:null,code:null,message:'Coordenadas '+x+','+y+' | pointer='+String(ev.pointerType||'')+' | cadeia DOM: '+JSON.stringify(nodes).slice(0,1100),time:now,coords:{x:x,y:y},trusted:true,nodes:nodes};" +
            "window.__bauLastPointerLog={time:now,x:x,y:y};add(entry);};" +
            "document.addEventListener('pointerup',function(ev){recordTouch(ev,'pointerup');},true);" +
            "document.addEventListener('click',function(ev){recordTouch(ev,'click');},true);}" +
            "window.__lerEstadoReal=function(){var t=(document.body&&document.body.innerText)||'';var validMatch=t.match(/V[aá]lido\\s*[:：-]?\\s*(\\d+)\\s*pessoa(?:\\(s\\)|s)?/i);var directMatch=t.match(/Meus\\s+subordinados\\s+diretos\\s*[:：-]?\\s*(\\d+)\\s*pessoa(?:\\(s\\)|s)?/i);return {indicados:directMatch?parseInt(directMatch[1],10):null,validos:validMatch?parseInt(validMatch[1],10):null,temValidacaoVisivel:validMatch!==null,ultimaRespostaResgate:window.__bauUltimaRespostaResgate||null,historico:window.__bauHistoricoRede.slice(-8)};};" +
            "publish();return 'active';" +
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
            webView.evaluateJavascript(source.toString(), result -> {
                resgateScriptLoaded = result != null && !result.equals("null");
                if (resgateScriptLoaded && isTreasurePage(webView.getUrl())) {
                    inspectTreasureCandidates();
                }
            });
        } catch (Exception e) {
            android.util.Log.e("BAU-FLUTUANTE", "Falha ao carregar acionar-resgate-bau.js", e);
        }
    }

    private void inspectTreasureCandidates() {
        if (webView == null || pageStatus == null || !resgateScriptLoaded) return;
        webView.evaluateJavascript(
            "(function(){try{return JSON.stringify(window.bauResgate.estado());}"
                + "catch(e){return JSON.stringify({erro:String(e)});}})();",
            raw -> {
                if (isFinishing() || pageStatus == null) return;
                try {
                    Object decoded = new JSONTokener(raw).nextValue();
                    JSONObject root = new JSONObject(String.valueOf(decoded));
                    JSONObject busca = root.optJSONObject("busca");
                    int total = busca != null ? busca.optInt("total", 0) : 0;
                    int habilitados = busca != null ? busca.optInt("habilitados", 0) : 0;
                    if (habilitados == 1) {
                        pageStatus.setText("Treasure Box pronto · 1 baú identificado · toque nele.");
                    } else if (habilitados > 1) {
                        pageStatus.setText("Treasure Box pronto · " + habilitados
                            + " opções · escolha manualmente.");
                    } else {
                        pageStatus.setText("Treasure Box aberto · escolha um baú na página.");
                    }
                } catch (Exception e) {
                    pageStatus.setText("Treasure Box aberto · interação manual disponível.");
                }
            }
        );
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
            pageStatus.setText("Abrindo a página oficial do baú. Depois toque no baú desejado dentro da plataforma.");
        }
        // Não dispara clique JavaScript sintético nem solicita prêmio.
        // O usuário realiza o toque no controle oficial e o servidor valida.
        openTreasureInCurrentOrigin();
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
