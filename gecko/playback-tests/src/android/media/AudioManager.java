package android.media;
public final class AudioManager {
    public static final int STREAM_MUSIC=3,AUDIOFOCUS_GAIN=1,AUDIOFOCUS_REQUEST_GRANTED=1,AUDIOFOCUS_REQUEST_FAILED=0;
    public interface OnAudioFocusChangeListener { void onAudioFocusChange(int change); }
    public boolean grant=true;public int requests,abandons;public OnAudioFocusChangeListener listener;
    public int requestAudioFocus(OnAudioFocusChangeListener listener,int stream,int gain) { this.listener=listener;requests++;return grant?AUDIOFOCUS_REQUEST_GRANTED:AUDIOFOCUS_REQUEST_FAILED; }
    public int abandonAudioFocus(OnAudioFocusChangeListener listener) { abandons++;return AUDIOFOCUS_REQUEST_GRANTED; }
    public void loseFocus() { if(listener!=null)listener.onAudioFocusChange(-1); }
}
