package cn.shutong.tvreader;
import java.io.*;
/** Voice design/storage are deliberately outside this playback suite. */
final class MiMoVoices {
    static final class Profile { final String name="",description="",sample=""; }
    static final Profile[] ALL=new Profile[0];
    interface Assets { InputStream open(String name) throws IOException; }
    static final class InvalidReference extends IOException { InvalidReference(String message) { super(message); } }
    static boolean available(File root,Assets assets,Profile profile) { throw new AssertionError("voice storage not tested"); }
    static byte[] read(File root,Assets assets,Profile profile) throws IOException { throw new AssertionError("voice storage not tested"); }
    static void save(File root,Profile profile,byte[] bytes) { throw new AssertionError("voice storage not tested"); }
    static void validate(byte[] wave) throws IOException { if(!MiMoSpeech.isWave(wave))throw new InvalidReference("invalid wav"); }
    static void interrupted() throws InterruptedIOException { if(Thread.currentThread().isInterrupted())throw new InterruptedIOException(); }
    static Profile find(String id) { throw new AssertionError("voice storage not tested"); }
}
