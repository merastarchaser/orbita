package app.orbita.core;

import android.database.Cursor;
import org.json.*;
import java.math.*;
import java.time.*;
import java.util.*;

/** Optional spending limits. All amounts and threshold comparisons are exact decimals. */
public final class BudgetEngine {
    private BudgetEngine() {}
    public static String period(String value){
        if("*".equals(value))return value;
        if(value==null||!value.matches("[0-9]{4}-[0-9]{2}"))throw new IllegalArgumentException("budget_period");
        YearMonth month=YearMonth.parse(value);if(month.getYear()<1900||month.getYear()>2200)throw new IllegalArgumentException("budget_period");return value;
    }
    public static String severity(BigDecimal spent,BigDecimal limit){
        if(limit==null||limit.signum()<=0||spent.compareTo(limit)<=0)return "none";
        return spent.multiply(new BigDecimal("100")).compareTo(limit.multiply(new BigDecimal("120")))>=0?"red":"yellow";
    }
    public static String activeMonth(LedgerStore db,String currency,YearMonth current){
        String start=current.atDay(1).toString(),end=current.plusMonths(1).atDay(1).toString();
        try(Cursor c=db.getReadableDatabase().rawQuery("SELECT MAX(date) FROM expenses WHERE deleted=0 AND currency=? AND date<?",new String[]{currency,end})){
            if(c.moveToFirst()&&!c.isNull(0)){String latest=c.getString(0);if(latest.compareTo(start)>=0)return current.toString();return latest.substring(0,7);}
        }return current.toString();
    }
    public static boolean spanish(LedgerStore db){String lang=db.pref("language","system");return lang.equals("es")||(!lang.equals("en")&&!Locale.getDefault().getLanguage().equals("en"));}
    public static JSONArray contexts(LedgerStore db)throws JSONException {
        JSONArray out=new JSONArray(),currencies=db.rows("currencies");YearMonth current=YearMonth.now();
        for(int i=0;i<currencies.length();i++){String currency=currencies.getJSONObject(i).getString("code");out.put(evaluate(db,currency,activeMonth(db,currency,current)));}return out;
    }
    public static JSONObject evaluate(LedgerStore db,String currency,String month)throws JSONException {
        currency=Finance.code(currency);period(month);if(month.equals("*"))throw new IllegalArgumentException("budget_period");
        JSONObject result=new JSONObject().put("currency",currency).put("month",month).put("alert",false).put("enabled",false).put("scope","none");
        BigDecimal total=BigDecimal.ZERO;Map<String,JSONObject> categories=new HashMap<>();Map<String,BigDecimal> sums=new HashMap<>();
        String end=YearMonth.parse(month).plusMonths(1).atDay(1).toString();
        try(Cursor c=db.getReadableDatabase().rawQuery("SELECT e.amount,c.id,c.name,c.icon,c.color FROM expenses e JOIN categories c ON c.id=e.category_id WHERE e.deleted=0 AND e.currency=? AND e.date>=? AND e.date<?",new String[]{currency,month+"-01",end})){
            while(c.moveToNext()){BigDecimal amount=new BigDecimal(c.getString(0));total=total.add(amount);String id=c.getString(1);sums.put(id,sums.getOrDefault(id,BigDecimal.ZERO).add(amount));categories.put(id,new JSONObject().put("id",id).put("name",categoryLabel(c.getString(1),c.getString(2),spanish(db))).put("icon",c.getString(3)).put("color",c.getString(4)));}
        }
        result.put("spent",total.toPlainString());List<String> sorted=new ArrayList<>(sums.keySet());sorted.sort((a,b)->{int cmp=sums.get(b).compareTo(sums.get(a));return cmp!=0?cmp:a.compareTo(b);});
        JSONArray top=new JSONArray();for(int i=0;i<Math.min(2,sorted.size());i++){String id=sorted.get(i);JSONObject category=categories.get(id);category.put("amount",sums.get(id).toPlainString()).put("share",total.signum()>0?sums.get(id).multiply(new BigDecimal("100")).divide(total,1,RoundingMode.DOWN).toPlainString():"0");top.put(category);}result.put("topCategories",top);
        String tip=top.length()>0?tipKey(top.getJSONObject(0).getString("icon")):"general";result.put("tipKey",tip).put("advice",advice(tip,spanish(db)));
        try(Cursor c=db.getReadableDatabase().rawQuery("SELECT period,amount,enabled FROM budgets WHERE currency=? AND period IN (?, '*') ORDER BY CASE WHEN period=? THEN 0 ELSE 1 END LIMIT 1",new String[]{currency,month,month})){
            if(!c.moveToFirst())return result;
            result.put("rulePeriod",c.getString(0)).put("scope",c.getString(0).equals("*")?"general":"month");
            if(c.getInt(2)==0)return result.put("scope","disabled");
            BigDecimal limit=new BigDecimal(c.getString(1));String level=severity(total,limit);BigDecimal excess=total.subtract(limit).max(BigDecimal.ZERO);
            return result.put("enabled",true).put("limit",limit.toPlainString()).put("severity",level).put("alert",!level.equals("none")).put("excess",excess.toPlainString()).put("percent",excess.multiply(new BigDecimal("100")).divide(limit,1,RoundingMode.DOWN).stripTrailingZeros().toPlainString());
        }
    }
    private static String categoryLabel(String id,String name,boolean es){
        if(es)return name;
        String expected=switch(id){case "food"->"Alimentación";case "home"->"Hogar";case "transport"->"Transporte";case "health"->"Salud";case "leisure"->"Ocio";case "shopping"->"Compras";case "education"->"Educación";case "other"->"Otros";default->"";};
        if(!name.equals(expected))return name;
        return switch(id){case "food"->"Food";case "home"->"Home";case "transport"->"Transport";case "health"->"Health";case "leisure"->"Leisure";case "shopping"->"Shopping";case "education"->"Education";default->"Other";};
    }
    private static String tipKey(String icon){return switch(icon){case "utensils","coffee"->"food";case "car","plane"->"transport";case "heart","pill"->"health";case "home"->"home";case "gamepad","headphones"->"leisure";case "bag","box"->"shopping";case "pen"->"education";default->"general";};}
    public static String advice(String tip,boolean es){return switch(tip){
        case "food" -> es?"Planifica las comidas y una lista de compras; revisa las salidas a comer que puedas ajustar.":"Plan meals and a shopping list; review dining-out expenses you could adjust.";
        case "transport" -> es?"Agrupa los desplazamientos y compara alternativas para tus recorridos habituales.":"Combine trips and compare alternatives for your usual routes.";
        case "health" -> es?"Planifica los gastos de salud recurrentes y reserva un margen para imprevistos.":"Plan recurring health costs and leave room for unexpected expenses.";
        case "home" -> es?"Prioriza las compras esenciales del hogar y programa las demás para otro período.":"Prioritize essential home purchases and schedule the others for another period.";
        case "leisure" -> es?"Revisa suscripciones y compras de ocio; fija un objetivo semanal para el próximo período.":"Review subscriptions and leisure purchases; set a weekly goal for the next period.";
        case "shopping" -> es?"Revisa las compras no esenciales y prepara una lista antes de comprar de nuevo.":"Review nonessential purchases and make a list before shopping again.";
        case "education" -> es?"Programa los gastos de estudio y compara opciones antes de comprar materiales.":"Plan study costs and compare options before buying materials.";
        default -> es?"Revisa las categorías de mayor gasto y fija un objetivo semanal para el próximo período.":"Review your largest spending categories and set a weekly goal for the next period.";
    };}
}
