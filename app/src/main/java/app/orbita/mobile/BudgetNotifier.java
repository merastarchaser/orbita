package app.orbita.mobile;

import app.orbita.core.*;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.Build;
import org.json.*;
import java.math.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** On-open budget notifications: no periodic job, network request or permanent service. */
public final class BudgetNotifier {
    public static final String CHANNEL="orbita_monthly_limits";
    private BudgetNotifier(){}
    public static boolean allowed(Context context){
        NotificationManager manager=context.getSystemService(NotificationManager.class);
        NotificationChannel channel=manager.getNotificationChannel(CHANNEL);
        return (Build.VERSION.SDK_INT<33||context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)&&manager.areNotificationsEnabled()&&(channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    public static boolean hasAlerts(LedgerStore db)throws JSONException{JSONArray contexts=BudgetEngine.contexts(db);for(int i=0;i<contexts.length();i++)if(contexts.getJSONObject(i).getBoolean("alert"))return true;return false;}
    private static int id(String currency){return 22000+Math.abs(currency.hashCode()%10000);}
    public static void check(Context context,LedgerStore db){
        if(SyncEngine.isWatch(context))return;
        try{
            boolean enabled=db.pref("budgetNotifications","1").equals("1"),es=BudgetEngine.spanish(db);
            NotificationManager manager=context.getSystemService(NotificationManager.class);
            NotificationChannel channel=new NotificationChannel(CHANNEL,es?"Topes mensuales":"Monthly spending limits",NotificationManager.IMPORTANCE_DEFAULT);channel.setDescription(es?"Avisos al abrir cuando se supera un tope configurado.":"On-open alerts when a configured limit is exceeded.");manager.createNotificationChannel(channel);
            JSONArray contexts=BudgetEngine.contexts(db);
            for(int i=0;i<contexts.length();i++){
                JSONObject alert=contexts.getJSONObject(i);String currency=alert.getString("currency");
                if(!enabled||!alert.getBoolean("alert")){manager.cancel("budget:"+currency,22001);db.getWritableDatabase().delete("alert_state","currency=?",new String[]{currency});continue;}
                if(!allowed(context))continue;
                String fingerprint=alert.getString("month")+"|"+alert.getString("limit")+"|"+alert.getString("severity");
                boolean suppress=false;try(android.database.Cursor c=db.getReadableDatabase().rawQuery("SELECT fingerprint,shown_at FROM alert_state WHERE currency=?",new String[]{currency})){
                    if(c.moveToFirst())suppress=fingerprint.equals(c.getString(0))&&Instant.ofEpochMilli(c.getLong(1)).atZone(ZoneId.systemDefault()).toLocalDate().equals(LocalDate.now());
                }if(suppress)continue;
                String title=es?"Tope mensual superado":"Monthly limit exceeded";
                Locale locale=es?Locale.forLanguageTag("es"):Locale.ENGLISH;
                String month=YearMonth.parse(alert.getString("month")).format(DateTimeFormatter.ofPattern("MMMM yyyy",locale));
                String line=month+" · +"+alert.getString("percent")+"% · "+currency;
                JSONArray top=alert.getJSONArray("topCategories");String detail=alert.getString("advice");if(top.length()>0)detail=(es?"Mayor gasto: ":"Largest category: ")+top.getJSONObject(0).getString("name")+". "+detail;
                Intent open=context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());if(open==null)continue;open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);open.setData(android.net.Uri.parse("orbita://budget/"+currency));open.putExtra("budgetCurrency",currency);
                PendingIntent pending=PendingIntent.getActivity(context,id(currency),open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
                boolean red=alert.getString("severity").equals("red");
                Notification publicVersion=new Notification.Builder(context,CHANNEL).setSmallIcon(app.orbita.core.R.drawable.ic_notification).setContentTitle("Órbita").setContentText(title).build();
                Notification notification=new Notification.Builder(context,CHANNEL).setSmallIcon(app.orbita.core.R.drawable.ic_notification).setContentTitle(title).setContentText(line).setSubText(detail).setColor(Color.parseColor(red?"#EF5350":"#E7B523")).setContentIntent(pending).setAutoCancel(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(publicVersion).setStyle(new Notification.BigPictureStyle().bigPicture(banner(red,title,"+"+alert.getString("percent")+"%",detail)).setSummaryText(line)).build();
                manager.notify("budget:"+currency,22001,notification);
                ContentValues values=new ContentValues();values.put("currency",currency);values.put("fingerprint",fingerprint);values.put("shown_at",System.currentTimeMillis());db.getWritableDatabase().insertWithOnConflict("alert_state",null,values,android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE);
            }
        }catch(Exception e){AppLog.warn("BUDGET_NOTIFICATION",e);}
    }
    public static Bitmap banner(boolean red,String title,String percent,String advice){
        Bitmap image=Bitmap.createBitmap(960,360,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(image);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new LinearGradient(0,0,960,360,red?Color.rgb(193,34,59):Color.rgb(255,216,92),red?Color.rgb(255,116,77):Color.rgb(242,163,50),Shader.TileMode.CLAMP));canvas.drawRoundRect(0,0,960,360,30,30,paint);paint.setShader(null);
        paint.setColor(red?Color.WHITE:Color.rgb(50,35,10));paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));paint.setTextSize(31);canvas.drawText(title,40,60,paint);paint.setTextSize(76);while(paint.measureText(percent)>880&&paint.getTextSize()>26)paint.setTextSize(paint.getTextSize()-2);canvas.drawText(percent,40,153,paint);
        paint.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));paint.setTextSize(26);int y=207;StringBuilder line=new StringBuilder();for(String word:advice.split(" ")){if(paint.measureText(line+" "+word)>865){canvas.drawText(line.toString(),40,y,paint);y+=36;line.setLength(0);}if(y>325)break;if(line.length()>0)line.append(' ');line.append(word);}if(line.length()>0&&y<=325)canvas.drawText(line.toString(),40,y,paint);return image;
    }
}
