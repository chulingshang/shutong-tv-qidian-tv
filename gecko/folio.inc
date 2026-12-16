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
 void home(){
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
 void details(){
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
