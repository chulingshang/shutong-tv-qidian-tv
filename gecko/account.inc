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
    web=new GeckoView(Main.this);root.addView(web,0,new FrameLayout.LayoutParams(-1,-1));session.open(runtime);web.setSession(session);
    if(interactive){hideBusy();loading=false;website=authPage=true;panel.setVisibility(View.INVISIBLE);web.requestFocus();}
    session.loadUri(interactive&&!site?"https://passport.qidian.com/login.html?returnUrl=https%3A%2F%2Fwww.qidian.com%2F":BASE+"/");
   }catch(RuntimeException e){finishAuth("unknown");}}
  }
  Auth auth=new Auth();h.postDelayed(()->{if(loading)auth.finishAuth("unknown");},26000);
   try{ensureRuntime();runtime.getWebExtensionController().ensureBuiltIn("resource://android/assets/reader/","reader@shutong.local").accept(auth::ready,e->auth.finishAuth("unknown"));}catch(RuntimeException|LinkageError e){auth.finishAuth("unknown");}
 }
