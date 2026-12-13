package app.orbita.core;

import android.content.Context;
import android.net.Uri;
import androidx.work.*;
import com.google.android.gms.wearable.*;
import com.google.android.gms.tasks.Tasks;
import org.json.*;
import java.util.concurrent.TimeUnit;

/** Event-driven delivery. No timers, foreground service, Bluetooth scans or periodic polling. */
public final class SyncEngine {
    private SyncEngine(){}
    public static boolean isWatch(Context c){return c.getPackageManager().hasSystemFeature("android.hardware.type.watch");}
    public static void schedule(Context c){
        try(LedgerStore db=new LedgerStore(c)){
            if(!isWatch(c)||db.count("SELECT count(*) FROM outbox WHERE queued=0")==0)return;
            WorkManager.getInstance(c).enqueueUniqueWork("orbita-outbox",ExistingWorkPolicy.APPEND_OR_REPLACE,new OneTimeWorkRequest.Builder(Delivery.class).setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS).build());
        }catch(Exception e){AppLog.warn("SYNC_SCHEDULE",e);}
    }
    public static void config(Context c,LedgerStore db){
        if(isWatch(c))return;
        try {
            JSONObject payload=new JSONObject().put("categories",db.rows("categories")).put("currencies",db.rows("currencies")).put("theme",db.pref("theme","dark")).put("language",db.pref("language","system")).put("baseCurrency",db.pref("baseCurrency","USD"));
            PutDataMapRequest req=PutDataMapRequest.create("/orbita/v1/config");req.getDataMap().putString("json",payload.toString());
            Wearable.getDataClient(c).putDataItem(req.asPutDataRequest()).addOnFailureListener(e->AppLog.warn("CONFIG_SEND",e));
        }catch(Exception e){AppLog.warn("CONFIG_BUILD",e);}
    }
    public static void put(Context c,String path,String payload) throws Exception {
        PutDataMapRequest p=PutDataMapRequest.create(path);p.getDataMap().putString("json",payload);
        Tasks.await(Wearable.getDataClient(c).putDataItem(p.asPutDataRequest().setUrgent()),20,TimeUnit.SECONDS);
    }
    public static void requestLogs(Context c) throws Exception {String id=java.util.UUID.randomUUID().toString();put(c,"/orbita/v1/log-request/"+id,"{}");}
    public static void sendLogs(Context c,String id) throws Exception {
        PutDataMapRequest p=PutDataMapRequest.create("/orbita/v1/log-response/"+Finance.id(id));
        p.getDataMap().putAsset("log",Asset.createFromBytes(AppLog.read().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        Tasks.await(Wearable.getDataClient(c).putDataItem(p.asPutDataRequest().setUrgent()),20,TimeUnit.SECONDS);
    }
    public static void receiveLogs(Context c,DataItem item) throws Exception {
        Asset a=DataMapItem.fromDataItem(item).getDataMap().getAsset("log");if(a==null)throw new IllegalArgumentException("log_asset");
        DataClient.GetFdForAssetResponse fd=Tasks.await(Wearable.getDataClient(c).getFdForAsset(a),20,TimeUnit.SECONDS);
        try(java.io.InputStream in=fd.getInputStream();java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
            if(in==null)throw new java.io.IOException("log_asset");byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>2*1024*1024)throw new java.io.IOException("log_size");}
            try(java.io.FileOutputStream file=c.openFileOutput("wear-diagnostics.log",Context.MODE_PRIVATE)){file.write(out.toByteArray());}
        }
        clean(c,item.getUri().getPath());
    }
    public static void clean(Context c,String path){Wearable.getDataClient(c).deleteDataItems(Uri.parse("wear://*"+path),DataClient.FILTER_LITERAL).addOnFailureListener(e->AppLog.warn("SYNC_CLEAN",e));}
    public static final class Delivery extends Worker {
        public Delivery(Context c,WorkerParameters p){super(c,p);}
        public Result doWork(){
            try(LedgerStore db=new LedgerStore(getApplicationContext())){
                JSONArray items=db.pending();while(items.length()>0){
                    for(int i=0;i<items.length();i++){
                        if(isStopped())return Result.retry();JSONObject e=items.getJSONObject(i);
                        JSONObject payload=new JSONObject().put("expense",e).put("categories",db.rows("categories")).put("currencies",db.rows("currencies"));
                        put(getApplicationContext(),"/orbita/v1/expense/"+e.getString("id"),payload.toString());db.queued(e.getString("id"));
                    }items=db.pending();
                }return Result.success();
            }catch(Exception e){AppLog.warn("SYNC_RETRY",e);return Result.retry();}
        }
    }
}
