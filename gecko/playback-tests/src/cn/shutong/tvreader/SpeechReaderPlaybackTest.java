package cn.shutong.tvreader;

import android.content.Context;
import android.media.MediaPlayer;
import android.os.Handler;
import java.io.*;
import java.lang.reflect.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.cert.Certificate;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;

/** Executes the real SpeechReader methods; no playback state machine lives in these tests. */
public final class SpeechReaderPlaybackTest {
    private static int assertions,passed;
    private static final List<FakeHttps> requests=new ArrayList<>();
    private static final String LONG_TEXT="第一句。第二句。"+"文".repeat(475);
    private static final SpeechReader.Cloud CLOUD=new SpeechReader.Cloud("https://playback.invalid/tts","test-only-placeholder","test-model","test-voice","",MiMoSpeech.PROTOCOL);
    interface Checked { void run() throws Exception; }
    static void check(boolean condition,String message) { assertions++;if(!condition)throw new AssertionError(message); }
    static void equal(Object expected,Object actual,String message) { check(Objects.equals(expected,actual),message+" (expected "+expected+", actual "+actual+")"); }
    static Object get(Object object,String field) throws Exception { Field f=object.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(object); }
    static void set(Object object,String field,Object value) throws Exception { Field f=object.getClass().getDeclaredField(field);f.setAccessible(true);f.set(object,value); }
    static Object call(Object object,String name,Class<?>[] types,Object... arguments) throws Exception {
        Method method=object.getClass().getDeclaredMethod(name,types);method.setAccessible(true);
        try{return method.invoke(object,arguments);}catch(InvocationTargetException e){if(e.getCause() instanceof Exception)throw (Exception)e.getCause();throw e;}
    }
    static void drainedDeletes() throws Exception { Field f=SpeechReader.class.getDeclaredField("cleanup");f.setAccessible(true);((ExecutorService)f.get(null)).submit(()->{}).get(5,TimeUnit.SECONDS); }
    static void receive(SpeechReader reader,int epoch,int slot,int start,int end,File file,String error) throws Exception {
        call(reader,"receive",new Class<?>[]{int.class,int.class,int.class,int.class,File.class,String.class},epoch,slot,start,end,file,error);
    }
    static final class ManualExecutor extends AbstractExecutorService {
        final Deque<Runnable> tasks=new ArrayDeque<>();boolean shutdown;int submitted;
        public void execute(Runnable task) { if(shutdown)throw new RejectedExecutionException();submitted++;tasks.add(task); }
        public void shutdown() { shutdown=true; }
        public List<Runnable> shutdownNow() { shutdown=true;List<Runnable> pending=new ArrayList<>(tasks);tasks.clear();return pending; }
        public boolean isShutdown() { return shutdown; }
        public boolean isTerminated() { return shutdown&&tasks.isEmpty(); }
        public boolean awaitTermination(long timeout,TimeUnit unit) { return isTerminated(); }
        void runNext() { check(!tasks.isEmpty(),"expected submitted synthesis task");Runnable task=tasks.remove();task.run();if(task instanceof Future<?>&&!((Future<?>)task).isCancelled()){try{((Future<?>)task).get();}catch(Exception e){throw new AssertionError("network task failed outside production exception handling",e);}} }
    }
    static final class Events implements SpeechReader.Listener {
        final List<String> ranges=new ArrayList<>(),errors=new ArrayList<>(),chapterBodies=new ArrayList<>();final List<Integer> positions=new ArrayList<>(),chapterRequests=new ArrayList<>();int changes,finished;
        public void position(int offset) { positions.add(offset); }
        public void range(int start,int end) { ranges.add(start+":"+end); }
        public void changed() { changes++; }
        public void finished() { finished++; }
        public void error(String message) { errors.add(message); }
        public void requestChapter(int index) { chapterRequests.add(index); }
        public void chapterStarted(int index,String text) { chapterBodies.add(index+":"+text); }
        String lastRange() { return ranges.get(ranges.size()-1); }
    }
    static final class Fixture implements AutoCloseable {
        final Context context;final Events events=new Events();final SpeechReader reader;final ManualExecutor network=new ManualExecutor(),chapterNetwork=new ManualExecutor();
        Fixture() throws Exception {
            Handler.reset();requests.clear();MediaPlayer.instances.clear();
            Path root=Path.of(System.getProperty("playback.test.output","out/playback-tests"),"tmp");Files.createDirectories(root);
            context=new Context(Files.createTempDirectory(root,"case-").toFile());reader=new SpeechReader(context,events);
            ((ExecutorService)get(reader,"network")).shutdownNow();set(reader,"network",network);
            ((ExecutorService)get(reader,"chapterNetwork")).shutdownNow();set(reader,"chapterNetwork",chapterNetwork);
        }
        void start(String text) { reader.start(text,0,1f,CLOUD); }
        void arrive() { network.runNext();Handler.flush(); }
        MediaPlayer player() throws Exception { return (MediaPlayer)get(reader,"player"); }
        MediaPlayer prepare() throws Exception { MediaPlayer p=player();check(p!=null,"player created");p.firePrepared();Handler.flush();return p; }
        MediaPlayer playing(String text) throws Exception { start(text);arrive();return prepare(); }
        @SuppressWarnings("unchecked") SpeechText.Prefetch<File> slot() throws Exception { return (SpeechText.Prefetch<File>)get(reader,"buffered"); }
        File bufferedFile() throws Exception { return (File)get(slot(),"value"); }
        int epoch() throws Exception { return (Integer)get(reader,"epoch"); }
        File playingFile() throws Exception { return (File)get(reader,"playingFile"); }
        public void close() throws Exception { reader.close();drainedDeletes();Handler.reset();try(var paths=Files.walk(context.getCacheDir().toPath())){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);} }
        void healthy() { equal(List.of(),events.errors,"no playback error callbacks"); }
    }
    static final class FakeHttps extends HttpsURLConnection {
        final ByteArrayOutputStream body=new ByteArrayOutputStream();boolean disconnected;final CountDownLatch disconnectedSignal=new CountDownLatch(1);
        FakeHttps(URL url) { super(url);requests.add(this); }
        public void connect() {}
        public void disconnect() { disconnected=true;disconnectedSignal.countDown(); }
        public boolean usingProxy() { return false; }
        public String getCipherSuite() { return "TEST"; }
        public Certificate[] getLocalCertificates() { return null; }
        public Certificate[] getServerCertificates() { return null; }
        public OutputStream getOutputStream() { return body; }
        static boolean limitOnce;
        public int getResponseCode() { if(limitOnce){limitOnce=false;return 429;}return 200; }
        public String getContentType() { return "application/json; charset=utf-8"; }
        public InputStream getInputStream() {
            byte[] wav=new byte[44];System.arraycopy("RIFF".getBytes(StandardCharsets.US_ASCII),0,wav,0,4);System.arraycopy("WAVE".getBytes(StandardCharsets.US_ASCII),0,wav,8,4);
            String data=java.util.Base64.getEncoder().encodeToString(wav);
            String json=new org.json.JSONObject().put("choices",new org.json.JSONArray().put(new org.json.JSONObject().put("message",new org.json.JSONObject().put("audio",new org.json.JSONObject().put("data",data))))).toString();
            return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
        }
    }
    static void pauseRetainsPreparedAndCachedNext() throws Exception {
        try(Fixture f=new Fixture()) {
            MediaPlayer p=f.playing(LONG_TEXT);f.arrive();File current=f.playingFile(),cached=f.bufferedFile();
            check(current.exists()&&cached.exists(),"current and prefetched WAV files exist");p.position=3456;
            int ticket=f.epoch(),submitted=f.network.submitted;Object request=get(f.reader,"request"),slot=f.slot();
            f.reader.pause();check(f.reader.active()&&f.reader.paused(),"pause remains active");
            check(p==f.player()&&!p.released,"pause retains exact player instance");check((Boolean)get(f.reader,"prepared"),"pause retains prepared state");
            equal(3456,p.position,"pause preserves playback milliseconds");equal(ticket,f.epoch(),"pause preserves epoch");
            check(current==f.playingFile()&&cached==f.bufferedFile()&&slot==f.slot(),"pause retains exact current file and prefetch slot/file");
            check(request==get(f.reader,"request"),"pause retains request handle");check(current.exists()&&cached.exists(),"pause does not delete retained files");
            equal(1,p.pauses,"pause once");f.reader.pause();equal(1,p.pauses,"repeated pause is idempotent");
            f.reader.resume();f.reader.resume();check(f.player()==p&&p.playing,"resume restarts same player");equal(2,p.starts,"repeated resume does not double start");
            equal(3456,p.position,"resume does not seek or restart");equal(submitted,f.network.submitted,"resume does not synthesize or duplicate cached prefetch");
            equal(2,requests.size(),"only initial and one prefetch HTTPS request");f.healthy();
        }
    }
    static void pausedInitialResponseCachesWithoutPlaying() throws Exception {
        try(Fixture f=new Fixture()) {
            f.start("第一句。第二句。");int ticket=f.epoch();f.reader.pause();f.network.runNext();
            check(f.player()==null&&f.slot().pending(),"network completion waits for explicit main flush");
            Handler.flush();File cached=f.bufferedFile();check(cached!=null&&cached.exists(),"paused initial WAV is cached");
            check(f.player()==null&&f.reader.paused(),"paused result creates no player");equal(ticket,f.epoch(),"paused response keeps epoch");
            f.reader.resume();MediaPlayer p=f.player();check(p!=null&&p.dataSource.equals(cached.getAbsolutePath()),"resume consumes cached initial WAV");
            equal(1,f.network.submitted,"resume does not resynthesize initial audio");f.prepare();check(p.playing,"cached audio starts after prepared callback");f.healthy();
        }
    }
    static void pausedPrefetchArrivalWaitsForResume() throws Exception {
        try(Fixture f=new Fixture()) {
            MediaPlayer p=f.playing(LONG_TEXT);p.position=2222;int ticket=f.epoch();f.reader.pause();f.arrive();
            File cached=f.bufferedFile();check(cached!=null&&cached.exists(),"in-flight next WAV lands in slot while paused");
            check(f.player()==p&&!p.playing,"prefetch completion does not restart paused current player");equal(1,p.starts,"arrival does not start player");
            equal(2,f.network.submitted,"arrival schedules no additional synthesis");equal(ticket,f.epoch(),"arrival retains ticket");
            f.reader.resume();check(f.player()==p&&p.playing,"resume uses paused player");equal(2222,p.position,"position survives asynchronous response");
            check(f.bufferedFile()==cached,"resume retains ready next WAV");equal(2,f.network.submitted,"resume does not replace ready slot");f.healthy();
        }
    }
    static void pausedPrepareCompletionDoesNotStart() throws Exception {
        try(Fixture f=new Fixture()) {
            f.start(LONG_TEXT);f.arrive();MediaPlayer p=f.player();f.reader.pause();p.firePrepared();
            check(!(Boolean)get(f.reader,"prepared"),"prepared callback is queued");Handler.flush();
            check((Boolean)get(f.reader,"prepared")&&p==f.player(),"prepared state retained while paused");
            equal(0,p.starts,"prepare completion while paused does not play");equal(1,f.network.submitted,"prepare completion while paused does not prefetch");
            f.reader.resume();equal(1,p.starts,"resume starts prepared player once");equal(2,f.network.submitted,"first resume begins exactly one next prefetch");f.healthy();
        }
    }
    static void resumeBeforePreparedWaits() throws Exception {
        try(Fixture f=new Fixture()) {
            f.start(LONG_TEXT);f.arrive();MediaPlayer p=f.player();f.reader.pause();f.reader.resume();
            check(f.player()==p&&!f.reader.paused(),"resume retains preparing player");equal(0,p.starts,"resume does not start before prepared");
            equal(1,f.network.submitted,"resume before prepared does not resynthesize");p.firePrepared();Handler.flush();
            equal(1,p.starts,"later prepare starts once");equal(2,f.network.submitted,"later prepare prefetches exactly once");f.healthy();
        }
    }
    static void repeatedResumeDoesNotDuplicatePendingPrefetch() throws Exception {
        try(Fixture f=new Fixture()) {
            MediaPlayer p=f.playing(LONG_TEXT);Object request=get(f.reader,"request");
            for(int i=0;i<4;i++){p.position=1000+i;f.reader.pause();f.reader.resume();}
            equal(2,f.network.submitted,"four resume cycles keep a single pending prefetch");equal(1,f.network.tasks.size(),"only one network task waits");
            check(request==get(f.reader,"request"),"resume preserves pending request handle");check(f.slot().pending(),"same prefetch still pending");
            equal(1,requests.size(),"only initial request executed before pending prefetch");f.healthy();
        }
    }
    static void cachedNextIsReusedAcrossSegmentBoundary() throws Exception {
        try(Fixture f=new Fixture()) {
            MediaPlayer first=f.playing(LONG_TEXT);int boundary=(Integer)get(f.reader,"playingEnd");f.arrive();File cached=f.bufferedFile();
            f.reader.pause();f.reader.resume();first.fireCompletion();Handler.flush();MediaPlayer second=f.player();
            check(second!=null&&second!=first&&first.released,"completion creates next player and releases completed one");
            equal(cached.getAbsolutePath(),second.dataSource,"next player uses exact prefetched file");equal(boundary,get(f.reader,"playingStart"),"next segment starts at previous exclusive end");
            equal(2,f.network.submitted,"boundary does not synthesize cached segment");f.prepare();equal(3,f.network.submitted,"next playback schedules one following segment");
            drainedDeletes();check(!Files.exists(Path.of(first.dataSource)),"completed WAV deleted");check(cached.exists(),"current second WAV retained");f.healthy();
        }
    }
    static void stopReleasesDeletesAndRejectsLateResult() throws Exception {
        try(Fixture f=new Fixture()) {
            MediaPlayer p=f.playing(LONG_TEXT);f.arrive();File current=f.playingFile(),cached=f.bufferedFile();int ticket=f.epoch();
            f.reader.pause();f.reader.stop();drainedDeletes();
            check(!f.reader.active()&&!f.reader.paused(),"stop fully deactivates");check(p.released&&f.player()==null,"stop releases retained player");
            check(!current.exists()&&!cached.exists(),"stop deletes current and cached files");equal(ticket+1,f.epoch(),"stop invalidates epoch");
            check(!f.slot().pending()&&f.bufferedFile()==null,"stop clears prefetch");equal("-1:-1",f.events.lastRange(),"stop clears range");
            File late=File.createTempFile("late-",".wav",f.context.getCacheDir());receive(f.reader,ticket,0,0,10,late,null);drainedDeletes();
            check(!late.exists()&&f.player()==null,"late old-epoch WAV deleted, never played");
            f.reader.resume();check(f.player()==null&&!f.reader.active(),"resume after stop cannot resurrect session");f.healthy();
        }
    }
    static void queuedReceiveAfterStopCannotResurrect() throws Exception {
        try(Fixture f=new Fixture()) {
            f.start("第一句。");f.network.runNext();File[] files=f.context.getCacheDir().listFiles();equal(1,files.length,"real synthesis produced one queued WAV");
            f.reader.stop();Handler.flush();drainedDeletes();check(f.player()==null&&!files[0].exists(),"real queued receive after stop discards WAV");
            equal(0,MediaPlayer.instances.size(),"queued result never creates player");f.healthy();
        }
    }
    static void latePrepareAndCompletionAfterStopAreIgnored() throws Exception {
        try(Fixture f=new Fixture()) {
            f.start("第一句。");f.arrive();MediaPlayer p=f.player();p.firePrepared();p.fireCompletion();f.reader.stop();Handler.flush();
            equal(0,p.starts,"late prepare does not restart released player");check(f.player()==null&&!f.reader.active(),"late completion cannot advance stopped session");
            equal(0,f.events.finished,"stopped session does not signal finished");f.healthy();
        }
    }
    static void highlightUsesPlaybackMillisecondsAndFreezesWhilePaused() throws Exception {
        try(Fixture f=new Fixture()) {
            f.reader.start("前缀：第一句。第二句。",3,1f,CLOUD);f.arrive();MediaPlayer p=f.prepare();equal("3:7",f.events.lastRange(),"first range includes global segment offset");
            int initial=f.events.ranges.size();Handler.advance(120);equal(initial,f.events.ranges.size(),"same sentence is not emitted repeatedly");
            p.position=9000;Handler.advance(120);equal("7:11",f.events.lastRange(),"range follows player milliseconds");equal(7,f.events.positions.get(f.events.positions.size()-1),"position callback matches range start");
            f.reader.pause();int ranges=f.events.ranges.size();p.position=0;Handler.advance(10000);equal(ranges,f.events.ranges.size(),"highlight stays frozen while paused");
            f.reader.resume();equal("3:7",f.events.lastRange(),"resume refreshes from current player milliseconds");f.reader.stop();equal(0,Handler.pending(),"stop removes progress callback");f.healthy();
        }
    }
    static void deniedInitialAudioFocusCanRetry() throws Exception {
        try(Fixture f=new Fixture()) {
            f.context.audio.grant=false;f.start("第一句。");check(f.reader.active()&&f.reader.paused(),"focus denial leaves retryable paused session");
            equal(0,f.network.submitted,"no synthesis without audio focus");f.reader.resume();check(f.reader.paused(),"denied retry remains paused");
            f.context.audio.grant=true;f.reader.resume();equal(1,f.network.submitted,"grant starts exactly one synthesis");f.arrive();MediaPlayer p=f.prepare();
            check(p.playing&&!f.reader.paused(),"focus retry eventually plays");f.healthy();
        }
    }
    static void deniedResumePreservesPlayerAndCanRetry() throws Exception {
        try(Fixture f=new Fixture()) {
            MediaPlayer p=f.playing("第一句。");p.position=4567;f.reader.pause();int ticket=f.epoch();
            f.context.audio.grant=false;f.reader.resume();check(f.reader.paused()&&f.player()==p&&!p.playing,"denied resume retains paused player");
            equal(4567,p.position,"denied resume retains position");equal(ticket,f.epoch(),"denied resume retains epoch");equal(1,p.starts,"denied resume cannot start");
            f.context.audio.grant=true;f.reader.resume();check(p.playing&&f.player()==p,"later grant reuses player");equal(2,p.starts,"granted retry starts once");
            equal(1,f.network.submitted,"focus retries do not synthesize current segment again");f.healthy();
        }
    }
    static void focusLossPostsPauseOnMainQueue() throws Exception {
        try(Fixture f=new Fixture()) {
            MediaPlayer p=f.playing("第一句。");p.position=3000;f.context.audio.loseFocus();check(!f.reader.paused(),"focus callback waits for main queue");
            Handler.flush();check(f.reader.paused()&&!p.playing&&p==f.player(),"focus loss pauses retaining player");equal(3000,p.position,"focus-loss pause keeps position");f.healthy();
        }
    }
    static void pausedBoundaryWaitsAndConsumesReadyNext() throws Exception {
        try(Fixture f=new Fixture()) {
            MediaPlayer p=f.playing(LONG_TEXT);f.arrive();File cached=f.bufferedFile();int end=(Integer)get(f.reader,"playingEnd");
            f.reader.pause();p.fireCompletion();Handler.flush();check(f.player()==null&&f.reader.paused(),"completion while paused does not advance playback");
            equal(end,get(f.reader,"offset"),"completion advances offset exactly to boundary");check(f.bufferedFile()==cached,"completion keeps next file");
            f.reader.resume();equal(cached.getAbsolutePath(),f.player().dataSource,"resume at boundary consumes prefetched next file");equal(2,f.network.submitted,"boundary resume does not resynthesize");f.healthy();
        }
    }
    static void staleSlotResultIsDeletedWithoutReplacingCache() throws Exception {
        try(Fixture f=new Fixture()) {
            f.start("第一句。");int ticket=f.epoch();int end=f.slot().end();File stale=File.createTempFile("stale-",".wav",f.context.getCacheDir());
            receive(f.reader,ticket,999,0,end,stale,null);drainedDeletes();check(!stale.exists()&&f.slot().pending(),"same-epoch wrong-slot result discarded");
            f.arrive();f.prepare();check(f.player().playing,"valid pending result still accepted");f.healthy();
        }
    }
    static void stopCancelsPendingNetworkAndDisconnects() throws Exception {
        try(Fixture f=new Fixture()) {
            MediaPlayer p=f.playing(LONG_TEXT);Future<?> pending=(Future<?>)get(f.reader,"request");File current=f.playingFile();
            FakeHttps open=(FakeHttps)new URL("https://playback.invalid/in-flight").openConnection();set(f.reader,"connection",open);
            f.reader.pause();check(!pending.isCancelled(),"pause does not cancel pending synthesis");f.reader.stop();
            check(pending.isCancelled(),"stop cancels pending network Future");check(get(f.reader,"request")==null&&get(f.reader,"connection")==null,"stop clears request and connection references");
            check(open.disconnectedSignal.await(5,TimeUnit.SECONDS),"stop dispatches HTTPS disconnect to real SpeechConnection executor");
            int before=requests.size();f.network.tasks.remove().run();equal(before,requests.size(),"cancelled pending task cannot open another connection");
            drainedDeletes();check(p.released&&!current.exists(),"stop cleans retained player and file while network pending");f.healthy();
        }
    }
    static void restartedSessionRejectsOldQueuedResult() throws Exception {
        try(Fixture f=new Fixture()) {
            f.start("旧的第一句。");f.network.runNext();File old=f.context.getCacheDir().listFiles()[0];int oldTicket=f.epoch();
            f.reader.stop();f.start("新的第一句。");check(f.epoch()!=oldTicket,"restarted session has fresh epoch");Handler.flush();drainedDeletes();
            check(!old.exists()&&f.player()==null&&f.slot().pending(),"old queued WAV cannot fill new session slot");
            check(f.reader.active()&&!f.reader.paused(),"old response cannot deactivate new session");f.arrive();MediaPlayer p=f.prepare();
            check(p.playing,"new session valid response still plays");equal(2,f.network.submitted,"one synthesis per session");f.healthy();
        }
    }
    static void normalCompletionClearsRangeAndFinishesOnce() throws Exception {
        try(Fixture f=new Fixture()) {
            MediaPlayer p=f.playing("第一句。第二句。");File current=f.playingFile();p.fireCompletion();Handler.flush();drainedDeletes();
            check(!f.reader.active()&&f.player()==null&&p.released,"natural final completion releases player and stops session");
            check(!current.exists(),"natural completion deletes final file");equal(1,f.events.finished,"natural completion signals finished once");
            equal("-1:-1",f.events.lastRange(),"natural completion clears highlight");equal(0,Handler.pending(),"natural completion removes progress timer");f.healthy();
        }
    }
    static void nextChapterIsPreparedAndPlayedContinuously() throws Exception {
        try(Fixture f=new Fixture()) {
            String nextText="甲乙丙丁戊己庚辛壬癸，故事继续。".repeat(28);
            f.reader.start("本章正文。",0,1f,CLOUD,0,2);equal(List.of(1),f.events.chapterRequests,"next chapter requested immediately when narration starts");f.arrive();MediaPlayer first=f.prepare();
            f.reader.prepareChapter(1,nextText);equal(1,f.chapterNetwork.submitted,"one background worker prepares the next chapter");
            f.chapterNetwork.runNext();Handler.flush();
            Object prepared=get(f.reader,"preparedChapter");check(prepared!=null,"complete next chapter is retained in chapter slot");
            @SuppressWarnings("unchecked") ArrayDeque<Object> segments=(ArrayDeque<Object>)get(prepared,"segments");check(segments.size()>1,"next chapter is split into speech segments");
            File firstChapterFile=(File)get(segments.peekFirst(),"file");check(firstChapterFile.exists(),"prefetched chapter audio exists in device cache");
            check(MediaPlayer.instances.size()==2,"next chapter player prepared before boundary");
            MediaPlayer standby=MediaPlayer.instances.get(1);standby.firePrepared();Handler.flush();
            check(first.linked==standby&&!standby.playing,"standby linked without early playback");
            first.fireCompletion();Handler.flush();
            check(standby.playing&&standby.starts==1,"automatic handoff starts exactly once");
            equal(List.of("1:"+nextText),f.events.chapterBodies,"chapter callback occurs after next audio preparation");
            equal(1,get(f.reader,"currentChapter"),"speech session advanced chapter index");
            equal(List.of(1),f.events.chapterRequests,"last chapter does not request beyond book boundary");
            MediaPlayer second=f.player();check(second!=null&&second!=first,"chapter boundary immediately creates next player");
            equal(firstChapterFile.getAbsolutePath(),second.dataSource,"playback consumes first prefetched chapter WAV");
            while(f.reader.active()){
                MediaPlayer current=f.player();if(current==null)break;
                if(!f.network.tasks.isEmpty())f.arrive();current.fireCompletion();Handler.flush();
            }
            check(!f.reader.active(),"last chapter completes without looping");equal(1,f.events.finished,"book completion reported once");drainedDeletes();
            check(!firstChapterFile.exists(),"played chapter WAV is deleted after playback");f.healthy();
        }
    }
    static void throttledPreload() throws Exception {
        try(Fixture f=new Fixture()){
            f.reader.start("Current.",0,1f,CLOUD,0,2);
            f.reader.prepareChapter(1,"Following.");
            CountDownLatch gate=(CountDownLatch)get(f.reader,"firstAudio");
            equal(1L,gate.getCount(),"preload waits for initial synthesis");
            f.arrive();MediaPlayer first=f.prepare();
            equal(0L,gate.getCount(),"first audio opens preload gate");
            FakeHttps.limitOnce=true;
            f.chapterNetwork.runNext();Handler.flush();
            equal(3,requests.size(),"one retry after 429");
            MediaPlayer standby=MediaPlayer.instances.get(1);
            standby.firePrepared();Handler.flush();
            check(first.linked==standby,"retry supplies playable audio");
            f.reader.pause();
            check(standby.released&&first.linked==null,"pause detaches queued player");
            f.reader.resume();
            check(MediaPlayer.instances.size()==3,"resume prepares cached file again");
            f.reader.stop();drainedDeletes();f.healthy();
        }finally{FakeHttps.limitOnce=false;}
    }
    static void partialChapter() throws Exception {
        try(Fixture f=new Fixture()) {
            f.reader.start("Current.",0,1f,CLOUD,0,2);f.arrive();MediaPlayer first=f.prepare();
            f.reader.prepareChapter(1,"Next sentence. ".repeat(46));
            first.fireCompletion();Handler.flush();
            f.chapterNetwork.runNext();Handler.flush();
            check(f.prepare().playing,"first published segment starts playback");
            equal(2,f.network.submitted,"tail uses normal prefetch after first segment handoff");
            f.reader.stop();drainedDeletes();f.healthy();
        }
    }
    static void followingChapterPreparationDoesNotDeleteCurrentAudioQueue() throws Exception {
        try(Fixture f=new Fixture()) {
            String nextText="甲乙丙丁戊己庚辛壬癸，故事继续。".repeat(28);
            f.reader.start("本章正文。",0,1f,CLOUD,0,3);f.arrive();MediaPlayer first=f.prepare();
            f.reader.prepareChapter(1,nextText);f.chapterNetwork.runNext();Handler.flush();
            Object ready=get(f.reader,"preparedChapter");@SuppressWarnings("unchecked") ArrayDeque<Object> segments=(ArrayDeque<Object>)get(ready,"segments");
            first.fireCompletion();Handler.flush();MediaPlayer chapterPlayer=f.player();check(chapterPlayer!=null&&chapterPlayer!=first,"next chapter starts at prior chapter boundary");
            @SuppressWarnings("unchecked") ArrayDeque<Object> currentQueue=(ArrayDeque<Object>)get(f.reader,"preparedSegments");
            check(!currentQueue.isEmpty(),"remaining next-chapter WAV segments become active queue");
            f.prepare();equal(1,f.network.submitted,"cached chapter segment is not requested twice");
            File queued=(File)get(currentQueue.peekFirst(),"file");f.reader.prepareChapter(2,"第三章也已提前生成。".repeat(3));
            check(currentQueue.size()==segments.size()-1,"starting the following pre-generation keeps queued playback segments");
            check(queued.exists(),"current playback WAV remains available while following chapter generates");
            f.reader.stop();drainedDeletes();check(!queued.exists(),"stop cleans remaining current-chapter audio");f.healthy();
        }
    }
    static void pauseCancelsAndResumeRestartsChapterPreparation() throws Exception {
        try(Fixture f=new Fixture()) {
            f.reader.start("本章正文。",0,1f,CLOUD,0,2);f.arrive();MediaPlayer current=f.prepare();
            f.reader.prepareChapter(1,"下一章内容。".repeat(8));equal(1,f.chapterNetwork.submitted,"next chapter worker queued");
            f.reader.pause();check(f.reader.paused(),"reader pauses");check(!(Boolean)get(f.reader,"chapterPreparing"),"background chapter task no longer reports running after pause");
            f.reader.resume();check(!f.reader.paused()&&current.playing,"current player resumes");equal(2,f.chapterNetwork.submitted,"resume restarts the interrupted next chapter task");
            f.chapterNetwork.runNext();f.chapterNetwork.runNext();Handler.flush();
            check(get(f.reader,"preparedChapter")!=null,"resumed generation completes a ready chapter");f.reader.stop();f.healthy();
        }
    }
    static void run(String name,Checked test) throws Exception { test.run();passed++;System.out.println("PASS "+name); }
    public static void main(String[] arguments) throws Exception {
        URL.setURLStreamHandlerFactory(protocol -> {
            if("http".equals(protocol))return new URLStreamHandler(){protected URLConnection openConnection(URL url){throw new AssertionError("Blocked real HTTP: "+url);}};else if(!"https".equals(protocol))return null;
            return new URLStreamHandler(){protected URLConnection openConnection(URL url){if(!"playback.invalid".equals(url.getHost()))throw new AssertionError("Blocked non-test host: "+url);return new FakeHttps(url);}};
        });
        run("pause retains prepared player, position, files, slot, epoch",SpeechReaderPlaybackTest::pauseRetainsPreparedAndCachedNext);
        run("paused initial async WAV caches and resumes without synthesis",SpeechReaderPlaybackTest::pausedInitialResponseCachesWithoutPlaying);
        run("paused in-flight prefetch arrives without playing",SpeechReaderPlaybackTest::pausedPrefetchArrivalWaitsForResume);
        run("prepare completes while paused without automatic playback",SpeechReaderPlaybackTest::pausedPrepareCompletionDoesNotStart);
        run("resume before prepare waits and starts once",SpeechReaderPlaybackTest::resumeBeforePreparedWaits);
        run("repeated resume preserves one pending prefetch",SpeechReaderPlaybackTest::repeatedResumeDoesNotDuplicatePendingPrefetch);
        run("segment boundary reuses prefetched WAV",SpeechReaderPlaybackTest::cachedNextIsReusedAcrossSegmentBoundary);
        run("stop releases/deletes and rejects late epoch result",SpeechReaderPlaybackTest::stopReleasesDeletesAndRejectsLateResult);
        run("real queued receive after stop cannot resurrect",SpeechReaderPlaybackTest::queuedReceiveAfterStopCannotResurrect);
        run("late prepare/completion callbacks after stop ignored",SpeechReaderPlaybackTest::latePrepareAndCompletionAfterStopAreIgnored);
        run("highlight follows player milliseconds and freezes on pause",SpeechReaderPlaybackTest::highlightUsesPlaybackMillisecondsAndFreezesWhilePaused);
        run("initial audio focus denial can retry",SpeechReaderPlaybackTest::deniedInitialAudioFocusCanRetry);
        run("resume audio focus denial preserves player and can retry",SpeechReaderPlaybackTest::deniedResumePreservesPlayerAndCanRetry);
        run("focus loss marshals pause through main queue",SpeechReaderPlaybackTest::focusLossPostsPauseOnMainQueue);
        run("completion while paused waits and reuses next WAV",SpeechReaderPlaybackTest::pausedBoundaryWaitsAndConsumesReadyNext);
        run("stale slot result is rejected",SpeechReaderPlaybackTest::staleSlotResultIsDeletedWithoutReplacingCache);
        run("stop cancels pending synthesis and dispatches disconnect",SpeechReaderPlaybackTest::stopCancelsPendingNetworkAndDisconnects);
        run("restarted session rejects old queued WAV",SpeechReaderPlaybackTest::restartedSessionRejectsOldQueuedResult);
        run("natural completion cleans final audio and finishes once",SpeechReaderPlaybackTest::normalCompletionClearsRangeAndFinishesOnce);
        run("next chapter audio is prepared and auto-played",SpeechReaderPlaybackTest::nextChapterIsPreparedAndPlayedContinuously);
        run("throttled preload",SpeechReaderPlaybackTest::throttledPreload);
        run("partial chapter",SpeechReaderPlaybackTest::partialChapter);
        run("following chapter preparation preserves queued playback",SpeechReaderPlaybackTest::followingChapterPreparationDoesNotDeleteCurrentAudioQueue);
        run("pause cancels and resume restarts next-chapter generation",SpeechReaderPlaybackTest::pauseCancelsAndResumeRestartsChapterPreparation);
        System.out.println("SpeechReader playback regression: "+passed+" tests, "+assertions+" assertions passed");
    }
}
