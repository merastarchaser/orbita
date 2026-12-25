package app.orbita.mobile;

import android.app.*;
import android.content.*;
import android.os.*;
import android.database.sqlite.SQLiteDatabase;
import android.webkit.WebView;
import app.orbita.core.*;
import org.json.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.concurrent.*;

/** Isolated emulator verification. All sample records are synthetic. Never runs on a physical device. */
public final class VerificationRunner extends Instrumentation {
    private Bundle args;private final JSONArray checks=new JSONArray();
    public void onCreate(Bundle arguments){super.onCreate(arguments);args=arguments==null?new Bundle():arguments;start();}
    private void check(boolean value,String name)throws Exception{if(!value)throw new AssertionError(name);checks.put(new JSONObject().put("check",name).put("status","PASS"));}
    private JSONObject expense(String id,String amount,String category,String date)throws Exception{return new JSONObject().put("id",id).put("name","Synthetic expense "+id).put("description","Fictional verification record").put("amount",amount).put("currency","USD").put("category_id",category).put("date",date).put("link","");}
    private JSONObject budget(String period,String amount)throws Exception{return new JSONObject().put("currency","USD").put("period",period).put("amount",amount).put("enabled",true);}
    @Override public void onStart(){Bundle out=new Bundle();try{
        if(args.getString("mode","").equals("smoke")){smoke();out.putString("status","PASS");out.putString("checks",checks.toString(2));finish(Activity.RESULT_OK,out);return;}
        if(!Build.PRODUCT.contains("sdk")&&!Build.FINGERPRINT.contains("generic"))throw new IllegalStateException("Emulator required; physical databases are never reset");
        if(args.getString("mode","verify").equals("capture"))capture();else{domain();migration();ui();}
        out.putString("status","PASS");out.putString("checks",checks.toString(2));finish(Activity.RESULT_OK,out);
    }catch(Throwable e){out.putString("status","FAIL");out.putString("failure",android.util.Log.getStackTraceString(e));out.putString("checks",checks.toString());finish(Activity.RESULT_CANCELED,out);}}
    /** Physical-device safe: exercises only uniquely named temporary databases; live data is read-only. */
    private void smoke()throws Exception{
        Context c=getTargetContext();String source="compat-"+java.util.UUID.randomUUID()+".db",target="compat-"+java.util.UUID.randomUUID()+".db";
        long liveBefore;try(LedgerStore live=new LedgerStore(c)){liveBefore=live.count("SELECT count(*) FROM expenses");}
        try(LedgerStore db=new LedgerStore(c,source);LedgerStore copy=new LedgerStore(c,target)){
            String month=YearMonth.now().toString();db.putPref("language","en");db.putPref("theme","light");db.putPref("dashboardOrder","recent,trend,categories,overview");
            check(db.pref("dashboardOrder","").startsWith("recent"),"Compatible preference and dashboard-order validation");
            db.save(expense("compat-one","7.25","food",month+"-01"),false,false);db.save(expense("compat-two","2.75","transport",month+"-02"),false,false);
            check(db.count("SELECT count(*) FROM expenses WHERE deleted=0")==2,"Temporary expense writes persist");
            db.budget(budget("*","8.00"));JSONObject alert=BudgetEngine.evaluate(db,"USD",month);
            check(alert.getString("spent").equals("10.00")&&alert.getString("severity").equals("red"),"Exact totals and budget warning work on device API");
            Transfer.apply(copy,Transfer.parse(Transfer.csv(db),"USD"),true);check(copy.exists("compat-one"),"CSV backup round-trip works on device API");
            Transfer.apply(copy,Transfer.parse(Transfer.json(db),"USD"),true);check(copy.rows("budgets").length()==1,"JSON backup round-trip includes limits");
            db.budget(budget(month,"").put("enabled",false));check(!BudgetEngine.evaluate(db,"USD",month).getBoolean("alert"),"Monthly no-limit exception remains compatible");
            db.delete("compat-one");check(db.count("SELECT count(*) FROM expenses WHERE deleted=0")==1,"Temporary expense deletion remains compatible");
        }finally{c.deleteDatabase(source);c.deleteDatabase(target);}
        Activity a=startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));WebView web=web(a);
        waitJs(web,"typeof api==='function'&&document.body.textContent.includes('Órbita')");check(true,"Native activity and bundled JavaScript start on device WebView");
        async(web,"window.__compatSnapshot=await api('snapshot',{})");check(Boolean.TRUE.equals(js(web,"Array.isArray(window.__compatSnapshot.expenses)&&Array.isArray(window.__compatSnapshot.budgets)")),"WebView native bridge returns SQLite snapshot");
        check(Boolean.TRUE.equals(js(web,"document.documentElement.scrollWidth<=innerWidth+1")),"Tablet interface fits the available width");
        try(LedgerStore live=new LedgerStore(c)){check(live.count("SELECT count(*) FROM expenses")==liveBefore,"Smoke checks preserve all live expense records");}
        runOnMainSync(a::finish);
    }
    private void domain()throws Exception{
        Context c=getTargetContext();c.deleteDatabase("budget-verification.db");c.deleteDatabase("budget-roundtrip.db");
        try(LedgerStore db=new LedgerStore(c,"budget-verification.db");LedgerStore copy=new LedgerStore(c,"budget-roundtrip.db")){
            String month=YearMonth.now().toString();db.putPref("language","en");db.save(expense("one","75.00","food",month+"-02"),false,false);db.save(expense("two","45.00","transport",month+"-03"),false,false);
            check(!BudgetEngine.evaluate(db,"USD",month).getBoolean("alert"),"No limit means no warning");
            db.budget(budget("*","100.00"));JSONObject context=BudgetEngine.evaluate(db,"USD",month);
            check(context.getBoolean("alert")&&context.getString("severity").equals("red"),"Exactly twenty percent excess is red");
            check(BudgetEngine.severity(new BigDecimal("119.99"),new BigDecimal("100")).equals("yellow"),"Nineteen point ninety-nine percent remains yellow");
            check(BudgetEngine.severity(new BigDecimal("100"),new BigDecimal("100")).equals("none"),"Exactly the limit produces no warning");
            check(BudgetEngine.severity(new BigDecimal("100.01"),new BigDecimal("100")).equals("yellow"),"Small positive excess is yellow");
            check(BudgetEngine.severity(new BigDecimal("999999999999999.99"),new BigDecimal("0.01")).equals("red"),"Large amounts retain exact severity");
            check(context.getString("tipKey").equals("food")&&context.getJSONArray("topCategories").getJSONObject(0).getString("id").equals("food"),"Advice follows the largest category");
            db.budget(budget(month,"200.00"));check(!BudgetEngine.evaluate(db,"USD",month).getBoolean("alert"),"Monthly limit overrides general limit");
            db.budget(budget(month,"").put("enabled",false));check(!BudgetEngine.evaluate(db,"USD",month).getBoolean("enabled"),"Disabled monthly exception suppresses general limit");
            String json=Transfer.json(db),csv=Transfer.csv(db);Transfer.apply(copy,Transfer.parse(json,"USD"),true);check(!BudgetEngine.evaluate(copy,"USD",month).getBoolean("enabled"),"JSON round-trip preserves disabled limits");
            copy.removeBudget("USD",month);Transfer.apply(copy,Transfer.parse(csv,"USD"),true);check(!BudgetEngine.evaluate(copy,"USD",month).getBoolean("enabled"),"CSV round-trip preserves disabled limits");
            db.removeBudget("USD",month);check(BudgetEngine.evaluate(db,"USD",month).getString("severity").equals("red"),"Removing monthly override falls back to general");
            db.budget(budget("*","150.00"));check(!BudgetEngine.evaluate(db,"USD",month).getBoolean("alert"),"Editing general limit recomputes warning");
            db.removeBudget("USD","*");check(!BudgetEngine.evaluate(db,"USD",month).getBoolean("alert"),"Deleting final limit removes warning");
            db.budget(budget("*","100.00"));check(!BudgetEngine.evaluate(db,"EUR",month).getBoolean("alert"),"Different currencies are never mixed");
            db.delete("one");check(!BudgetEngine.evaluate(db,"USD",month).getBoolean("alert"),"Deleted expenses do not contribute");
            db.save(expense("three","100.00","transport",month+"-04"),false,false);check(BudgetEngine.evaluate(db,"USD",month).getString("tipKey").equals("transport"),"Advice updates when dominant category changes");
            db.save(expense("future","1.00","other",YearMonth.now().plusMonths(1)+"-01"),false,false);check(BudgetEngine.activeMonth(db,"USD",YearMonth.now()).equals(month),"Current month takes priority; future expenses do not trigger early warning");
            String previous=YearMonth.now().minusMonths(1).toString();db.save(expense("old","35.00","other",previous+"-01").put("currency","EUR"),false,false);check(BudgetEngine.activeMonth(db,"EUR",YearMonth.now()).equals(previous),"Latest entered past month is fallback");
            boolean invalid=false;try{db.budget(budget("*","0"));}catch(Exception e){invalid=true;}check(invalid,"Zero limit is rejected; absence is represented by no rule");
            invalid=false;try{db.budget(budget("2030-13","100.00"));}catch(Exception e){invalid=true;}check(invalid,"Invalid month is rejected");
            JSONObject legacy=new JSONObject().put("schemaVersion",1).put("expenses",new JSONArray().put(expense("legacy","7.00","other",month+"-01")));Transfer.apply(db,legacy,true);check(db.exists("legacy"),"Version-one JSON remains importable");
            if(Build.VERSION.SDK_INT>=33){try(android.os.ParcelFileDescriptor command=getUiAutomation().executeShellCommand("pm grant app.orbita.ledger android.permission.POST_NOTIFICATIONS");java.io.InputStream in=new android.os.ParcelFileDescriptor.AutoCloseInputStream(command)){in.readAllBytes();}}
            BudgetNotifier.check(c,db);Thread.sleep(350);NotificationManager manager=c.getSystemService(NotificationManager.class);
            check(manager.getActiveNotifications().length==1,"Exceeded limit posts a native notification");
            Notification notification=manager.getActiveNotifications()[0].getNotification();android.graphics.Bitmap picture=(android.graphics.Bitmap)notification.extras.getParcelable(Notification.EXTRA_PICTURE);
            check(picture!=null&&picture.getPixel(10,180)!=picture.getPixel(940,180),"Expanded notification contains a real severity gradient");
            manager.cancelAll();BudgetNotifier.check(c,db);Thread.sleep(200);check(manager.getActiveNotifications().length==0,"Same daily alert is not reposted after dismissal");
            db.budget(budget("*","140.00"));BudgetNotifier.check(c,db);Thread.sleep(250);check(manager.getActiveNotifications().length==1&&manager.getActiveNotifications()[0].getNotification().color==android.graphics.Color.parseColor("#E7B523"),"Editing limit posts yellow severity immediately");
            db.removeBudget("USD","*");BudgetNotifier.check(c,db);Thread.sleep(200);check(manager.getActiveNotifications().length==0,"Removing a limit cancels its device notification");
            db.budget(budget("*","100.00"));db.putPref("budgetNotifications","0");BudgetNotifier.check(c,db);Thread.sleep(150);check(manager.getActiveNotifications().length==0&&BudgetEngine.evaluate(db,"USD",month).getBoolean("alert"),"Notifications can be disabled while dashboard warnings remain active");
        }finally{c.deleteDatabase("budget-verification.db");c.deleteDatabase("budget-roundtrip.db");}
    }
    private void migration()throws Exception{
        Context c=getTargetContext();c.deleteDatabase("schema-upgrade.db");
        try(SQLiteDatabase old=SQLiteDatabase.openOrCreateDatabase(c.getDatabasePath("schema-upgrade.db"),null)){
            old.execSQL("CREATE TABLE currencies(code TEXT PRIMARY KEY,name TEXT NOT NULL,decimals INTEGER NOT NULL)");old.execSQL("INSERT INTO currencies VALUES('USD','US Dollar',2)");
            old.execSQL("CREATE TABLE categories(id TEXT PRIMARY KEY,name TEXT NOT NULL,icon TEXT NOT NULL,color TEXT NOT NULL)");old.execSQL("INSERT INTO categories VALUES('other','Demo category','grid','#A0B0C0')");
            old.execSQL("CREATE TABLE expenses(id TEXT PRIMARY KEY,owner_id TEXT NOT NULL,name TEXT NOT NULL,description TEXT NOT NULL,category_id TEXT NOT NULL,currency TEXT NOT NULL,amount TEXT NOT NULL,date TEXT NOT NULL,link TEXT NOT NULL,updated TEXT NOT NULL,source TEXT NOT NULL,deleted INTEGER NOT NULL)");old.execSQL("INSERT INTO expenses VALUES('synthetic-retained','local','Synthetic retained record','','other','USD','42.10','2030-01-01','','2030-01-01T00:00:00Z','phone',0)");old.setVersion(1);
        }
        try(LedgerStore next=new LedgerStore(c,"schema-upgrade.db")){check(next.exists("synthetic-retained"),"Schema migration preserves existing expenses");check(next.rows("budgets").length()==0,"Schema migration creates no limits by default");check(next.getReadableDatabase().getVersion()==2,"Schema migrates to version two");}finally{c.deleteDatabase("schema-upgrade.db");}
    }
    private WebView web(Activity a){android.view.View v=((android.view.ViewGroup)a.findViewById(android.R.id.content)).getChildAt(0);if(v instanceof WebView)return (WebView)v;return (WebView)((android.view.ViewGroup)v).getChildAt(0);}
    private Object js(WebView web,String code)throws Exception{Object[] value=new Object[1];CountDownLatch done=new CountDownLatch(1);runOnMainSync(()->web.evaluateJavascript(code,result->{try{value[0]=new JSONTokener(result).nextValue();}catch(Exception e){value[0]=result;}done.countDown();}));if(!done.await(8,TimeUnit.SECONDS))throw new IllegalStateException("JS timeout");return value[0];}
    private void waitJs(WebView web,String expr)throws Exception{long end=System.currentTimeMillis()+15000;while(System.currentTimeMillis()<end){if(Boolean.TRUE.equals(js(web,expr)))return;Thread.sleep(100);}throw new AssertionError(expr);}
    private void async(WebView web,String statement)throws Exception{js(web,"window.__done=false;(async()=>{"+statement+";window.__done=true})().catch(e=>window.__done=String(e));true");waitJs(web,"window.__done===true");}
    private void ui()throws Exception{
        Context c=getTargetContext();c.deleteDatabase("orbita.db");
        try(LedgerStore db=new LedgerStore(c)){db.putPref("onboarded","1");db.putPref("language","es");db.putPref("budgetNotifications","0");String month=YearMonth.now().toString();db.save(expense("ui-sample","120.00","food",month+"-01"),false,false);db.budget(budget("*","100.00"));}
        Activity a=startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));WebView web=web(a);waitJs(web,"!!document.querySelector('.budget-warning.red')");check(true,"Dashboard displays red warning at twenty percent");
        js(web,"navigate('settings');true");check(Boolean.TRUE.equals(js(web,"!!document.querySelector('.budget-settings')")),"Settings expose optional monthly limits");
        js(web,"budgetModal('USD','*');true");js(web,"document.querySelector('#budget-amount').value='110.00';document.querySelector('[name=notify]').checked=false;document.querySelector('#budget-form').requestSubmit();true");waitJs(web,"!document.querySelector('#budget-form')");js(web,"navigate('dashboard');true");waitJs(web,"!!document.querySelector('.budget-warning.yellow')");check(true,"Editing a limit updates warning severity");
        js(web,"budgetModal('USD','*');document.querySelector('[data-act=budgetRemove]').click();true");waitJs(web,"!document.querySelector('.budget-warning')");check(true,"No warning remains when limit is removed");
        async(web,"await preference('language','en')");js(web,"navigate('settings');true");check(Boolean.TRUE.equals(js(web,"document.body.textContent.includes('Monthly spending limits')")),"New feature is translated into English");
        runOnMainSync(a::finish);
    }
    private void seed(LedgerStore db)throws Exception{
        db.putPref("language","es");db.putPref("theme","dark");db.putPref("onboarded","1");db.putPref("baseCurrency","USD");db.putPref("budgetNotifications","0");String month=YearMonth.now().toString();
        String[][] sample={{"food","260.00","Compra de alimentos de ejemplo"},{"food","200.00","Comida de ejemplo"},{"home","210.00","Compra del hogar de ejemplo"},{"transport","95.00","Transporte de ejemplo"},{"leisure","84.30","Actividad de ocio de ejemplo"},{"health","86.50","Gasto de salud de ejemplo"}};
        for(int i=0;i<sample.length;i++)db.save(expense("demo-"+i,sample[i][1],sample[i][0],month+"-"+String.format(java.util.Locale.ROOT,"%02d",i+1)).put("name",sample[i][2]).put("description","Datos ficticios para mostrar la interfaz"),false,false);
        db.budget(budget("*","800.00"));
    }
    private void photo(String name)throws Exception{Thread.sleep(700);android.graphics.Bitmap bitmap=getUiAutomation().takeScreenshot();java.io.File dir=new java.io.File(getTargetContext().getFilesDir(),"previews");dir.mkdirs();try(java.io.FileOutputStream out=new java.io.FileOutputStream(new java.io.File(dir,args.getString("prefix","phone")+"-"+name+".png"))){bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}bitmap.recycle();}
    private void capture()throws Exception{
        Context c=getTargetContext();c.deleteDatabase("orbita.db");try(LedgerStore db=new LedgerStore(c)){seed(db);}
        Activity a=startActivitySync(new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));runOnMainSync(()->a.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));WebView web=web(a);waitJs(web,"!!document.querySelector('.budget-warning.yellow')");photo("budget-yellow");check(Boolean.TRUE.equals(js(web,"document.documentElement.scrollWidth<=innerWidth+1")),"Dashboard fits preview width");
        try(LedgerStore db=new LedgerStore(c)){db.budget(budget("*","700.00"));}async(web,"await reloadData()");photo("budget-red");
        js(web,"navigate('settings');true");photo("budget-settings");js(web,"budgetModal('USD','*');true");photo("budget-editor");js(web,"closeModal();true");
        async(web,"await preference('theme','light')");js(web,"navigate('dashboard');true");photo("light");async(web,"await preference('language','en')");photo("english");
        try(LedgerStore db=new LedgerStore(c)){db.removeBudget("USD","*");}async(web,"await reloadData()");photo("no-limit");
        android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(1024,1024,android.graphics.Bitmap.Config.ARGB_8888);android.graphics.drawable.Drawable drawable=c.getDrawable(app.orbita.core.R.drawable.ic_orbita);drawable.setBounds(0,0,1024,1024);drawable.draw(new android.graphics.Canvas(image));java.io.File dir=new java.io.File(c.getFilesDir(),"previews");try(java.io.FileOutputStream file=new java.io.FileOutputStream(new java.io.File(dir,"orbita-icon.png"))){image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,file);}image.recycle();
        async(web,"await preference('language','es');await preference('theme','dark')");
        try(LedgerStore db=new LedgerStore(c)){db.budget(budget("*","800.00"));db.putPref("budgetNotifications","1");BudgetNotifier.check(c,db);}
        if(Build.VERSION.SDK_INT>=33){try(android.os.ParcelFileDescriptor command=getUiAutomation().executeShellCommand("pm grant app.orbita.ledger android.permission.POST_NOTIFICATIONS");java.io.InputStream in=new android.os.ParcelFileDescriptor.AutoCloseInputStream(command)){in.readAllBytes();}Thread.sleep(500);}
        try(LedgerStore db=new LedgerStore(c)){db.getWritableDatabase().delete("alert_state",null,null);BudgetNotifier.check(c,db);}
        NotificationManager manager=c.getSystemService(NotificationManager.class);long deadline=System.currentTimeMillis()+5000;while(manager.getActiveNotifications().length==0&&System.currentTimeMillis()<deadline)Thread.sleep(100);check(manager.getActiveNotifications().length>0,"Yellow notification exists before capture");
        android.os.ParcelFileDescriptor panel=getUiAutomation().executeShellCommand("cmd statusbar expand-notifications");panel.close();Thread.sleep(1000);photo("notification-yellow");
        try(LedgerStore db=new LedgerStore(c)){db.budget(budget("*","700.00"));BudgetNotifier.check(c,db);}photo("notification-red");
        android.os.ParcelFileDescriptor collapse=getUiAutomation().executeShellCommand("cmd statusbar collapse");collapse.close();runOnMainSync(a::finish);
    }
}
