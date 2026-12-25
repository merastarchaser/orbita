package app.orbita.core;

import org.json.*;
import android.database.sqlite.SQLiteDatabase;
import java.text.Normalizer;
import java.util.*;

/** Versioned backup format. Imports are validated transactionally before user confirmation. */
public final class Transfer {
    private static final String[] HEAD={"format","record_type","id","name","description","category_id","currency","amount","date","link","decimals","icon","color","deleted","updated","source","period","enabled","value"};
    private Transfer(){}
    public static JSONObject parse(String input,String defaultCurrency) throws JSONException {
        if(input.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>8*1024*1024)throw new IllegalArgumentException("size");
        if(input.startsWith("\uFEFF"))input=input.substring(1);
        if(input.trim().startsWith("{")) {
            JSONObject root=new JSONObject(input);
            if(!Arrays.asList("1","2").contains(root.optString("schemaVersion")))throw new IllegalArgumentException("schema");
            if(root.optJSONArray("expenses")==null)throw new IllegalArgumentException("schema");
            if(root.getJSONArray("expenses").length()>50000)throw new IllegalArgumentException("size");return root;
        }
        List<List<String>> lines=Finance.csv(input);if(lines.size()<2)throw new IllegalArgumentException("csv");
        List<String> header=lines.remove(0);Map<String,Integer> h=new HashMap<>();for(int i=0;i<header.size();i++)h.put(normal(header.get(i)),i);
        boolean nativeFormat=h.containsKey("record_type");
        if(!nativeFormat && !(h.containsKey("amount")||h.containsKey("monto")))throw new IllegalArgumentException("columns");
        if(!nativeFormat && !(h.containsKey("date")||h.containsKey("fecha")))throw new IllegalArgumentException("columns");
        JSONObject root=new JSONObject().put("schemaVersion",1);JSONArray expenses=new JSONArray(),cats=new JSONArray(),curr=new JSONArray(),prefs=new JSONArray(),budgets=new JSONArray();
        root.put("expenses",expenses).put("categories",cats).put("currencies",curr).put("preferences",prefs).put("budgets",budgets);
        Map<String,String> categoryNames=new LinkedHashMap<>();
        for(List<String> row:lines){
            if(row.size()!=header.size())throw new IllegalArgumentException("columns");
            Map<String,String> m=new HashMap<>();for(Map.Entry<String,Integer> e:h.entrySet())m.put(e.getKey(),row.get(e.getValue()));
            if(nativeFormat){
                if(!Arrays.asList("orbita-v1","orbita-v2").contains(m.get("format")))throw new IllegalArgumentException("schema");
                m.replaceAll((k,v)->Finance.unprotect(v));
                String type=m.get("record_type");
                switch(type){
                    case "currency":curr.put(new JSONObject().put("code",m.get("currency")).put("name",m.get("name")).put("decimals",Integer.parseInt(m.get("decimals"))));break;
                    case "category":cats.put(new JSONObject().put("id",m.get("id")).put("name",m.get("name")).put("icon",m.get("icon")).put("color",m.get("color")));break;
                    case "budget":budgets.put(new JSONObject().put("currency",m.get("currency")).put("period",m.get("period")).put("amount",m.get("amount")).put("enabled","1".equals(m.get("enabled"))));break;
                    case "preference":prefs.put(new JSONObject().put("key",m.get("id")).put("value",m.get("value")));break;
                    case "expense":JSONObject o=new JSONObject();for(String key:new String[]{"id","name","description","category_id","currency","amount","date","link"})o.put(key,m.get(key));o.put("deleted",Integer.parseInt(m.get("deleted")));if(m.containsKey("updated"))o.put("updated",m.get("updated"));if(m.containsKey("source"))o.put("source",m.get("source"));expenses.put(o);break;
                    default:throw new IllegalArgumentException("record_type");
                }
            } else {
                String name=get(m,"name","nombre");String desc=get(m,"description","descripcion");if(name.trim().isEmpty())name=desc;
                String category=get(m,"category","categoria");if(category.trim().isEmpty())category="Otros";
                String catId=categoryNames.computeIfAbsent(category,k->UUID.randomUUID().toString());
                String code=get(m,"currency","moneda");if(code.trim().isEmpty())code=defaultCurrency;
                String date=get(m,"date","fecha");if(date.matches("\\d{2}/\\d{2}/\\d{4}"))date=date.substring(6)+"-"+date.substring(3,5)+"-"+date.substring(0,2);
                String amount=get(m,"amount","monto").trim();if(amount.matches("[0-9]+,[0-9]+"))amount=amount.replace(',','.');
                expenses.put(new JSONObject().put("id",m.getOrDefault("id","" )).put("name",name).put("description",desc.equals(name)?"":desc).put("category_id",catId).put("currency",code).put("amount",amount).put("date",date).put("link",get(m,"link","enlace")));
            }
        }
        for(Map.Entry<String,String> e:categoryNames.entrySet())cats.put(new JSONObject().put("id",e.getValue()).put("name",e.getKey()));
        return root;
    }
    private static String normal(String s){return Normalizer.normalize(s.trim().toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}","");}
    private static String get(Map<String,String> m,String a,String b){return m.getOrDefault(a,m.getOrDefault(b,""));}
    public static JSONObject apply(LedgerStore store,JSONObject root,boolean commit) throws JSONException {
        if(!Arrays.asList("1","2").contains(root.optString("schemaVersion")))throw new IllegalArgumentException("schema");
        SQLiteDatabase db=store.getWritableDatabase();db.beginTransaction();
        int added=0,skipped=0;try {
            JSONArray currencies=root.optJSONArray("currencies");if(currencies!=null)for(int i=0;i<currencies.length();i++)store.currency(currencies.getJSONObject(i));
            Map<String,String> mapping=new HashMap<>();JSONArray cats=root.optJSONArray("categories");
            if(cats!=null)for(int i=0;i<cats.length();i++){JSONObject c=cats.getJSONObject(i);String original=c.optString("id");String id=store.category(c);if(!original.trim().isEmpty())mapping.put(original,id);}
            JSONArray expenses=root.getJSONArray("expenses");
            for(int i=0;i<expenses.length();i++){
                JSONObject e=new JSONObject(expenses.getJSONObject(i).toString());String cat=e.getString("category_id");e.put("category_id",mapping.getOrDefault(cat,cat));
                JSONObject valid=store.validate(e);
                if(store.exists(valid.getString("id"))){skipped++;continue;}
                store.save(valid,true,false);added++;
            }
            JSONArray budgets=root.optJSONArray("budgets");if(budgets!=null)for(int i=0;i<budgets.length();i++)store.budget(budgets.getJSONObject(i));
            JSONArray prefs=root.optJSONArray("preferences");if(prefs!=null)for(int i=0;i<prefs.length();i++){JSONObject p=prefs.getJSONObject(i);String k=p.getString("key");if(!k.equals("onboarded"))store.putPref(k,p.getString("value"));}
            if(commit)db.setTransactionSuccessful();
            return new JSONObject().put("added",added).put("skipped",skipped).put("total",expenses.length());
        }finally{db.endTransaction();}
    }
    public static String json(LedgerStore s) throws JSONException {
        JSONObject root=s.snapshot();root.remove("pending");root.remove("awaiting");root.remove("rates");root.remove("budgetContexts");root.put("app","Orbita").put("exportedAt",java.time.Instant.now().toString());return root.toString(2);
    }
    public static String csv(LedgerStore s) throws JSONException {
        StringBuilder out=new StringBuilder(String.join(",",HEAD)).append("\r\n");
        for(String t:new String[]{"currencies","categories","expenses","preferences","budgets"}){
            JSONArray a=s.rows(t);for(int i=0;i<a.length();i++){
                JSONObject o=a.getJSONObject(i);Map<String,String> m=new HashMap<>();
                for(Iterator<String>k=o.keys();k.hasNext();){String key=k.next();m.put(key,o.getString(key));}
                m.put("format","orbita-v2");m.put("record_type",switch(t){case "currencies"->"currency";case "categories"->"category";case "expenses"->"expense";case "budgets"->"budget";default->"preference";});
                if(t.equals("currencies"))m.put("currency",o.getString("code"));if(t.equals("preferences"))m.put("id",o.getString("key"));
                for(int j=0;j<HEAD.length;j++){if(j>0)out.append(',');out.append(Finance.csvCell(Finance.protect(m.getOrDefault(HEAD[j],""))));}out.append("\r\n");
            }
        }return out.toString();
    }
}
