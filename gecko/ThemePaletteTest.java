package cn.shutong.tvreader;

public final class ThemePaletteTest {
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static int over(int foreground,int background){
  int alpha=(foreground>>>24)&255,result=0xff000000;
  for(int shift:new int[]{16,8,0})result|=(((foreground>>>shift)&255)*alpha+((background>>>shift)&255)*(255-alpha)+127)/255<<shift;
  return result;
 }
 public static void main(String[] args){
  ThemePalette day=ThemePalette.of(false),night=ThemePalette.of(true);
  check(day.paper==0xfff5f2eb&&night.paper==0xff171614,"distinct day/night surfaces");
  check(ThemePalette.resolve("night",true),"saved dark setting wins");
  check(!ThemePalette.resolve("day",false),"saved light setting wins");
  check(!ThemePalette.resolve("",true),"legacy light reading preference maps to day");
  check(ThemePalette.resolve("",false),"legacy night reading preference maps to night");
  check(ThemePalette.nextMinuteDelay(0)==60000,"minute boundary delay");
  check(ThemePalette.nextMinuteDelay(60001)==59999,"next minute delay");
  check(ThemePalette.nextMinuteDelay(123456)>=1&&ThemePalette.nextMinuteDelay(123456)<=60000,"delay bounded");
  check(ThemePalette.contrast(day.primaryText,day.accent)>=4.5,"day primary button contrast");
  check(ThemePalette.contrast(night.primaryText,night.accent)>=4.5,"night primary button contrast");
  for(ThemePalette p:new ThemePalette[]{day,night}){
   check(ThemePalette.contrast(p.text,p.paper)>=4.5,"body text contrast");
   check(ThemePalette.contrast(p.muted,p.paper)>=4.5,"muted text contrast");
   check(ThemePalette.contrast(p.accent,p.paper)>=4.5,"accent label contrast");
   check(ThemePalette.contrast(p.primaryText,p.pressed)>=4.5,"focused primary contrast");
   check((p.focus>>>24)>=1&&(p.focus>>>24)<255,"focus tint must stay translucent over content");
   for(int background:new int[]{p.paper,p.surface}){
    int focused=over(p.focus,background);
    check(ThemePalette.contrast(p.text,focused)>=4.5,"focused body text contrast");
    check(ThemePalette.contrast(p.muted,focused)>=4.5,"focused muted text contrast");
    check(ThemePalette.contrast(p.accent,focused)>=4.5,"focused accent label contrast");
   }
  }
  check(day.map(day.paper,night)==night.paper,"theme color mapping");
  check(day.map(day.focus,night)==night.focus&&night.map(night.focus,day)==day.focus,"focus tint follows theme changes");
  check(day.map(0xff123456,night)==0xff123456,"custom color preserved");
  System.out.println("ThemePaletteTest: OK");
 }
}
