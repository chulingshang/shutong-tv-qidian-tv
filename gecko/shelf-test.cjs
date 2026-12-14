const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const src=fs.readFileSync(__dirname+'/src/main/assets/reader/shelf.js','utf8');
const visible={getClientRects:()=>[{}],closest:()=>null,querySelector:()=>null,matches:()=>true};
function row(id,host='www.qidian.com',exclude=false){return {...visible,closest:s=>s.startsWith('aside')?exclude:true,dataset:{},querySelectorAll:()=>[{hostname:host,pathname:'/book/'+id+'/',innerText:'示例'+id}],querySelector:s=>s.startsWith('td.col4')?{innerText:'甲'}:null}}
async function run(pages,title='',origin='https://my.qidian.com',reply='next'){
 const messages=[];let i=0;const next={...visible,click(){i++}};
 const document={title,body:{innerText:''},querySelectorAll(s){return s.startsWith('#shelfTable')?pages[i]:s.startsWith('.ui-page-next')&&i+1<pages.length?[next]:[]}};
 await vm.runInNewContext(src,{location:{origin,pathname:'/bookcase/'},document,getComputedStyle:()=>({visibility:'visible',opacity:'1'}),setTimeout:cb=>cb(),browser:{runtime:{sendNativeMessage(n,obj){assert.equal(n,'shutong');assert.deepEqual(Object.keys(obj),['state','books','rows','links']);messages.push([obj.state,JSON.parse(obj.books)]);return reply}}}});return messages;
}
(async()=>{
 const pages=[[row('1234'),row('1234'),row('9876','example.com'),row('321','www.qidian.com',true)],[row('534','book.qidian.com')]];
 assert.deepEqual(await run(pages),[['page',[['1234','示例1234','甲']]],['done',[['534','示例534','甲']]]]);
 assert.equal((await run(pages,'',undefined,'stop')).length,1);
 for(const [title,state] of [['安全验证','verify'],['请先登录','login'],['书架空空','empty'],['','unknown']])assert.deepEqual(await run([[]],title),[[state,[]]]);
 assert.deepEqual(await run(pages,'','https://my.qidian.com.example.org'),[]);
 assert.deepEqual(await run([[row('1234')],[row('1234')]]),[['page',[['1234','示例1234','甲']]],['partial',[]]]);
 console.log('shelf: deduplication, exclusions, pagination, stop, no-progress, empty vs unknown, verification, login and origin OK');
})().catch(e=>{console.error(e);process.exitCode=1});