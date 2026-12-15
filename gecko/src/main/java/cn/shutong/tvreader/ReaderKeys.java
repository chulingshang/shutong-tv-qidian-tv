package cn.shutong.tvreader;

/** Pure routing policy; only the reader owns these shortcuts, never another screen. */
final class ReaderKeys {
    static final int NONE=0, MENU=1, TOGGLE=2;
    static boolean toggle(int key){return key==82||key==176||key==85;}
    static int action(int key,boolean reading,boolean overlay){
        if(!reading||overlay)return NONE;
        if(toggle(key))return TOGGLE;
        return key==23||key==66?MENU:NONE;
    }
}
