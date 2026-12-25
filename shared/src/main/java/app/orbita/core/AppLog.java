package app.orbita.core;

import android.content.Context;
import android.util.Log;
import java.io.*;
import java.time.Instant;

/** Rotating, private diagnostics. Never log expense contents, links or imported files. */
public final class AppLog {
    private static Context context;
    public static void init(Context c) { context=c.getApplicationContext(); }
    public static synchronized void warn(String code, Throwable t) {write("WARN", code, t);}
    public static synchronized void error(String code, Throwable t) {write("ERROR", code, t);}
    private static void write(String level, String code, Throwable t) {
        Log.println(level.equals("ERROR")?Log.ERROR:Log.WARN,"Orbita",code+" "+(t==null?"":t.getClass().getSimpleName()));
        if(context==null)return;
        try {
            File f=new File(context.getFilesDir(),"orbita.log");
            if(f.length()>512*1024) {File old=new File(context.getFilesDir(),"orbita.previous.log");if(old.exists())old.delete();f.renameTo(old);}
            try(FileWriter w=new FileWriter(f,true)) {
                w.write(Instant.now()+" "+level+" "+code+" "+(t==null?"":t.getClass().getName())+"\n");
                if(t!=null)for(StackTraceElement e:t.getStackTrace())if(e.getClassName().startsWith("app.orbita"))w.write("  at "+e+"\n");
            }
        } catch(IOException ignored) {Log.w("Orbita","LOG_WRITE_FAILED");}
    }
    public static synchronized String readBundle() throws IOException {
        String own=read();File wear=new File(context.getFilesDir(),"wear-diagnostics.log");
        return own+(wear.exists()?"\n--- Wear OS diagnostics ---\n"+new String(java.nio.file.Files.readAllBytes(wear.toPath()),java.nio.charset.StandardCharsets.UTF_8):"");
    }
    public static synchronized String read() throws IOException {
        StringBuilder s=new StringBuilder("Orbita 1.1.1 | Android "+android.os.Build.VERSION.SDK_INT+"\nApplication warnings and errors; excludes private financial content.\n");
        for(String name:new String[]{"orbita.previous.log","orbita.log"}) {
            File f=new File(context.getFilesDir(),name);
            if(f.exists())s.append(new String(java.nio.file.Files.readAllBytes(f.toPath()),java.nio.charset.StandardCharsets.UTF_8));
        }
        return s.toString();
    }
}
