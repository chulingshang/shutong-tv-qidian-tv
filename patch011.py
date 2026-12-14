from pathlib import Path
m=Path('AndroidManifest.xml');s=m.read_text('utf8').replace('versionCode="1"','versionCode="2"').replace('0.1.0','0.1.1').replace('<category android:name="android.intent.category.LAUNCHER"/>','<category android:name="android.intent.category.DEFAULT"/><category android:name="android.intent.category.LAUNCHER"/>');m.write_text(s,'utf8')
p=Path('src/Main.java');s=p.read_text('utf8').replace('stop();retry.run();','retry.run();');a=s.index('  retry=()->load');b=s.index(' public void onDestroy',a)
s=s[:a]+'''  CookieManager cm=CookieManager.getInstance();cm.setAcceptCookie(true);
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
''' +s[b:]
s=s.replace('class Site extends WebViewClient{','class Site extends WebViewClient{public void onReceivedError(WebView v,int code,String desc,String url){logState("load error="+code);if(loading){stop();toast("网页加载失败，错误码 "+code);}}public void onPageFinished(WebView v,String url){if(loading||website){logState("page finished");persist();}}')
s=s.replace('if(web!=null){web.stopLoading();','if(web!=null){web.stopLoading();').replace('if(reader!=null){details();','if(reader!=null){details();')
p.write_text(s,'utf8')
