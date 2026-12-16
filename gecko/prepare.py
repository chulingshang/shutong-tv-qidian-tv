from pathlib import Path
import shutil
base=Path(__file__).resolve().parent
src=base.parent/'src';dest=base/'src/main/java/cn/shutong/tvreader';dest.mkdir(parents=True,exist_ok=True)
s=(src/'Main.java').read_text('utf8').replace('import android.webkit.*;', 'import org.mozilla.geckoview.*;').replace('WebView web; String script;', 'GeckoView web;').replace('Runnable retry;', '')
def splice(a,b,t=''):
 global s
 i=s.index(a);j=s.index(b,i);s=s[:i]+t+s[j:]
splice('  try{BufferedReader','  home();');splice(' void stop()', ' void toast');splice('if(website&&(k==82','return super.dispatchKeyEvent');splice('if(website&&(k==KEYCODE_MENU','if(loading&&k!=KEYCODE_BACK');splice(' void load(', ' class Reader extends', (base/'loader.inc').read_text('utf8')+'\n'+(base/'prefetch.inc').read_text('utf8'))
s=s.replace('void show(View v){','void show(View v){logState("show "+v.getClass().getSimpleName());').replace('void save(){prefs','void save(){logState("chapter="+chapter+" page="+p);prefs').replace('"阅览室"','"阅览室 · A"')
shared=(base/'design.inc').read_text('utf8')
ui=(base/'folio.inc').read_text('utf8')+'\n'+(base/'theme.inc').read_text('utf8')+'\n'+(base/'shelf.inc').read_text('utf8')
splice(' void grid(', ' void fetchList(',ui+'\n'+shared[shared.index(' final android.util.LruCache'):shared.index(' View jacket(')]+shared[shared.index(' void fetchCover('):shared.index(' String intro(')]+(base/'desk.inc').read_text('utf8')+(base/'account.inc').read_text('utf8')+'\n')
s=s.replace('void show(View v){','void show(View v){dismissPanel();').replace('public void onBackPressed(){','public void onBackPressed(){if(authPage){stop();checkAccount();return;}if(panel!=null&&!loading&&!website){dismissPanel();return;}')
s=s.replace(' void open(JSONArray b){book=b;', ''' void open(JSONArray b){open(b,false);}
 void opened(boolean resume){details();if(resume)read(saved(),prefs.getInt("pos"+id(),0));}
  void open(JSONArray b,boolean resume){book=b;''').replace('put(false));details();return;', 'put(false));opened(resume);return;').replace('put(x.optString(1)).put(b.optString(3));chapters=x.optJSONArray(2);details();','put(x.optString(1).isEmpty()?b.optString(2):x.optString(1)).put(b.optString(3).trim().isEmpty()?x.optString(3):b.optString(3));chapters=x.optJSONArray(2);opened(resume);')
splice(' boolean detail,toc;',' void contents(', ' boolean detail,toc;\n')
splice('if(id().equals("demo")){StringBuilder', 'load("/chapter/', 'if(id().equals("demo")){display(i,offset,sample(i));return;}\n  ')
s=s[:s.index(' class Reader extends')]+(base/'reading.inc').read_text('utf8')+'\n}\n'
s=s.replace('if(i==5){detail=toc=false;home();','if(i==5){showShelf();').replace('busy=label("正在读取起点公开页…  返回可取消",24,MINT)','busy=label("正在读取起点公开页…  返回可取消",20,RED)').replace('busy.setBackgroundColor(BG)','busy.setBackgroundColor(PAPER)')
s=s.replace('root.setBackgroundColor(BG)','root.setBackgroundColor(PAPER)').replace('books=(JSONArray)val;section=name;', 'resetView();books=(JSONArray)val;section=name;')
s=s.replace('onDestroy(){serial++;','onDestroy(){pool.shutdownNow();serial++;')
splice(' void menu(){',' public void onBackPressed(){',(base/'narration.inc').read_text('utf8')+'\n'+(base/'reader-controls.inc').read_text('utf8')+'\n')
s=s.replace('void show(View v){','void show(View v){if(current instanceof Reader&&v!=current)stopNarration();')
s=s.replace('void read(int i,int offset){','void read(int i,int offset){stopNarration();')
s=s.replace('public void onDestroy(){','public void onDestroy(){if(narration!=null)narration.close();speechKey="";')
splice(' void results()', ' void open(JSONArray b)', (base/'ranks.inc').read_text('utf8')+'\n')
s=s.replace('int k=e.getKeyCode();if(reader!=null', '''int k=e.getKeyCode();
   int readerAction=ReaderKeys.action(k,reader!=null&&current==reader&&!toc&&!website&&!loading,panel!=null||readerSettings!=null,narration!=null&&narration.active());
   if(readerAction!=ReaderKeys.NONE){if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){if(readerAction==ReaderKeys.MENU)menu();else pauseToggleNarration();}return true;}
  if(panel!=null&&!loading&&!website&&k==KEYCODE_MENU){if(e.getAction()==0&&e.getRepeatCount()==0)dismissPanel();return true;}
  if(k==KEYCODE_MENU&&!loading&&!website&&!toc&&reader==null&&!onRanks()){
   if(e.getAction()==0&&e.getRepeatCount()==0)extras();return true;
  }
  if(onRanks()&&(k==KEYCODE_MENU||k==KEYCODE_PAGE_UP||k==KEYCODE_PAGE_DOWN)){
   if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){if(k==KEYCODE_MENU)chooseRank();else loadRank(ranking,rankPage+(k==KEYCODE_PAGE_UP?-1:1));}return true;
  }
   if(reader!=null''')
s=s.replace('if(reader!=null&&!toc&&!website&&!loading&&(k==23||k==66||k==82)){if(e.getAction()==0&&e.getRepeatCount()==0)menu();return true;}','')
s=s.replace('case KEYCODE_DPAD_CENTER:case KEYCODE_ENTER:case KEYCODE_MENU:menu();break;', 'case KEYCODE_MENU:menu();break;case KEYCODE_DPAD_CENTER:case KEYCODE_ENTER:if(narration!=null&&narration.active()&&!loading)pauseToggleNarration();else menu();break;')
# Restore only local UI hints; retain Gecko's existing default profile and all saved data.
s=s.replace('public void onCreate(Bundle s){super.onCreate(s);', 'public void onCreate(Bundle s){SharedPreferences startup=getSharedPreferences("studio",0);setTheme(ThemePalette.resolve(startup.getString("theme_mode",""),startup.getBoolean("light",true))?android.R.style.Theme_Material:android.R.style.Theme_Material_Light);super.onCreate(s);')
s=s.replace('prefs=getSharedPreferences("studio",0);', 'prefs=getSharedPreferences("studio",0);restoreAccountState();initTheme();')
s=s.replace('v.requestFocus();bar();}', 'v.requestFocus();bar();readerClockChangedView();}')
s=s.replace('protected void onPause(){', 'protected void onPause(){readerClockPause();prefetchPause();')
s=s.replace('public void onDestroy(){', 'public void onDestroy(){prefetchDestroy();readerClockDestroy();')
s=s.replace(' public void onWindowFocusChanged', ' protected void onResume(){super.onResume();readerClockResume();prefetchResume();}\n public void onWindowFocusChanged')
# All official-site sessions share the current palette, including login and shelf flows.
s=s.replace('web=new GeckoView(Main.this);root.addView', 'web=new GeckoView(Main.this);web.setBackgroundColor(PAPER);root.addView')
s=s.replace('session.open(runtime);web.setSession', 'session.open(runtime);applyWebTheme(session);web.setSession')
s=s.replace('current.setVisibility(View.INVISIBLE);web.setFocusable', 'current.setVisibility(View.INVISIBLE);readerClockChangedView();web.setFocusable')
s=s.replace('current.setVisibility(View.VISIBLE);current.requestFocus();}}', 'current.setVisibility(View.VISIBLE);current.requestFocus();}readerClockChangedView();}')
s=s.replace('TextView busy;','View busy;')
s=s.replace('void home(){','void home(){leaveReaderCache();').replace('void details(){','void details(){leaveReaderCache();')
s=s.replace('void display(int i,int pos,String body){toc=false;chapter=i;store(true);reader=new Reader(body,pos);show(reader);}', 'void display(int i,int pos,String body){prefetchCancel("display");toc=false;chapter=i;store(true);reader=new Reader(body,pos);show(reader);chapterCacheEnter(i,body);}')
s=s.replace('load("/chapter/"+id()+"/"+c.optString(0)+"/","read",id(),v->display(i,offset,(String)v));}', 'String cached=chapterCache.get(i);if(cached!=null){logState("chapter cache hit book="+id()+" index="+i+" page="+offset+" hits="+chapterCache.hits());display(i,offset,cached);return;}prefetchCancel("foreground");logState("chapter cache miss book="+id()+" index="+i+" hits="+chapterCache.hits()+" misses="+chapterCache.misses());load("/chapter/"+id()+"/"+c.optString(0)+"/","read",id(),v->display(i,offset,(String)v));}')
s=s.replace('if(loading||website){stop();return;}','if(loading||website){stop();if(reader!=null)scheduleChapterPrefetch();return;}')
assert 'if(onRanks()' in s and 'void loadRank(' in s and 'void details()' in s and 'void login()' in s and 'void open(JSONArray b,boolean resume)' in s and 'void read(int i,int offset)' in s
assert s.count('void onResume()')==1 and s.count('readerClockChangedView();')>=1
assert s.count('void onDestroy()')==1 and s.count('prefetchDestroy();')==1 and s.count('prefetchPause();')==1 and s.count('prefetchResume();')==1
assert s.count('chapterCacheEnter(i,body);')==1 and s.count('chapterCache.get(i)')==1
assert 'View busy;' in s and 'void showBusy(String message){hideBusy();LoadingIndicator indicator' in s
assert s.index('setTheme(ThemePalette.resolve')<s.index('super.onCreate(s)')
assert s.index('restoreAccountState();initTheme();')<s.index('root=new FrameLayout(this)')
(dest/'Main.java').write_text(s,'utf8');shutil.copyfile(src/'Pages.java',dest/'Pages.java')
shutil.copyfile(base/'ThemePalette.java',dest/'ThemePalette.java')
shutil.copyfile(base/'ChapterWindow.java',dest/'ChapterWindow.java')
(base/'src/main/assets/reader/extract.js').write_text('const extract='+ (base.parent/'assets/source.js').read_text('utf8').replace("get(document,'.book-meta .author'),out]", """get(document,'.book-meta .author,.book-info .author'),out,(document.querySelector('meta[property="og:description"]')?.content||'').trim().slice(0,800)]""")+(base/'bridge.js').read_text('utf8'),'utf8')
