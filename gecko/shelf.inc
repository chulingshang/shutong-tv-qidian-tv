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
    web=new GeckoView(Main.this);root.addView(web,0,new FrameLayout.LayoutParams(-1,-1));web.setFocusable(false);session.open(runtime);web.setSession(session);session.loadUri("https://my.qidian.com/bookcase/");
   }catch(RuntimeException e){finishShelf("failed");}}
  }
  Sync sync=new Sync();h.postDelayed(()->sync.finishShelf("timeout"),45000);
   try{ensureRuntime();runtime.getWebExtensionController().ensureBuiltIn("resource://android/assets/reader/","reader@shutong.local").accept(sync::ready,e->sync.finishShelf("failed"));}catch(RuntimeException|LinkageError e){sync.finishShelf("failed");}
 }
