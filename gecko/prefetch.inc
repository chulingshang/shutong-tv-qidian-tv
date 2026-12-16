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
