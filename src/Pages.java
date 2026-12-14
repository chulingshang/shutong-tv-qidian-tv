package cn.shutong.tvreader;
import java.util.*;
final class Pages {
 final ArrayList<Integer> starts=new ArrayList<Integer>();
 Pages(int[] top,int height){
  if(height<=0||top.length<2)throw new IllegalArgumentException();
  int i=0;while(i<top.length-1){int base=top[i]; starts.add(i++);while(i<top.length-1&&top[i+1]-base<=height)i++;}
 }
 int at(int line){int i=Collections.binarySearch(starts,line);return i>=0?i:-i-2;}
 int turn(int p,int dir,int columns){return p+dir*columns;}
}
