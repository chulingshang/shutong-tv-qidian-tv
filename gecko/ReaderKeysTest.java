package cn.shutong.tvreader;
public final class ReaderKeysTest {
 public static void main(String[] args){
  int count=0;
  for(int key=0;key<300;key++)for(boolean reading:new boolean[]{false,true})for(boolean overlay:new boolean[]{false,true})for(boolean narrating:new boolean[]{false,true}){
   int expected=!reading||overlay?ReaderKeys.NONE:ReaderKeys.menu(key)?ReaderKeys.MENU:ReaderKeys.ok(key)?(narrating?ReaderKeys.PAUSE_TOGGLE:ReaderKeys.MENU):ReaderKeys.NONE;
   int actual=ReaderKeys.action(key,reading,overlay,narrating);
   if(actual!=expected)throw new AssertionError("key "+key+" reading="+reading+" overlay="+overlay+" narrating="+narrating+" expected="+expected+" actual="+actual);
   if(ReaderKeys.menu(key)&&actual==ReaderKeys.PAUSE_TOGGLE)throw new AssertionError("menu key must never pause narration: "+key);
   if(overlay&&actual!=ReaderKeys.NONE)throw new AssertionError("overlay must own its keys: "+key);
   count++;
  }
  for(int key:new int[]{82,176,85}){
   if(!ReaderKeys.menu(key))throw new AssertionError("menu key not recognised: "+key);
   if(ReaderKeys.ok(key))throw new AssertionError("menu key must not be an OK key: "+key);
   if(ReaderKeys.action(key,true,false,true)!=ReaderKeys.MENU)throw new AssertionError("menu key must open the panel while narrating: "+key);
   if(ReaderKeys.action(key,true,false,false)!=ReaderKeys.MENU)throw new AssertionError("menu key must open the panel while idle: "+key);
  }
  for(int key:new int[]{23,66}){
   if(!ReaderKeys.ok(key))throw new AssertionError("OK key not recognised: "+key);
   if(ReaderKeys.menu(key))throw new AssertionError("OK key must not be a menu key: "+key);
   if(ReaderKeys.action(key,true,false,false)!=ReaderKeys.MENU)throw new AssertionError("OK must open the panel when idle: "+key);
   if(ReaderKeys.action(key,true,false,true)!=ReaderKeys.PAUSE_TOGGLE)throw new AssertionError("OK must pause when narrating: "+key);
   if(ReaderKeys.action(key,true,true,true)!=ReaderKeys.NONE)throw new AssertionError("OK must confirm the focused button inside the dialog: "+key);
  }
  if(ReaderKeys.action(4,true,false,true)!=ReaderKeys.NONE)throw new AssertionError("back must not be routed");
  System.out.println("ReaderKeys: "+count+" routing checks passed");
 }
}
