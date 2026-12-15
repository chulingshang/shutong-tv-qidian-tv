package cn.shutong.tvreader;

import java.io.File;
import java.nio.file.Files;

/** Tests the same single-slot handoff used by SpeechReader; no Android or network needed. */
public final class SpeechPrefetchTest {
    static int checks;
    static void check(boolean ok){checks++;if(!ok)throw new AssertionError("check "+checks);}
    interface Attempt {void run();}
    static void rejects(Attempt attempt){boolean rejected=false;try{attempt.run();}catch(IllegalStateException expected){rejected=true;}check(rejected);}
    static void delete(File file){if(file!=null)check(file.delete());}
    public static void main(String[] args) throws Exception {
        SpeechText.Prefetch<File> slot=new SpeechText.Prefetch<>();
        File dir=Files.createTempDirectory("speech-prefetch-test-").toFile();
        try {
            int ticket=slot.begin(0,200);check(slot.pending()&&slot.matches(0));
            rejects(()->slot.take(0));rejects(()->slot.begin(200,400));
            File first=File.createTempFile("first-",".wav",dir);
            check(!slot.complete(ticket,1,200,first,null));
            check(!slot.complete(ticket,0,201,first,null));check(slot.pending());
            check(slot.complete(ticket,0,200,first,null));check(!slot.pending()&&slot.end()==200);
            rejects(()->slot.take(200));
            File playing=slot.take(0);check(playing==first);check(!slot.matches(0));
            rejects(()->slot.take(0));
            int next=slot.begin(200,400);File second=File.createTempFile("second-",".wav",dir);
            check(slot.complete(next,200,400,second,null));
            check(playing.exists()&&second.exists());
            // Pause/stop after the result arrived returns ownership for cleanup.
            delete(slot.cancel());check(!second.exists()&&playing.exists());delete(playing);
            // A result posted before cancellation cannot enter a resumed session, even at identical offsets.
            int old=slot.begin(200,400);check(slot.cancel()==null);
            int resumed=slot.begin(200,400);File late=File.createTempFile("stale-",".wav",dir);
            check(!slot.complete(old,200,400,late,null));delete(late);check(slot.pending());
            check(slot.complete(resumed,200,400,null,"HTTP 429"));
            check(!slot.pending()&&slot.matches(200)&&slot.error().equals("HTTP 429"));
            rejects(()->slot.take(200));check(slot.cancel()==null);
            // Repeated cancellation + out-of-order/duplicate delivery never steals a live result.
            for(int i=0;i<100;i++){
                int stale=slot.begin(400,600);slot.cancel();int current=slot.begin(400,600);
                File rejected=File.createTempFile("rejected-",".wav",dir),accepted=File.createTempFile("accepted-",".wav",dir);
                check(!slot.complete(stale,400,600,rejected,null));delete(rejected);
                check(slot.complete(current,400,600,accepted,null));
                check(!slot.complete(current,400,600,null,"duplicate"));
                File result=slot.take(400);check(result==accepted);delete(result);
            }
            check(dir.list().length==0);
        }finally{for(File file:dir.listFiles())file.delete();dir.delete();}
        System.out.println("SpeechPrefetch: "+checks+" checks OK; one-slot ownership, pause/stop/reset, stale+duplicate callbacks, offset validation, errors and temporary-file cleanup");
    }
}
