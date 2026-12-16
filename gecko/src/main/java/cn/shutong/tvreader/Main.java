package cn.shutong.tvreader;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import org.mozilla.geckoview.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.io.*;
import static android.view.KeyEvent.*;

public class Main extends Activity {
 static final int BG=0xff101d23,INK=0xfffaf3df,FAINT=0xffa8c3bf,MINT=0xff8ae1c3,CARD=0xff20343b;
 static final String BASE="https://www.qidian.com";
 SharedPreferences prefs; FrameLayout root; GeckoView web; float unit;
 int serial; boolean loading,website; View current;  Handler h=new Handler();
 JSONArray shelf,books,chapters,book; String section="",listUrl="",query=""; int selected,chapter,rankPage=1; Reader reader;
 int px(float x){return Math.round(x*unit);}
 public void onCreate(Bundle s){SharedPreferences startup=getSharedPreferences("studio",0);setTheme(ThemePalette.resolve(startup.getString("theme_mode",""),startup.getBoolean("light",true))?android.R.style.Theme_Material:android.R.style.Theme_Material_Light);super.onCreate(s);unit=Math.min(getResources().getDisplayMetrics().widthPixels/1280f,getResources().getDisplayMetrics().heightPixels/720f);
  prefs=getSharedPreferences("studio",0);restoreAccountState();initTheme();try{shelf=new JSONArray(prefs.getString("shelf","[]"));}catch(Exception ex){shelf=new JSONArray();}
  root=new FrameLayout(this);root.setBackgroundColor(PAPER);setContentView(root);
  home();
 }
 void bar(){getWindow().getDecorView().setSystemUiVisibility(5894);}
 protected void onResume(){super.onResume();readerClockResume();prefetchResume();}
 public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)bar();}
 TextView label(String t,int size,int color){TextView v=new TextView(this);v.setText(t);v.setTextColor(color);v.setTextSize(0,px(size));v.setGravity(Gravity.CENTER_VERTICAL);v.setIncludeFontPadding(false);return v;}
 GradientDrawable tile(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(px(13));return d;}
 LinearLayout stack(int dir){LinearLayout l=new LinearLayout(this);l.setOrientation(dir);return l;}
 void show(View v){if(current instanceof Reader&&v!=current)stopNarration();dismissPanel();logState("show "+v.getClass().getSimpleName());if(current!=null)root.removeView(current);current=v;root.addView(v,-1,-1);v.requestFocus();bar();readerClockChangedView();}
 View busy;
 void hideBusy(){if(busy!=null){root.removeView(busy);busy=null;}}
 void toast(String t){Toast.makeText(this,t,Toast.LENGTH_SHORT).show();}
 interface Pick{void pick(int index);}
 interface Row{String[] row(int i);}
 int RED=0xffb5222b,PAPER=0xfff5f2eb,TEXT=0xff151412,MUTED=0xff57534e,EDGE=0xff857e72,SURFACE=0xffece7db,SELECTION=0xfff3e3dc,PRIMARY_TEXT=0xfffcfbf8;
 Typeface song; Bitmap coast;
 int dp(int n){return Math.round(n*unit/1.5f);}
 String two(int i){return String.format(Locale.US,"%02d",i);}
 String id(){return book.optString(0);}
 String note(JSONArray b){return prefs.getString("note"+b.optString(0),b.optString(2)+"　/　未读");}
 String intro(JSONArray b){return b.optString(0).equals("demo")?"邮差收到一封没有地址的信。循着信封上的潮线，她在灯塔背后发现了一条地图上没有的街道。每当潮水退去，那里的信箱里就多出一封写给未来的回信。":b.optString(3).trim();}
 Bitmap image(String file){try(InputStream in=getAssets().open(file)){return BitmapFactory.decodeStream(in);}catch(IOException ex){logState("missing "+file);return null;}}
 <T extends View>T at(FrameLayout box,T v,int x,int y,int w,int h){FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(dp(w),dp(h),Gravity.LEFT|Gravity.TOP);p.leftMargin=dp(x);p.topMargin=dp(y);box.addView(v,p);return v;}
 TextView txt(FrameLayout box,String s,int x,int y,int w,int h,int size,int color,boolean serif){TextView t=label(s,16,color);t.setTextSize(0,dp(size));t.setSingleLine();t.setEllipsize(TextUtils.TruncateAt.END);if(serif)t.setTypeface(song);return at(box,t,x,y,w,h);}
 void para(FrameLayout box,String s,int x,int y,int w,int count,int step){TextView t=txt(box,s,x,y,w,count*step,30,TEXT,true);t.setSingleLine(false);t.setMaxLines(count);t.setLineSpacing(dp(step)-t.getPaint().getFontSpacing(),1f);t.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);}
 void rule(FrameLayout f,int x,int y,int w,int h,int color){at(f,new View(this),x,y,w,h).setBackgroundColor(color);}
 void art(FrameLayout f,int x,int y,int w,int h){ImageView v=at(f,new ImageView(this),x,y,w,h);v.setScaleType(ImageView.ScaleType.FIT_XY);v.setImageBitmap(coast);}
 GradientDrawable ink(int fill,int border,int weight){GradientDrawable d=new GradientDrawable();d.setColor(fill);if(weight>0)d.setStroke(dp(weight),border);themeInks.put(d,new int[]{fill,border,weight});return d;}
 StateListDrawable highlight(int fill,int border,int weight){StateListDrawable d=new StateListDrawable();for(int state:new int[]{android.R.attr.state_focused,android.R.attr.state_selected,android.R.attr.state_pressed})d.addState(new int[]{state},ink(fill==RED?theme.pressed:theme.focus,fill==RED?TEXT:RED,4));d.addState(new int[]{},ink(fill,border,weight));return d;}
 <T extends View>T tap(T v,Runnable action){v.setFocusable(true);v.setOnClickListener(k->action.run());v.setBackground(highlight(0,0,0));return v;}
 TextView button(FrameLayout f,String title,int x,int y,boolean primary,Runnable action){TextView b=tap(txt(f,title,x,y,207,72,30,primary?PRIMARY_TEXT:TEXT,false),action);b.setGravity(Gravity.CENTER);b.setTypeface(Typeface.DEFAULT_BOLD);b.setBackground(highlight(primary?RED:0,TEXT,primary?0:1));return b;}
 void resetView(){reader=null;detail=toc=false;}
 JSONArray demo(){return new JSONArray().put("demo").put("山海邮局").put("书童 · 离线样章");}
 FrameLayout sheet(int tab,String code,String hint){
  FrameLayout f=new FrameLayout(this);f.setBackgroundColor(PAPER);
 TextView mark=txt(f,"书",88,54,56,56,39,PRIMARY_TEXT,true);mark.setGravity(Gravity.CENTER);mark.setBackgroundColor(RED);
  txt(f,"书童",160,46,115,72,39,TEXT,true);
  String[] titles={"书城","我的书架","排行榜"};int[] starts={346,473,660},width={61,121,92};
  for(int j=0;j<3;j++){final int q=j;TextView nav=tap(txt(f,titles[j],starts[j]-10,42,width[j]+20,74,30,tab==j?RED:TEXT,false),()->{if(q==0)home();else if(q==1)showShelf();else if(onRanks())chooseRank();else loadRank("yuepiao",1);});nav.setGravity(Gravity.CENTER);if(j==tab){nav.setTypeface(Typeface.DEFAULT_BOLD);rule(f,starts[j],120,width[j],5,RED);}}
  tap(txt(f,accountState.equals("yes")?"菜单　/　已登录":"菜单　/　搜索与账号",1450,46,382,72,24,MUTED,false),this::extras).setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
  rule(f,88,128,1744,2,TEXT);rule(f,88,132,1744,2,TEXT);rule(f,88,988,1744,2,TEXT);
  txt(f,hint,88,1000,1360,52,24,MUTED,false);txt(f,code,1450,1000,382,52,24,RED,true).setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);return f;
 }
 void tick(FrameLayout f,String t,int x,int y,int w){rule(f,x,y+22,44,4,RED);txt(f,t,x+53,y,w-53,46,24,RED,true);}
 void jacket(FrameLayout f,JSONArray b,int x,int y,int w,int h){
  FrameLayout a=at(f,new FrameLayout(this),x,y,w,h);a.setBackgroundColor(SURFACE);String key=b.optString(0);
  if(key.equals("demo")){boolean big=w>400;rule(a,0,0,14,h,TEXT);txt(a,"山海邮局",54,42,w-60,big?104:58,big?76:39,TEXT,true).setLetterSpacing(.10f);art(a,14,big?243:137,w-14,big?248:204);txt(a,big?"书童　·　短篇小说":"书童　原创样章",54,h-85,w-60,50,24,MUTED,false);return;}
  TextView title=txt(a,b.optString(1),6,0,w-12,h,w>300?36:21,TEXT,true);title.setGravity(Gravity.CENTER);title.setSingleLine(false);title.setMaxLines(4);
  ImageView im=at(a,new ImageView(this),0,0,w,h);im.setScaleType(ImageView.ScaleType.CENTER_CROP);im.setTag(key);
  if(key.startsWith("local"))im.setImageBitmap(image("folio/"+key.substring(5)+".png"));
   else if(key.matches("[0-9]{1,15}"))im.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewDetachedFromWindow(View v){}public void onViewAttachedToWindow(View v){fetchCover(im,key);}});
 }
 String shortChapter(String title){return title.replaceFirst("^第\\s*\\d+\\s*章\\s*[·、：]?\\s*","");}
 void home(){leaveReaderCache();
  if(song==null){try{song=Typeface.createFromAsset(getAssets(),"folio.ttf");}catch(RuntimeException e){song=Typeface.SERIF;logState("font fallback");}coast=image("coast.png");}
  resetView();section=listUrl="";book=null;
  FrameLayout f=sheet(0,"01　/　书城","方向键　选择　　 OK　打开　　 返回　上一级　　 菜单　搜索与账号");
  JSONArray recentFirst=sortedBooks(shelf,true);JSONArray recent=recentFirst.length()==0?demo():recentFirst.optJSONArray(0);String key=recent.optString(0);boolean saved=prefs.contains("cid"+key);
  String note=saved?note(recent).split("   ·   ")[0]:"";
  if(saved&&key.equals("demo"))note="第 "+two(savedDemo())+" 章";
  tick(f,saved?"最近阅读　 /　 "+note:"精选试读",88,201,810);
  String name=recent.optString(1);txt(f,name,88,244,831,100,Math.max(40,Math.min(76,810/Math.max(1,name.length()))),TEXT,true);
  String excerpt=key.equals("demo")?"灯塔每隔七秒亮一次。第七次闪光时，\n她推开了那扇通往海上的门。":intro(recent);
  para(f,excerpt.isEmpty()?recent.optString(2):excerpt,88,359,815,2,48);
  TextView main=button(f,saved?"继续阅读":"开始试读",88,489,true,()->open(recent,true));
  tap(txt(f,"作品详情　→",331,489,206,72,24,TEXT,false),()->open(recent));art(f,970,161,862,440);rule(f,88,628,1744,2,TEXT);
  txt(f,"月票榜",88,635,220,88,39,TEXT,true);
  tap(txt(f,"完整榜单　→",1620,647,212,68,24,TEXT,false),()->loadRank("yuepiao",1)).setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
  JSONArray monthly=null;try{monthly=new JSONArray(prefs.getString("monthly","[]"));}catch(JSONException ignored){}
  String[] names={"请勿高考时渡劫","玄鉴仙族","让仙门再次伟大","神宠供应商"},authors={"最白的乌鸦","季越人","鹤守月满池","轻泉流响"};
  boolean cache=monthly!=null&&monthly.length()>0;
  txt(f,cache?"上次加载":"精选预览",254,649,194,64,24,MUTED,false);
  for(int j=0;j<(cache?Math.min(4,monthly.length()):4);j++){
   JSONArray b=cache?monthly.optJSONArray(j):new JSONArray().put("local"+j).put(names[j]).put(authors[j]);if(b==null)continue;
   FrameLayout cell=at(f,new FrameLayout(this),88+444*j,733,412,180);jacket(cell,b,0,0,135,180);
   txt(cell,two(j+1),156,18,240,44,24,RED,false).setTypeface(Typeface.MONOSPACE);
   txt(cell,b.optString(1),156,62,254,52,30,TEXT,true);txt(cell,b.optString(2),156,116,254,44,24,MUTED,false);
   tap(cell,()->{if(cache)open(b);else loadRank("yuepiao",1);});cell.setForeground(highlight(0,0,0));
  }
  show(f);main.requestFocus();logState("folio home");
 }
 int savedDemo(){String cid=prefs.getString("ciddemo","d1");return cid.equals("d2")?2:cid.equals("d3")?3:1;}
 void details(){leaveReaderCache();
  detail=true;toc=false;reader=null;int i=saved();boolean sample=id().equals("demo");
  FrameLayout f=sheet(-1,"04　/　作品详情","方向键　选择　　 OK　确认　　 返回　上一级");jacket(f,book,88,219,500,660);
  tick(f,(sample?"短篇":"作品")+"　/　全 "+two(chapters.length())+" 章",684,245,1050);
  String name=book.optString(1);txt(f,name,684,290,1148,103,Math.max(38,Math.min(76,1120/Math.max(1,name.length()))),TEXT,true);
  txt(f,sample?"书童 著　　完结　　离线试读":book.optString(2)+"　　公开试读",684,397,1100,48,24,MUTED,false);
  para(f,intro(book).isEmpty()?"暂无简介":intro(book),684,474,910,3,54);
  TextView primary=button(f,prefs.contains("cid"+id())?"继续阅读":"开始试读",684,673,true,()->read(i,prefs.getInt("pos"+id(),0)));
  button(f,has()?"本机书架":"加入本机",927,673,false,()->{if(has())localShelf("");else{store(true);details();}});
  if(has())tap(txt(f,"从本机移除",1180,673,156,72,24,MUTED,false),()->{store(false);details();});
  rule(f,684,793,1148,1,EDGE);tap(txt(f,"章节目录",684,805,145,64,24,TEXT,false),()->contents(i));
  int start=Math.max(0,Math.min(i-1,chapters.length()-3)),cw=sample?156:324;
  for(int j=0;j<3&&start+j<chapters.length();j++){int pos=start+j;JSONArray ch=chapters.optJSONArray(pos);tap(txt(f,two(pos+1)+"　"+shortChapter(ch.optString(1)),837+j*cw,805,cw-13,64,24,pos==i?RED:MUTED,false),()->read(pos,0));}
  show(f);primary.requestFocus();logState("folio detail");
 }
 void grid(String name,String hint,int count,int cols,int focus,Row rows,Pick pick){
  boolean cloud=!toc&&section.equals(CLOUD),own=cloud||(!toc&&section.equals(LOCAL)),rank=!toc&&listUrl.startsWith("/rank/");
  FrameLayout f=sheet(own?1:rank?2:-1,own?"02　/　书架":rank?"03　/　排行":toc?"章节目录":"搜索",hint);
  String title=toc?"章节目录":own&&!cloud?"本机书架":name;int titleWidth=Math.min(930,Math.max(230,title.length()*77));
  txt(f,title,88,180,titleWidth+12,113,76,TEXT,true);
  int tx=titleWidth+120;tick(f,own?two(count)+"  本":rank?genreName+"　 /　 第 "+rankPage+" 页　 /　 "+books.length()+" 本":toc?book.optString(1):count+" 本",tx,242,Math.min(800,1810-tx));
  if(own){
   txt(f,shelfNotice.isEmpty()?(cloud?(shelfSortRecent()?"最近阅读　/　只读":"官网顺序　/　只读"):shelfSortRecent()?"按最近阅读排序":"按加入书架排序"):shelfNotice,tx+205,236,cloud?460:640,51,24,MUTED,false);
   if(cloud)button(f,shelfSortRecent()?"官网顺序":"阅读顺序",1135,211,false,()->{toggleShelfSort();books=cloudDisplay();selected=0;results();});
   if(cloud)button(f,"本机书架",1380,211,false,()->localShelf(""));
     if(!cloud)button(f,shelfSortRecent()?"加入顺序":"阅读顺序",1380,211,false,()->{toggleShelfSort();localShelf("");});
   button(f,cloud?"刷新":"起点书架",1625,211,false,this::showShelf);
  }
  if(rank)tap(txt(f,"榜单与分类　→",1580,227,252,62,24,RED,false),this::chooseRank).setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
  if(count==0){TextView go=button(f,"去书城",88,450,true,this::home);txt(f,cloud?"起点书架暂无作品，可在手机上收藏后刷新。":"本机还没有收藏，打开作品详情即可加入。",88,329,1200,90,30,TEXT,true);show(f);go.requestFocus();return;}
  GridView g=at(f,new GridView(this),88,329,1744,own?602:639);g.setNumColumns(own?4:2);g.setHorizontalSpacing(dp(own?56:66));g.setSelector(new ColorDrawable(0));g.setVerticalScrollBarEnabled(false);
  g.setAdapter(new BaseAdapter(){public int getCount(){return count;}public Object getItem(int j){return j;}public long getItemId(int j){return j;}
   public View getView(int j,View old,ViewGroup parent){FrameLayout cell=new FrameLayout(Main.this);cell.setLayoutParams(new AbsListView.LayoutParams(-1,dp(own?602:toc?106:213)));cell.setForeground(highlight(0,0,0));String[] row=rows.row(j);
    if(own){jacket(cell,books.optJSONArray(j),0,0,394,458);txt(cell,row[0],14,473,366,58,30,TEXT,true);txt(cell,row[1],14,530,366,55,24,MUTED,false);}
    else {rule(cell,0,0,839,1,EDGE);
     if(toc||j>=books.length()){txt(cell,row[0],17,toc?4:70,805,60,30,TEXT,true);if(row.length>1)txt(cell,row[1],17,56,780,42,24,MUTED,false);}
     else{JSONArray b=books.optJSONArray(j);int num=(rank?(rankPage-1)*rankSize:0)+j+1;txt(cell,two(num),5,64,70,86,num<100?39:27,RED,false).setTypeface(Typeface.MONOSPACE);jacket(cell,b,75,27,120,160);txt(cell,row[0],227,37,606,55,30,TEXT,true);txt(cell,row[1],227,92,606,46,24,MUTED,false);txt(cell,intro(b),227,140,606,46,24,MUTED,false);}
    }return cell;}
  });g.setOnItemClickListener((p,v,i,n)->pick.pick(i));show(f);g.requestFocus();g.setSelection(Math.min(count-1,Math.max(0,focus)));logState("folio "+(own?"shelf":rank?"rank":"list"));
 }

 ThemePalette theme=ThemePalette.of(false);
 final Map<GradientDrawable,int[]> themeInks=new WeakHashMap<>();
 final Set<AlertDialog> themeDialogs=Collections.newSetFromMap(new WeakHashMap<AlertDialog,Boolean>());
 boolean clockResumed,clockRegistered;
 String readerTime="";
 boolean isNightTheme(){return theme.night;}
 void initTheme(){
  theme=ThemePalette.of(ThemePalette.resolve(prefs.getString("theme_mode",""),prefs.getBoolean("light",true)));
  setPaletteFields();
 }
 void setPaletteFields(){RED=theme.accent;PAPER=theme.paper;TEXT=theme.text;MUTED=theme.muted;EDGE=theme.edge;SURFACE=theme.surface;SELECTION=theme.selection;PRIMARY_TEXT=theme.primaryText;}
 Context themeContext(){return new ContextThemeWrapper(this,isNightTheme()?android.R.style.Theme_Material:android.R.style.Theme_Material_Light);}
 AlertDialog.Builder dialogBuilder(){
  return new AlertDialog.Builder(themeContext()){
   @Override public AlertDialog create(){AlertDialog d=super.create();themeDialogs.add(d);d.setOnShowListener(v->styleThemeDialog(d));return d;}
  };
 }
 void styleThemeDialog(AlertDialog d){
  if(d.getWindow()==null)return;
  d.getWindow().setBackgroundDrawable(new ColorDrawable(PAPER));
  styleThemeForm(d.getWindow().getDecorView());
  for(int id:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL})if(d.getButton(id)!=null)d.getButton(id).setTextColor(RED);
 }
 void styleThemeForm(View view){
  if(view instanceof TextView){TextView t=(TextView)view;boolean known=false;for(int c:theme.colors())if(c==t.getCurrentTextColor())known=true;if(!known)t.setTextColor(TEXT);t.setHintTextColor(MUTED);}
  if(view instanceof EditText){view.setBackgroundTintList(android.content.res.ColorStateList.valueOf(EDGE));}
  if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)styleThemeForm(group.getChildAt(i));}
 }
 void recolorView(View view,ThemePalette old){
  if(view==null)return;
  if(view instanceof TextView){TextView t=(TextView)view;t.setTextColor(old.map(t.getCurrentTextColor(),theme));t.setHintTextColor(old.map(t.getCurrentHintTextColor(),theme));}
  if(view.getBackground() instanceof ColorDrawable){ColorDrawable d=(ColorDrawable)view.getBackground();d.setColor(old.map(d.getColor(),theme));}
  if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)recolorView(group.getChildAt(i),old);}
  view.invalidate();
 }
 void setNightTheme(boolean night){
  if(theme.night==night)return;
  ThemePalette old=theme;theme=ThemePalette.of(night);setPaletteFields();
  prefs.edit().putString("theme_mode",night?ThemePalette.NIGHT:ThemePalette.DAY).putBoolean("light",!night).apply();
  for(Map.Entry<GradientDrawable,int[]> e:new ArrayList<>(themeInks.entrySet())){
   GradientDrawable drawable=e.getKey();int[] spec=e.getValue();if(drawable==null||spec==null)continue;
   spec[0]=old.map(spec[0],theme);spec[1]=old.map(spec[1],theme);drawable.setColor(spec[0]);if(spec[2]>0)drawable.setStroke(dp(spec[2]),spec[1]);
  }
  recolorView(root,old);
  if(busy instanceof LoadingIndicator)((LoadingIndicator)busy).setTheme(night);
  if(reader!=null)reader.invalidate();
  if(readerSettings!=null&&readerSettings.isShowing())recolorView(readerSettings.getWindow().getDecorView(),old);
  for(AlertDialog d:new ArrayList<>(themeDialogs))if(d!=null&&d!=readerSettings&&d.isShowing())styleThemeDialog(d);
  refreshReaderControls();applyWebTheme(session);
 }
 void toggleTheme(){setNightTheme(!isNightTheme());}
 void applyWebTheme(GeckoSession target){
  if(runtime!=null)runtime.getSettings().setPreferredColorScheme(isNightTheme()?GeckoRuntimeSettings.COLOR_SCHEME_DARK:GeckoRuntimeSettings.COLOR_SCHEME_LIGHT);
  if(web!=null)web.setBackgroundColor(PAPER);
 }
 final Runnable readerClockTick=new Runnable(){public void run(){
  h.removeCallbacks(this);
  if(!clockResumed||reader==null||current!=reader||website||reader.getVisibility()!=View.VISIBLE){readerClockChangedView();return;}
  readerTime=android.text.format.DateFormat.getTimeFormat(Main.this).format(new Date());reader.invalidate();
  h.postDelayed(this,ThemePalette.nextMinuteDelay(System.currentTimeMillis()));
 }};
 final BroadcastReceiver readerTimeReceiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){readerClockTick.run();}};
 void readerClockChangedView(){
  h.removeCallbacks(readerClockTick);boolean active=clockResumed&&reader!=null&&current==reader&&!website&&reader.getVisibility()==View.VISIBLE;
  if(active&&!clockRegistered){IntentFilter f=new IntentFilter();f.addAction(Intent.ACTION_TIME_CHANGED);f.addAction(Intent.ACTION_TIMEZONE_CHANGED);f.addAction(Intent.ACTION_TIME_TICK);registerReceiver(readerTimeReceiver,f);clockRegistered=true;}
  if(!active&&clockRegistered){unregisterReceiver(readerTimeReceiver);clockRegistered=false;}
  if(active)readerClockTick.run();
 }
 void readerClockResume(){clockResumed=true;readerClockChangedView();}
 void readerClockPause(){clockResumed=false;readerClockChangedView();}
 void readerClockDestroy(){readerClockPause();}

 static final String CLOUD="起点书架", LOCAL="我的书架";
 String shelfNotice="";
 void localShelf(String notice){
  resetView();books=sortedShelf();section=LOCAL;listUrl="";selected=0;shelfNotice=notice;results();
  logState("shelf local count="+books.length());
 }
 void showShelf(){
  if(loading||website)return;
  dismissPanel();localShelf("");
  int ticket=++serial;loading=true;logState("shelf start");
   showBusy("正在读取起点书架…　返回查看本机书架");
  class Sync implements WebExtension.MessageDelegate, GeckoSession.NavigationDelegate, GeckoSession.ProgressDelegate {
   final JSONArray list=new JSONArray(); final Set<String> ids=new HashSet<>(); int pages,redirects;
    String landing="init";boolean loginPage;
   boolean live(){return serial==ticket&&loading;}
   void finishShelf(String state){
    if(!live())return;
    stop();logState("shelf status="+state+" pages="+pages+" count="+list.length());
    if(state.equals("verify")||state.equals("login")){
      observeAccount(state.equals("login")?"no":"verify");
     localShelf(state.equals("login")?"请在菜单登录起点":"请在菜单完成官网验证");return;
    }
     if(list.length()==0&&!state.equals("empty")){observeAccount("unknown");localShelf("起点书架未加载，请重试");return;}
     observeAccount("yes");resetView();cloudOriginal=list;books=cloudDisplay();section=CLOUD;listUrl="";selected=0;
    shelfNotice=state.equals("done")||state.equals("empty")?"":"仅加载部分书籍";results();
   }
   public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s,LoadRequest r){
    if(!live())return GeckoResult.deny();
    String stage=LoginRoute.shelf(r.uri)?"bookcase":LoginRoute.classify(r.uri);
    logState("shelf route="+stage);
    if(stage.equals("bookcase"))return GeckoResult.allow();
    if((stage.equals("handoff")||stage.equals("passport"))&&++redirects<=6)return GeckoResult.allow();
     h.post(()->finishShelf(stage.equals("verification")?"verify":"redirect"));
    return GeckoResult.deny();
   }
   public void onLocationChange(GeckoSession s,String url,List<GeckoSession.PermissionDelegate.ContentPermission> perms,Boolean gesture){
     if(!live())return;landing=LoginRoute.shelf(url)?"bookcase":LoginRoute.classify(url);loginPage=LoginRoute.loginPage(url);logState("shelf landing="+landing);
   }
   public void onPageStop(GeckoSession s,boolean ok){if(!live())return;logState("shelf loaded="+ok);
     if(ok&&landing.equals("passport"))h.postDelayed(()->{if(live()&&landing.equals("passport"))finishShelf(loginPage?"login":"unknown");},5500);
   }
   public GeckoResult<Object> onMessage(String app,Object message,WebExtension.MessageSender sender){
    if(!live()||!sender.isTopLevel()||!LoginRoute.shelf(sender.url)||!(message instanceof JSONObject))return null;
    JSONObject obj=(JSONObject)message;String state=obj.optString("state");
    if(!state.matches("page|done|empty|unknown|login|verify|partial"))return null;
    logState("shelf stage="+state+" rows="+obj.optInt("rows")+" links="+obj.optInt("links"));
    if(state.equals("page")||state.equals("done")){
     int old=list.length();
     try{
      JSONArray rows=new JSONArray(obj.getString("books"));
      for(int i=0;i<rows.length()&&list.length()<5000;i++){
       JSONArray b=rows.getJSONArray(i);String key=b.getString(0),name=b.getString(1).trim(),author=b.optString(2);
       if(key.matches("[0-9]{1,15}")&&!name.isEmpty()&&name.length()<=120&&author.length()<=60&&ids.add(key))list.put(new JSONArray().put(key).put(name).put(author));
      }
     }catch(JSONException e){h.post(()->finishShelf("invalid"));return null;}
     if(old==list.length()||list.length()>=5000||++pages>100){h.post(()->finishShelf("partial"));return null;}
     if(state.equals("page")){
      return GeckoResult.fromValue((Object)"next");
     }
    }
    h.post(()->finishShelf(state));return null;
   }
   void ready(WebExtension ext){if(!live())return;try{
    if(ext.metaData!=null){logState("shelf extension enabled="+ext.metaData.enabled);if(!ext.metaData.enabled){finishShelf("unavailable");return;}}
    session=new GeckoSession();session.getSettings().setViewportMode(GeckoSessionSettings.VIEWPORT_MODE_DESKTOP);session.getSettings().setUserAgentMode(GeckoSessionSettings.USER_AGENT_MODE_DESKTOP);
    session.setNavigationDelegate(this);session.setProgressDelegate(this);session.getWebExtensionController().setMessageDelegate(ext,this,"shutong");
    web=new GeckoView(Main.this);web.setBackgroundColor(PAPER);root.addView(web,0,new FrameLayout.LayoutParams(-1,-1));web.setFocusable(false);session.open(runtime);applyWebTheme(session);web.setSession(session);session.loadUri("https://my.qidian.com/bookcase/");
   }catch(RuntimeException e){finishShelf("failed");}}
  }
  Sync sync=new Sync();h.postDelayed(()->sync.finishShelf("timeout"),45000);
   try{ensureRuntime();runtime.getWebExtensionController().ensureBuiltIn("resource://android/assets/reader/","reader@shutong.local").accept(sync::ready,e->sync.finishShelf("failed"));}catch(RuntimeException|LinkageError e){sync.finishShelf("failed");}
 }

 final android.util.LruCache<String,Bitmap> covers=new android.util.LruCache<>(20);
 final java.util.concurrent.ExecutorService pool=java.util.concurrent.Executors.newFixedThreadPool(2);
 final Set<String> pending=new HashSet<>();
 void fetchCover(ImageView im,String key){Bitmap got=covers.get(key);if(got!=null){im.setImageBitmap(got);return;}if(!pending.add(key))return;
 pool.execute(()->{java.net.HttpURLConnection c=null;Bitmap result=null;try{c=(java.net.HttpURLConnection)new java.net.URL("https://bookcover.yuewen.com/qdbimg/349573/"+key+"/300").openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(5000);c.setReadTimeout(6000);if(c.getResponseCode()==200){try(InputStream in=c.getInputStream()){result=BitmapFactory.decodeStream(in);}}}catch(IOException ex){logState("cover "+ex.getClass().getSimpleName());}finally{if(c!=null)c.disconnect();}final Bitmap bm=result;h.post(()->{pending.remove(key);if(bm==null||isDestroyed())return;covers.put(key,bm);logState("cover ok");applyCover(root,key,bm);});});}
 void applyCover(View v,String k,Bitmap image){if(v instanceof ImageView&&k.equals(v.getTag()))((ImageView)v).setImageBitmap(image);if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)applyCover(g.getChildAt(i),k,image);}}
 FrameLayout panel; View previous; EditText field;
 void dismissPanel(){
  if(panel==null)return;
  if(field!=null){((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(field.getWindowToken(),0);field=null;}
  root.removeView(panel);panel=null;current.setVisibility(View.VISIBLE);if(previous!=null)previous.requestFocus();previous=null;
 }
 FrameLayout panel(int tab,String code){
  dismissPanel();previous=current.findFocus();current.setVisibility(View.INVISIBLE);
  panel=sheet(tab,code,"方向键　选择　　 OK　确认　　 返回　关闭");root.addView(panel,-1,-1);bar();return panel;
 }
 void extras(){desk(0,false);}
 void desk(int item,boolean enter){
  String[] actions={"搜索作品","起点账号","榜单与分类","我的书架","离线试读","界面主题","返回"};
  FrameLayout f=panel(-1,"菜单　/　"+actions[item]);
  txt(f,"快捷菜单",88,200,500,110,76,TEXT,true);rule(f,639,210,1,700,EDGE);
  FrameLayout[] rows=new FrameLayout[actions.length];
  for(int i=0;i<rows.length;i++){
   int j=i;FrameLayout row=rows[i]=at(f,new FrameLayout(this),88,337+80*i,479,80);
   rule(row,0,79,479,1,EDGE);if(j==item){rule(row,0,0,479,80,SELECTION);rule(row,0,0,6,80,RED);}
   txt(row,two(i+1),24,0,64,80,24,MUTED,false).setTypeface(Typeface.MONOSPACE);txt(row,actions[i],90,0,360,80,30,j==item?RED:TEXT,false);
   tap(row,()->{if(j==0)desk(0,true);else if(j==1)checkAccount();else if(j==2)chooseRank();else if(j==3)showShelf();else if(j==4){dismissPanel();open(demo());}else if(j==5)desk(5,true);else dismissPanel();});row.setForeground(highlight(0,0,0));row.setContentDescription(actions[i]);
   row.setOnFocusChangeListener((v,focus)->{if(focus&&j!=item&&panel==f)h.post(()->{if(panel==f&&v.hasFocus())desk(j,false);});});
  }
  art(f,1212,600,620,310);View first;
  if(item==0){
   tick(f,"起点中文网　 /　 作品检索",732,245,800);txt(f,actions[0],732,300,1000,108,76,TEXT,true);
   txt(f,"输入书名、作者名或数字书号。",732,425,1000,58,30,MUTED,false);
   EditText q=field=at(f,new EditText(this),732,520,800,96);first=q;q.setSingleLine();q.setHint("书名、作者或书号");q.setText(query);q.setSelection(query.length());q.setTextSize(0,dp(39));q.setTextColor(TEXT);q.setHintTextColor(MUTED);q.setPadding(dp(20),0,dp(20),0);q.setBackground(highlight(0,0,0));rule(f,732,614,800,2,TEXT);
   Runnable run=()->{String s=q.getText().toString().trim();if(s.isEmpty()){toast("请输入书名、作者或书号");q.requestFocus();return;}query=s;dismissPanel();if(query.matches("[0-9]{4,15}"))open(new JSONArray().put(query).put(query));else fetchList("搜索 · "+query,"/so/"+Uri.encode(query)+".html");};
   q.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);q.setOnEditorActionListener((v,a,e)->{if(e==null||e.getAction()==KeyEvent.ACTION_DOWN)run.run();return true;});button(f,"搜索",1562,530,true,run);
   if(enter)q.post(()->{if(panel==f)((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(q,0);});
  }else if(item==1){
   tick(f,"起点中文网　 /　 账号状态",732,245,850);
   boolean yes=accountState.equals("yes");String status=yes?"已登录":accountState.equals("no")?"未登录":accountState.equals("unknown")?"暂时无法确认":accountState.equals("verify")?"需要官网验证":"检查登录状态";
   txt(f,status,732,300,1080,110,76,TEXT,true);
   boolean verify=accountState.equals("verify");
   txt(f,yes?"起点官网已确认本机登录。":verify?"如已扫码，请选择「官网验证」完成检查。":"请用起点读书 App 扫码，随后在手机上确认。",732,425,1090,50,30,MUTED,false);
   txt(f,yes?"可重新检查状态，或进入官网管理账号。":"若未自动返回，请按返回键检查登录状态。",732,476,1090,50,30,MUTED,false);
   first=button(f,yes?"起点官网":"扫码登录",732,571,true,this::login);button(f,"重新检查",980,571,false,this::checkAccount);
   if(verify)button(f,"官网验证",1228,571,false,this::verifyHome);
   if(yes)button(f,"起点书架",1228,571,false,this::showShelf);
   txt(f,"起点书架只读，阅读进度保存在本机。",732,681,478,58,24,MUTED,false);
  }else if(item==5){
   tick(f,"书童　 /　 全局主题",732,245,800);txt(f,isNightTheme()?"黑夜模式":"日间模式",732,300,1000,108,76,TEXT,true);
   txt(f,"书城、书架、阅读与起点网页跟随同一主题。",732,425,1090,58,30,MUTED,false);
   txt(f,"选择会保存在本机，下次打开自动恢复。",732,483,1090,50,24,MUTED,false);
   first=button(f,isNightTheme()?"切换日间":"切换黑夜",732,571,true,()->{toggleTheme();desk(5,true);});
  }else{
   tick(f,"书童　 /　 快捷菜单",732,245,800);txt(f,actions[item],732,300,1000,108,76,TEXT,true);
   txt(f,new String[]{"","","按题材查看月票榜、畅销榜等作品榜单。","查看起点账号书架，或切换到本机书架。","阅读书童原创样章《山海邮局》。","","关闭菜单，返回刚才的页面。"}[item],732,425,1090,58,30,MUTED,false);
   first=button(f,item==6?"返回":"打开",732,540,true,()->rows[item].performClick());
  }
  View target=first;rows[item].setOnKeyListener((v,k,e)->{if(k!=KEYCODE_DPAD_RIGHT)return false;if(e.getAction()==0)target.requestFocus();return true;});
  if(enter)first.requestFocus();else rows[item].requestFocus();logState("desk item="+item);
 }
 boolean authPage;
 String accountState="";
 void restoreAccountState(){if(accountState.isEmpty()&&!prefs.getString("account_confirmed","").isEmpty())accountState="unknown";}
 void observeAccount(String state){
  accountState=LoginRoute.mergeAccountState(accountState,state);
  if(state.equals("yes")||state.equals("no"))prefs.edit().putString("account_confirmed",state).apply();
 }
 void login(){account(true,accountState.equals("yes")||prefs.getString("account_confirmed","").equals("yes"));}
 void verifyHome(){account(true,true);}
 void checkAccount(){account(false,false);}
 void account(boolean interactive,boolean site){
  if(loading||website)return;
  if(section.equals(CLOUD)){localShelf("");desk(1,true);}
  boolean manage=site&&accountState.equals("yes");
  final int ticket=++serial;loading=true;
  showBusy("正在连接起点官网…　返回可取消");
  class Auth implements WebExtension.MessageDelegate,GeckoSession.NavigationDelegate,GeckoSession.ProgressDelegate {
   boolean live(){return serial==ticket&&(loading||authPage);}
    void finishAuth(String state){if(!live())return;stop();observeAccount(state);logState("account status="+accountState+" observed="+state);desk(1,true);}
   public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s,LoadRequest r){
    if(!live())return GeckoResult.deny();
    String stage=LoginRoute.classify(r.uri);logState("account route="+stage);
    if(!stage.equals("blocked"))return GeckoResult.allow();
    h.post(()->{if(live()&&interactive)toast("书童已阻止未识别的跳转，请按返回键检查登录状态");});return GeckoResult.deny();
   }
    public void onPageStop(GeckoSession s,boolean ok){if(live())logState(ok?"account loaded":"account navigation interrupted");}
   public GeckoResult<Object> onMessage(String app,Object message,WebExtension.MessageSender sender){
    if(!live()||manage||!sender.isTopLevel()||sender.url==null||!sender.url.startsWith(BASE+"/")||!"/".equals(Uri.parse(sender.url).getPath())||!(message instanceof JSONObject))return null;
    String state=((JSONObject)message).optString("account");
    if(!state.matches("yes|no|unknown|verify"))return null;
    h.post(()->{
     if(!live())return;
     // Keep the real page on screen while the user completes any site challenge.
     if(interactive&&!state.equals("yes")){
      logState("account pending="+state);
      toast(state.equals("verify")?"请在官网完成验证，再按返回键检查":"暂未确认登录，请在官网确认后按返回键检查");return;
     }
     finishAuth(state);
    });return null;
   }
    void ready(WebExtension ext){if(!live())return;try{
     if(ext.metaData!=null)logState("account extension enabled="+ext.metaData.enabled);
    session=new GeckoSession();session.getSettings().setViewportMode(GeckoSessionSettings.VIEWPORT_MODE_DESKTOP);session.getSettings().setUserAgentMode(GeckoSessionSettings.USER_AGENT_MODE_DESKTOP);
    session.setNavigationDelegate(this);session.setProgressDelegate(this);session.getWebExtensionController().setMessageDelegate(ext,this,"shutong");
    web=new GeckoView(Main.this);web.setBackgroundColor(PAPER);root.addView(web,0,new FrameLayout.LayoutParams(-1,-1));session.open(runtime);applyWebTheme(session);web.setSession(session);
    if(interactive){hideBusy();loading=false;website=authPage=true;panel.setVisibility(View.INVISIBLE);web.requestFocus();}
    session.loadUri(interactive&&!site?"https://passport.qidian.com/login.html?returnUrl=https%3A%2F%2Fwww.qidian.com%2F":BASE+"/");
   }catch(RuntimeException e){finishAuth("unknown");}}
  }
  Auth auth=new Auth();h.postDelayed(()->{if(loading)auth.finishAuth("unknown");},26000);
   try{ensureRuntime();runtime.getWebExtensionController().ensureBuiltIn("resource://android/assets/reader/","reader@shutong.local").accept(auth::ready,e->auth.finishAuth("unknown"));}catch(RuntimeException|LinkageError e){auth.finishAuth("unknown");}
 }

 void fetchList(String name,String path){load(path,"list","",val->{resetView();books=(JSONArray)val;section=name;listUrl=path;selected=0;results();});}
 final LinkedHashMap<String,String> rankNames=new LinkedHashMap<>();
 {rankNames.put("yuepiao","月票榜");rankNames.put("hotsales","畅销榜");rankNames.put("recom","推荐榜");}
 int rankSize;
 String ranking="",genre="",genreName="全部";
 final Map<String,LinkedHashMap<String,String>> genreLists=new HashMap<>();
 void updateGenres(String path,String json){
  String key=path.split("/")[2];LinkedHashMap<String,String> options=new LinkedHashMap<>();options.put("","全部");
  try{JSONArray data=new JSONArray(json);for(int i=0;i<data.length();i++){
   JSONArray a=data.getJSONArray(i);String code=a.getString(0),label=a.getString(1);
   if(code.matches("(?:catid|chanid|chnid|chan|chn|cate)[0-9]{1,7}")&&label.matches("[一-龥]{2,8}")&&!options.containsValue(label))options.put(code,label);
  }}catch(JSONException ignored){return;}
  if(path.matches("/rank/[a-z0-9_-]+/page1/")||!genreLists.containsKey(key))genreLists.put(key,options);
  logState("genres "+key+" "+options);
 }
 void updateRanks(String json){
  try{
   JSONArray links=new JSONArray(json);
   for(int i=0;i<links.length();i++){
    JSONArray pair=links.optJSONArray(i);if(pair==null)continue;
    String key=pair.optString(0),name=pair.optString(1);
    if(key.matches("[a-z][a-z0-9_-]{1,30}")&&name.matches("[一-龥a-zA-Z0-9·]{1,14}榜")&&!rankNames.containsKey(key)&&!rankNames.containsValue(name))rankNames.put(key,name);
   }
   logState("rank options="+rankNames.keySet());
  }catch(JSONException ignored){logState("rank options invalid");}
 }
  boolean onRanks(){return panel==null&&!loading&&!website&&!detail&&!toc&&reader==null&&!section.isEmpty()&&listUrl.startsWith("/rank/");}
 void chooseRank(){
  filter(ranking.isEmpty()?"yuepiao":ranking,false);
 }
 void filter(String key,boolean right){
  if(!genreLists.containsKey(key)){load("/rank/"+key+"/page1/","list","",v->filter(key,right));return;}
  FrameLayout f=panel(2,"排行　/　筛选");txt(f,"榜单与分类",88,180,900,112,76,TEXT,true);
  String chosen=key.equals(ranking)?genreName:"全部";
  TextView title=txt(f,rankNames.get(key)+"　/　"+chosen,930,190,902,98,39,RED,true);title.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
  tick(f,"01",88,351,105);txt(f,"榜单",197,334,600,81,39,TEXT,true);rule(f,88,423,840,2,TEXT);
  tick(f,"02",1000,351,105);txt(f,"作品分类",1109,334,650,81,39,TEXT,true);rule(f,1000,423,832,2,TEXT);
  LinkedHashMap<String,String> genres=genreLists.get(key);
  View selectedRank=null,selectedGenre=null;
  for(int side=0;side<2;side++){
   boolean isRank=side==0;int cols=isRank?3:4,w=isRank?274:202,i=0;
   Map<String,String> map=isRank?rankNames:genres;
   int step=map.size()>4*cols?Math.max(55,392/((map.size()+cols-1)/cols)):98;
   for(Map.Entry<String,String> entry:map.entrySet()){
    String code=entry.getKey(),name=entry.getValue();boolean active=isRank?code.equals(key):name.equals(chosen);
    int x=(isRank?88:1000)+i%cols*(w+8),y=445+i/cols*step;i++;
    rule(f,x,y+step-9,w,1,EDGE);
    TextView t=tap(txt(f,name,x,y,w,step-8,30,active&&isRank?PRIMARY_TEXT:active?RED:TEXT,false),()->{if(isRank)filter(code,true);else requestRank(key,code,1);});t.setGravity(Gravity.CENTER);
    if(active&&isRank){selectedRank=t;t.setBackground(highlight(RED,0,0));}
    if(!isRank){if(active){selectedGenre=t;t.setBackground(highlight(SELECTION,RED,2));}t.setOnFocusChangeListener((v,has)->{if(has)title.setText(rankNames.get(key)+"　/　"+name);});}
   }
  }
  rule(f,88,881,1744,1,EDGE);txt(f,genres.size()>1?"选好榜单后，按 OK 选择分类。选择「全部」可查看该榜总榜。":"本榜暂未识别到独立分类，可选择「全部」查看总榜。",88,894,1700,58,24,MUTED,false);
  (right&&selectedGenre!=null?selectedGenre:selectedRank).requestFocus();logState("filter "+key+" genres="+genres.size());
 }
 void loadRank(String key,int page){
  requestRank(key,onRanks()&&key.equals(ranking)?genre:"",page);
 }
 void requestRank(String key,String code,int page){
  if(!rankNames.containsKey(key))return;
  if(!code.isEmpty()&&(!genreLists.containsKey(key)||!genreLists.get(key).containsKey(code)))return;
  String label=code.isEmpty()?"全部":genreLists.get(key).get(code);
  if(page<1){toast("已经是第一页");return;}
  if(page>1&&(!key.equals(ranking)||Math.abs(page-rankPage)>1))return;
  if(page>rankPage&&books!=null&&books.length()<rankSize){toast("已经是最后一页");return;}
  String path="/rank/"+key+"/"+(code.isEmpty()?"":code+"/")+"page"+page+"/";
  logState("rank request="+path);
  load(path,"list","",value->{
   JSONArray next=(JSONArray)value;
   if(page!=rankPage&&onRanks()&&key.equals(ranking)&&code.equals(genre)&&next.optJSONArray(0).optString(0).equals(books.optJSONArray(0).optString(0))){toast("没有更多作品");return;}
   if(page==1)rankSize=next.length();
   if(page==1&&key.equals("yuepiao")&&code.isEmpty())prefs.edit().putString("monthly",next.toString()).apply();
   resetView();genre=code;genreName=label;
   rankPage=page;ranking=key;books=next;section=rankNames.get(key);listUrl=path;selected=0;
   logState("rank ready="+key+" page="+page+" count="+books.length()+" first="+books.optJSONArray(0).optString(0));results();
  });
 }
 void results(){
  boolean rank=listUrl.startsWith("/rank/");int n=books.length();
  String[] actions={"上一页","下一页","榜单与分类","刷新本页"};
  grid(section,rank?"方向键　选择　　 OK　打开　　 菜单　切榜　　 翻页键　换页":"方向键　选择　　 OK　打开　　 返回　上一级",n+(rank?4:0),2,selected,i->{
   if(i>=n)return new String[]{actions[i-n]};
   JSONArray b=books.optJSONArray(i);return new String[]{b.optString(1),section.equals(LOCAL)?note(b):b.optString(2)};
  },i->{
   if(i<n){selected=i;open(books.optJSONArray(i));return;}
   switch(i-n){case 0:loadRank(ranking,rankPage-1);break;case 1:loadRank(ranking,rankPage+1);break;case 2:chooseRank();break;case 3:loadRank(ranking,rankPage);}
  });
 }

 void open(JSONArray b){open(b,false);}
 void opened(boolean resume){details();if(resume)read(saved(),prefs.getInt("pos"+id(),0));}
  void open(JSONArray b,boolean resume){book=b;if(id().equals("demo")){chapters=new JSONArray();for(int i=1;i<=3;i++)chapters.put(new JSONArray().put("d"+i).put("第 "+i+" 章 · "+new String[]{"潮声","灯塔","归信"}[i-1]).put(false));opened(resume);return;}
  load("/book/"+id()+"/","toc",id(),v->{JSONArray x=(JSONArray)v;book=new JSONArray().put(id()).put(x.optString(0,b.optString(1))).put(x.optString(1).isEmpty()?b.optString(2):x.optString(1)).put(b.optString(3).trim().isEmpty()?x.optString(3):b.optString(3));chapters=x.optJSONArray(2);opened(resume);});}
 int saved(){String last=prefs.getString("cid"+id(),"");for(int i=0;i<chapters.length();i++)if(chapters.optJSONArray(i).optString(0).equals(last))return i;return 0;}
 boolean has(){for(int i=0;i<shelf.length();i++)if(id().equals(shelf.optJSONArray(i).optString(0)))return true;return false;}
  void store(boolean add){boolean fresh=add&&!has();if(add&&!fresh)return;JSONArray s=new JSONArray();if(add)s.put(book);for(int i=0;i<shelf.length();i++)if(!id().equals(shelf.optJSONArray(i).optString(0)))s.put(shelf.optJSONArray(i));shelf=s;SharedPreferences.Editor ed=prefs.edit().putString("shelf",s.toString());if(fresh)ed.putLong("added_at"+id(),System.currentTimeMillis());ed.apply();}
  long readAt(String bid){return prefs.getLong("read_at"+bid,0L);}
  long addedAt(String bid){return prefs.getLong("added_at"+bid,0L);}
  boolean shelfProgress(String bid){return prefs.contains("cid"+bid)||prefs.contains("pos"+bid)||prefs.contains("note"+bid);}
  boolean shelfSortRecent(){return ShelfSort.recent(prefs.getString("shelf_sort",ShelfSort.RECENT));}
  void toggleShelfSort(){prefs.edit().putString("shelf_sort",shelfSortRecent()?ShelfSort.ADDED:ShelfSort.RECENT).apply();logState("shelf sort="+(shelfSortRecent()?ShelfSort.RECENT:ShelfSort.ADDED));}
  JSONArray sortedShelf(){return sortedBooks(shelf,shelfSortRecent());}
  JSONArray cloudOriginal=new JSONArray();
  JSONArray cloudDisplay(){return shelfSortRecent()?sortedBooks(cloudOriginal,true):cloudOriginal;}
  JSONArray sortedBooks(JSONArray src,boolean recent){
   if(src==null)return new JSONArray();
   if(src.length()<2)return src;
   List<ShelfSort.Item> items=new ArrayList<ShelfSort.Item>();
   for(int i=0;i<src.length();i++){JSONArray b=src.optJSONArray(i);if(b==null)continue;String bid=b.optString(0);items.add(new ShelfSort.Item(bid,readAt(bid),addedAt(bid),shelfProgress(bid)));}
   List<ShelfSort.Item> out=ShelfSort.sort(items,recent);
   Map<String,Deque<JSONArray>> pool=new HashMap<String,Deque<JSONArray>>();
   for(int i=0;i<src.length();i++){JSONArray b=src.optJSONArray(i);if(b==null)continue;String bid=b.optString(0);Deque<JSONArray> q=pool.get(bid);if(q==null){q=new ArrayDeque<JSONArray>();pool.put(bid,q);}q.add(b);}
   JSONArray res=new JSONArray();
   for(int i=0;i<out.size();i++){Deque<JSONArray> q=pool.get(out.get(i).id);JSONArray b=(q==null||q.isEmpty())?null:q.poll();if(b!=null)res.put(b);}
   return res;
  }
 boolean detail,toc;
 void contents(int index){toc=true;grid("目录   ·   "+book.optString(1),"方向键选择     OK 阅读     返回关闭目录",chapters.length(),2,index,i->{JSONArray c=chapters.optJSONArray(i);return new String[]{c.optString(1),c.optBoolean(2)?"锁定 · 请在官方客户端阅读":"试读   /   "+(i+1)};},i->read(i,0));}
 void read(int i,int offset){stopNarration();if(i<0||i>=chapters.length()){toast("已到目录边界");return;}JSONArray c=chapters.optJSONArray(i);if(c.optBoolean(2)){toast("本章已锁定，请到起点官方客户端阅读");return;}
  if(id().equals("demo")){display(i,offset,sample(i));return;}
  String cached=chapterCache.get(i);if(cached!=null){logState("chapter cache hit book="+id()+" index="+i+" page="+offset+" hits="+chapterCache.hits());display(i,offset,cached);return;}prefetchCancel("foreground");logState("chapter cache miss book="+id()+" index="+i+" hits="+chapterCache.hits()+" misses="+chapterCache.misses());load("/chapter/"+id()+"/"+c.optString(0)+"/","read",id(),v->display(i,offset,(String)v));}
 void display(int i,int pos,String body){prefetchCancel("display");toc=false;chapter=i;store(true);reader=new Reader(body,pos);show(reader);chapterCacheEnter(i,body);}
  SpeechReader narration; String speechKey=""; boolean speechPreview; int speechWantedChapter=-1; AlertDialog speechVoiceDialog;
 SpeechReader speaker(){
  if(narration==null)narration=new SpeechReader(this,new SpeechReader.Listener(){
   public void position(int offset){if(!speechPreview&&reader!=null&&current==reader)reader.revealSpeech(offset);}
   public void range(int start,int end){if(reader!=null&&(!speechPreview||start<0)){reader.highlightSpeech(start,end);logState("speech highlight start="+start+" end="+end);}}
    public void changed(){if(reader!=null)reader.invalidate();refreshReaderControls();}
    public void finished(){toast(speechPreview?"试音结束":"连续朗读完成");speechPreview=false;speechWantedChapter=-1;}
    public void error(String message){speechPreview=false;speechWantedChapter=-1;toast(message);}
    public void requestChapter(int index){requestNarrationChapter(index);}
    public void chapterStarted(int index,String body){displayNarrationChapter(index,body);}
  });return narration;
 }
  void stopNarration(){if(narration!=null)narration.stop();speechPreview=false;speechWantedChapter=-1;}
 void pauseNarration(){if(narration!=null)narration.pause();}
   protected void onPause(){readerClockPause();prefetchPause();if(readerSettings!=null)readerSettings.dismiss();if(narration!=null)narration.cancelVoicePreparation();if(speechVoiceDialog!=null){speechVoiceDialog.dismiss();speechVoiceDialog=null;}pauseNarration();super.onPause();}
  String speechStatus(){return narration!=null&&narration.active()?narration.status():"";}
  void requestNarrationChapter(int index){
   if(speechPreview||narration==null||!narration.active()||index!=chapter+1)return;
   if(chapters==null||index<0||index>=chapters.length()){narration.chapterUnavailable("本书可读章节已读完");return;}
   JSONArray row=chapters.optJSONArray(index);if(row==null||row.optBoolean(2)){narration.chapterUnavailable("下一章已锁定或无法读取，连续朗读已停止");return;}
   if(id().equals("demo")){narration.prepareChapter(index,sample(index));return;}
   if(chapterCache.contains(index)){narration.prepareChapter(index,chapterCache.get(index));return;}
   speechWantedChapter=index;
   if(prefetchJob!=null&&prefetchJob.index!=index){prefetchCancel("speech-next-priority");}
   prefetchTried.remove(index);scheduleChapterPrefetch();
  }
  void displayNarrationChapter(int index,String body){
   if(!narration.active()||index<0||index>=chapters.length())return;
   chapter=index;toc=false;store(true);Reader nextReader=new Reader(body,0);
   if(current!=null)root.removeView(current);current=reader=nextReader;root.addView(nextReader,-1,-1);nextReader.requestFocus();bar();readerClockChangedView();chapterCacheEnter(index,body);
  }
 void speechControls(){
   SpeechReader s=speaker();
   String rateLabel=prefs.getInt("speech_protocol",0)==MiMoSpeech.PROTOCOL?"语速与停顿：通过情感提示词设置":"语速："+prefs.getFloat("speech_rate",1f)+" 倍";
   String[] items={s.active()?(s.paused()?"继续朗读":"暂停朗读"):"从当前页开始朗读","停止朗读","AI 接口设置","朗读音色与情感",rateLabel,"AI 试音（约 50 字）"};
   readerChoices("听书设置",s.status(),items,i->{
    if(i==0)toggleNarration();
    else if(i==1)stopNarration();else if(i==2)configureSpeech();else if(i==3)speechStyle();else if(i==4)speechRate();else beginNarration(true);
   });
 }
 EditText speechInput(LinearLayout box,String title,String value,boolean secret){
  TextView label=label(title,17,TEXT);box.addView(label,-1,px(35));
  EditText input=new EditText(themeContext());input.setTextSize(18);input.setTextColor(TEXT);input.setHintTextColor(MUTED);input.setSingleLine(true);input.setInputType(secret?android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD:android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);input.setText(value);box.addView(input,-1,px(48));return input;
 }
 void configureSpeech(){
  stopNarration();
  if(speechKey.isEmpty())try{speechKey=SpeechSecret.load(this,prefs,prefs.getString("speech_url",""));}catch(Exception e){toast("已保存的 Key 无法解密，请重新填写");}
  LinearLayout box=stack(1);box.setPadding(px(24),px(10),px(24),px(10));
   TextView tip=label("支持小米 MiMo 与 OpenAI 兼容语音接口；需要联网和对应平台 Key，费用以平台为准。Key 仅加密保存在本机。",15,TEXT);tip.setSingleLine(false);box.addView(tip,-1,px(72));
   EditText endpoint=speechInput(box,"完整语音 API 地址（HTTPS）",prefs.getString("speech_url",MiMoSpeech.ENDPOINT),false);
  EditText key=speechInput(box,"API Key",speechKey,true);key.setSaveEnabled(false);
   EditText model=speechInput(box,"语音模型（不是聊天模型）",prefs.getString("speech_model",MiMoSpeech.MODEL),false);
   EditText voice=speechInput(box,"音色 ID（支持服务商的自定义音色 ID）",prefs.getString("speech_voice",MiMoSpeech.VOICE),false);
   TextView protocol=label("接口与情感协议",17,TEXT);box.addView(protocol,-1,px(35));
   Spinner format=new Spinner(themeContext());String[] formats={"标准兼容（不传情感指令）","CosyVoice2：情感前缀","OpenAI：instructions 参数","小米 MiMo：JSON 内嵌 WAV"};format.setAdapter(new ArrayAdapter<String>(themeContext(),android.R.layout.simple_spinner_dropdown_item,formats){
    View styled(View v){if(v instanceof TextView){((TextView)v).setTextColor(TEXT);v.setBackgroundColor(PAPER);}return v;}
    public View getView(int position,View convert,ViewGroup parent){return styled(super.getView(position,convert,parent));}
    public View getDropDownView(int position,View convert,ViewGroup parent){return styled(super.getDropDownView(position,convert,parent));}
   });format.setSelection(prefs.getInt("speech_protocol",MiMoSpeech.PROTOCOL));box.addView(format,-1,px(48));
   Button mimoPreset=new Button(themeContext());mimoPreset.setText("使用小米 MiMo 预设（视频同类方案）");box.addView(mimoPreset,-1,px(48));mimoPreset.setOnClickListener(v->{if(!endpoint.getText().toString().trim().equals(MiMoSpeech.ENDPOINT))key.setText("");endpoint.setText(MiMoSpeech.ENDPOINT);model.setText(MiMoSpeech.MODEL);voice.setText(MiMoSpeech.VOICE);format.setSelection(MiMoSpeech.PROTOCOL);});
   Button preset=new Button(themeContext());preset.setText("使用硅基流动 CosyVoice2 预设");box.addView(preset,-1,px(48));preset.setOnClickListener(v->{if(!endpoint.getText().toString().trim().equals("https://api.siliconflow.cn/v1/audio/speech"))key.setText("");endpoint.setText("https://api.siliconflow.cn/v1/audio/speech");model.setText("FunAudioLLM/CosyVoice2-0.5B");voice.setText("FunAudioLLM/CosyVoice2-0.5B:claire");format.setSelection(1);});
  ScrollView scroll=new ScrollView(this);scroll.addView(box);
  AlertDialog dialog=dialogBuilder().setTitle("AI 朗读接口").setView(scroll).setPositiveButton("保存并启用",null).setNeutralButton("清除 Key",null).setNegativeButton("取消",null).create();dialog.show();dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{speechKey="";key.setText("");prefs.edit().remove("speech_secret").apply();toast("本机保存的 Key 已清除");});
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String url=endpoint.getText().toString().trim(),token=key.getText().toString().trim(),m=model.getText().toString().trim(),voiceId=voice.getText().toString().trim();
   if(!SpeechReader.validEndpoint(url)){endpoint.setError("请填写完整 HTTPS 地址，不含账号密码、查询串或片段");endpoint.requestFocus();return;}
   if(token.isEmpty()||token.indexOf('\n')>=0||token.indexOf('\r')>=0){key.setError("请填写有效 Key");key.requestFocus();return;}
   if(m.isEmpty()){model.setError("请填写语音模型名");model.requestFocus();return;}
   if(voiceId.isEmpty()){voice.setError("请填写音色 ID");voice.requestFocus();return;}
   try{SpeechSecret.save(this,prefs,url,token);}catch(Exception ex){toast("本机安全存储不可用，未保存；请检查系统密钥库");return;}
    speechKey=token;android.content.SharedPreferences.Editor saved=prefs.edit().putString("speech_url",url).putString("speech_model",m).putString("speech_voice",voiceId).putInt("speech_protocol",format.getSelectedItemPosition()).putBoolean("speech_ai",true).remove("speech_consent");
    if(!MiMoSpeech.ENDPOINT.equals(url)||format.getSelectedItemPosition()!=MiMoSpeech.PROTOCOL||!MiMoSpeech.CLONE_MODEL.equals(m)||!voiceId.equals(prefs.getString("speech_voice","")))saved.remove("speech_profile");
    saved.apply();dialog.dismiss();toast("已保存 AI 接口；选择 AI 试音可检查连接");
  });
 }
   String speechInstruction(){MiMoVoices.Profile profile=MiMoVoices.find(prefs.getString("speech_profile",""));return prefs.getString("speech_instruction",profile==null?"请用自然中等偏快的普通话连贯朗读，句间短停，字尾干净，不拖腔，忠实朗读正文，不增加内容。":profile.defaultInstruction());}
 void speechStyle(){
    String[] styles={"自然叙述","温柔讲述","故事演绎","悬疑氛围","自定义情感提示词","填写音色 ID","小米 MiMo 内置音色","书童专属音色"};
  String[] instructions={"请用自然流畅的普通话朗读，忠实朗读原文，不增加内容。","请用温柔、自然的普通话朗读，语句之间适当停顿，忠实朗读正文，不增加内容。","请像讲故事一样朗读，根据上下文表达喜怒哀乐，对话与旁白略有区分，不夸张，不增加内容。","请用低缓、克制且略有悬念的语气朗读，适当停顿，不增加内容。"};
   dialogBuilder().setTitle("AI 情感（效果取决于模型）").setItems(styles,(d,i)->{
     if(i==7){exclusiveSpeechVoices();return;}
     if(i==6){if(prefs.getInt("speech_protocol",0)!=MiMoSpeech.PROTOCOL){toast("请先在 AI 接口设置中选择小米 MiMo 预设");return;}dialogBuilder().setTitle("小米 MiMo 音色").setItems(MiMoSpeech.VOICES,(a,b)->{stopNarration();prefs.edit().putString("speech_voice",MiMoSpeech.VOICES[b]).putString("speech_model",MiMoSpeech.MODEL).remove("speech_profile").apply();toast("已选择："+MiMoSpeech.VOICES[b]);}).setNegativeButton("返回",null).show();return;}
   if(i<4){stopNarration();prefs.edit().putString("speech_instruction",instructions[i]).apply();toast("已设置："+styles[i]);return;}
   LinearLayout box=stack(1);box.setPadding(px(20),px(10),px(20),px(10));EditText input=speechInput(box,i==4?"情感要求":"音色 ID",i==4?speechInstruction():prefs.getString("speech_voice","FunAudioLLM/CosyVoice2-0.5B:claire"),false);
   if(i==4){input.setSingleLine(false);input.setMinLines(3);}
    dialogBuilder().setTitle(styles[i]).setView(box).setPositiveButton("保存",(a,b)->{String value=input.getText().toString().trim();if(value.length()>500){toast("请控制在 500 字以内");return;}stopNarration();android.content.SharedPreferences.Editor saved=prefs.edit().putString(i==4?"speech_instruction":"speech_voice",value);if(i==5){saved.remove("speech_profile");if(prefs.getInt("speech_protocol",0)==MiMoSpeech.PROTOCOL)saved.putString("speech_model",MiMoSpeech.MODEL);}saved.apply();}).setNegativeButton("取消",null).show();
  }).setNegativeButton("返回",null).show();
  }
  void exclusiveSpeechVoices(){
   stopNarration();
   AlertDialog waiting=dialogBuilder().setTitle("书童专属音色").setMessage("正在本机检查参考样音，无需 Key…").setNegativeButton("取消",(d,i)->{speaker().cancelVoicePreparation();speechVoiceDialog=null;}).create();
   speechVoiceDialog=waiting;waiting.setOnCancelListener(d->{speaker().cancelVoicePreparation();speechVoiceDialog=null;});waiting.show();
   speaker().voiceStates(states->{
    if(speechVoiceDialog!=waiting||isFinishing())return;waiting.dismiss();
    String selected=prefs.getString("speech_profile","");String[] choices=new String[MiMoVoices.ALL.length];
    for(int i=0;i<choices.length;i++){MiMoVoices.Profile p=MiMoVoices.ALL[i];choices[i]=p.name+(p.id.equals(selected)?" · 当前":"")+"\n"+states[i];}
    AlertDialog list=dialogBuilder().setTitle("书童专属音色").setItems(choices,(d,i)->{speechVoiceDialog=null;prepareExclusiveSpeechVoice(MiMoVoices.ALL[i]);}).setNegativeButton("返回",(d,i)->speechVoiceDialog=null).create();
    speechVoiceDialog=list;list.setOnCancelListener(d->speechVoiceDialog=null);list.show();
   });
  }
  SpeechReader.Cloud speechCloud(String url,String profile){
   return new SpeechReader.Cloud(url,speechKey,prefs.getString("speech_model",""),prefs.getString("speech_voice",""),speechInstruction(),prefs.getInt("speech_protocol",0),profile,()->SpeechSecret.load(getApplicationContext(),prefs,url));
  }
  void prepareExclusiveSpeechVoice(MiMoVoices.Profile profile){
   String url=prefs.getString("speech_url","");
   if(!MiMoSpeech.ENDPOINT.equals(url)||prefs.getInt("speech_protocol",0)!=MiMoSpeech.PROTOCOL){toast("请先在 AI 接口设置中保存小米 MiMo 官方预设，再选择专属音色");return;}
   AlertDialog progress=dialogBuilder().setTitle(profile.name).setMessage("正在检查本机参考样音…").setNegativeButton("取消",(d,i)->{speaker().cancelVoicePreparation();speechVoiceDialog=null;}).create();
   speechVoiceDialog=progress;progress.setOnCancelListener(d->{speaker().cancelVoicePreparation();speechVoiceDialog=null;});progress.show();
   speaker().prepareVoice(profile,speechCloud(url,""),new SpeechReader.VoiceListener(){
    public void progress(String message){if(speechVoiceDialog==progress)progress.setMessage(message);}
    public void ready(boolean generated){
     if(speechVoiceDialog!=progress||isFinishing())return;progress.dismiss();speechVoiceDialog=null;stopNarration();
      prefs.edit().putString("speech_profile",profile.id).putString("speech_model",MiMoSpeech.CLONE_MODEL).putString("speech_instruction",profile.defaultInstruction()).putBoolean("speech_ai",true).apply();
     AlertDialog success=dialogBuilder().setTitle("专属音色已就绪").setMessage("已选择："+profile.name+"\n"+(generated?"参考样音已保存，以后直接复用，无需再次创建。":"已复用本机参考样音，无需再次创建。")+"\nAI 试音将使用此参考样音克隆朗读。").setPositiveButton("AI 试音",(d,i)->{speechVoiceDialog=null;beginNarration(true);}).setNegativeButton("返回音色列表",(d,i)->{speechVoiceDialog=null;exclusiveSpeechVoices();}).create();speechVoiceDialog=success;success.setOnCancelListener(d->speechVoiceDialog=null);success.show();
    }
    public void error(String message){if(speechVoiceDialog!=progress||isFinishing())return;progress.dismiss();speechVoiceDialog=null;dialogBuilder().setTitle("专属音色未创建").setMessage(message+"\n\n原音色和设置未改变，可稍后重新选择。").setPositiveButton("知道了",null).show();}
   });
  }
  void speechRate(){if(prefs.getInt("speech_protocol",0)==MiMoSpeech.PROTOCOL){speechStyle();return;}final float[] values={.75f,1f,1.15f,1.3f,1.5f};dialogBuilder().setTitle("朗读速度").setItems(new String[]{"0.75 倍","1.0 倍","1.15 倍","1.3 倍","1.5 倍"},(d,i)->{stopNarration();prefs.edit().putFloat("speech_rate",values[i]).apply();toast("语速已更新，重新开始朗读后生效");}).show();}
 void beginNarration(boolean preview){
  if(!preview&&(reader==null||current!=reader||loading||website))return;
   String url=prefs.getString("speech_url","");
    if(!SpeechReader.validEndpoint(url)||(!prefs.contains("speech_secret")&&speechKey.isEmpty())){configureSpeech();return;}
    String profile=prefs.getString("speech_profile","");if(!profile.isEmpty()&&(!MiMoSpeech.ENDPOINT.equals(url)||prefs.getInt("speech_protocol",0)!=MiMoSpeech.PROTOCOL)){toast("专属音色仅支持已配置的小米 MiMo 官方接口，请重新选择音色");return;}
    if(!url.equals(prefs.getString("speech_consent",""))||(!preview&&!prefs.getBoolean("speech_continuous_consent",false))){dialogBuilder().setTitle("使用 AI 生成语音").setMessage("正在朗读的正文会分段发送到：\n"+Uri.parse(url).getHost()+"\n\n连续朗读会在播放本章时额外生成下一章全部语音，生成内容只暂存于本机，可能增加请求量及服务费用；可随时暂停或停止。").setPositiveButton("同意并开始",(d,i)->{SharedPreferences.Editor consent=prefs.edit().putString("speech_consent",url);if(!preview)consent.putBoolean("speech_continuous_consent",true);consent.apply();beginNarration(preview);}).setNegativeButton("取消",null).show();return;}
  stopNarration();speechPreview=preview;
   SpeechReader.Cloud cloud=speechCloud(url,prefs.getString("speech_profile",""));
   if(preview)speaker().start("夜色渐渐笼罩海面。她轻轻推开木门，微笑着说：“你终于回来了。”远处的灯塔亮了，像一个温柔的回答。",0,prefs.getFloat("speech_rate",1f),cloud);
   else speaker().start(reader.body,reader.position(),prefs.getFloat("speech_rate",1f),cloud,chapter,chapters==null?0:chapters.length());
 }

 AlertDialog readerSettings;
 TextView readerPlay,readerPlayback,readerFont,readerColumns,readerPaper;
 void toggleNarration(){
  if(reader==null||current!=reader||loading||website||toc)return;
  SpeechReader s=speaker();
  if(speechPreview){stopNarration();beginNarration(false);}
  else if(!s.active())beginNarration(false);
  else if(s.paused())s.resume();else s.pause();
  logState("reader speech shortcut active="+s.active()+" paused="+s.paused()+" "+s.diagnostics());
 }
  // OK on the reader body only pauses / resumes an already running narration; it never starts one.
 void pauseToggleNarration(){
  if(reader==null||current!=reader||loading||website||toc)return;
  if(narration==null||!narration.active())return;
  if(narration.paused())narration.resume();else narration.pause();
  logState("reader ok shortcut active="+narration.active()+" paused="+narration.paused()+" "+narration.diagnostics());
 }
 String readerVoiceName(){MiMoVoices.Profile p=MiMoVoices.find(prefs.getString("speech_profile",""));return p!=null?p.name:prefs.getString("speech_voice",MiMoSpeech.VOICE);}
 void refreshReaderControls(){
  if(readerSettings==null||readerPlay==null)return;
  boolean active=narration!=null&&narration.active(),paused=active&&narration.paused();
  readerPlay.setText(speechPreview?"开始正文朗读":active?(paused?"继续朗读":"暂停朗读"):"开始朗读");
  readerPlayback.setText((speechPreview?"试音中，点击开始正文朗读":active?narration.status():"从当前页开始听书")+"　 ·　 "+readerVoiceName());
  if(reader!=null){readerFont.setText(reader.size==23?"默认":"字号 "+reader.size);readerColumns.setText(reader.cols==1?"单栏":"双栏");readerPaper.setText(isNightTheme()?"黑夜（全局）":"日间（全局）");}
 }
 TextView readerButton(FrameLayout f,String text,int x,int y,int width,boolean primary,Runnable run){
  TextView b=tap(txt(f,text,x,y,width,76,28,primary?PRIMARY_TEXT:TEXT,false),run);b.setGravity(Gravity.CENTER);b.setTypeface(Typeface.DEFAULT_BOLD);b.setBackground(highlight(primary?RED:0,TEXT,primary?0:1));b.setId(View.generateViewId());return b;
 }
 void readerDialog(AlertDialog d,FrameLayout f,int width,int height,View focus){
  readerSettings=d;
  d.setOnDismissListener(v->{if(readerSettings==d){readerSettings=null;readerPlay=readerPlayback=readerFont=readerColumns=readerPaper=null;}if(current==reader&&panel==null)reader.requestFocus();});
  // Inside the panel the menu key only closes it; OK stays with the focused button and never touches narration.
   d.setOnKeyListener((v,k,e)->{if(!ReaderKeys.menu(k))return false;if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)d.dismiss();return true;});
  d.show();Window w=d.getWindow();w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setLayout(dp(width),dp(height));w.setDimAmount(.55f);w.getDecorView().setSystemUiVisibility(5894);focus.requestFocus();
 }
 void saveReaderAppearance(){prefs.edit().putInt("cols",reader.cols).putInt("size",reader.size).apply();refreshReaderControls();}
 void readerSize(int delta){int pos=reader.position();reader.size=Math.max(20,Math.min(52,reader.size+delta));reader.layoutText(pos);saveReaderAppearance();}
 void menu(){
  if(reader==null||current!=reader||loading||toc||website)return;
  if(readerSettings!=null&&readerSettings.isShowing())return;
  FrameLayout f=new FrameLayout(this);f.setBackground(ink(PAPER,EDGE,1));
  txt(f,"阅读设置",52,28,850,74,46,TEXT,true);txt(f,reader.title,52,108,1090,46,24,MUTED,false);
  AlertDialog d=dialogBuilder().setView(f).create();
  TextView close=readerButton(f,"返回阅读",1160,44,224,false,d::dismiss);
  rule(f,52,182,1336,1,EDGE);
  txt(f,"听书",52,208,170,46,30,TEXT,true);
  readerPlayback=txt(f,"",52,270,850,52,26,MUTED,false);
  readerPlay=readerButton(f,"开始朗读",960,218,200,true,()->toggleNarration());
  TextView stop=readerButton(f,"停止",1184,218,200,false,this::stopNarration);
  rule(f,52,350,1336,1,EDGE);
  txt(f,"正文字号",52,376,310,76,30,TEXT,false);
  readerFont=txt(f,"",640,376,250,76,28,MUTED,false);
  TextView smaller=readerButton(f,"减小",960,376,200,false,()->readerSize(-2));
  TextView larger=readerButton(f,"增大",1184,376,200,false,()->readerSize(2));
  txt(f,"页面排版",52,478,310,76,30,TEXT,false);
  readerColumns=txt(f,"",640,478,250,76,28,MUTED,false);
  TextView columns=readerButton(f,"切换单双栏",960,478,424,false,()->{int pos=reader.position();reader.cols=3-reader.cols;reader.layoutText(pos);saveReaderAppearance();});
  txt(f,"界面与阅读主题",52,580,310,76,30,TEXT,false);
  readerPaper=txt(f,"",640,580,250,76,28,MUTED,false);
  TextView paper=readerButton(f,"切换日间 / 黑夜",960,580,424,false,this::toggleTheme);
  rule(f,52,686,1336,1,EDGE);
  TextView directory=readerButton(f,"章节目录",52,712,252,false,()->{d.dismiss();contents(chapter);});
  TextView voices=readerButton(f,"朗读音色",328,712,252,false,()->{d.dismiss();exclusiveSpeechVoices();});
  TextView more=readerButton(f,"听书设置",604,712,252,false,()->{d.dismiss();speechControls();});
  TextView shelfButton=readerButton(f,"返回书架",1132,712,252,false,()->{d.dismiss();showShelf();});
  txt(f,"方向键选择　 ·　 OK 确认　 ·　 菜单键 / 返回 关闭",52,812,1336,46,24,MUTED,false);
  readerDialog(d,f,1440,900,readerPlay);refreshReaderControls();
  // Explicit vertical lanes keep the four-way remote out of passive labels.
  View[] lane={readerPlay,smaller,columns,paper,more};
  for(int i=0;i<lane.length;i++){if(i>0)lane[i].setNextFocusUpId(lane[i-1].getId());if(i+1<lane.length)lane[i].setNextFocusDownId(lane[i+1].getId());}
  readerPlay.setNextFocusUpId(close.getId());close.setNextFocusDownId(readerPlay.getId());
  stop.setNextFocusDownId(larger.getId());larger.setNextFocusDownId(columns.getId());shelfButton.setNextFocusUpId(paper.getId());
  logState("reader settings opened");
 }
 void readerChoices(String title,String subtitle,String[] items,Pick pick){
  FrameLayout f=new FrameLayout(this);f.setBackground(ink(PAPER,EDGE,1));
  txt(f,title,48,24,1000,74,46,TEXT,true);txt(f,subtitle,48,104,1000,50,26,MUTED,false);rule(f,48,174,1000,1,EDGE);
  AlertDialog d=dialogBuilder().setView(f).create();TextView first=null;
  for(int i=0;i<items.length;i++){final int j=i;TextView row=readerButton(f,items[i],48,200+i*84,1000,i==0,()->{d.dismiss();pick.pick(j);});row.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);row.setPadding(dp(24),0,dp(24),0);if(i==0)first=row;}
  readerButton(f,"返回阅读",48,220+items.length*84,1000,false,d::dismiss);
  readerDialog(d,f,1096,330+items.length*84,first);
 }

 public void onBackPressed(){if(authPage){stop();checkAccount();return;}if(panel!=null&&!loading&&!website){dismissPanel();return;}if(loading||website){stop();if(reader!=null)scheduleChapterPrefetch();return;}if(toc){toc=false;if(reader!=null)show(reader);else details();return;}if(reader!=null){details();return;}if(detail){detail=false;if(section.equals("我的书架")){books=sortedShelf();if(shelf.length()==0){home();return;}}else if(section.equals("起点书架"))books=cloudDisplay();if(section.equals("我的书架")||section.equals("起点书架")){for(int i=0;i<books.length();i++)if(id().equals(books.optJSONArray(i).optString(0))){selected=i;break;}}if(section.length()>0)results();else home();return;}if(section.length()>0)home();else finish();}
 public boolean dispatchKeyEvent(KeyEvent e){int k=e.getKeyCode();
   int readerAction=ReaderKeys.action(k,reader!=null&&current==reader&&!toc&&!website&&!loading,panel!=null||readerSettings!=null,narration!=null&&narration.active());
   if(readerAction!=ReaderKeys.NONE){if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){if(readerAction==ReaderKeys.MENU)menu();else pauseToggleNarration();}return true;}
  if(panel!=null&&!loading&&!website&&k==KEYCODE_MENU){if(e.getAction()==0&&e.getRepeatCount()==0)dismissPanel();return true;}
  if(k==KEYCODE_MENU&&!loading&&!website&&!toc&&reader==null&&!onRanks()){
   if(e.getAction()==0&&e.getRepeatCount()==0)extras();return true;
  }
  if(onRanks()&&(k==KEYCODE_MENU||k==KEYCODE_PAGE_UP||k==KEYCODE_PAGE_DOWN)){
   if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){if(k==KEYCODE_MENU)chooseRank();else loadRank(ranking,rankPage+(k==KEYCODE_PAGE_UP?-1:1));}return true;
  }
   if(loading&&(k>=19&&k<=23||k==66||k==82||k==92||k==93))return true;return super.dispatchKeyEvent(e);}
 public boolean onKeyDown(int k,KeyEvent e){if(loading&&k!=KEYCODE_BACK)return true;
  if(!website&&reader!=null&&!toc&&k!=KEYCODE_BACK){if(e.getRepeatCount()>0)return true;switch(k){case KEYCODE_DPAD_LEFT:case KEYCODE_PAGE_UP:reader.turn(-1);break;case KEYCODE_DPAD_RIGHT:case KEYCODE_PAGE_DOWN:reader.turn(1);break;case KEYCODE_DPAD_UP:read(chapter-1,0);break;case KEYCODE_DPAD_DOWN:read(chapter+1,0);break;case KEYCODE_MENU:menu();break;case KEYCODE_DPAD_CENTER:case KEYCODE_ENTER:if(narration!=null&&narration.active()&&!loading)pauseToggleNarration();else menu();break;default:return super.onKeyDown(k,e);}return true;}return super.onKeyDown(k,e);}
 interface Done{void accept(Object val);}
 static GeckoRuntime runtime;
 GeckoSession session;
 // A single default Gecko profile retains the site's own login cookies across sessions.
 void ensureRuntime(){if(runtime==null)runtime=GeckoRuntime.create(getApplicationContext());}
 void showBusy(String message){hideBusy();LoadingIndicator indicator=new LoadingIndicator(this,unit);indicator.setTheme(isNightTheme());busy=indicator;root.addView(busy,-1,-1);}
 void closePage(){if(web!=null){root.removeView(web);web.releaseSession();web=null;}if(session!=null&&session.isOpen())session.close();session=null;}
  void stop(){hideBusy();serial++;loading=website=authPage=false;closePage();if(panel!=null){panel.setVisibility(View.VISIBLE);if(!panel.hasFocus())panel.requestFocus();}else if(current!=null){current.setVisibility(View.VISIBLE);current.requestFocus();}readerClockChangedView();}
 void logState(String msg){android.util.Log.i("ShuTongA",msg);}
 void load(String path,String kind,String bid,Done done){
  if(loading||website)return;
   dismissPanel();int ticket=++serial;loading=true;String url=BASE+path;logState(kind+" start");
   showBusy("正在读取起点公开页…　返回可取消");
  class Page implements WebExtension.MessageDelegate, GeckoSession.NavigationDelegate, GeckoSession.ProgressDelegate {
   boolean live(){return serial==ticket&&loading;}
   void fail(String why){if(!live())return;logState(kind+" "+why);stop();toast("独立内核加载失败："+why);}
   void reveal(String why){if(!live())return;logState(kind+" "+why);hideBusy();loading=false;website=true;current.setVisibility(View.INVISIBLE);readerClockChangedView();web.setFocusable(true);web.requestFocus();toast((why.equals("verify")?"站点要求验证":why.equals("blocked")?"站点拒绝访问":why.equals("locked")?"请在官方客户端阅读":"未读取到内容")+"，已停止读取，返回可退出");}
   public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s,LoadRequest r){return r.uri.startsWith(BASE+"/")?GeckoResult.allow():GeckoResult.deny();}
   public void onPageStop(GeckoSession s,boolean ok){if(live())logState(kind+" loaded="+ok);}
   public GeckoResult<Object> onMessage(String app,Object message,WebExtension.MessageSender sender){
    if(!live()||!sender.isTopLevel()||sender.url==null||!sender.url.startsWith(BASE+"/")||!(message instanceof JSONObject))return null;
    JSONObject obj=(JSONObject)message;String state=obj.optString("state");final Object data;
    try{data=new JSONTokener(obj.getString("payload")).nextValue();}catch(JSONException e){h.post(()->reveal("invalid"));return null;}
    final boolean match=path.equals(obj.optString("path"))&&path.equals(Uri.parse(sender.url).getEncodedPath());
    h.post(()->{if(!live())return;
     if(!state.equals("parsed")){reveal(state);return;}
     if(!match){reveal("redirect");return;}
     JSONArray arr=data instanceof JSONArray?(JSONArray)data:null;
     boolean valid=kind.equals("read")?data instanceof String&&!((String)data).trim().isEmpty():arr!=null&&arr.length()>0&&(kind.equals("toc")?arr.optJSONArray(2)!=null&&arr.optJSONArray(2).length()>0:arr.optJSONArray(0)!=null);
     if(!valid){reveal("invalid");return;}
      if(path.startsWith("/rank/")){updateRanks(obj.optString("ranks","[]"));updateGenres(path,obj.optString("genres","[]"));}
      logState(kind+" parsed");stop();done.accept(data);
    });return null;
   }
   void ready(WebExtension ext){if(!live())return;try{
    session=new GeckoSession();session.getSettings().setViewportMode(GeckoSessionSettings.VIEWPORT_MODE_DESKTOP);session.getSettings().setUserAgentMode(GeckoSessionSettings.USER_AGENT_MODE_DESKTOP);
    session.setNavigationDelegate(this);session.setProgressDelegate(this);session.getWebExtensionController().setMessageDelegate(ext,this,"shutong");
     web=new GeckoView(Main.this);web.setBackgroundColor(PAPER);root.addView(web,0,new FrameLayout.LayoutParams(-1,-1));web.setFocusable(false);session.open(runtime);applyWebTheme(session);web.setSession(session);session.loadUri(url);
    h.postDelayed(()->reveal("timeout"),30000);
   }catch(RuntimeException e){fail(e.getClass().getSimpleName());}}
  }
  Page page=new Page();h.postDelayed(()->{if(session==null)page.fail("初始化超时");},20000);
   try{ensureRuntime();runtime.getWebExtensionController().ensureBuiltIn("resource://android/assets/reader/","reader@shutong.local").accept(page::ready,e->page.fail(e.getClass().getSimpleName()));}catch(RuntimeException|LinkageError e){page.fail(e.getClass().getSimpleName());}
 }
  public void onDestroy(){prefetchDestroy();readerClockDestroy();if(narration!=null)narration.close();speechKey="";pool.shutdownNow();serial++;hideBusy();h.removeCallbacksAndMessages(null);closePage();super.onDestroy();}

 final ChapterWindow chapterCache=new ChapterWindow();
 boolean prefetchPaused;
 PrefetchJob prefetchJob;
 final Set<Integer> prefetchTried=new HashSet<Integer>();

 static String indexList(int[] xs){
  if(xs==null||xs.length==0)return "[]";
  StringBuilder b=new StringBuilder("[");
  for(int i=0;i<xs.length;i++){if(i>0)b.append(",");b.append(xs[i]);}
  return b.append("]").toString();
 }
 static String evictedList(int[] before,int[] after){
  StringBuilder b=new StringBuilder("[");
  boolean any=false;
  for(int x:before){
   boolean kept=false;for(int y:after)if(x==y)kept=true;
   if(kept)continue;
   if(any)b.append(",");b.append(x);any=true;
  }
  return b.append("]").toString();
 }
 void chapterCacheEnter(int index,String body){
  int[] before=chapterCache.indices();
  chapterCache.enter(id(),index,body,chapters==null?ChapterWindow.UNKNOWN_TOTAL:chapters.length());
  int[] after=chapterCache.indices();
  logState("chapter cache enter book="+id()+" current="+index+" cached="+indexList(after)+" evicted="+evictedList(before,after)+" size="+chapterCache.size());
  prefetchTried.clear();
  scheduleChapterPrefetch();
 }
 void leaveReaderCache(){
  prefetchCancel("leave");
  chapterCache.clear();
  prefetchTried.clear();
 }
 void prefetchCancel(String why){
  PrefetchJob job=prefetchJob;
  if(job!=null){prefetchJob=null;job.close(why);}
 }
 void prefetchPause(){
  prefetchPaused=true;
  prefetchCancel("pause");
 }
 void prefetchResume(){
  prefetchPaused=false;
  scheduleChapterPrefetch();
 }
 void prefetchDestroy(){
  prefetchPaused=true;
  prefetchCancel("destroy");
  chapterCache.clear();
  prefetchTried.clear();
 }
 void scheduleChapterPrefetch(){
  if(prefetchPaused||prefetchJob!=null||reader==null||chapters==null||id().equals("demo"))return;
  if(loading||website)return;
  int[] targets=chapterCache.prefetchTargets();
  for(int target:targets){
   if(target<0||target>=chapters.length()||prefetchTried.contains(target)||chapterCache.contains(target))continue;
   JSONArray c=chapters.optJSONArray(target);
   if(c==null||c.optBoolean(2))continue;
   prefetchTried.add(target);
   startChapterPrefetch(target,c.optString(0));
   return;
  }
 }
 void startChapterPrefetch(int index,String chapterId){
  final String bookId=id();
  final String path="/chapter/"+bookId+"/"+chapterId+"/";
  final PrefetchJob job=new PrefetchJob(index,bookId,path,BASE+path);
  prefetchJob=job;
  logState("chapter prefetch start book="+bookId+" index="+index+" current="+chapter+" cached="+indexList(chapterCache.indices()));
  try{
   ensureRuntime();
   runtime.getWebExtensionController().ensureBuiltIn("resource://android/assets/reader/","reader@shutong.local").accept(ext->h.post(()->job.ready(ext)),e->h.post(()->job.finish("extension-error")));
  }catch(RuntimeException|LinkageError e){job.finish("error-"+e.getClass().getSimpleName());}
 }
 class PrefetchJob implements WebExtension.MessageDelegate,GeckoSession.NavigationDelegate,GeckoSession.ProgressDelegate{
  final int index;
  final String bookId,path,url;
  final Runnable timeout=()->finish("timeout");
  GeckoSession s;
  GeckoView v;
  boolean closed;
  PrefetchJob(int index,String bookId,String path,String url){
   this.index=index;this.bookId=bookId;this.path=path;this.url=url;
   h.postDelayed(timeout,25000);
  }
  boolean live(){return !closed&&prefetchJob==this;}
  void ready(WebExtension ext){
   if(!live())return;
   try{
    GeckoSession next=new GeckoSession();
    next.getSettings().setViewportMode(GeckoSessionSettings.VIEWPORT_MODE_DESKTOP);
    next.getSettings().setUserAgentMode(GeckoSessionSettings.USER_AGENT_MODE_DESKTOP);
    next.setNavigationDelegate(this);next.setProgressDelegate(this);
    next.getWebExtensionController().setMessageDelegate(ext,this,"shutong");
    GeckoView view=new GeckoView(Main.this);
    view.setBackgroundColor(PAPER);view.setFocusable(false);view.setFocusableInTouchMode(false);
    view.setClickable(false);view.setLongClickable(false);view.setAlpha(0f);
    view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    s=next;v=view;
    root.addView(view,0,new FrameLayout.LayoutParams(1,1));
    next.open(runtime);applyWebTheme(next);view.setSession(next);next.loadUri(url);
   }catch(RuntimeException e){finish("error-"+e.getClass().getSimpleName());}
  }
  public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession session,LoadRequest r){
   return r.uri.startsWith(BASE+"/")?GeckoResult.allow():GeckoResult.deny();
  }
  public void onPageStop(GeckoSession session,boolean ok){
   if(live())logState("chapter prefetch loaded="+ok+" index="+index);
  }
  public GeckoResult<Object> onMessage(String app,Object message,WebExtension.MessageSender sender){
   if(!live()||!sender.isTopLevel()||sender.url==null||!sender.url.startsWith(BASE+"/")||!(message instanceof JSONObject))return null;
   JSONObject obj=(JSONObject)message;
   String state=obj.optString("state");
   if(!state.equals("parsed")){h.post(()->finish(state));return null;}
   final Object data;
   try{data=new JSONTokener(obj.getString("payload")).nextValue();}catch(JSONException e){h.post(()->finish("invalid"));return null;}
   final boolean match=path.equals(obj.optString("path"))&&path.equals(Uri.parse(sender.url).getEncodedPath());
   h.post(()->{
    if(!live())return;
    if(!match){finish("redirect");return;}
    if(!(data instanceof String)||((String)data).trim().isEmpty()){finish("invalid");return;}
     chapterCache.retain(bookId,index,(String)data);
     if(chapterCache.contains(index)){
      logState("chapter prefetch ready book="+bookId+" index="+index+" current="+chapter+" cached="+indexList(chapterCache.indices())+" size="+chapterCache.size());
      if(speechWantedChapter==index&&narration!=null&&narration.active()){speechWantedChapter=-1;narration.prepareChapter(index,(String)data);}
      finish("ready",true);
    }else{
     logState("chapter prefetch discarded stale book="+bookId+" index="+index+" current="+chapter+" cached="+indexList(chapterCache.indices()));
     finish("stale",false);
    }
   });
   return null;
  }
  void finish(String why){finish(why,false);}
  void finish(String why,boolean accepted){
   if(closed)return;
   closed=true;
   h.removeCallbacks(timeout);
   if(prefetchJob==this)prefetchJob=null;
   if(!accepted)logState("chapter prefetch skip book="+bookId+" index="+index+" reason="+why+" current="+chapter);
   try{if(v!=null){root.removeView(v);v.releaseSession();}}catch(RuntimeException ignored){}
   v=null;
   try{if(s!=null&&s.isOpen())s.close();}catch(RuntimeException ignored){}
   s=null;
   if(!prefetchPaused&&reader!=null)scheduleChapterPrefetch();
  }
  void close(String why){
   if(closed)return;
   closed=true;
   h.removeCallbacks(timeout);
   logState("chapter prefetch cancel index="+index+" reason="+why);
   try{if(v!=null){root.removeView(v);v.releaseSession();}}catch(RuntimeException ignored){}
   v=null;
   try{if(s!=null&&s.isOpen())s.close();}catch(RuntimeException ignored){}
   s=null;
  }
 }
 String sample(int chapterIndex){
  if(chapterIndex==0)return "风从山口吹来，邮差把小船系在老榕树旁。今天只有一封信，信封上没有地址，只有一道蓝色的潮线。\n她找遍岛上的门牌，又把信封翻过来。那条细细的线在她掌心里慢慢移动。\n远处的灯塔亮了一下，潮线正指着那里。";
  if(chapterIndex==2)return "清早，海水退去，台阶上留下一枚贝壳。邮差把回信放进旧邮筒，听见远方传来一声汽笛。\n她把贝壳放在窗前。从那天起，每逢涨潮，信箱里便会响起细细的沙声。\n偶尔，也有一封写着明天日期的来信。";
  return "灯塔每隔七秒亮一次。她在第七次闪光时打开木门，发现门后是一条没有在地图上画出的街道。\n她退回门外，扭头看了一眼来时的路。小船还系在榕树下，白色的邮袋搁在船头。潮水正在涨。\n再有半个钟头，回去的石阶就要淹没了。她把信往怀里一揣，跨过了门槛。\n街上很静。每家门口都立着一只漆成深绿色的信箱，黄铜名牌上没有姓名，只有日期。\n她挨个儿读过去。最靠近灯塔的那一只写着昨天，下一只写着今天。第三只的箱口衔着半枚贝壳，像一张刚要说话的嘴。\n她认出了贝壳上的缺口。小时候，父亲教她用这样的贝壳吹哨。只要一声，渡船就会从对岸回来。\n远处忽然响起了一声汽笛。\n她从信箱上取下贝壳，试着吹了一声。隔着街口的薄雾，一条小船慢慢靠岸，船上只放着一只邮袋。\n邮袋里是一封封回信。她翻到最底下，看见父亲熟悉的笔迹，一笔一画，写着她小时候的名字。\n灯塔又亮了。这一次，门那边已经能看见老榕树。她把邮袋搭上肩，赶在潮水没过最后一级石阶之前，跨回了自己的小岛。";
 }
 class Reader extends View{
  final String body,title;
  int size=prefs.getInt("size",23),cols=prefs.getInt("cols",2),p,initial,w,step;
   int speechStart=-1,speechEnd=-1;
  final TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
  StaticLayout layout;final ArrayList<Integer> starts=new ArrayList<>();
  Reader(String text,int pos){super(Main.this);body=text;initial=pos;
   title=id().equals("demo")?new String[]{"第一章　潮声","第二章　灯塔","第三章　归信"}[chapter]:chapters.optJSONArray(chapter).optString(1);
   setFocusable(true);setKeepScreenOn(true);setOnClickListener(v->{if(narration!=null&&narration.active())pauseToggleNarration();else menu();});paint.setTypeface(song);
  }
  protected void onSizeChanged(int x,int y,int ox,int oy){layoutText(layout==null?initial:position());}
  int gap(int line){return line>0&&body.charAt(layout.getLineStart(line)-1)=='\n'?dp(26):0;}
  void layoutText(int pos){
   w=(getWidth()-dp(248)-(cols-1)*dp(104))/cols;int height=getHeight()-dp(345);if(w<=0||height<=0)return;
   paint.setTextSize(size==23?dp(34):px(size));step=Math.round(paint.getTextSize()*1.9f);
   layout=new StaticLayout(body,paint,w,Layout.Alignment.ALIGN_NORMAL,1,0,false);
   starts.clear();int top=dp(114);starts.add(0);
   int split=id().equals("demo")&&chapter==1&&cols==2&&size==23?body.indexOf("街上很静"): -1;
   int next=split>=0?body.indexOf("她从信箱上"):-1;
   for(int i=0;i<layout.getLineCount();i++){
    int offset=layout.getLineStart(i);if(offset>=body.length())break;
    if(i>0&&(offset==split||offset==next||top+gap(i)+step>height)){starts.add(i);top=0;}else top+=gap(i);
    top+=step;
   }
   int line=layout.getLineForOffset(pos<0?body.length():Math.min(body.length(),pos));
   int j=Collections.binarySearch(starts,line);p=(j<0?-j-2:j)/cols*cols;save();invalidate();
  }
  int position(){return starts.isEmpty()?0:layout.getLineStart(starts.get(p));}
  String numbering(){return two(p/cols+1)+"　/　"+two((starts.size()+cols-1)/cols);}
  void save(){logState("folio reader chapter="+chapter+" page="+numbering());prefs.edit().putString("cid"+id(),chapters.optJSONArray(chapter).optString(0)).putInt("pos"+id(),position()).putString("note"+id(),chapters.optJSONArray(chapter).optString(1)+"   ·   "+numbering()).putLong("read_at"+id(),System.currentTimeMillis()).apply();}
   void revealSpeech(int offset){if(layout==null||starts.isEmpty())return;int line=layout.getLineForOffset(Math.min(body.length(),offset));int j=Collections.binarySearch(starts,line);int target=(j<0?-j-2:j)/cols*cols;if(target!=p){p=target;save();}invalidate();}
   void highlightSpeech(int start,int end){speechStart=start;speechEnd=end;invalidate();}
  void turn(int dir){stopNarration();if(starts.isEmpty())return;int n=p+dir*cols;if(n<0||n>=starts.size()){read(chapter+dir,dir<0?-1:0);return;}p=n;save();invalidate();}
  void drawLabel(Canvas c,TextPaint t,String text,int x,int y,int max){c.drawText(TextUtils.ellipsize(text,t,dp(max),TextUtils.TruncateAt.END).toString(),dp(x),dp(y),t);}
  protected void onDraw(Canvas c){
   int fg=TEXT,accent=RED;c.drawColor(PAPER);if(starts.isEmpty())return;
   TextPaint m=new TextPaint(Paint.ANTI_ALIAS_FLAG);m.setColor(fg);m.setTextSize(dp(24));
   drawLabel(c,m,"←　"+book.optString(1),124,110,510);m.setTextAlign(Paint.Align.RIGHT);drawLabel(c,m,readerTime,1796,110,200);
   c.drawRect(dp(124),dp(149),dp(1796),dp(151),m);c.drawRect(dp(124),dp(153),dp(1796),dp(155),m);c.drawRect(dp(88),dp(988),dp(1832),dp(990),m);
    m.setTextAlign(Paint.Align.LEFT);m.setColor(MUTED);String speech=speechStatus();drawLabel(c,m,speech.isEmpty()?"左右键 翻页　 上下键 换章　 OK / 菜单键 阅读设置":speech+"　 /　 OK 暂停·继续　 菜单键 阅读设置",88,1035,1340);
   m.setColor(accent);m.setTextAlign(Paint.Align.RIGHT);drawLabel(c,m,numbering(),1832,1035,410);
   m.setTextAlign(Paint.Align.CENTER);m.setTypeface(song);drawLabel(c,m,"━━　"+(id().equals("demo")?"第 "+two(chapter+1)+" 章　/　"+shortChapter(chapters.optJSONArray(chapter).optString(1)):title),960,110,628);
   m.setColor(fg);m.setTextAlign(Paint.Align.LEFT);m.setTextSize(dp(54));
   if(p==0)drawLabel(c,m,title,124,272,Math.round(w*1.5f/unit));
   paint.setColor(fg);Paint.FontMetrics fm=paint.getFontMetrics();
   for(int j=0;j<cols&&p+j<starts.size();j++){
    int first=starts.get(p+j),end=p+j+1<starts.size()?starts.get(p+j+1):layout.getLineCount();int x=dp(124)+j*(w+dp(104)),y=dp(first==0?327:213);
    for(int l=first;l<end;l++){
     if(l!=first)y+=gap(l);int a=layout.getLineStart(l),b=layout.getLineEnd(l);if(b>a&&body.charAt(b-1)=='\n')b--;
      float baseline=y+(step-fm.ascent-fm.descent)/2;
      int redStart=Math.max(a,speechStart),redEnd=Math.min(b,speechEnd);
      if(redStart<redEnd){
       paint.setColor(fg);c.drawText(body,a,redStart,x,baseline,paint);
       float redX=x+paint.measureText(body,a,redStart);paint.setColor(accent);c.drawText(body,redStart,redEnd,redX,baseline,paint);
       float tailX=x+paint.measureText(body,a,redEnd);paint.setColor(fg);c.drawText(body,redEnd,b,tailX,baseline,paint);
      }else{paint.setColor(fg);c.drawText(body,a,b,x,baseline,paint);}
      y+=step;
    }
   }
   if(cols==2){m.setAlpha(50);c.drawLine(getWidth()/2,dp(213),getWidth()/2,dp(840),m);}
  }
 }

}
