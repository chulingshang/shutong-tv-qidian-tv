package cn.shutong.tvreader;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Activity-owned playback. All state/callbacks live on the main thread. */
final class SpeechReader {
    interface Listener {
        void position(int offset);
        void range(int start,int end);
        void changed();
        void finished();
        void error(String message);
        default void requestChapter(int index){}
        default void chapterStarted(int index,String text){}
    }
    static final class Cloud {
        final String endpoint, key, model, voice, instructions, profileId;
        final int protocol;
        final KeySource keySource;
        String referenceVoice;
        Cloud(String endpoint, String key, String model, String voice, String instructions,int protocol) {
            this(endpoint,key,model,voice,instructions,protocol,"",null);
        }
        Cloud(String endpoint,String key,String model,String voice,String instructions,int protocol,String profileId,KeySource keySource) {
            this.endpoint=endpoint;this.key=key;this.model=model;this.voice=voice;this.instructions=instructions;this.protocol=protocol;
            this.profileId=profileId;this.keySource=keySource;
        }
    }
    interface KeySource {String read() throws Exception;}
    interface VoiceListener {void progress(String message);void ready(boolean generated);void error(String message);}
    interface VoiceStates {void complete(String[] states);}
    private static final class SpeechFailure extends IOException {SpeechFailure(String message){super(message);}}
    static boolean validEndpoint(String endpoint) {
        try {
            URL u=new URL(endpoint);
            return u.getProtocol().equals("https") && !u.getHost().isEmpty() && u.getUserInfo()==null && u.getRef()==null && u.getQuery()==null;
        } catch (Exception e) { return false; }
    }
    private final Context context;
    private final Listener listener;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final AudioManager audio;
    private final ExecutorService network=Executors.newSingleThreadExecutor();
    private final ExecutorService chapterNetwork=Executors.newSingleThreadExecutor();
    private static final ExecutorService cleanup=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"speech-file-cleanup");t.setDaemon(true);return t;});
    private final SpeechText.Prefetch<File> buffered=new SpeechText.Prefetch<>();
    private static final class Segment {
        final int start,end;
        final File file;
        Segment(int start,int end,File file){this.start=start;this.end=end;this.file=file;}
    }
    private static final class PreparedChapter {
        final int index;
        final String text;
        final ArrayDeque<Segment> segments;
        PreparedChapter(int index,String text,ArrayDeque<Segment> segments){this.index=index;this.text=text;this.segments=segments;}
    }
    private final ArrayDeque<Segment> preparedSegments=new ArrayDeque<>();
    private final AudioManager.OnAudioFocusChangeListener focus=change->{if(change<0)main.post(this::pause);};
    private boolean active, paused, closed, preparingVoice,chapterPreparing,chapterFailed;
    private String text="", status="未开始";
    private int offset, epoch,currentChapter=-1,chapterCount=-1,nextChapterIndex=-1;
    private volatile int chapterTicket;
    private final AtomicInteger synthesisCount=new AtomicInteger();
    private volatile boolean chapterWorkerCancelled;
    private float rate=1f;
    private Cloud cloud;
    private Future<?> request;
    private Future<?> chapterRequest;
    private volatile HttpsURLConnection connection;
    private volatile HttpsURLConnection chapterConnection;
    private String nextChapterText;
    private PreparedChapter preparedChapter;
    private static void trace(String detail){System.out.println("STAudio "+detail);}
    // Some providers permit a single synthesis in flight. Never hold the gate on the UI thread.
    private final java.util.concurrent.locks.ReentrantLock synthesisGate=new java.util.concurrent.locks.ReentrantLock(true);
    private CountDownLatch firstAudio=new CountDownLatch(0);
    private static final class RateLimited extends IOException {}
    private MediaPlayer player;
    private File playingFile;
    private boolean prepared;
    private int playingStart,playingEnd,highlightStart=-1,highlightEnd=-1;
    private SpeechTiming timing;
    private final Runnable progress=new Runnable(){
        public void run(){
            if(!active||paused||player==null||!prepared)return;
            publishRange();main.postDelayed(this,120);
        }
    };

    SpeechReader(Context context, Listener listener) {
        this.context=context.getApplicationContext(); this.listener=listener;
        audio=(AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
    }
    boolean active(){return active;}
    boolean paused(){return paused;}
    String status(){return status;}
    String diagnostics(){
        int ms=-1;
        try{if(player!=null&&prepared)ms=player.getCurrentPosition();}catch(IllegalStateException ignored){}
        return "requests="+synthesisCount.get()+" positionMs="+ms+" player="+(player!=null)+" prepared="+prepared+" nextPending="+buffered.pending()+" chapterPreparing="+chapterPreparing+" chapterQueued="+preparedSegments.size();
    }
    void start(String text, int start, float rate, Cloud cloud) {
        start(text,start,rate,cloud,-1,-1);
    }
    void start(String text,int start,float rate,Cloud cloud,int chapterIndex,int totalChapters) {
        stop(); if(closed)return;
        if(cloud==null){listener.error("请先配置 AI 朗读接口");return;}
        this.text=text; this.offset=SpeechText.skipSpace(text,start); this.rate=rate; this.cloud=cloud;
        currentChapter=chapterIndex;chapterCount=totalChapters;
        if(offset>=text.length()){listener.error("当前章节已读完");return;}
        active=true; paused=false;firstAudio=new CountDownLatch(1);
        if(chapterCount>=0&&currentChapter>=0&&currentChapter+1<chapterCount)listener.requestChapter(currentChapter+1);
        next();
    }
    void prepareChapter(int index,String body){
        if(closed||!active||chapterCount<0||index!=currentChapter+1||body==null||body.trim().isEmpty())return;
        if(index==nextChapterIndex&&(chapterPreparing||preparedChapter!=null||chapterFailed))return;
        cancelChapterPreparation();nextChapterIndex=index;nextChapterText=body;chapterFailed=false;
        if(body.length()>60000){chapterFailed=true;chapterPreparing=false;status="下一章较长，将在播放时逐段生成";listener.changed();if(offset>=text.length())next();return;}
        chapterPreparing=true;status=offset>=text.length()?"正在生成下一章语音":"正在播放并预生成下一章";listener.changed();
        final int ticket=chapterTicket,session=epoch;final String source=body;final int target=index;final Cloud settings=cloud;final float speed=rate;
        chapterWorkerCancelled=false;
        final CountDownLatch initial=firstAudio;
        chapterRequest=chapterNetwork.submit(()->{
            int count=0; long bytes=0;
            try{
                initial.await();
                int cursor=0;
                while(cursor<source.length()){
                    if(chapterWorkerCancelled||ticket!=chapterTicket||Thread.currentThread().isInterrupted())throw new InterruptedException();
                    int start=SpeechText.skipSpace(source,cursor);
                    if(start>=source.length())break;
                    int end=SpeechText.end(source,start,220);
                    if(end<=start)throw new IOException("invalid chapter segment");
                    trace("preload begin index="+target+" start="+start);
                    File file=synthesizeFile(settings,source.substring(start,end),speed,true);
                    if(chapterWorkerCancelled||ticket!=chapterTicket||Thread.currentThread().isInterrupted()){file.delete();throw new InterruptedException();}
                    if(++count>256){file.delete();throw new SpeechFailure("下一章语音过长，将在播放时逐段生成");}
                    bytes+=file.length();
                    if(bytes>160L*1024L*1024L){file.delete();throw new SpeechFailure("下一章语音缓存超出本机上限，将在播放时逐段生成");}
                    // Transfer each file to the main thread as soon as it is playable.
                    Segment segment=new Segment(start,end,file);
                    main.post(()->{
                        if(!sessionLive(session)||ticket!=chapterTicket||target!=currentChapter+1){discard(file);return;}
                        if(preparedChapter==null)preparedChapter=new PreparedChapter(target,source,new ArrayDeque<>());
                        preparedChapter.segments.addLast(segment);warmBoundary();trace("cached index="+target+" start="+start);
                        if(offset>=text.length()&&!paused)next();
                    });
                    cursor=end;
                }
                main.post(()->{
                    if(!sessionLive(session)||ticket!=chapterTicket||target!=currentChapter+1)return;
                    chapterRequest=null;chapterPreparing=false;chapterFailed=false;
                    status=offset>=text.length()?"下一章语音已准备，正在接续":"正在播放，下一章语音已准备";listener.changed();
                    if(offset>=text.length()&&!paused)next();
                });
            }catch(Exception error){
                trace("preload failed "+error.getClass().getSimpleName());
                main.post(()->{
                    if(!sessionLive(session)||ticket!=chapterTicket)return;
                    chapterRequest=null;chapterPreparing=false;chapterFailed=true;status="下一章将边播边生成";listener.changed();
                    if(offset>=text.length()&&!paused)next();
                });
            }
        });
    }
    private static void deleteSegments(ArrayDeque<Segment> segments){while(!segments.isEmpty()){Segment segment=segments.removeFirst();if(segment.file!=null)segment.file.delete();}}
    private void cancelChapterPreparation(){
        chapterTicket++;chapterWorkerCancelled=true;
        if(chapterRequest!=null){chapterRequest.cancel(true);chapterRequest=null;}
        HttpsURLConnection c=chapterConnection;if(c!=null){chapterConnection=null;SpeechConnection.disconnect(c);}
        if(preparedChapter!=null){deleteSegments(preparedChapter.segments);preparedChapter=null;}
        chapterPreparing=false;chapterFailed=false;nextChapterIndex=-1;nextChapterText=null;
    }
    void chapterUnavailable(String message){if(!active)return;stop();listener.error(message);}
    void resume(){
        if(!active||!paused||closed)return;
        if(!audioFocus())return;
        paused=false;
        if(nextChapterText!=null&&preparedChapter==null&&!chapterPreparing&&!chapterFailed)prepareChapter(nextChapterIndex,nextChapterText);
        if(player==null)next();
        else if(prepared)startPlayer(epoch,player);
        else{status="AI 正在准备音频";listener.changed();}
    }
    void pause(){
        if(!active||paused)return;
        paused=true;main.removeCallbacks(progress);
        releaseStandby();pauseChapterPreparation();
        try{if(player!=null&&prepared&&player.isPlaying())player.pause();}
        catch(IllegalStateException e){fail("音频暂停失败，请重新开始朗读");return;}
        // Keep the player, the current file, and the one in-flight/ready prefetch slot.
        // A request already sent may finish while paused, but no next request starts.
        audio.abandonAudioFocus(focus);status="已暂停（保留播放位置）";listener.changed();
    }
    private void pauseChapterPreparation(){
        if(!chapterPreparing)return;
        chapterTicket++;chapterWorkerCancelled=true;
        if(chapterRequest!=null){chapterRequest.cancel(true);chapterRequest=null;}
        HttpsURLConnection c=chapterConnection;if(c!=null){chapterConnection=null;SpeechConnection.disconnect(c);}
        chapterPreparing=false;
    }
    void stop(){
        releaseStandby();active=false;paused=false;preparingVoice=false;deleteSegments(preparedSegments);cancelChapterPreparation();cancel();text="";cloud=null;status="未开始";listener.range(-1,-1);listener.changed();
    }
    void cancelVoicePreparation(){if(preparingVoice)stop();}
    void close(){if(closed)return;stop();closed=true;network.shutdownNow();chapterNetwork.shutdownNow();}
    private static void discard(File file){if(file!=null)cleanup.execute(()->file.delete());}
    private void cancel(){
        epoch++;
        main.removeCallbacks(progress);prepared=false;timing=null;highlightStart=highlightEnd=-1;
        discard(buffered.cancel());
        if(request!=null){request.cancel(true);request=null;}
        HttpsURLConnection c=connection;if(c!=null){connection=null;SpeechConnection.disconnect(c);}
        if(player!=null){player.release();player=null;}
        discard(playingFile);playingFile=null;
        audio.abandonAudioFocus(focus);
    }
    private boolean sessionLive(int ticket){return !closed&&active&&ticket==epoch;}
    private boolean live(int ticket){return sessionLive(ticket)&&!paused;}
    private boolean voiceLive(int ticket){return !closed&&preparingVoice&&ticket==epoch;}
    void voiceStates(VoiceStates callback){
        stop();if(closed)return;preparingVoice=true;final int ticket=epoch;
        request=network.submit(()->{
            String[] states=new String[MiMoVoices.ALL.length];
            for(int i=0;i<states.length;i++)states[i]=MiMoVoices.available(context.getFilesDir(),name->context.getAssets().open(name),MiMoVoices.ALL[i])?"已就绪，可直接使用":"未就绪，选择后检查并创建";
            main.post(()->{if(voiceLive(ticket)){preparingVoice=false;callback.complete(states);}});
        });
    }
    void prepareVoice(MiMoVoices.Profile profile,Cloud settings,VoiceListener callback){
        stop();if(closed)return;preparingVoice=true;final int ticket=epoch;
        callback.progress("正在检查本机参考样音…");
        request=network.submit(()->{
            try{
                boolean generated=false;
                try{MiMoVoices.read(context.getFilesDir(),name->context.getAssets().open(name),profile);}
                catch(FileNotFoundException missing){
                    if(settings==null||settings.protocol!=MiMoSpeech.PROTOCOL||!MiMoSpeech.ENDPOINT.equals(settings.endpoint))
                        throw new SpeechFailure("请先配置小米 MiMo 官方接口，再创建专属音色");
                    main.post(()->{if(voiceLive(ticket))callback.progress("首次创建“"+profile.name+"”…\n正在合成完整参考故事，通常需要几十秒，可取消。\n完成后保存在本机，以后直接复用。");});
                    byte[] wave=requestMiMo(settings,MiMoSpeech.designRequest(profile),120000);
                    MiMoVoices.validate(wave);MiMoVoices.interrupted();
                    MiMoVoices.save(context.getFilesDir(),profile,wave);generated=true;
                }
                final boolean created=generated;
                main.post(()->{if(voiceLive(ticket)){preparingVoice=false;callback.ready(created);}});
            }catch(Exception e){
                final String message=safeError(e,"音色创建失败，请检查网络与 MiMo 模型权限；原音色和设置未改变");
                main.post(()->{if(voiceLive(ticket)){preparingVoice=false;callback.error(message);}});
            }
        });
    }
    private static String safeError(Exception e,String fallback){
        return e instanceof SpeechFailure||e instanceof MiMoVoices.InvalidReference?e.getMessage():fallback;
    }
    private String key(Cloud settings) throws SpeechFailure {
        try{
            String token=settings.key;
            if(token.isEmpty()&&settings.keySource!=null)token=settings.keySource.read();
            if(token==null||token.trim().isEmpty()||token.indexOf('\n')>=0||token.indexOf('\r')>=0)throw new IOException();
            return token;
        }catch(Exception e){throw new SpeechFailure("无法读取已保存的 Key，请在 AI 接口设置中填写有效 Key");}
    }
    private static String httpError(int code){
        return code==401||code==403?"MiMo / AI 服务拒绝授权（HTTP "+code+"），请检查 Key 和所选语音模型权限":code==402||code==429?"MiMo / AI 服务额度不足或请求过快（HTTP "+code+"），请稍后重试":code>=300&&code<400?"AI 服务发生重定向，请填写最终 HTTPS 地址":"AI 服务返回 HTTP "+code+"，请检查模型与参数";
    }
    private byte[] requestMiMo(Cloud settings,JSONObject body,int timeout) throws Exception {return requestMiMo(settings,body,timeout,false);}
    private byte[] requestMiMo(Cloud settings,JSONObject body,int timeout,boolean chapter) throws Exception {
        if(!validEndpoint(settings.endpoint))throw new SpeechFailure("AI 语音接口地址无效");
        String token=key(settings);HttpsURLConnection c=(HttpsURLConnection)new URL(settings.endpoint).openConnection();
        try{
            if(chapter)chapterConnection=c;else connection=c;MiMoVoices.interrupted();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(timeout);c.setRequestMethod("POST");c.setDoOutput(true);
            c.setRequestProperty("Content-Type","application/json; charset=utf-8");c.setRequestProperty("Accept","application/json");c.setRequestProperty("Authorization","Bearer "+token);
            byte[] bytes=body.toString().getBytes("UTF-8");c.setFixedLengthStreamingMode(bytes.length);
            try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            int code=c.getResponseCode();trace("http="+code+" preload="+chapter);if(code==429&&timeout==60000)throw new RateLimited();if(code!=200)throw new SpeechFailure(httpError(code));
            String type=c.getContentType();
            if(type==null||!type.toLowerCase(Locale.ROOT).startsWith("application/json"))throw new SpeechFailure("MiMo 未返回预期的 JSON 音频，请检查接口");
            ByteArrayOutputStream json=new ByteArrayOutputStream();int total=0;
            try(InputStream in=c.getInputStream()){
                byte[] buffer=new byte[8192];int n;
                while((n=in.read(buffer))!=-1){MiMoVoices.interrupted();total+=n;if(total>17*1024*1024)throw new IOException();json.write(buffer,0,n);}
            }
            byte[] wave=android.util.Base64.decode(MiMoSpeech.audioData(json.toString("UTF-8")),android.util.Base64.DEFAULT);
            if(wave.length>12*1024*1024||!MiMoSpeech.isWave(wave))throw new SpeechFailure("MiMo 返回的 WAV 音频无效");
            MiMoVoices.interrupted();return wave;
        }finally{if(chapter){if(chapterConnection==c)chapterConnection=null;}else if(connection==c)connection=null;c.disconnect();}
    }
    private void fail(String message){stop();listener.error(message);}
    private boolean audioFocus(){
        if(audio.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED)return true;
        status="未能取得音频播放权限，请稍后继续";listener.changed();return false;
    }
    private void next(){
        if(closed||!active||paused)return;
        offset=SpeechText.skipSpace(text,offset);
        if(offset>=text.length()){
            if(chapterCount>=0&&currentChapter+1<chapterCount){
                if(preparedChapter!=null&&preparedChapter.index==currentChapter+1){
                    PreparedChapter ready=preparedChapter;preparedChapter=null;
                    deleteSegments(preparedSegments);preparedSegments.addAll(ready.segments);
                    // Keep the published prefix. Normal playback synthesizes the remaining tail.
                    cancelChapterPreparation();
                    text=ready.text;currentChapter=ready.index;nextChapterIndex=-1;nextChapterText=null;chapterFailed=false;offset=0;
                    listener.chapterStarted(currentChapter,text);if(currentChapter+1<chapterCount)listener.requestChapter(currentChapter+1);next();return;
                }
                if(chapterFailed&&nextChapterText!=null){
                    trace("fallback index="+(currentChapter+1));
                    text=nextChapterText;currentChapter++;nextChapterIndex=-1;nextChapterText=null;chapterFailed=false;chapterPreparing=false;offset=0;
                    listener.chapterStarted(currentChapter,text);if(currentChapter+1<chapterCount)listener.requestChapter(currentChapter+1);next();return;
                }
                status=chapterPreparing?"正在准备下一章语音":"正在读取下一章";listener.changed();listener.requestChapter(currentChapter+1);return;
            }
            stop();listener.finished();return;
        }
        if(!audioFocus()){paused=true;return;}
        if(!preparedSegments.isEmpty()&&preparedSegments.peekFirst().start==offset){Segment segment=preparedSegments.removeFirst();play(epoch,segment.end,segment.file);return;}
        if(buffered.matches(offset)){
            if(buffered.pending()){status="AI 正在接续下一段";listener.changed();return;}
            if(buffered.error()!=null){fail(buffered.error());return;}
            int end=buffered.end();File file=buffered.take(offset);
            play(epoch,end,file);return;
        }
        status="AI 生成语音中";listener.changed();prefetch(offset);
    }
    private void prefetch(int from){
        from=SpeechText.skipSpace(text,from);
        if(!active||paused||closed||from>=text.length()||buffered.matches(from))return;
        if(!preparedSegments.isEmpty()&&preparedSegments.peekFirst().start==from)return;
        final int start=from,end=SpeechText.end(text,from,220);
        final int slot=buffered.begin(start,end),ticket=epoch;
        synthesize(ticket,slot,start,end,text.substring(start,end),cloud,rate);
    }
    private void receive(int ticket,int slot,int start,int end,File file,String error){
        if(!sessionLive(ticket)||!buffered.complete(slot,start,end,file,error)){discard(file);return;}
        if(error==null)firstAudio.countDown();
        if(player==null&&!paused)next();
    }
    private File synthesizeFile(Cloud settings,String sentence,float speed,boolean chapter) throws Exception {
        for(int attempt=0;;attempt++){
            synthesisGate.lockInterruptibly();
            try{return synthesizeOnce(settings,sentence,speed,chapter);}
            catch(RateLimited limited){
                if(attempt!=0)throw new SpeechFailure(httpError(429));
            }finally{synthesisGate.unlock();}
            trace("retry 429 preload="+chapter);
            Thread.sleep(2000);
        }
    }
    private File synthesizeOnce(Cloud settings,String sentence,float speed,boolean chapter) throws Exception {
        synthesisCount.incrementAndGet();
        File file=null;HttpsURLConnection c=null;
        try{
            if(!validEndpoint(settings.endpoint))throw new IOException();
            boolean mimo=settings.protocol==MiMoSpeech.PROTOCOL;
            if(!settings.profileId.isEmpty()&&(!mimo||!MiMoSpeech.ENDPOINT.equals(settings.endpoint)))throw new SpeechFailure("专属音色仅支持小米 MiMo 官方接口，请重新选择音色或服务");
            if(mimo){
                String voice=settings.voice,model=settings.model;
                if(!settings.profileId.isEmpty()){
                    MiMoVoices.Profile profile=MiMoVoices.find(settings.profileId);
                    if(profile==null)throw new SpeechFailure("已保存的专属音色不存在，请重新选择");
                    if(settings.referenceVoice==null){byte[] wave;try{wave=MiMoVoices.read(context.getFilesDir(),name->context.getAssets().open(name),profile);}catch(FileNotFoundException e){throw new SpeechFailure("专属音色参考样音缺失，请在书童专属音色中创建后再朗读");}settings.referenceVoice="data:audio/wav;base64,"+android.util.Base64.encodeToString(wave,android.util.Base64.NO_WRAP);}
                    voice=settings.referenceVoice;model=MiMoSpeech.CLONE_MODEL;
                }
                byte[] wave=requestMiMo(settings,MiMoSpeech.request(model,voice,settings.instructions,sentence),60000,chapter);
                file=File.createTempFile("narration-",".wav",context.getCacheDir());try(OutputStream out=new FileOutputStream(file)){out.write(wave);}
            }else{
                String input=settings.protocol==1&&!settings.instructions.isEmpty()?settings.instructions+"<|endofprompt|>"+sentence:sentence;
                JSONObject body=new JSONObject().put("model",settings.model).put("voice",settings.voice).put("input",input).put("response_format","mp3").put("speed",speed);
                if(settings.protocol==2&&!settings.instructions.isEmpty())body.put("instructions",settings.instructions);
                c=(HttpsURLConnection)new URL(settings.endpoint).openConnection();if(chapter)chapterConnection=c;else connection=c;
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(45000);c.setRequestMethod("POST");c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json; charset=utf-8");c.setRequestProperty("Accept","audio/mpeg");c.setRequestProperty("Authorization","Bearer "+key(settings));
                byte[] bytes=body.toString().getBytes("UTF-8");c.setFixedLengthStreamingMode(bytes.length);try(OutputStream out=c.getOutputStream()){out.write(bytes);}
                int code=c.getResponseCode();trace("http="+code+" preload="+chapter);if(code==429)throw new RateLimited();if(code!=200)throw new SpeechFailure(httpError(code));String type=c.getContentType();
                if(type==null||!(type.toLowerCase(Locale.ROOT).startsWith("audio/")||type.toLowerCase(Locale.ROOT).startsWith("application/octet-stream")))throw new IOException();
                file=File.createTempFile("narration-",".mp3",context.getCacheDir());int total=0;
                try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(file)){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();total+=n;if(total>12*1024*1024)throw new IOException();out.write(buffer,0,n);}}
                if(total==0)throw new IOException();
            }
            MiMoVoices.interrupted();File result=file;file=null;return result;
        }finally{if(file!=null)file.delete();if(c!=null){if(chapter){if(chapterConnection==c)chapterConnection=null;}else if(connection==c)connection=null;c.disconnect();}}
    }
    private void synthesize(int ticket,int slot,int start,int end,String sentence,Cloud settings,float speed){
        request=network.submit(()->{
            File file=null;
            try{file=synthesizeFile(settings,sentence,speed,false);File result=file;file=null;main.post(()->receive(ticket,slot,start,end,result,null));}
            catch(Exception e){final String message=safeError(e,settings.protocol==MiMoSpeech.PROTOCOL?"MiMo 语音请求失败，请检查网络、Key、语音模型与音色；需返回 JSON 内嵌 WAV 音频":"AI 语音请求失败，请检查网络、HTTPS 地址及服务是否返回 MP3 音频");main.post(()->receive(ticket,slot,start,end,null,message));}
            finally{if(file!=null)file.delete();}
        });
    }
    // Link only the final segment to the following chapter. The queue owns the WAV.
    private MediaPlayer standby;
    private File standbyFile;
    private boolean standbyReady;
    private void releaseStandby(){
        if(standby==null)return;
        if(player!=null)try{player.setNextMediaPlayer(null);}catch(RuntimeException ignored){}
        standby.release();standby=null;standbyFile=null;standbyReady=false;
    }
    private void warmBoundary(){
        if(paused||player==null||!prepared||preparedChapter==null||standby!=null||
           SpeechText.skipSpace(text,playingEnd)<text.length())return;
        Segment head=preparedChapter.segments.peekFirst();
        if(head==null)return;
        try{
            MediaPlayer current=player;
            MediaPlayer p=new MediaPlayer();standby=p;standbyFile=head.file;
            p.setAudioStreamType(AudioManager.STREAM_MUSIC);p.setDataSource(head.file.getAbsolutePath());
            p.setOnErrorListener((mp,w,e)->{if(mp==standby)releaseStandby();return true;});
            p.setOnPreparedListener(mp->{
                if(mp!=standby||current!=player)return;
                standbyReady=true;
                try{current.setNextMediaPlayer(mp);trace("linked index="+(currentChapter+1));}
                catch(RuntimeException unsupported){trace("manual handoff");}
            });
            p.prepareAsync();
        }catch(Exception unavailable){releaseStandby();}
    }
    private void play(int ticket,int end,File file){
        if(!live(ticket)){discard(file);return;}
        trace("prepare index="+currentChapter+" offset="+offset);playingFile=file;playingStart=offset;playingEnd=end;prepared=false;timing=null;
        try {
            boolean handoff=standbyReady&&standbyFile==file;
            final MediaPlayer p;
            if(handoff){
                p=standby;standby=null;standbyReady=false;standbyFile=null;
                trace("handoff running="+p.isPlaying());
            }else{
                releaseStandby();p=new MediaPlayer();player=p;
                p.setAudioStreamType(AudioManager.STREAM_MUSIC);p.setDataSource(file.getAbsolutePath());
            }
            player=p;
            p.setOnPreparedListener(mp->{if(sessionLive(ticket)&&player==mp){
                prepared=true;timing=SpeechTiming.create(text.substring(playingStart,playingEnd),mp.getDuration());
                if(!paused)startPlayer(ticket,mp);
            }});
            p.setOnCompletionListener(mp->{if(sessionLive(ticket)&&player==mp){
                trace("complete index="+currentChapter);main.removeCallbacks(progress);mp.release();player=null;prepared=false;timing=null;discard(file);playingFile=null;offset=end;
                if(!paused)next();
            }});
            p.setOnErrorListener((mp,what,extra)->{if(sessionLive(ticket)&&player==mp)fail("AI 音频无法播放，请确认服务返回设备支持的 MP3 或 WAV");return true;});
            if(handoff){
                prepared=true;timing=SpeechTiming.create(text.substring(playingStart,playingEnd),p.getDuration());
                startPlayer(ticket,p);
            }else p.prepareAsync();
        }catch(Exception e){fail("无法播放 AI 音频");}
    }
    private void startPlayer(int ticket,MediaPlayer mp){
        if(!live(ticket)||player!=mp||!prepared)return;
        try{
            if(!mp.isPlaying())mp.start();warmBoundary();trace("started index="+currentChapter+" duration="+mp.getDuration());status=chapterPreparing?"AI 朗读中 · 正在预生成下一章":preparedChapter!=null?"AI 朗读中 · 下一章已准备":"AI 朗读中";listener.changed();
            main.removeCallbacks(progress);progress.run();prefetch(playingEnd);
        }catch(IllegalStateException e){fail("无法继续 AI 音频，请重新开始朗读");}
    }
    private void publishRange(){
        if(timing==null||player==null)return;
        try{
            int ms=player.getCurrentPosition(),start=playingStart+timing.startAt(ms),end=playingStart+timing.endAt(ms);
            if(start!=highlightStart||end!=highlightEnd){highlightStart=start;highlightEnd=end;listener.range(start,end);listener.position(start);}
        }catch(IllegalStateException ignored){}
    }
}
