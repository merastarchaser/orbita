package app.orbita.mobile;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.webkit.*;
import android.view.*;
import app.orbita.core.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.nio.charset.StandardCharsets;

/** Native storage / SAF boundary. UI assets are bundled and cannot navigate to remote code. */
public final class MainActivity extends Activity {
    private WebView web;private LedgerStore db;private final ExecutorService io=Executors.newSingleThreadExecutor();
    private JSONObject staged;private String exportBody;private String importCurrency="USD";private boolean ready=false;
    private final BroadcastReceiver refresh=new BroadcastReceiver(){public void onReceive(Context c,Intent i){if(ready)web.evaluateJavascript("window.reloadData&&reloadData()",null);}};
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,this::handleBack);db=new LedgerStore(this);web=new WebView(this);android.widget.FrameLayout host=new android.widget.FrameLayout(this);host.setBackgroundColor(android.graphics.Color.rgb(11,17,24));host.addView(web,new android.widget.FrameLayout.LayoutParams(-1,-1));setContentView(host);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        web.setBackgroundColor(android.graphics.Color.rgb(11,17,24));
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(host,(v,in)->{int types=androidx.core.view.WindowInsetsCompat.Type.systemBars()|androidx.core.view.WindowInsetsCompat.Type.displayCutout();androidx.core.graphics.Insets bar=in.getInsets(types);v.setPadding(bar.left,bar.top,bar.right,bar.bottom);return new androidx.core.view.WindowInsetsCompat.Builder(in).setInsets(types,androidx.core.graphics.Insets.NONE).build();});
        WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(false);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setJavaScriptCanOpenWindowsAutomatically(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setGeolocationEnabled(false);
        CookieManager.getInstance().setAcceptCookie(false);
        web.addJavascriptInterface(new Bridge(),"OrbitaNative");
        web.setWebViewClient(new WebViewClient(){
            public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
            public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                Uri u=r.getUrl();if(!"https".equals(u.getScheme())||!"orbita.local".equals(u.getHost()))return blocked();
                String path=u.getPath();String file=path==null?"":path.substring(path.lastIndexOf('/')+1);if(file.isEmpty())file="index.html";
                if(!Arrays.asList("index.html","app.js","budget-ui.js","style.css","icon.svg").contains(file))return blocked();
                String mime=file.endsWith(".css")?"text/css":file.endsWith(".js")?"application/javascript":file.endsWith(".svg")?"image/svg+xml":"text/html";
                try{return new WebResourceResponse(mime,"UTF-8",getAssets().open(file));}catch(IOException e){AppLog.error("ASSET",e);return blocked();}
            }
            private WebResourceResponse blocked(){return new WebResourceResponse("text/plain","UTF-8",403,"Forbidden",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));}
            public void onPageFinished(WebView v,String url){ready=true;}
            public void onReceivedError(WebView v,WebResourceRequest r,WebResourceError e){AppLog.error("WEB_RESOURCE",null);}
        });
        web.setWebChromeClient(new WebChromeClient(){public boolean onConsoleMessage(ConsoleMessage m){if(m.messageLevel()==ConsoleMessage.MessageLevel.ERROR)AppLog.error("UI_ERROR_LINE_"+m.lineNumber(),null);else if(m.messageLevel()==ConsoleMessage.MessageLevel.WARNING)AppLog.warn("UI_WARN_LINE_"+m.lineNumber(),null);return true;}});
        web.loadUrl("https://orbita.local/index.html");
        androidx.core.content.ContextCompat.registerReceiver(this,refresh,new IntentFilter("app.orbita.REFRESH"),androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
        io.execute(()->{updateSystemTheme();SyncEngine.config(this,db);});
    }
    private JSONObject appSnapshot()throws JSONException{return db.snapshot().put("notificationsAllowed",BudgetNotifier.allowed(this)).put("openBudgetCurrency",getIntent().getStringExtra("budgetCurrency"));}
    private void checkBudgets(boolean requestPermission){
        try{
            boolean opted=db.pref("budgetNotifications","1").equals("1");
            if(requestPermission&&opted&&Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                runOnUiThread(()->requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},44));
            }else BudgetNotifier.check(this,db);
        }catch(Exception e){AppLog.warn("BUDGET_CHECK",e);}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(request,permissions,grants);if(request==44)io.execute(()->{BudgetNotifier.check(this,db);if(ready)runOnUiThread(()->web.evaluateJavascript("window.reloadData&&reloadData()",null));});
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);String currency=intent.getStringExtra("budgetCurrency");
        if(ready&&currency!=null)web.evaluateJavascript("if(data.currencies.some(c=>c.code==="+JSONObject.quote(currency)+")){selected="+JSONObject.quote(currency)+";navigate('dashboard');}",null);
    }
    private void updateSystemTheme(){
        String theme=db.pref("theme","dark");boolean light=theme.equals("light")||(theme.equals("system")&&(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_NO);
        runOnUiThread(()->{if(isDestroyed())return;int color=android.graphics.Color.parseColor(light?"#F2F5F0":"#0B1118");web.setBackgroundColor(color);((android.view.View)web.getParent()).setBackgroundColor(color);androidx.core.view.WindowInsetsControllerCompat controller=androidx.core.view.WindowCompat.getInsetsController(getWindow(),getWindow().getDecorView());controller.setAppearanceLightStatusBars(light);controller.setAppearanceLightNavigationBars(light);});
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration configuration){super.onConfigurationChanged(configuration);updateSystemTheme();if(ready)web.evaluateJavascript("window.applyTheme&&applyTheme()",null);}
    @Override protected void onResume(){super.onResume();if(db!=null)io.execute(()->checkBudgets(false));if(ready)web.evaluateJavascript("window.reloadData&&reloadData()",null);}
    private void reply(String id,boolean ok,Object result){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;try{JSONObject o=new JSONObject().put("ok",ok).put(ok?"data":"error",result);web.evaluateJavascript("window.nativeResult("+JSONObject.quote(id)+","+o+")",null);}catch(JSONException e){AppLog.error("BRIDGE_REPLY",e);}});}
    private void event(String name,Object value){runOnUiThread(()->{if(isDestroyed())return;web.evaluateJavascript("window.nativeEvent("+JSONObject.quote(name)+","+String.valueOf(value)+")",null);});}
    public final class Bridge {
        @JavascriptInterface public void call(String id,String action,String body){
            if(body.length()>8*1024*1024){reply(id,false,"size");return;}
            io.execute(()->{try{
                JSONObject p=new JSONObject(body);Object data=new JSONObject();
                switch(action){
                    case "snapshot":data=appSnapshot().put("systemLanguage",getResources().getConfiguration().getLocales().get(0).getLanguage());break;
                    case "save":db.save(p,false,false);checkBudgets(false);data=appSnapshot();break;
                    case "delete":db.delete(Finance.id(p.getString("id")));checkBudgets(false);data=appSnapshot();break;
                    case "budgetSave":db.budget(p);checkBudgets(p.optBoolean("requestPermission",false));data=appSnapshot();break;
                    case "budgetDelete":db.removeBudget(p.getString("currency"),p.getString("period"));checkBudgets(false);data=appSnapshot();break;
                    case "notificationPermission":db.putPref("budgetNotifications","1");checkBudgets(true);data=appSnapshot();break;
                    case "category":db.category(p);SyncEngine.config(MainActivity.this,db);data=appSnapshot();break;
                    case "currency":db.currency(p);SyncEngine.config(MainActivity.this,db);data=appSnapshot();break;
                    case "preference":db.putPref(p.getString("key"),p.getString("value"));updateSystemTheme();checkBudgets(false);SyncEngine.config(MainActivity.this,db);data=appSnapshot();break;
                    case "import":importCurrency=Finance.code(p.getString("currency"));db.decimals(importCurrency);runOnUiThread(()->{Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/csv","text/plain","text/comma-separated-values","application/octet-stream"});startActivityForResult(intent,10);});break;
                    case "importConfirm":if(staged==null)throw new IllegalArgumentException("import_expired");Transfer.apply(db,staged,true);staged=null;db.putPref("onboarded","1");updateSystemTheme();checkBudgets(false);SyncEngine.config(MainActivity.this,db);data=appSnapshot();break;
                    case "importCancel":staged=null;break;
                    case "export":exportBody=p.getString("format").equals("csv")?Transfer.csv(db):Transfer.json(db);chooseExport(p.getString("format"));break;
                    case "logs":data=AppLog.readBundle();break;
                    case "requestWearLogs":SyncEngine.requestLogs(MainActivity.this);break;
                    case "exportLogs":exportBody=AppLog.readBundle();chooseExport("log");break;
                    case "rates":String base=Finance.code(p.getString("base"));Exchange.refresh(db,base);data=appSnapshot();break;
                    case "openLink":String link=Finance.link(p.getString("link"));runOnUiThread(()->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE));}catch(Exception e){AppLog.warn("OPEN_LINK",e);event("failure",JSONObject.quote("link"));}});break;
                    default:throw new IllegalArgumentException("action");
                }reply(id,true,data);
            }catch(Exception e){AppLog.warn("ACTION_"+action.toUpperCase(Locale.ROOT),e);reply(id,false,errorCode(e));}});
        }
    }
    private String errorCode(Exception e){if(e instanceof java.net.UnknownHostException||e instanceof java.net.SocketTimeoutException||e instanceof IOException)return "network";String m=e.getMessage();return m!=null&&m.matches("[a-z_]{1,40}")?m:"validation";}
    private void chooseExport(String format){runOnUiThread(()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(format.equals("json")?"application/json":format.equals("csv")?"text/csv":"text/plain").putExtra(Intent.EXTRA_TITLE,"orbita-"+java.time.LocalDate.now()+"."+format);startActivityForResult(i,11);});}
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();
        io.execute(()->{try{
            if(request==10){
                String content;try(InputStream in=getContentResolver().openInputStream(uri);ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    if(in==null)throw new IOException("file");byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>8*1024*1024)throw new IllegalArgumentException("size");}content=new String(out.toByteArray(),StandardCharsets.UTF_8);
                }
                staged=Transfer.parse(content,importCurrency);JSONObject summary=Transfer.apply(db,staged,false);event("importPreview",summary);
            }else if(request==11){
                if(exportBody==null)throw new IllegalStateException("export_expired");try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("file");out.write(exportBody.getBytes(StandardCharsets.UTF_8));}exportBody=null;event("exported","{}");
            }
        }catch(Exception e){staged=null;AppLog.error("FILE_TRANSFER",e);event("failure",JSONObject.quote(errorCode(e)));}});
    }
    private void handleBack(){if(ready)web.evaluateJavascript("window.back?window.back():false",r->{if("false".equals(r))finish();});else finish();}
    // API 29–32 legacy back; API 33+ uses the registered OnBackInvokedCallback.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed(){handleBack();}
    @Override protected void onDestroy(){unregisterReceiver(refresh);web.removeJavascriptInterface("OrbitaNative");web.destroy();io.execute(()->db.close());io.shutdown();super.onDestroy();}
}
