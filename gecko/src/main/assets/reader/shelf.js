// Only the rendered official shelf. No profile, storage, or credentials cross this bridge.
(async function(){
 if(location.origin!=='https://my.qidian.com'||!/^\/bookcase\/?$/.test(location.pathname))return;
 const send=(state,books=[],rows=0,links=0)=>browser.runtime.sendNativeMessage('shutong',{state,books:JSON.stringify(books),rows,links});
 const wait=ms=>new Promise(r=>setTimeout(r,ms));
 const visible=e=>e&&e.getClientRects().length>0&&getComputedStyle(e).visibility==='visible'&&getComputedStyle(e).opacity!=='0';
 const text=e=>(e?.innerText||e?.title||'').replace(/\s+/g,' ').trim();
 const list=(root,s)=>Array.from(root.querySelectorAll(s));
 function parse(){
   const rows=list(document,'#shelfTable tbody tr,table tbody tr,.shelf-item,.bookcase-item,.book-item,[data-bid],[data-bookid],.shelf-list li,.book-list li,[class*="bookcase"] li,[class*="bookshelf"] li');
   const found=new Map();
   for(const row of rows){
     if(!visible(row)||row.closest('aside,header,footer,nav,[class*="recommend"],[class*="guess"],.rec-list,.book-rec'))continue;
     const strong=row.closest('#shelfTable,.shelf-list,.bookcase-list,.bookshelf-list,[class*="shelf-item"],[class*="bookcase-item"]')||row.querySelector('a[href*="/chapter/"],a[href*="read.qidian.com"],input[type=checkbox],.col5,.progress,.book-progress');
     if(!strong&&!row.matches('tbody tr'))continue;
     let key='',title='';
     for(const a of list(row,'a[href]')){
       if(!['www.qidian.com','book.qidian.com','m.qidian.com'].includes(a.hostname))continue;
       const m=a.pathname.match(/^\/(?:book|info)\/(\d{1,15})\/?$/);if(!m)continue;
       const name=text(a)||a.querySelector('img')?.alt?.trim();
       if(!name||/^(?:详情|作品详情|立即阅读|继续阅读|目录|去阅读|阅读)$/.test(name))continue;
       key=m[1];title=name;break;
     }
     if(!key&&strong){
       const name=row.querySelector('.book-name,.bookName,.book-title,.col2 b a:nth-of-type(2),[data-bookname]');
       const bid=row.querySelector('[data-bid],[data-bookid],input[type=checkbox]');
       key=row.dataset.bid||row.dataset.bookid||bid?.dataset.bid||bid?.dataset.bookid||bid?.value;
       title=text(name)||name?.dataset.bookname;
     }
     if(!key||!/^\d{1,15}$/.test(key)||!title||found.has(key))continue;
     const author=text(row.querySelector('td.col4 a,.author,.book-author,a[href*="/author/"]'));
     found.set(key,[key,title.slice(0,120),author.slice(0,60)]);
   }
   return {items:[...found.values()],rows:rows.length,links:document.querySelectorAll('a[href*="/book/"],a[href*="/info/"]').length};
 }
 function next(){
   return list(document,'.ui-page-next,.pagination .next,.pagination-next,.page-next,.el-pager + .btn-next,.ant-pagination-next,[aria-label="下一页"],a[rel=next],.pagination a,.ui-page a').find(e=>{
     if(!visible(e)||e.closest('[disabled],[aria-disabled=true],.disabled,.is-disabled,.ant-pagination-disabled')||/disabled/.test(e.className))return false;
     if(!e.matches('.ui-page-next,.pagination .next,.pagination-next,.page-next,.btn-next,.ant-pagination-next,[aria-label="下一页"],a[rel=next]')&&!/^(下一页|下页|›|>)$/.test(text(e)))return false;
     const a=e.closest('a')||e.querySelector('a');
     return !a||!a.getAttribute('href')||/^javascript:(?:;|void\(0\);?)$/i.test(a.getAttribute('href'))||(a.origin===location.origin&&/^\/bookcase\/?$/.test(a.pathname));
   });
 }
 let last='',sample='',stats={items:[],rows:0,links:0};
 for(let step=0;step<50;step++){
   if(step)await wait(550);
   const status=document.title+' '+(document.body?.innerText||'').slice(0,420);
   if(/安全验证|访问被拒绝|请求已中断|403 Forbidden|人机验证|拖动下方滑块/.test(status)||list(document,'iframe[src*=captcha]').some(visible))return send('verify');
   if(/登录.*起点|请先登录|登录后查看书架/.test(document.title)||/请先登录|登录后查看书架/.test(status))return send('login');
   stats=parse();const {items,rows,links}=stats;
   if(!items.length){
     if(step>=5&&!last&&/书架(?:上)?(?:还)?(?:没有|暂无|空空|为空)|书架是空的|暂无收藏|暂无书籍|还没有收藏/.test(status))return send('empty',[],rows,links);
     if(step>=14&&!last)break;
     continue;
   }
   const key=items.map(x=>x[0]).join(',');
   if(key===last)continue;
   if(key!==sample){sample=key;continue;}
   const more=next();
   if(!more)return send('done',items,rows,links);
   if(await send('page',items,rows,links)!=='next')return;
   last=key;more.click();
 }
 return send(last?'partial':'unknown',[],stats.rows,stats.links);
})();
