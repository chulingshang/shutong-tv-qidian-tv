package cn.shutong.tvreader;

import javax.net.ssl.HttpsURLConnection;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Android 5 TLS shutdown can perform network I/O: never do it on the UI thread. */
final class SpeechConnection {
    private static final ExecutorService closer=Executors.newCachedThreadPool(r->{
        Thread t=new Thread(r,"speech-disconnect");t.setDaemon(true);return t;
    });
    static void disconnect(HttpsURLConnection connection){
        if(connection!=null)closer.execute(()->{try{connection.disconnect();}catch(RuntimeException ignored){}});
    }
}
