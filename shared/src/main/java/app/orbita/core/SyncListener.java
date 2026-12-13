package app.orbita.core;

import com.google.android.gms.wearable.*;
import org.json.*;

public final class SyncListener extends WearableListenerService {
    @Override public void onDataChanged(DataEventBuffer events){
        try(LedgerStore db=new LedgerStore(this)){
            for(DataEvent event:events){
                String path=event.getDataItem().getUri().getPath();if(path==null)continue;
                if(event.getType()==DataEvent.TYPE_DELETED){
                    if(SyncEngine.isWatch(this)&&path.startsWith("/orbita/v1/expense/")){db.requeue(path.substring("/orbita/v1/expense/".length()));SyncEngine.schedule(this);}
                    continue;
                }
                if(event.getType()!=DataEvent.TYPE_CHANGED)continue;
                try {
                    if(path.startsWith("/orbita/v1/log-request/")&&SyncEngine.isWatch(this)){SyncEngine.sendLogs(this,path.substring("/orbita/v1/log-request/".length()));SyncEngine.clean(this,path);continue;}
                    if(path.startsWith("/orbita/v1/log-response/")&&!SyncEngine.isWatch(this)){SyncEngine.receiveLogs(this,event.getDataItem());continue;}
                    String json=DataMapItem.fromDataItem(event.getDataItem()).getDataMap().getString("json");
                    if(path.startsWith("/orbita/v1/expense/")&&!SyncEngine.isWatch(this)){
                        if(json==null||json.length()>90000)throw new IllegalArgumentException("sync_size");
                        JSONObject root=new JSONObject(json);JSONObject e=root.getJSONObject("expense");
                        if(!path.equals("/orbita/v1/expense/"+Finance.id(e.getString("id"))))throw new IllegalArgumentException("sync_id");
                        root.put("schemaVersion",1).put("expenses",new JSONArray().put(e));
                        Transfer.apply(db,root,true);
                        SyncEngine.put(this,"/orbita/v1/ack/"+e.getString("id"),"{}");
                        sendBroadcast(new android.content.Intent("app.orbita.REFRESH").setPackage(getPackageName()));
                    }else if(path.startsWith("/orbita/v1/ack/")&&SyncEngine.isWatch(this)){
                        String id=path.substring("/orbita/v1/ack/".length());Finance.id(id);db.ack(id);
                        SyncEngine.clean(this,"/orbita/v1/expense/"+id);SyncEngine.clean(this,path);
                    }else if(path.equals("/orbita/v1/config")&&SyncEngine.isWatch(this)){
                        if(json==null||json.length()>90000)throw new IllegalArgumentException("sync_size");
                        JSONObject root=new JSONObject(json).put("schemaVersion",1).put("expenses",new JSONArray());Transfer.apply(db,root,true);
                        db.putPref("theme",root.optString("theme","dark"));db.putPref("language",root.optString("language","system"));db.putPref("baseCurrency",root.optString("baseCurrency","USD"));
                    }
                }catch(Exception e){AppLog.error("SYNC_RECEIVE",e);}
            }
        }
    }
}
