const extract=(function(kind,bid){
  function all(root,s){return root.querySelectorAll(s)}
  function text(e){return e?(e.innerText||e.textContent||'').replace(/^\s+|\s+$/g,''):''}
  function get(root,s){return text(root.querySelector(s))}
  var out=[],seen={},i,e,a,id,title,list,b;
  if(location.protocol!=='https:'||location.host!=='www.qidian.com')return null;
  if(kind==='list'){
    list=all(document,'#book-img-text li,.res-book-item');
    for(i=0;i<list.length;i++){
      e=list[i];a=e.querySelector('.book-info-title a,h2 a');if(!a)continue;
      id=a.getAttribute('data-bid');title=text(a);if(!/^\d+$/.test(id)||!title||seen[id])continue;
      seen[id]=true;out.push([id,title,get(e,'.author .name,.author a'),get(e,'.intro').slice(0,140)]);
    }
  }else if(kind==='toc'&&location.pathname.indexOf('/book/'+bid+'/')===0){
    list=all(document,'.chapter-item');
    for(i=0;i<list.length;i++){
      e=list[i];a=e.querySelector('a.chapter-name');if(!a)continue;
      b=a.pathname.match(/^\/chapter\/(\d+)\/(\d+)\/?$/);if(!b||b[1]!==bid||seen[b[2]])continue;
      seen[b[2]]=true;out.push([b[2],text(a),!!e.querySelector('.chapter-locked')]);
    }
    if(out.length)return [get(document,'#bookName,h1'),get(document,'.book-meta .author,.book-info .author'),out,(document.querySelector('meta[property="og:description"]')?.content||'').trim().slice(0,800)];
  }else if(kind==='read'&&location.pathname.indexOf('/chapter/'+bid+'/')===0){
    e=document.querySelector('.print .content,.read-content');if(!e)return null;
    list=all(e,'p');for(i=0;i<list.length;i++){a=list[i];title=text(a.querySelector('.content-text')||a);if(a.offsetHeight>0&&title)out.push('　　'+title);}
    if(out.length)return out.join('\n');
  }
  return out.length?out:null;
});
(async function(){
 const path=location.pathname, id=(path.match(/^\/(?:chapter|book)\/(\d+)\//)||[])[1]||'';
 const kind=path.startsWith('/chapter/')?'read':path.startsWith('/book/')?'toc':'list';
 // Only the official home page can report a session. Never send its HTML or user fields.
 if(path==='/'){
   const visible=s=>Array.from(document.querySelectorAll(s)).some(e=>{
     const style=getComputedStyle(e);
     return style.visibility==='visible'&&style.opacity!=='0'&&Array.from(e.getClientRects()).some(r=>r.width>1&&r.height>1&&r.right>0&&r.bottom>0&&r.left<innerWidth&&r.top<innerHeight);
   });
    let account='unknown', signedOutSamples=0, signedIn=false;
    for(const wait of [0,900,1800,2600,4000]){
     if(wait)await new Promise(r=>setTimeout(r,wait));
     if(visible('iframe[src*=captcha]')||/安全验证|访问被拒绝|请求已中断|403 Forbidden/.test(document.title)){account='verify';break;}
     const inside=visible('#user-name,#userName,.sign-in .user-name,.sign-in a[href*="my.qidian.com"],.user-info a[href*="my.qidian.com"],#login-out,#logout,.login-in .nickname,a[href*="/logout"]');
      const outside=visible('#login-btn,.sign-out a.login,.sign-out #login-btn,a[href*="passport.qidian.com/login"]');
      // A login link can render before the asynchronous user menu. Give it time
      // to settle, and never retract positive evidence within this same probe.
      if(inside&&!outside)signedIn=true;
      signedOutSamples=outside&&!inside?signedOutSamples+1:0;
      account=signedIn?'yes':signedOutSamples>=3?'no':'unknown';
      if(account==='yes'&&wait)break;
   }
   return browser.runtime.sendNativeMessage('shutong',{account});
 }
 function genres(){
   const items=new Map(),base=path.split('/')[2];
   for(const a of document.querySelectorAll('a[href*="/rank/"]')){
     if(a.hostname!=='www.qidian.com'||a.search||a.hash||!a.pathname.startsWith('/rank/'+base+'/'))continue;
     const label=(a.innerText||a.title||'').replace(/\s+/g,'');
     const m=a.pathname.match(/^\/rank\/[a-z0-9_-]+\/((?:catid|chanid|chnid|chan|chn|cate)\d{1,7})(?:\/page1)?\/?$/);
     if(m&&/^[\u4e00-\u9fff]{2,8}$/.test(label)&&!/(全部|总榜|排行|作品榜)/.test(label))items.set(m[1],label);
   }
   return [...items];
 }
  function ranks(){
    const items=new Map();
    for(const a of document.querySelectorAll('a[href*="/rank/"]')){
      if(a.hostname!=='www.qidian.com'||a.search||a.hash)continue;
      const match=a.pathname.match(/^\/rank\/([a-z][a-z0-9_-]{1,30})(?:\/page1)?\/?$/);
      if(!match)continue;
      const label=[a.innerText,a.title].map(s=>(s||'').replace(/\s+/g,'')).find(s=>/^[\u4e00-\u9fffA-Za-z0-9·]{1,14}榜$/.test(s));
      if(label&&!/(作家|作者|粉丝|盟主|打赏用户|读者|红包|总排行榜|排行榜单)/.test(label))items.set(match[1],label);
    }
    return [...items];
  }
  const send=(state,data=null)=>{
    const msg={state,path,payload:JSON.stringify(data)};
    if(state==='parsed'&&path.startsWith('/rank/')){msg.ranks=JSON.stringify(ranks());msg.genres=JSON.stringify(genres());}
    return browser.runtime.sendNativeMessage('shutong',msg);
  };
 for(const wait of [0,1200,2800]){
  if(wait) await new Promise(r=>setTimeout(r,wait));
  const text=document.title+' '+(document.body?.innerText||'').slice(0,500);
  if(/请求已中断|访问被拒绝|403 Forbidden|Access Denied/i.test(text))return send('blocked');
  if(/安全验证|拖动下方滑块|完成拼图|人机验证/.test(text)||document.querySelector('iframe[src*=captcha]'))return send('verify');
  if(kind==='read'&&/订阅本章|订阅后阅读|登录后阅读/.test(text))return send('locked');
  const data=extract(kind,id); if(data)return send('parsed',data);
 }
 return send('empty');
})();
