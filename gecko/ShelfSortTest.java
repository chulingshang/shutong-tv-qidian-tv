package cn.shutong.tvreader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Host-side coverage for the shelf ordering rules. No Android types, no device. */
public class ShelfSortTest {
    static int checks;

    static void check(boolean ok,String what){
        checks++;
        if(!ok)throw new AssertionError("ShelfSort check failed: "+what);
    }

    static ShelfSort.Item it(String id,long readAt,long addedAt,boolean progress){
        return new ShelfSort.Item(id,readAt,addedAt,progress);
    }

    static List<String> ids(List<ShelfSort.Item> items){
        List<String> out=new ArrayList<String>();
        for(int i=0;i<items.size();i++)out.add(items.get(i).id);
        return out;
    }

    static List<ShelfSort.Item> list(ShelfSort.Item... items){
        return new ArrayList<ShelfSort.Item>(Arrays.asList(items));
    }

    public static void main(String[] args){
        // most recently read first
        check(ids(ShelfSort.sort(list(it("a",100,1,false),it("b",300,2,false),it("c",200,3,false)),true))
            .equals(Arrays.asList("b","c","a")),"recent read first");

        // never-read books last; books that only have a saved position sit between timestamped and unread
        List<ShelfSort.Item> mixed=list(it("u1",0,5,false),it("p1",0,4,true),it("r1",900,3,false),it("u2",0,2,false),it("p2",0,1,true));
        check(ids(ShelfSort.sort(mixed,true)).equals(Arrays.asList("r1","p1","p2","u1","u2")),
            "legacy progress between timestamped and unread, unread last, stable");

        // equal timestamps keep the stored order
        check(ids(ShelfSort.sort(list(it("x",500,1,false),it("y",500,2,false),it("z",500,3,false)),true))
            .equals(Arrays.asList("x","y","z")),"equal read_at keeps stored order");

        // added mode: newest added first, books without a timestamp keep the stored order at the end
        check(ids(ShelfSort.sort(list(it("o1",0,0,false),it("n1",0,700,false),it("o2",0,0,false),it("n2",0,800,false)),false))
            .equals(Arrays.asList("n2","n1","o1","o2")),"added mode newest first, unknown last stable");

        // added mode ignores reading time
        check(ids(ShelfSort.sort(list(it("k1",999,10,false),it("k2",1,20,false)),false))
            .equals(Arrays.asList("k2","k1")),"added mode ignores read_at");

        // mode parsing: anything that is not exactly "added" means recent
        check(ShelfSort.recent(null)&&ShelfSort.recent("recent")&&ShelfSort.recent("weird")&&!ShelfSort.recent("added"),
            "mode parsing");

        // switching to added and back to the default restores the recent order
        check(ids(ShelfSort.sort(ShelfSort.sort(mixed,false),true)).equals(Arrays.asList("r1","p1","p2","u1","u2")),
            "switching back to recent restores recent order");

        // the input list is never modified; empty, single and null lists are safe
        List<ShelfSort.Item> keep=list(it("a",1,1,false),it("b",2,2,false));
        ShelfSort.sort(keep,true);
        check(ids(keep).equals(Arrays.asList("a","b")),"input list untouched");
        check(ShelfSort.sort(new ArrayList<ShelfSort.Item>(),true).isEmpty(),"empty list");
        check(ids(ShelfSort.sort(list(it("solo",0,0,false)),true)).equals(Arrays.asList("solo")),"single item");
        check(ShelfSort.sort(null,true).isEmpty(),"null list");

        // tier and time helpers
        check(ShelfSort.tier(it("t",0,0,true),true)==1&&ShelfSort.tier(it("t",5,0,false),true)==2
            &&ShelfSort.tier(it("t",0,0,false),true)==0,"recent tiers");
        check(ShelfSort.tier(it("t",0,7,false),false)==2&&ShelfSort.tier(it("t",9,0,true),false)==0,"added tiers");
        check(ShelfSort.tier(null,true)==0&&ShelfSort.time(null,true)==0L,"null item");

        System.out.println("ShelfSort: "+checks+" ordering checks passed");
    }
}
