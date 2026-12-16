package cn.shutong.tvreader;

/**
 * Pure routing policy; only the reader owns these shortcuts, never another screen.
 *
 * Reader body page rules:
 *   menu key (82 / 176 / 85)  -> always open the reading settings panel
 *   OK key   (23 / 66)        -> open the panel when nothing is being read aloud,
 *                                otherwise pause / resume the narration
 * Any overlay (panel or reading settings dialog) owns its own keys and returns NONE,
 * so OK still confirms the focused button and the menu key never toggles narration.
 */
final class ReaderKeys {
    static final int NONE=0, MENU=1, PAUSE_TOGGLE=2;

    static boolean menu(int key){return key==82||key==176||key==85;}

    static boolean ok(int key){return key==23||key==66;}

    static int action(int key,boolean reading,boolean overlay,boolean narrating){
        if(!reading||overlay)return NONE;
        if(menu(key))return MENU;
        if(!ok(key))return NONE;
        return narrating?PAUSE_TOGGLE:MENU;
    }
}
