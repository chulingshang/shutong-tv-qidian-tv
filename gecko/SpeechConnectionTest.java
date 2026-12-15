package cn.shutong.tvreader;

import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.security.cert.Certificate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class SpeechConnectionTest {
    public static void main(String[] args) throws Exception {
        Thread caller=Thread.currentThread();CountDownLatch closed=new CountDownLatch(1);
        boolean[] background={false};
        HttpsURLConnection c=new HttpsURLConnection(new URL("https://example.invalid")){
            public void disconnect(){background[0]=Thread.currentThread()!=caller;closed.countDown();throw new IllegalStateException("simulated TLS shutdown failure");}
            public boolean usingProxy(){return false;}
            public void connect(){}
            public String getCipherSuite(){return "test";}
            public Certificate[] getLocalCertificates(){return null;}
            public Certificate[] getServerCertificates(){return null;}
        };
        SpeechConnection.disconnect(null);SpeechConnection.disconnect(c);
        if(!closed.await(2,TimeUnit.SECONDS)||!background[0])throw new AssertionError("TLS cancellation must run off caller thread");
        System.out.println("SpeechConnection: asynchronous TLS shutdown and failure isolation passed");
    }
}
