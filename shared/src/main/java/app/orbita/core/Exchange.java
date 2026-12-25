package app.orbita.core;

import org.json.*;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.io.*;

public final class Exchange {
    public static JSONArray refresh(LedgerStore db,String base) throws Exception {
        base=Finance.code(base);db.decimals(base);
        JSONArray currencies=db.rows("currencies");StringBuilder quotes=new StringBuilder();for(int i=0;i<currencies.length();i++){
            String code=currencies.getJSONObject(i).getString("code");if(!code.equals(base)){if(quotes.length()>0)quotes.append(',');quotes.append(code);}
        }
        if(quotes.length()==0)return new JSONArray();
        URL url=new URL("https://api.frankfurter.dev/v2/rates?base="+base);
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection();c.setConnectTimeout(10000);c.setReadTimeout(15000);c.setRequestProperty("Accept","application/json");c.setRequestProperty("User-Agent","Orbita/1.1.1");
        try{
            if(c.getResponseCode()!=200)throw new IOException("rate_http");ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){out.write(b,0,n);if(out.size()>1024*1024)throw new IOException("rate_size");}}
            JSONArray rates=new JSONArray(new String(out.toByteArray(),StandardCharsets.UTF_8));
            for(int i=0;i<rates.length();i++)if(!base.equalsIgnoreCase(rates.getJSONObject(i).getString("base")))throw new IOException("rate_base");
            // The API rejects the whole request if any quote is unknown. Fetch one base
            // and retain registered quotes so custom currencies never block valid rates.
            java.util.Set<String> registered=new java.util.HashSet<>();for(int i=0;i<currencies.length();i++)registered.add(currencies.getJSONObject(i).getString("code"));
            JSONArray filtered=new JSONArray();for(int i=0;i<rates.length();i++){JSONObject r=rates.getJSONObject(i);if(registered.contains(r.getString("quote"))&&!base.equals(r.getString("quote")))filtered.put(r);}
            db.cacheRates(base,filtered);return filtered;
        }finally{c.disconnect();}
    }
}
