 static GeckoRuntime runtime;
 GeckoSession session;
 // A single default Gecko profile retains the site's own login cookies across sessions.
 void ensureRuntime(){if(runtime==null)runtime=GeckoRuntime.create(getApplicationContext());}
 void showBusy(String message){hideBusy();LoadingIndicator indicator=new LoadingIndicator(this,unit);indicator.setTheme(isNightTheme());busy=indicator;root.addView(busy,-1,-1);}
 void closePage(){if(web!=null){root.removeView(web);web.releaseSession();web=null;}if(session!=null&&session.isOpen())session.close();session=null;}
  void stop(){hideBusy();serial++;loading=website=authPage=false;closePage();if(panel!=null){panel.setVisibility(View.VISIBLE);if(!panel.hasFocus())panel.requestFocus();}else if(current!=null){current.setVisibility(View.VISIBLE);current.requestFocus();}}
 void logState(String msg){android.util.Log.i("ShuTongA",msg);}
 void load(String path,String kind,String bid,Done done){
  if(loading||website)return;
   dismissPanel();int ticket=++serial;loading=true;String url=BASE+path;logState(kind+" start");
   showBusy("正在读取起点公开页…　返回可取消");
  class Page implements WebExtension.MessageDelegate, GeckoSession.NavigationDelegate, GeckoSession.ProgressDelegate {
   boolean live(){return serial==ticket&&loading;}
   void fail(String why){if(!live())return;logState(kind+" "+why);stop();toast("独立内核加载失败："+why);}
   void reveal(String why){if(!live())return;logState(kind+" "+why);hideBusy();loading=false;website=true;current.setVisibility(View.INVISIBLE);web.setFocusable(true);web.requestFocus();toast((why.equals("verify")?"站点要求验证":why.equals("blocked")?"站点拒绝访问":why.equals("locked")?"请在官方客户端阅读":"未读取到内容")+"，已停止读取，返回可退出");}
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
  public void onDestroy(){serial++;hideBusy();h.removeCallbacksAndMessages(null);closePage();super.onDestroy();}
