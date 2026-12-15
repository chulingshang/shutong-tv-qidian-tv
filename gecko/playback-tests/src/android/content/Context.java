package android.content;
import java.io.File;
import android.media.AudioManager;
import android.content.res.AssetManager;
public final class Context {
    public static final String AUDIO_SERVICE="audio";
    public final AudioManager audio=new AudioManager();
    private final File directory;
    public Context(File directory) { this.directory=directory;directory.mkdirs(); }
    public Context getApplicationContext() { return this; }
    public Object getSystemService(String name) { if(!AUDIO_SERVICE.equals(name))throw new AssertionError(name);return audio; }
    public File getCacheDir() { return directory; }
    public File getFilesDir() { return directory; }
    public AssetManager getAssets() { return new AssetManager(); }
}
