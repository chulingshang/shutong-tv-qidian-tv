package android.os;
import java.util.*;
/** Virtual-time main queue: posting never executes callbacks inline. */
public final class Handler {
    private static long now, sequence;
    private static final List<Entry> queue = new ArrayList<>();
    private static final class Entry {
        final Handler owner; final Runnable callback; final long due, order;
        Entry(Handler owner, Runnable callback, long due) { this.owner=owner;this.callback=callback;this.due=due;this.order=sequence++; }
    }
    public Handler(Looper ignored) {}
    public boolean post(Runnable callback) { return postDelayed(callback, 0); }
    public boolean postDelayed(Runnable callback, long delay) { queue.add(new Entry(this,callback,now+delay));return true; }
    public void removeCallbacks(Runnable callback) { queue.removeIf(e -> e.owner==this && e.callback==callback); }
    public static void flush() {
        int guard=0;
        while(true) {
            Entry first=null;
            for(Entry e:queue) if(e.due<=now && (first==null || e.due<first.due || e.due==first.due && e.order<first.order)) first=e;
            if(first==null)return;
            if(++guard>10000)throw new AssertionError("main queue did not quiesce");
            queue.remove(first);first.callback.run();
        }
    }
    public static void advance(long millis) { now+=millis;flush(); }
    public static int pending() { return queue.size(); }
    public static void reset() { queue.clear();now=0;sequence=0; }
}
