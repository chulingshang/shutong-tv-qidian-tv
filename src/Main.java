package cn.shutong.tvreader;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.io.*;
import static android.view.KeyEvent.*;

public class Main extends Activity {
 static final int BG=0xff101d23,INK=0xfffaf3df,FAINT=0xffa8c3bf,MINT=0xff8ae1c3,CARD=0xff20343b;
 static final String BASE="https://www.qidian.com";
 SharedPreferences prefs; FrameLayout root; WebView web; String script; float unit;
 int serial; boolean loading,website; View current; Runnable retry; Handler h=new Handler();
 JSONArray shelf,books,chapters,book; String section="",listUrl="",query=""; int selected,chapter,rankPage=1; Reader reader;
 int px(float x){return Math.round(x*unit);}
 public void onCreate(Bundle s){super.onCreate(s);unit=Math.min(getResources().getDisplayMetrics().widthPixels/1280f,getResources().getDisplayMetrics().heightPixels/720f);
  prefs=getSharedPreferences("studio",0);try{shelf=new JSONArray(prefs.getString("shelf","[]"));}catch(Exception ex){shelf=new JSONArray();}
  root=new FrameLayout(this);root.setBackgroundColor(BG);setContentView(root);
  try{BufferedReader in=new BufferedReader(new InputStreamReader(getAssets().open("source.js"),"UTF-8"));StringBuilder sb=new StringBuilder();String line;while((line=in.readLine())!=null)sb.append(line).append('\n');in.close();script=sb.toString();}catch(IOException e){throw new IllegalStateException(e);}
  home();
 }
 void bar(){getWindow().getDecorView().setSystemUiVisibility(5894);}
 public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)bar();}
 TextView label(String t,int size,int color){TextView v=new TextView(this);v.setText(t);v.setTextColor(color);v.setTextSize(0,px(size));v.setGravity(Gravity.CENTER_VERTICAL);v.setIncludeFontPadding(false);return v;}
 GradientDrawable tile(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(px(13));return d;}
 LinearLayout stack(int dir){LinearLayout l=new LinearLayout(this);l.setOrientation(dir);return l;}
 void show(View v){if(current!=null)root.removeView(current);current=v;root.addView(v,-1,-1);v.requestFocus();bar();}
 TextView busy;
 void hideBusy(){if(busy!=null){root.removeView(busy);busy=null;}}
 void stop(){hideBusy();serial++;loading=website=false;if(web!=null){web.stopLoading();web.setVisibility(View.INVISIBLE);web.clearFocus();}if(current!=null){current.setVisibility(View.VISIBLE);current.requestFocus();}}
 void toast(String t){Toast.makeText(this,t,Toast.LENGTH_SHORT).show();}
 interface Pick{void pick(int index);}
 interface Row{String[] row(int i);}
 void grid(String name,String hint,int count,int cols,int focus,Row rows,Pick pick){
  LinearLayout frame=stack(1);frame.setBackgroundColor(BG);frame.setPadding(px(54),px(29),px(54),px(25));
  TextView title=label("书童   /   "+name,34,INK);title.setTypeface(Typeface.DEFAULT_BOLD);frame.addView(title,-1,px(66));
  GridView g=new GridView(this);g.setNumColumns(cols);g.setHorizontalSpacing(px(14));g.setVerticalSpacing(px(12));g.setVerticalScrollBarEnabled(false);g.setSelector(new ColorDrawable(0));g.setPadding(0,px(10),0,px(10));
  class Cards extends BaseAdapter{public long getItemId(int i){return i;}public int getCount(){return count;}public Object getItem(int i){return i;}
   public View getView(int i,View old,ViewGroup parent){String[] x=rows.row(i);LinearLayout l=stack(1);l.setGravity(Gravity.CENTER_VERTICAL);l.setPadding(px(21),0,px(21),0);l.setLayoutParams(new AbsListView.LayoutParams(-1,px(cols==1?73:119)));
    StateListDrawable d=new StateListDrawable();d.addState(new int[]{android.R.attr.state_selected},tile(MINT));d.addState(new int[]{android.R.attr.state_pressed},tile(MINT));d.addState(new int[]{},tile(CARD));l.setBackground(d);
    for(int j=0;j<x.length;j++){TextView v=label(x[j],j==0?25:18,INK);v.setSingleLine();v.setEllipsize(TextUtils.TruncateAt.END);v.setTextColor(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_selected},{}},new int[]{BG,j==0?INK:FAINT}));l.addView(v,-1,px(j==0?42:31));}return l;}}g.setAdapter(new Cards());
  g.setOnItemClickListener((p,v,i,id)->pick.pick(i));frame.addView(g,new LinearLayout.LayoutParams(-1,0,1));frame.addView(label(hint,19,FAINT),-1,px(43));show(frame);g.requestFocus();g.setSelection(Math.max(0,Math.min(count-1,focus)));
 }
 String id(){return book.optString(0);}
 String note(JSONArray b){return prefs.getString("note"+b.optString(0),b.optString(2));}
 int homeIndex;
 void home(){reader=null;section="";book=null;String[][] entries={{"我的书架",shelf.length()+" 本  ·  本机保存"},{"搜索","输入书名、作者或起点书号"},{"月票榜","起点中文网"},{"畅销榜","起点中文网"},{"推荐榜","起点中文网"},{"离线试读","检查遥控与排版  ·  原创样章"}};
  int extra=shelf.length()>0?1:0;grid("阅览室","方向键选择     OK 打开     返回退出     ·     非官方客户端，仅供公开试读",6+extra,3,homeIndex,i->i<extra?new String[]{"继续 · "+shelf.optJSONArray(0).optString(1),note(shelf.optJSONArray(0))}:entries[i-extra],i->{homeIndex=i;
   switch(i-extra){case -1:open(shelf.optJSONArray(0));break;case 0:if(shelf.length()==0)toast("在书籍详情中加入书架，或开始阅读");else{books=shelf;section="我的书架";listUrl="";selected=0;results();}break;
   case 1:search();break;case 5:open(new JSONArray().put("demo").put("山海邮局").put("书童 · 离线样章"));break;
   default:rankPage=1;fetchList(entries[i-extra][0],"/rank/"+new String[]{"yuepiao","hotsales","recom"}[i-extra-2]+"/page1/");}
  });}
 void search(){EditText q=new EditText(this);q.setSingleLine();q.setHint("书名 / 作者 / 数字书号");q.setText(query);q.selectAll();AlertDialog d=new AlertDialog.Builder(this).setTitle("搜索起点中文网").setView(q).setPositiveButton("查找",(x,n)->{query=q.getText().toString().trim();if(query.matches("[0-9]{4,15}"))open(new JSONArray().put(query).put(query));else if(query.length()>0)fetchList("搜索 · "+query,"/so/"+Uri.encode(query)+".html");}).setNegativeButton("取消",null).create();d.show();q.setOnEditorActionListener((v,a,e)->{d.getButton(-1).performClick();return true;});}
 void fetchList(String name,String path){load(path,"list","",val->{books=(JSONArray)val;section=name;listUrl=path;selected=0;results();});}
 void results(){boolean rank=listUrl.startsWith("/rank/");int n=books.length();grid(section+(rank?"    /    "+rankPage:""),"OK 查看详情     返回首页",n+(rank?2:0),3,selected,i->{if(i>=n)return new String[]{i==n?"上一页":"下一页"};JSONArray b=books.optJSONArray(i);return new String[]{b.optString(1),section.equals("我的书架")?note(b):b.optString(2)};},i->{if(i<n){selected=i;open(books.optJSONArray(i));}else{int to=rankPage+(i==n?-1:1);if(to<1){toast("已经是第一页");return;}String path=listUrl.replaceAll("page[0-9]+/","page"+to+"/");load(path,"list","",val->{rankPage=to;books=(JSONArray)val;listUrl=path;selected=0;results();});}});}
 void open(JSONArray b){book=b;if(id().equals("demo")){chapters=new JSONArray();for(int i=1;i<=3;i++)chapters.put(new JSONArray().put("d"+i).put("第 "+i+" 章 · "+new String[]{"潮声","灯塔","归信"}[i-1]).put(false));details();return;}
  load("/book/"+id()+"/","toc",id(),v->{JSONArray x=(JSONArray)v;book=new JSONArray().put(id()).put(x.optString(0,b.optString(1))).put(x.optString(1)).put(b.optString(3));chapters=x.optJSONArray(2);details();});}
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
 void details(){detail=true;toc=false;reader=null;int i=saved();String[][] ops={{prefs.contains("cid"+id())?"继续阅读":"开始试读",note(book)},{"章节目录",chapters.length()+" 条 · 标注锁定章节"},{has()?"移出书架":"加入书架","保留本地阅读进度"}};
  grid(book.optString(1),book.optString(2)+"    ·    返回上一级",3,3,0,j->ops[j],j->{if(j==0)read(i,prefs.getInt("pos"+id(),0));else if(j==1)contents(i);else{store(!has());details();}});
  TextView intro=label(book.optString(3),23,FAINT);intro.setMaxLines(4);LinearLayout l=(LinearLayout)current;l.addView(intro,1,new LinearLayout.LayoutParams(-1,-2));}
 void contents(int index){toc=true;grid("目录   ·   "+book.optString(1),"方向键选择     OK 阅读     返回关闭目录",chapters.length(),2,index,i->{JSONArray c=chapters.optJSONArray(i);return new String[]{c.optString(1),c.optBoolean(2)?"锁定 · 请在官方客户端阅读":"试读   /   "+(i+1)};},i->read(i,0));}
 void read(int i,int offset){if(i<0||i>=chapters.length()){toast("已到目录边界");return;}JSONArray c=chapters.optJSONArray(i);if(c.optBoolean(2)){toast("本章已锁定，请到起点官方客户端阅读");return;}
  if(id().equals("demo")){StringBuilder sb=new StringBuilder();String[] para={"风从山口吹来，邮差把小船系在老榕树旁。今天只有一封信，信封上没有地址，只有一道蓝色的潮线。","灯塔每隔七秒亮一次。她在第七次闪光时打开木门，发现门后是一条没有在地图上画出的街道。","清早，海水退去，台阶上留下一枚贝壳。邮差把回信放进旧邮筒，听见远方传来一声汽笛。"};for(int j=1;j<=16;j++)sb.append("　　").append(j).append("  ·  ").append(para[i]).append('\n');display(i,offset,sb.toString());return;}
  load("/chapter/"+id()+"/"+c.optString(0)+"/","read",id(),v->display(i,offset,(String)v));}
 void display(int i,int pos,String body){toc=false;chapter=i;store(true);reader=new Reader(body,pos);show(reader);}
 void menu(){String[] items={"章节目录","字号 +","字号 −",reader.cols==1?"双栏阅读":"单栏阅读","切换纸色","返回书架"};new AlertDialog.Builder(this).setItems(items,(d,i)->{if(i==0){contents(chapter);return;}if(i==5){detail=toc=false;home();return;}if(i==4){reader.light=!reader.light;reader.invalidate();}else{int pos=reader.position();if(i==3)reader.cols=3-reader.cols;else reader.size=Math.max(20,Math.min(52,reader.size+(i==1?2:-2)));reader.layoutText(pos);}prefs.edit().putInt("cols",reader.cols).putInt("size",reader.size).putBoolean("light",reader.light).apply();}).show();}
 public void onBackPressed(){if(loading||website){stop();return;}if(toc){toc=false;if(reader!=null)show(reader);else details();return;}if(reader!=null){details();return;}if(detail){detail=false;if(section.equals("我的书架")){books=sortedShelf();if(shelf.length()==0){home();return;}}else if(section.equals("起点书架"))books=cloudDisplay();if(section.equals("我的书架")||section.equals("起点书架")){for(int i=0;i<books.length();i++)if(id().equals(books.optJSONArray(i).optString(0))){selected=i;break;}}if(section.length()>0)results();else home();return;}if(section.length()>0)home();else finish();}
 public boolean dispatchKeyEvent(KeyEvent e){int k=e.getKeyCode();if(reader!=null&&!toc&&!website&&!loading&&(k==23||k==66||k==82)){if(e.getAction()==0&&e.getRepeatCount()==0)menu();return true;}if(loading&&(k>=19&&k<=23||k==66||k==82||k==92||k==93))return true;if(website&&(k==82||k==93)){if(e.getAction()==0&&e.getRepeatCount()==0){retry.run();}return true;}return super.dispatchKeyEvent(e);}
 public boolean onKeyDown(int k,KeyEvent e){if(website&&(k==KEYCODE_MENU||k==KEYCODE_PAGE_DOWN)){retry.run();return true;}if(loading&&k!=KEYCODE_BACK)return true;
  if(!website&&reader!=null&&!toc&&k!=KEYCODE_BACK){if(e.getRepeatCount()>0)return true;switch(k){case KEYCODE_DPAD_LEFT:case KEYCODE_PAGE_UP:reader.turn(-1);break;case KEYCODE_DPAD_RIGHT:case KEYCODE_PAGE_DOWN:reader.turn(1);break;case KEYCODE_DPAD_UP:read(chapter-1,0);break;case KEYCODE_DPAD_DOWN:read(chapter+1,0);break;case KEYCODE_DPAD_CENTER:case KEYCODE_ENTER:case KEYCODE_MENU:menu();break;default:return super.onKeyDown(k,e);}return true;}return super.onKeyDown(k,e);}
 interface Done{void accept(Object val);}
 void load(String path,String kind,String bid,Done done){
  if(web==null){try{web=new WebView(this);WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);s.setUserAgentString(s.getUserAgentString().replaceFirst("\\([^)]*\\)","(X11; Linux x86_64)").replace(" Mobile "," "));class Site extends WebViewClient{public void onReceivedError(WebView v,int code,String desc,String url){logState("load error="+code);if(loading){stop();toast("网页加载失败，错误码 "+code);}}public void onPageFinished(WebView v,String url){if(loading||website){logState("page finished");persist();}}public boolean shouldOverrideUrlLoading(WebView v,String url){return !url.startsWith(BASE+"/");}}web.setWebViewClient(new Site());root.addView(web,0,new FrameLayout.LayoutParams(-1,-1));}catch(Throwable e){toast("系统 WebView 不可用："+e.getClass().getSimpleName());return;}}
  CookieManager cm=CookieManager.getInstance();cm.setAcceptCookie(true);
  logState(kind+" start cookiesEnabled="+cm.acceptCookie());
  loading=true;website=false;int ticket=++serial;web.setVisibility(View.VISIBLE);web.setFocusable(false);busy=label("正在读取起点公开页…  返回可取消",24,MINT);busy.setGravity(Gravity.CENTER);busy.setBackgroundColor(0xf0101d23);busy.setClickable(true);root.addView(busy,-1,-1);
  class Probe implements Runnable {
   int ticks; boolean pending; String last="";
   void schedule(long delay){h.removeCallbacks(this);h.postDelayed(this,delay);}
   void reveal(){hideBusy();loading=false;website=true;current.setVisibility(View.INVISIBLE);web.setFocusable(true);web.requestFocus();}
   public void run(){if(serial!=ticket||pending)return;pending=true;
    String js="(function(){try{var t=(document.title+' '+(document.body?document.body.innerText:'').slice(0,400));if(/安全验证|拖动下方滑块|完成拼图/.test(t)||document.querySelector('iframe[src*=captcha]'))return 'verify';if(location.origin!=="+JSONObject.quote(BASE)+"||location.pathname!=="+JSONObject.quote(path)+")return 'redirect';var data="+script.trim()+"('"+kind+"','"+bid+"');return data?{data:data}:(document.readyState==='complete'?'empty':'waiting');}catch(e){return 'parse';}})()";
    web.evaluateJavascript(js,str->{pending=false;if(serial!=ticket)return;Object obj=null;try{if(str!=null)obj=new JSONTokener(str).nextValue();}catch(JSONException ignored){}
     Object val=obj instanceof JSONObject?((JSONObject)obj).opt("data"):null;
     if((kind.equals("read")&&val instanceof String&&((String)val).trim().length()>0)||(!kind.equals("read")&&val instanceof JSONArray&&((JSONArray)val).length()>0)){
      logState(kind+" parsed afterWeb="+website);persist();stop();done.accept(val);return;}
     String state=obj instanceof String&&Arrays.asList("verify","redirect","empty","waiting","parse").contains(obj)?(String)obj:"script";
     if(!last.equals(state)){logState(kind+" "+state);last=state;}
     if(state.equals("verify")&&!website){reveal();toast("请手动验证，完成后自动读取。菜单键只检查当前页");}
     if(website){if(++ticks<90)schedule(3000);else if(ticks==90)toast("已暂停检查，按菜单键读取当前页");return;}
     if(++ticks<16)schedule(1200);
    });
   }
   void timeout(){if(serial!=ticket||website)return;h.removeCallbacks(this);reveal();String msg=last.equals("empty")?"网页已加载，未匹配到内容":last.equals("redirect")?"网页已跳转，未到达目标页":last.equals("parse")||last.equals("script")?"网页脚本解析失败":"网页加载超时";
    logState(kind+" timeout");toast(msg+"。请检查原页，菜单键读取，返回取消");schedule(3000);}
  }
  Probe probe=new Probe();retry=()->{logState(kind+" inspect-current");probe.schedule(0);};web.loadUrl(BASE+path);probe.schedule(1000);h.postDelayed(probe::timeout,22000);
 }
 void logState(String state){android.util.Log.i("ShuTongTV",state);}
 void persist(){if(web!=null)new Thread(()->{try{CookieManager.getInstance().flush();logState("cookie flush complete");}catch(RuntimeException ex){logState("cookie flush failed");}},"CookieFlush").start();}
 protected void onPause(){persist();super.onPause();}
 public void onDestroy(){serial++;h.removeCallbacksAndMessages(null);if(web!=null){root.removeView(web);web.destroy();}super.onDestroy();}
 class Reader extends View{
  String body;int size=prefs.getInt("size",29),cols=prefs.getInt("cols",2),p,initial;boolean light=prefs.getBoolean("light",false);TextPaint paint=new TextPaint(1);StaticLayout layout;Pages pages;int w,area;
  Reader(String text,int pos){super(Main.this);body=text;initial=pos;setFocusable(true);setKeepScreenOn(true);setOnClickListener(v->menu());}
  protected void onSizeChanged(int x,int y,int ox,int oy){layoutText(layout==null?initial:position());}
  void layoutText(int pos){paint.setTextSize(px(size));w=(getWidth()-px(112)-(cols-1)*px(48))/cols;area=getHeight()-px(130);if(w<=0||area<=0)return;layout=new StaticLayout(body,paint,w,Layout.Alignment.ALIGN_NORMAL,1.24f,0,false);int[] tops=new int[layout.getLineCount()+1];for(int i=0;i<tops.length;i++)tops[i]=layout.getLineTop(i);pages=new Pages(tops,area);p=pos<0?pages.starts.size()-1:pages.at(layout.getLineForOffset(Math.min(body.length(),pos)));p=p/cols*cols;save();invalidate();}
  int position(){return layout==null?0:layout.getLineStart(pages.starts.get(p));}
  void save(){prefs.edit().putString("cid"+id(),chapters.optJSONArray(chapter).optString(0)).putInt("pos"+id(),position()).putString("note"+id(),chapters.optJSONArray(chapter).optString(1)+"   ·   "+(p/cols+1)+" / "+((pages.starts.size()+cols-1)/cols)).apply();}
  void turn(int dir){if(pages==null)return;int next=pages.turn(p,dir,cols);if(next<0||next>=pages.starts.size()){read(chapter+dir,dir<0?-1:0);return;}p=next;save();invalidate();}
  protected void onDraw(Canvas c){c.drawColor(light?0xffeee5cf:BG);if(layout==null)return;paint.setColor(light?0xff342d24:INK);Paint meta=new Paint(1);meta.setColor(light?0xff625744:MINT);meta.setTextSize(px(18));c.drawText(booksTitle(),px(56),px(39),meta);
   for(int j=0;j<cols&&p+j<pages.starts.size();j++){int line=pages.starts.get(p+j),end=p+j+1<pages.starts.size()?pages.starts.get(p+j+1):layout.getLineCount();c.save();c.translate(px(56)+j*(w+px(48)),px(67));c.clipRect(0,0,w,layout.getLineTop(end)-layout.getLineTop(line));c.translate(0,-layout.getLineTop(line));layout.draw(c);c.restore();}
   c.drawText("← → 翻页      ↑ ↓ 换章      OK 设置",px(56),getHeight()-px(24),meta);meta.setTextAlign(Paint.Align.RIGHT);c.drawText((p/cols+1)+"  /  "+((pages.starts.size()+cols-1)/cols),getWidth()-px(56),getHeight()-px(24),meta);meta.setAlpha(65);if(cols==2)c.drawLine(getWidth()/2,px(65),getWidth()/2,getHeight()-px(65),meta);}
  String booksTitle(){return book.optString(1)+"     /     "+chapters.optJSONArray(chapter).optString(1);}
 }
}
