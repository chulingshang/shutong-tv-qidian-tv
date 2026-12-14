package cn.shutong.kerneltest;
import android.app.Activity;
import android.os.Bundle;
import android.util.Log;
import org.mozilla.geckoview.*;
public class Probe extends Activity {
 static GeckoRuntime runtime; GeckoSession engine;
 public void onCreate(Bundle b){super.onCreate(b);GeckoView view=new GeckoView(this);setContentView(view);
 if(runtime==null)runtime=GeckoRuntime.create(this);
 engine=new GeckoSession();engine.setContentDelegate(new GeckoSession.ContentDelegate(){public void onTitleChange(GeckoSession s,String title){if("SHUTONG_OK".equals(title)) Log.i("STKernel","SHUTONG_OK");}});
 engine.setProgressDelegate(new GeckoSession.ProgressDelegate(){public void onPageStop(GeckoSession s,boolean ok){Log.i("STKernel","loaded="+ok);}});
 engine.open(runtime);view.setSession(engine);engine.loadUri("resource://android/assets/test.html");}
 public void onDestroy(){if(engine!=null&&engine.isOpen())engine.close();super.onDestroy();}
}
