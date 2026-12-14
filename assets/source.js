(function(kind,bid){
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
    if(out.length)return [get(document,'#bookName,h1'),get(document,'.book-meta .author'),out];
  }else if(kind==='read'&&location.pathname.indexOf('/chapter/'+bid+'/')===0){
    e=document.querySelector('.print .content,.read-content');if(!e)return null;
    list=all(e,'p');for(i=0;i<list.length;i++){a=list[i];title=text(a.querySelector('.content-text')||a);if(a.offsetHeight>0&&title)out.push('　　'+title);}
    if(out.length)return out.join('\n');
  }
  return out.length?out:null;
})