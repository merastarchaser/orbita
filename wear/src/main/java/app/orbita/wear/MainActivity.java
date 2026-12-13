package app.orbita.wear;

import android.app.*;
import android.content.*;
import android.os.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import app.orbita.core.*;
import org.json.*;
import java.math.*;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;

/** Round-screen-first, touch and rotary-scroll friendly native Wear OS capture UI. */
public final class MainActivity extends Activity {
    private int bg=Color.rgb(8,14,20),panel=Color.rgb(23,34,44),accent=Color.rgb(183,247,107),muted=Color.rgb(148,167,183),white=Color.rgb(244,247,248);
    private LedgerStore db;private LinearLayout column;private final ExecutorService io=Executors.newSingleThreadExecutor();
    private JSONArray currencies,categories;private EditText amount,name,description,date,link;private Spinner currency,category;private boolean form=false,saving=false;private String language="";
    @Override protected void attachBaseContext(Context base){
        try(LedgerStore store=new LedgerStore(base)){String lang=store.pref("language","system");if(lang.equals("es")||lang.equals("en")){android.content.res.Configuration c=new android.content.res.Configuration(base.getResources().getConfiguration());c.setLocale(Locale.forLanguageTag(lang));base=base.createConfigurationContext(c);}}
        super.attachBaseContext(base);
    }
    @Override public void onCreate(Bundle state){super.onCreate(state);if(Build.VERSION.SDK_INT>=33)getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,()->{if(form)home();else finish();});db=new LedgerStore(this);language=db.pref("language","system");if(state!=null&&state.getBoolean("form")){showForm();amount.setText(state.getString("amount",""));name.setText(state.getString("name",""));description.setText(state.getString("description",""));date.setText(state.getString("date",LocalDate.now().toString()));link.setText(state.getString("link",""));currency.setSelection(state.getInt("currency",0));category.setSelection(state.getInt("category",0));}else home();}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private void root(){
        String theme=db.pref("theme","dark");boolean light=theme.equals("light")||(theme.equals("system")&&(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_NO);
        bg=Color.parseColor(light?"#F2F5F0":"#080E14");panel=Color.parseColor(light?"#FFFFFF":"#17222C");accent=Color.parseColor(light?"#37631B":"#B7F76B");muted=Color.parseColor(light?"#5C716B":"#94A7B7");white=Color.parseColor(light?"#172322":"#F4F7F8");
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(bg);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
        column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);column.setGravity(Gravity.CENTER_HORIZONTAL);column.setPadding(dp(27),dp(24),dp(27),dp(43));scroll.addView(column,new ScrollView.LayoutParams(-1,-2));setContentView(scroll);
        scroll.setFocusable(true);scroll.setOnGenericMotionListener((v,event)->{if(event.getAction()==MotionEvent.ACTION_SCROLL){float n=event.getAxisValue(MotionEvent.AXIS_SCROLL);if(n!=0){scroll.smoothScrollBy(0,(int)(-n*dp(38)));return true;}}return false;});scroll.requestFocus();
    }
    private TextView text(String value,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextColor(color);t.setTextSize(size);t.setGravity(Gravity.CENTER);t.setFontFeatureSettings("tnum");if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));t.setPadding(0,dp(3),0,dp(3));t.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));column.addView(t);return t;}
    private void space(int height){Space s=new Space(this);column.addView(s,new LinearLayout.LayoutParams(1,dp(height)));}
    private Button button(String value,boolean primary,Runnable action){Button b=new Button(this);b.setText(value);b.setTextSize(13);b.setAllCaps(false);b.setTextColor(primary?bg:white);b.setBackground(shape(primary?accent:panel,26));b.setMinimumHeight(dp(48));b.setMinHeight(dp(48));b.setPadding(dp(8),0,dp(8),0);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.topMargin=dp(8);b.setLayoutParams(lp);column.addView(b);b.setOnClickListener(v->action.run());return b;}
    private String label(JSONObject c){String id=c.optString("id");if(!getResources().getConfiguration().getLocales().get(0).getLanguage().equals("en"))return c.optString("name");return switch(id){case "food"->"Food";case "home"->"Home";case "transport"->"Transport";case "health"->"Health";case "leisure"->"Leisure";case "shopping"->"Shopping";case "education"->"Education";case "other"->"Other";default->c.optString("name");};}
    private void home(){
        form=false;root();
        try{
            LinearLayout brand=new LinearLayout(this);brand.setGravity(Gravity.CENTER);brand.setOrientation(LinearLayout.HORIZONTAL);
            ImageView logo=new ImageView(this);logo.setImageResource(app.orbita.core.R.drawable.ic_orbita);brand.addView(logo,new LinearLayout.LayoutParams(dp(24),dp(24)));
            TextView brandName=new TextView(this);brandName.setText(getString(R.string.app_name));brandName.setTextSize(15);brandName.setTextColor(white);brandName.setPadding(dp(7),0,0,0);brand.addView(brandName);column.addView(brand,new LinearLayout.LayoutParams(-1,dp(26)));space(7);JSONArray all=db.rows("expenses");JSONObject latest=null;for(int i=0;i<all.length();i++)if(all.getJSONObject(i).optInt("deleted")==0){latest=all.getJSONObject(i);break;}
            if(latest!=null){text(getString(R.string.last_expense),8,muted,false).setLetterSpacing(.15f);String code=latest.getString("currency");BigDecimal n=new BigDecimal(latest.getString("amount"));java.text.NumberFormat f=java.text.NumberFormat.getNumberInstance(getResources().getConfiguration().getLocales().get(0));f.setMinimumFractionDigits(db.decimals(code));f.setMaximumFractionDigits(db.decimals(code));text(f.format(n),27,white,false);text(latest.getString("name")+" · "+code,10,muted,false).setMaxLines(1);}
            else{text(getString(R.string.empty_title),17,white,true);text(getString(R.string.empty_hint),11,muted,false);}
            button("+  "+getString(R.string.new_expense),true,this::showForm);space(7);
            long pending=db.count("SELECT count(*) FROM outbox");text(pending>0?getResources().getQuantityString(R.plurals.pending,(int)pending,pending):getString(R.string.ready),10,pending>0?accent:muted,false);
            space(12);text(getString(R.string.phone_hint),10,muted,false);space(14);
            text(getString(R.string.history),12,white,true);for(int i=0;i<Math.min(5,all.length());i++){JSONObject e=all.getJSONObject(i);if(e.optInt("deleted")==1)continue;TextView row=text(e.getString("name")+"\n"+e.getString("amount")+" "+e.getString("currency"),11,muted,false);row.setPadding(dp(8),dp(10),dp(8),dp(10));}
            SyncEngine.schedule(this);
        }catch(Exception e){AppLog.error("WEAR_HOME",e);text(getString(R.string.error),12,muted,false);button(getString(R.string.new_expense),true,this::showForm);}
    }
    private EditText input(String title,String value,int type,int max){text(title,10,muted,false);EditText e=new EditText(this);e.setText(value);e.setTextColor(white);e.setHintTextColor(muted);e.setTextSize(14);e.setSingleLine(true);e.setInputType(type);e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});e.setGravity(Gravity.CENTER);e.setPadding(dp(10),dp(7),dp(10),dp(7));e.setBackground(shape(panel,15));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.bottomMargin=dp(8);column.addView(e,lp);return e;}
    private Spinner spinner(String title,List<String> labels,int selection){text(title,10,muted,false);Spinner s=new Spinner(this);s.setBackground(shape(panel,15));ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,labels){public View getView(int p,View v,android.view.ViewGroup parent){TextView t=(TextView)super.getView(p,v,parent);t.setTextColor(white);t.setTextSize(12);t.setGravity(Gravity.CENTER);return t;}public View getDropDownView(int p,View v,android.view.ViewGroup parent){TextView t=(TextView)super.getDropDownView(p,v,parent);t.setTextColor(white);t.setBackgroundColor(panel);t.setTextSize(12);t.setPadding(dp(10),dp(12),dp(10),dp(12));return t;}};
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);s.setSelection(selection);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.bottomMargin=dp(8);column.addView(s,lp);return s;
    }
    private void showForm(){
        form=true;root();text(getString(R.string.form_title),17,white,true);space(10);
        amount=input(getString(R.string.amount),"",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL,24);amount.setTextSize(23);amount.setHint("0.00");
        try{
            currencies=db.rows("currencies");categories=db.rows("categories");List<String> codes=new ArrayList<>(),cats=new ArrayList<>();int selected=0;String base=db.pref("baseCurrency","USD");
            for(int i=0;i<currencies.length();i++){String code=currencies.getJSONObject(i).getString("code");codes.add(code);if(base.equals(code))selected=i;}
            for(int i=0;i<categories.length();i++)cats.add(label(categories.getJSONObject(i)));
            currency=spinner(getString(R.string.currency),codes,selected);
            name=input(getString(R.string.name),"",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,120);
            category=spinner(getString(R.string.category),cats,0);
            text(getString(R.string.details),12,accent,true);space(6);
            description=input(getString(R.string.description),"",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES,2000);
            date=input(getString(R.string.date),LocalDate.now().toString(),InputType.TYPE_CLASS_DATETIME|InputType.TYPE_DATETIME_VARIATION_DATE,10);
            link=input(getString(R.string.link),"",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI,2048);
            button(getString(R.string.save),true,this::save);button(getString(R.string.back),false,this::home);space(7);text(getString(R.string.sync_note),10,muted,false);
        }catch(Exception e){AppLog.error("WEAR_FORM",e);text(getString(R.string.error),12,muted,false);}
    }
    private void save(){
        if(saving)return;
        try{
            JSONObject o=new JSONObject().put("name",name.getText().toString()).put("amount",amount.getText().toString().replace(',','.')).put("currency",currencies.getJSONObject(currency.getSelectedItemPosition()).getString("code")).put("category_id",categories.getJSONObject(category.getSelectedItemPosition()).getString("id")).put("description",description.getText().toString()).put("date",date.getText().toString()).put("link",link.getText().toString()).put("source","wear");
            db.validate(o);saving=true;io.execute(()->{try{db.save(o,false,true);SyncEngine.schedule(this);runOnUiThread(()->{saving=false;if(isDestroyed())return;form=false;root();space(6);text("✓",31,accent,true);text(getString(R.string.saved),16,white,true);text(getString(R.string.saved_hint),10,muted,false);space(4);button(getString(R.string.done),true,this::home);});}catch(Exception e){AppLog.error("WEAR_SAVE",e);runOnUiThread(()->{saving=false;if(!isDestroyed())Toast.makeText(this,R.string.error,Toast.LENGTH_LONG).show();});}});
        }catch(Exception e){AppLog.warn("WEAR_VALIDATION",e);Toast.makeText(this,R.string.invalid,Toast.LENGTH_LONG).show();}
    }
    @Override protected void onResume(){super.onResume();if(db!=null&&!form){if(!language.equals(db.pref("language","system"))){recreate();return;}home();}}
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed(){if(form)home();else super.onBackPressed();}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putBoolean("form",form);if(form&&amount!=null){b.putString("amount",amount.getText().toString());b.putString("name",name.getText().toString());b.putString("description",description.getText().toString());b.putString("date",date.getText().toString());b.putString("link",link.getText().toString());b.putInt("currency",currency.getSelectedItemPosition());b.putInt("category",category.getSelectedItemPosition());}}
    @Override protected void onDestroy(){io.execute(()->db.close());io.shutdown();super.onDestroy();}
}
