package app.orbita.core;
import android.app.Application;
public final class OrbitaApp extends Application {
    public void onCreate() {
        super.onCreate();AppLog.init(this);
        Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t,e)->{AppLog.error("UNCAUGHT",e);if(previous!=null)previous.uncaughtException(t,e);});
        SyncEngine.schedule(this);
    }
}
