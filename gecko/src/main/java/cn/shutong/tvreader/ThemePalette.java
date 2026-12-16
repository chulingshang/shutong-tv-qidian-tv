package cn.shutong.tvreader;

/** Android-free theme and clock rules, shared by native views and tests. */
public final class ThemePalette {
 public static final String DAY="day", NIGHT="night";
 public final boolean night;
 public final int accent,paper,text,muted,edge,surface,selection,focus,primaryText,pressed;
 private ThemePalette(boolean dark){
  night=dark;
  accent=dark?0xffe99b88:0xffb5222b;
  paper=dark?0xff171614:0xfff5f2eb;
  text=dark?0xfff3efe6:0xff151412;
  muted=dark?0xffbcb5a9:0xff57534e;
  edge=dark?0xff81796d:0xff857e72;
  surface=dark?0xff24211d:0xffece7db;
  selection=dark?0xff392821:0xfff3e3dc;
  // Focus is also drawn as a foreground selection frame over covers and text.
  // Keep it translucent in both themes so the focused item remains readable.
  focus=dark?0x29e99b88:0x12b5222b;
  primaryText=dark?0xff211510:0xfffcfbf8;
  pressed=dark?0xfff0af9e:0xff991b20;
 }
 public static ThemePalette of(boolean night){return new ThemePalette(night);}
 public static boolean resolve(String saved,boolean oldReaderLight){return NIGHT.equals(saved)||(!DAY.equals(saved)&&!oldReaderLight);}
 public static long nextMinuteDelay(long now){return 60000L-Math.floorMod(now,60000L);}
 public int[] colors(){return new int[]{accent,paper,text,muted,edge,surface,selection,focus,primaryText,pressed};}
 public int map(int color,ThemePalette next){int[] a=colors(),b=next.colors();for(int i=0;i<a.length;i++)if(a[i]==color)return b[i];return color;}
 public static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
 private static double luminance(int c){return .2126*linear((c>>16)&255)+.7152*linear((c>>8)&255)+.0722*linear(c&255);}
 private static double linear(int c){double v=c/255.0;return v<=.04045?v/12.92:Math.pow((v+.055)/1.055,2.4);}
}
