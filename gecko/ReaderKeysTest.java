package cn.shutong.tvreader;
public final class ReaderKeysTest {
 public static void main(String[] args){
  int count=0;
  for(int key=0;key<300;key++)for(boolean reading:new boolean[]{false,true})for(boolean overlay:new boolean[]{false,true}){
   int expected=!reading||overlay?0:key==82||key==176||key==85?2:key==23||key==66?1:0;
   if(ReaderKeys.action(key,reading,overlay)!=expected)throw new AssertionError("key "+key);count++;
  }
  System.out.println("ReaderKeys: "+count+" routing checks passed");
 }
}
