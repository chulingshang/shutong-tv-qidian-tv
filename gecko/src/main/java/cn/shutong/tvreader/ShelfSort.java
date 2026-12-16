package cn.shutong.tvreader;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure shelf ordering rules, kept free of Android types so the host regression suite can cover them.
 *
 * recent (default): books with a read_at timestamp first (newest read first), then books that only have a
 *                   saved reading position (cid/pos/note, written by earlier versions), then never-read books.
 * added:            books with an added_at timestamp first (newest added first), everything else keeps the
 *                   order already stored in the shelf array.
 * Equal keys are never swapped, so the sort is stable and never reshuffles books it has no information about.
 */
public final class ShelfSort {
    public static final String RECENT="recent", ADDED="added";

    private ShelfSort(){}

    public static final class Item {
        public final String id;
        public final long readAt, addedAt;
        public final boolean progress;
        public Item(String id,long readAt,long addedAt,boolean progress){
            this.id=id==null?"":id; this.readAt=readAt; this.addedAt=addedAt; this.progress=progress;
        }
    }

    /** recent: 2 = timestamped read, 1 = saved position without timestamp, 0 = never read. added: 2 = timestamped add, 0 = unknown. */
    public static int tier(Item it,boolean recent){
        if(it==null)return 0;
        if(!recent)return it.addedAt>0?2:0;
        if(it.readAt>0)return 2;
        return it.progress?1:0;
    }

    public static long time(Item it,boolean recent){return it==null?0L:(recent?it.readAt:it.addedAt);}

    /** True when a must be displayed before b. Ties return false so the sort stays stable. */
    public static boolean ahead(Item a,Item b,boolean recent){
        int ta=tier(a,recent),tb=tier(b,recent);
        if(ta!=tb)return ta>tb;
        return time(a,recent)>time(b,recent);
    }

    /** Stable descending insertion sort. Returns a new list; the input list is never modified. */
    public static List<Item> sort(List<Item> items,boolean recent){
        List<Item> out=new ArrayList<Item>();
        if(items!=null)out.addAll(items);
        for(int i=1;i<out.size();i++){
            Item cur=out.get(i);int j=i-1;
            while(j>=0&&ahead(cur,out.get(j),recent)){out.set(j+1,out.get(j));j--;}
            out.set(j+1,cur);
        }
        return out;
    }

    /** Anything that is not exactly "added" means "recent", so a missing or damaged preference keeps the default. */
    public static boolean recent(String mode){return !ADDED.equals(mode);}
}
