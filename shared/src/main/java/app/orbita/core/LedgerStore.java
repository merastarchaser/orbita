package app.orbita.core;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import org.json.*;
import java.math.BigDecimal;
import java.util.*;

/** Local repository. Stable IDs, tombstones and owner_id permit a future cloud adapter. */
public final class LedgerStore extends SQLiteOpenHelper {
    public static final int VERSION=2;
    public LedgerStore(Context c){this(c,"orbita.db");}
    public LedgerStore(Context c,String file){super(c,file,null,VERSION);setWriteAheadLoggingEnabled(true);}
    public void onConfigure(SQLiteDatabase db){db.setForeignKeyConstraintsEnabled(true);}
    public void onCreate(SQLiteDatabase db){
        db.execSQL("CREATE TABLE currencies(code TEXT PRIMARY KEY,name TEXT NOT NULL,decimals INTEGER NOT NULL CHECK(decimals BETWEEN 0 AND 8))");
        db.execSQL("CREATE TABLE categories(id TEXT PRIMARY KEY,name TEXT NOT NULL UNIQUE COLLATE NOCASE,icon TEXT NOT NULL,color TEXT NOT NULL)");
        db.execSQL("CREATE TABLE expenses(id TEXT PRIMARY KEY,owner_id TEXT NOT NULL DEFAULT 'local',name TEXT NOT NULL,description TEXT NOT NULL,category_id TEXT NOT NULL REFERENCES categories(id),currency TEXT NOT NULL REFERENCES currencies(code),amount TEXT NOT NULL,date TEXT NOT NULL,link TEXT NOT NULL,updated TEXT NOT NULL,source TEXT NOT NULL,deleted INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX expenses_period ON expenses(deleted,currency,date)");
        db.execSQL("CREATE TABLE outbox(id TEXT PRIMARY KEY REFERENCES expenses(id),queued INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE preferences(key TEXT PRIMARY KEY,value TEXT NOT NULL)");
        db.execSQL("CREATE TABLE rates(base TEXT NOT NULL,quote TEXT NOT NULL,rate TEXT NOT NULL,date TEXT NOT NULL,fetched INTEGER NOT NULL,PRIMARY KEY(base,quote))");
        db.execSQL("INSERT INTO currencies VALUES('COP','Peso colombiano',2),('USD','US Dollar',2),('EUR','Euro',2)");
        createBudgetTables(db);
        String[][] cats={{"food","Alimentación","utensils","#B7F76B"},{"home","Hogar","home","#8FD6EC"},{"transport","Transporte","car","#A2BBFF"},{"health","Salud","heart","#FA8EAE"},{"leisure","Ocio","gamepad","#BDA8FF"},{"shopping","Compras","bag","#FFB98B"},{"education","Educación","pen","#7EDCC8"},{"other","Otros","grid","#A0B0C0"}};
        for(String[] c:cats)db.execSQL("INSERT INTO categories VALUES(?,?,?,?)",c);
    }
    private void createBudgetTables(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS budgets(period TEXT NOT NULL,currency TEXT NOT NULL REFERENCES currencies(code),amount TEXT NOT NULL,enabled INTEGER NOT NULL DEFAULT 1,updated TEXT NOT NULL,PRIMARY KEY(currency,period))");
        db.execSQL("CREATE TABLE IF NOT EXISTS alert_state(currency TEXT PRIMARY KEY,fingerprint TEXT NOT NULL,shown_at INTEGER NOT NULL)");
    }
    public void onUpgrade(SQLiteDatabase db,int old,int next){
        if(old==1&&next>=2){createBudgetTables(db);old=2;}
        if(old!=next)throw new IllegalStateException("Migration required: "+old+" -> "+next);
    }
    public synchronized void budget(JSONObject input)throws JSONException{
        String currency=Finance.code(input.getString("currency")),period=BudgetEngine.period(input.getString("period"));
        String flag=input.optString("enabled","1");if(!Arrays.asList("0","1","true","false").contains(flag))throw new IllegalArgumentException("budget_enabled");boolean enabled=flag.equals("1")||flag.equals("true");String amount=enabled?Finance.amount(input.getString("amount"),decimals(currency)):"";decimals(currency);
        ContentValues values=new ContentValues();values.put("currency",currency);values.put("period",period);values.put("amount",amount);values.put("enabled",enabled?1:0);values.put("updated",java.time.Instant.now().toString());
        getWritableDatabase().insertWithOnConflict("budgets",null,values,SQLiteDatabase.CONFLICT_REPLACE);getWritableDatabase().delete("alert_state","currency=?",new String[]{currency});
    }
    public synchronized void removeBudget(String currency,String period){
        currency=Finance.code(currency);period=BudgetEngine.period(period);getWritableDatabase().delete("budgets","currency=? AND period=?",new String[]{currency,period});getWritableDatabase().delete("alert_state","currency=?",new String[]{currency});
    }
    public synchronized JSONArray rows(String table) throws JSONException {
        if(!Arrays.asList("currencies","categories","expenses","preferences","rates","budgets").contains(table))throw new IllegalArgumentException("table");
        JSONArray a=new JSONArray();String order=table.equals("expenses")?" ORDER BY date DESC,updated DESC":"";
        try(Cursor c=getReadableDatabase().rawQuery("SELECT * FROM "+table+order,null)){
            while(c.moveToNext()){JSONObject o=new JSONObject();for(int i=0;i<c.getColumnCount();i++)o.put(c.getColumnName(i),c.getType(i)==Cursor.FIELD_TYPE_INTEGER?c.getLong(i):c.getString(i));a.put(o);}
        }return a;
    }
    public synchronized JSONObject snapshot() throws JSONException {
        JSONObject o=new JSONObject();o.put("schemaVersion",VERSION);
        for(String t:new String[]{"currencies","categories","expenses","preferences","rates","budgets"})o.put(t,rows(t));
        o.put("budgetContexts",BudgetEngine.contexts(this));
        o.put("pending",count("SELECT count(*) FROM outbox WHERE queued=0"));o.put("awaiting",count("SELECT count(*) FROM outbox WHERE queued=1"));return o;
    }
    public long count(String sql){try(Cursor c=getReadableDatabase().rawQuery(sql,null)){c.moveToFirst();return c.getLong(0);}}
    public String pref(String key,String fallback){try(Cursor c=getReadableDatabase().rawQuery("SELECT value FROM preferences WHERE key=?",new String[]{key})){return c.moveToFirst()?c.getString(0):fallback;}}
    public void putPref(String key,String value){
        if(key.equals("baseCurrency"))value=Finance.code(value);
        if(!Arrays.asList("language","theme","iconStyle","dashboardOrder","onboarded","baseCurrency","budgetNotifications").contains(key)||value.length()>200)throw new IllegalArgumentException("preference");
        boolean valid=switch(key){
            case "language" -> Arrays.asList("system","es","en").contains(value);
            case "theme" -> Arrays.asList("system","dark","light").contains(value);
            case "iconStyle" -> Arrays.asList("outline","duotone").contains(value);
            case "onboarded", "budgetNotifications" -> Arrays.asList("0","1").contains(value);
            case "baseCurrency" -> {decimals(Finance.code(value));yield true;}
            case "dashboardOrder" -> {String[] cards=value.split(",");yield cards.length==4&&new HashSet<>(Arrays.asList(cards)).equals(new HashSet<>(Arrays.asList("overview","categories","trend","recent")));}
            default -> false;
        };
        if(!valid)throw new IllegalArgumentException("preference");
        ContentValues v=new ContentValues();v.put("key",key);v.put("value",value);getWritableDatabase().insertWithOnConflict("preferences",null,v,SQLiteDatabase.CONFLICT_REPLACE);
    }
    public int decimals(String code){try(Cursor c=getReadableDatabase().rawQuery("SELECT decimals FROM currencies WHERE code=?",new String[]{code})){if(!c.moveToFirst())throw new IllegalArgumentException("currency");return c.getInt(0);}}
    public synchronized void currency(JSONObject o) throws JSONException {
        String code=Finance.code(o.getString("code"));int d=o.getInt("decimals");if(!o.getString("decimals").matches("[0-8]")||d<0||d>8)throw new IllegalArgumentException("decimals");
        try(Cursor c=getReadableDatabase().rawQuery("SELECT decimals FROM currencies WHERE code=?",new String[]{code})){if(c.moveToFirst()&&c.getInt(0)!=d)throw new IllegalArgumentException("currency_decimals");}
        ContentValues v=new ContentValues();v.put("code",code);v.put("name",Finance.text(o.getString("name"),80,true));v.put("decimals",d);getWritableDatabase().insertWithOnConflict("currencies",null,v,SQLiteDatabase.CONFLICT_IGNORE);
    }
    public synchronized String category(JSONObject o) throws JSONException {
        String name=Finance.text(o.getString("name"),60,true);
        try(Cursor c=getReadableDatabase().rawQuery("SELECT id FROM categories WHERE name=? COLLATE NOCASE",new String[]{name})){if(c.moveToFirst())return c.getString(0);}
        String id=Finance.id(o.optString("id"));String icon=o.optString("icon","grid"),color=o.optString("color","#B7F76B");
        if(!Arrays.asList("utensils","home","gamepad","headphones","heart","box","tool","leaf","pill","pen","grid","car","plane","bag","coffee").contains(icon))throw new IllegalArgumentException("icon");
        if(!color.matches("#[0-9a-fA-F]{6}"))throw new IllegalArgumentException("color");
        ContentValues v=new ContentValues();v.put("id",id);v.put("name",name);v.put("icon",icon);v.put("color",color);
        if(getWritableDatabase().insertWithOnConflict("categories",null,v,SQLiteDatabase.CONFLICT_IGNORE)==-1)throw new IllegalArgumentException("category_id");return id;
    }
    public synchronized JSONObject validate(JSONObject o) throws JSONException {
        JSONObject x=new JSONObject();x.put("id",Finance.id(o.optString("id")));x.put("owner_id","local");
        x.put("name",Finance.text(o.getString("name"),120,true));x.put("description",Finance.text(o.optString("description"),2000,false));
        String cat=o.getString("category_id");try(Cursor c=getReadableDatabase().rawQuery("SELECT id FROM categories WHERE id=?",new String[]{cat})){if(!c.moveToFirst())throw new IllegalArgumentException("category");}
        x.put("category_id",cat);String code=Finance.code(o.getString("currency"));x.put("currency",code);x.put("amount",Finance.amount(o.getString("amount"),decimals(code)));
        x.put("date",Finance.date(o.getString("date")));x.put("link",Finance.link(o.optString("link")));
        String updated=o.optString("updated",java.time.Instant.now().toString());if(updated.length()>40)throw new IllegalArgumentException("updated");java.time.Instant.parse(updated);x.put("updated",updated);x.put("source",o.optString("source").equals("wear")?"wear":"phone");x.put("deleted",o.optInt("deleted",0)==1?1:0);return x;
    }
    public synchronized String save(JSONObject input,boolean fromWatch,boolean enqueue) throws JSONException {
        JSONObject o=validate(input);String id=o.getString("id");SQLiteDatabase db=getWritableDatabase();
        db.beginTransaction();try {
            // Replayed watch items must never resurrect edited or deleted phone records.
            if(!fromWatch || !exists(id)) {
                ContentValues v=new ContentValues();for(Iterator<String>it=o.keys();it.hasNext();){String k=it.next();if(k.equals("deleted"))v.put(k,o.getInt(k));else v.put(k,o.getString(k));}
                if(exists(id))db.update("expenses",v,"id=?",new String[]{id});else if(db.insertOrThrow("expenses",null,v)==-1)throw new IllegalStateException("save");
                if(enqueue){ContentValues q=new ContentValues();q.put("id",id);q.put("queued",0);db.insertWithOnConflict("outbox",null,q,SQLiteDatabase.CONFLICT_REPLACE);}
            }
            db.setTransactionSuccessful();return id;
        }finally{db.endTransaction();}
    }
    public boolean exists(String id){try(Cursor c=getReadableDatabase().rawQuery("SELECT 1 FROM expenses WHERE id=?",new String[]{id})){return c.moveToFirst();}}
    public synchronized void delete(String id){ContentValues v=new ContentValues();v.put("deleted",1);v.put("updated",java.time.Instant.now().toString());getWritableDatabase().update("expenses",v,"id=?",new String[]{id});}
    public synchronized JSONArray pending() throws JSONException {
        JSONArray a=new JSONArray();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT e.* FROM expenses e JOIN outbox o ON e.id=o.id WHERE o.queued=0 LIMIT 100",null)){
            while(c.moveToNext()){JSONObject o=new JSONObject();for(int i=0;i<c.getColumnCount();i++)o.put(c.getColumnName(i),c.getType(i)==Cursor.FIELD_TYPE_INTEGER?c.getLong(i):c.getString(i));a.put(o);}
        }return a;
    }
    public void requeue(String id){getWritableDatabase().execSQL("UPDATE outbox SET queued=0 WHERE id=?",new Object[]{id});}
    public void queued(String id){getWritableDatabase().execSQL("UPDATE outbox SET queued=1 WHERE id=?",new Object[]{id});}
    public void ack(String id){getWritableDatabase().delete("outbox","id=?",new String[]{id});}
    public synchronized void cacheRates(String base,JSONArray rates) throws JSONException {
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();try{
            for(int i=0;i<rates.length();i++){
                JSONObject r=rates.getJSONObject(i);String q=Finance.code(r.getString("quote"));String rate=r.getString("rate");BigDecimal n=new BigDecimal(rate);if(n.signum()<=0||n.precision()>30)throw new IllegalArgumentException("rate");
                ContentValues v=new ContentValues();v.put("base",base);v.put("quote",q);v.put("rate",n.toPlainString());v.put("date",Finance.date(r.getString("date")));v.put("fetched",System.currentTimeMillis());db.insertWithOnConflict("rates",null,v,SQLiteDatabase.CONFLICT_REPLACE);
            }db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
}
