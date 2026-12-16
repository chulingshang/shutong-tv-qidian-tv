const vm=require('node:vm'),fs=require('node:fs'),assert=require('node:assert/strict');
const src=fs.readFileSync(__dirname+'/src/main/assets/reader/extract.js','utf8');
const bridge=fs.readFileSync(__dirname+'/bridge.js','utf8');
async function accountProbe(samples){
 let index=0,message;const rect={width:100,height:50,left:5,top:5,right:105,bottom:55};
 await vm.runInNewContext(bridge,{innerWidth:1920,innerHeight:1080,location:{pathname:'/'},
  document:{get title(){return samples[Math.min(index,samples.length-1)].title||''},querySelectorAll(s){
   const sample=samples[Math.min(index,samples.length-1)],present=s.startsWith('iframe')?sample.challenge:s.includes('#user-name')?sample.inside:sample.outside;
   return present?[{getClientRects:()=>[rect]}]:[];
  }},getComputedStyle:()=>({visibility:'visible',opacity:'1'}),setTimeout:cb=>{index++;cb()},browser:{runtime:{sendNativeMessage:(n,m)=>{assert.equal(n,'shutong');message=m}}}});
 assert.deepStrictEqual(Object.keys(message),['account']);return message.account;
}
async function rankNavigation(){
 const path='/rank/yuepiao/page1/';
 const anchor=(pathname,innerText,extra={})=>({hostname:'www.qidian.com',pathname,innerText,...extra});
 const links=[anchor('/rank/newbook/',' 新书榜 '),anchor('/rank/newbook/page1/','新书榜'),
  anchor('/rank/fin/','',{title:'完本榜'}),anchor('/rank/vip/page2/','翻页榜'),
  anchor('/rank/fans/','粉丝榜'),anchor('/rank/other/','其他榜',{hostname:'other.example'}),
  anchor('/rank/test/','筛选榜',{search:'?x=1'}),anchor('/rank/a/b/','分组榜'),
  anchor('/rank/yuepiao/catid21/','玄幻'),anchor('/rank/yuepiao/catid1/page1/','奇幻'),
  anchor('/rank/yuepiao/catid1/202601/','历史'),anchor('/rank/another/catid2/','都市'),
  anchor('/rank/yuepiao/catid3/','武侠',{hostname:'invalid.example'}),anchor('/rank/yuepiao/catid4/page2/','轻小说')];
 const row={querySelector:s=>s.startsWith('.book-info-title')?{innerText:'山海邮局',getAttribute:()=> '1234'}:null};
 let msg;
 await vm.runInNewContext(src,{location:{protocol:'https:',host:'www.qidian.com',pathname:path},
  document:{title:'',body:{innerText:''},querySelector:()=>null,querySelectorAll:s=>s.startsWith('a[href')?links:[row]},
  browser:{runtime:{sendNativeMessage:(n,m)=>{msg=m}}},setTimeout});
  assert.equal(msg.path,path);assert.deepStrictEqual(JSON.parse(msg.ranks),[['newbook','新书榜'],['fin','完本榜']]);
  assert.deepStrictEqual(JSON.parse(msg.genres),[['catid21','玄幻'],['catid1','奇幻']]);
 assert.deepStrictEqual(JSON.parse(msg.payload),[['1234','山海邮局','','']]);console.log('rank links, filters and payload OK');
}
async function test(path,body,root,expected){let messages=[];await vm.runInNewContext(src,{location:{protocol:'https:',host:'www.qidian.com',pathname:path},document:{title:'',body:{innerText:body},querySelector:s=>s.startsWith('iframe')?null:root,querySelectorAll:()=>[root]},browser:{runtime:{sendNativeMessage:(name,obj)=>{assert.equal(name,'shutong');messages.push(obj)}}},setTimeout});assert.equal(messages.length,1);let {state,payload}=messages[0];assert.equal(typeof payload,'string');assert.deepStrictEqual([state,JSON.parse(payload)],expected);console.log(path,state)}
(async()=>{
await rankNavigation();
 for(const [inside,outside,title,expected,challenge] of [[1,0,'','yes'],[0,1,'','no'],[1,1,'','unknown'],[0,0,'','unknown'],[1,0,'安全验证','verify'],[1,0,'','yes','hidden'],[1,0,'','verify','shown'],[0,1,'','no','offscreen']]){
  const rect={width:100,height:50,left:5,top:5,right:105,bottom:55};
  function nodes(s){const iframe=s.startsWith('iframe');const show=iframe?challenge:s.includes('#user-name')?inside:outside;
   return show?[{hidden:iframe&&challenge==='hidden',getClientRects:()=>[iframe&&challenge==='offscreen'?{...rect,top:-80,bottom:-30}:rect]}]:[];}
   let message;await vm.runInNewContext(bridge,{innerWidth:1920,innerHeight:1080,location:{pathname:'/'},document:{title,querySelectorAll:nodes},getComputedStyle:e=>({visibility:e.hidden?'hidden':'visible'}),setTimeout:r=>r(),browser:{runtime:{sendNativeMessage:(n,m)=>message=m}}});
 assert.deepStrictEqual(Object.keys(message),['account']);assert.equal(message.account,expected);
}
 console.log('account states and message minimization OK');
 assert.equal(await accountProbe([{outside:1},{outside:1},{outside:1},{outside:1},{inside:1}]),'yes');
 assert.equal(await accountProbe([{inside:1},{outside:1}]),'yes');
 assert.equal(await accountProbe([{},{},{},{},{outside:1}]),'unknown');
 assert.equal(await accountProbe([{outside:1},{outside:1},{},{outside:1},{outside:1}]),'unknown');
 assert.equal(await accountProbe([{outside:1}]),'no');
 assert.equal(await accountProbe([{inside:1},{title:'安全验证'}]),'verify');
 console.log('delayed user menu, retained positive evidence and consecutive logout evidence OK');
await test('/rank/','安全验证',null,['verify',null]);await test('/rank/','您的请求已中断',null,['blocked',null]);
const link={innerText:'山海邮局',getAttribute:()=> '1234',pathname:'/chapter/1234/2/'};
await test('/rank/','',{querySelector:s=>s.startsWith('.book-info-title')?link:null},['parsed',[['1234','山海邮局','','']]]);
await test('/book/1234/','',{innerText:'标题',content:'当前作品简介',querySelector:s=>s==='a.chapter-name'?link:null},['parsed',['标题','标题',[['2','山海邮局',false]],'当前作品简介']]);
await test('/chapter/1234/2/','',{querySelectorAll:()=>[{offsetHeight:12,querySelector:()=>link}]},['parsed','　　山海邮局']);
})().catch(e=>{console.error(e);process.exitCode=1});
