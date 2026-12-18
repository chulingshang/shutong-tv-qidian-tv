package android.media;
import android.os.*;
import java.util.*;
/** A deliberately passive player; only tests fire prepare/completion callbacks. */
public final class MediaPlayer {
    public interface OnPreparedListener { void onPrepared(MediaPlayer player); }
    public interface OnCompletionListener { void onCompletion(MediaPlayer player); }
    public interface OnErrorListener { boolean onError(MediaPlayer player,int what,int extra); }
    public static final List<MediaPlayer> instances=new ArrayList<>();
    private OnPreparedListener onPrepared;private OnCompletionListener onCompletion;private OnErrorListener onError;
    public boolean released,playing,preparing,ready;
    public int position,duration=10000,starts,pauses,releases;public String dataSource;
    public MediaPlayer() { instances.add(this); }
    private void alive() { if(released)throw new IllegalStateException("released"); }
    public void setAudioStreamType(int stream) { alive(); }
    public void setDataSource(String source) { alive();dataSource=source; }
    public void setOnPreparedListener(OnPreparedListener listener) { onPrepared=listener; }
    public void setOnCompletionListener(OnCompletionListener listener) { onCompletion=listener; }
    public void setOnErrorListener(OnErrorListener listener) { onError=listener; }
    public MediaPlayer linked;
    public void setNextMediaPlayer(MediaPlayer next){alive();linked=next;}
    public void prepareAsync() { alive();preparing=true; }
    public void start() { alive();if(!ready)throw new IllegalStateException("not prepared");playing=true;starts++; }
    public void pause() { alive();if(!ready)throw new IllegalStateException("not prepared");playing=false;pauses++; }
    public boolean isPlaying() { alive();return playing; }
    public int getDuration() { alive();return duration; }
    public int getCurrentPosition() { alive();return position; }
    public void release() { released=true;playing=false;releases++; }
    public void firePrepared() { new Handler(Looper.getMainLooper()).post(() -> {preparing=false;ready=true;if(onPrepared!=null)onPrepared.onPrepared(this);}); }
    public void fireCompletion() { new Handler(Looper.getMainLooper()).post(() -> {playing=false;if(linked!=null)linked.start();if(onCompletion!=null)onCompletion.onCompletion(this);}); }
    public void fireError() { new Handler(Looper.getMainLooper()).post(() -> {if(onError!=null)onError.onError(this,1,0);}); }
}
