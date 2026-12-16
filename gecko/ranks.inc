 final LinkedHashMap<String,String> rankNames=new LinkedHashMap<>();
 {rankNames.put("yuepiao","月票榜");rankNames.put("hotsales","畅销榜");rankNames.put("recom","推荐榜");}
 int rankSize;
 String ranking="",genre="",genreName="全部";
 final Map<String,LinkedHashMap<String,String>> genreLists=new HashMap<>();
 void updateGenres(String path,String json){
  String key=path.split("/")[2];LinkedHashMap<String,String> options=new LinkedHashMap<>();options.put("","全部");
  try{JSONArray data=new JSONArray(json);for(int i=0;i<data.length();i++){
   JSONArray a=data.getJSONArray(i);String code=a.getString(0),label=a.getString(1);
   if(code.matches("(?:catid|chanid|chnid|chan|chn|cate)[0-9]{1,7}")&&label.matches("[一-龥]{2,8}")&&!options.containsValue(label))options.put(code,label);
  }}catch(JSONException ignored){return;}
  if(path.matches("/rank/[a-z0-9_-]+/page1/")||!genreLists.containsKey(key))genreLists.put(key,options);
  logState("genres "+key+" "+options);
 }
 void updateRanks(String json){
  try{
   JSONArray links=new JSONArray(json);
   for(int i=0;i<links.length();i++){
    JSONArray pair=links.optJSONArray(i);if(pair==null)continue;
    String key=pair.optString(0),name=pair.optString(1);
    if(key.matches("[a-z][a-z0-9_-]{1,30}")&&name.matches("[一-龥a-zA-Z0-9·]{1,14}榜")&&!rankNames.containsKey(key)&&!rankNames.containsValue(name))rankNames.put(key,name);
   }
   logState("rank options="+rankNames.keySet());
  }catch(JSONException ignored){logState("rank options invalid");}
 }
  boolean onRanks(){return panel==null&&!loading&&!website&&!detail&&!toc&&reader==null&&!section.isEmpty()&&listUrl.startsWith("/rank/");}
 void chooseRank(){
  filter(ranking.isEmpty()?"yuepiao":ranking,false);
 }
 void filter(String key,boolean right){
  if(!genreLists.containsKey(key)){load("/rank/"+key+"/page1/","list","",v->filter(key,right));return;}
  FrameLayout f=panel(2,"排行　/　筛选");txt(f,"榜单与分类",88,180,900,112,76,TEXT,true);
  String chosen=key.equals(ranking)?genreName:"全部";
  TextView title=txt(f,rankNames.get(key)+"　/　"+chosen,930,190,902,98,39,RED,true);title.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
  tick(f,"01",88,351,105);txt(f,"榜单",197,334,600,81,39,TEXT,true);rule(f,88,423,840,2,TEXT);
  tick(f,"02",1000,351,105);txt(f,"作品分类",1109,334,650,81,39,TEXT,true);rule(f,1000,423,832,2,TEXT);
  LinkedHashMap<String,String> genres=genreLists.get(key);
  View selectedRank=null,selectedGenre=null;
  for(int side=0;side<2;side++){
   boolean isRank=side==0;int cols=isRank?3:4,w=isRank?274:202,i=0;
   Map<String,String> map=isRank?rankNames:genres;
   int step=map.size()>4*cols?Math.max(55,392/((map.size()+cols-1)/cols)):98;
   for(Map.Entry<String,String> entry:map.entrySet()){
    String code=entry.getKey(),name=entry.getValue();boolean active=isRank?code.equals(key):name.equals(chosen);
    int x=(isRank?88:1000)+i%cols*(w+8),y=445+i/cols*step;i++;
    rule(f,x,y+step-9,w,1,EDGE);
    TextView t=tap(txt(f,name,x,y,w,step-8,30,active&&isRank?PRIMARY_TEXT:active?RED:TEXT,false),()->{if(isRank)filter(code,true);else requestRank(key,code,1);});t.setGravity(Gravity.CENTER);
    if(active&&isRank){selectedRank=t;t.setBackground(highlight(RED,0,0));}
    if(!isRank){if(active){selectedGenre=t;t.setBackground(highlight(SELECTION,RED,2));}t.setOnFocusChangeListener((v,has)->{if(has)title.setText(rankNames.get(key)+"　/　"+name);});}
   }
  }
  rule(f,88,881,1744,1,EDGE);txt(f,genres.size()>1?"选好榜单后，按 OK 选择分类。选择「全部」可查看该榜总榜。":"本榜暂未识别到独立分类，可选择「全部」查看总榜。",88,894,1700,58,24,MUTED,false);
  (right&&selectedGenre!=null?selectedGenre:selectedRank).requestFocus();logState("filter "+key+" genres="+genres.size());
 }
 void loadRank(String key,int page){
  requestRank(key,onRanks()&&key.equals(ranking)?genre:"",page);
 }
 void requestRank(String key,String code,int page){
  if(!rankNames.containsKey(key))return;
  if(!code.isEmpty()&&(!genreLists.containsKey(key)||!genreLists.get(key).containsKey(code)))return;
  String label=code.isEmpty()?"全部":genreLists.get(key).get(code);
  if(page<1){toast("已经是第一页");return;}
  if(page>1&&(!key.equals(ranking)||Math.abs(page-rankPage)>1))return;
  if(page>rankPage&&books!=null&&books.length()<rankSize){toast("已经是最后一页");return;}
  String path="/rank/"+key+"/"+(code.isEmpty()?"":code+"/")+"page"+page+"/";
  logState("rank request="+path);
  load(path,"list","",value->{
   JSONArray next=(JSONArray)value;
   if(page!=rankPage&&onRanks()&&key.equals(ranking)&&code.equals(genre)&&next.optJSONArray(0).optString(0).equals(books.optJSONArray(0).optString(0))){toast("没有更多作品");return;}
   if(page==1)rankSize=next.length();
   if(page==1&&key.equals("yuepiao")&&code.isEmpty())prefs.edit().putString("monthly",next.toString()).apply();
   resetView();genre=code;genreName=label;
   rankPage=page;ranking=key;books=next;section=rankNames.get(key);listUrl=path;selected=0;
   logState("rank ready="+key+" page="+page+" count="+books.length()+" first="+books.optJSONArray(0).optString(0));results();
  });
 }
 void results(){
  boolean rank=listUrl.startsWith("/rank/");int n=books.length();
  String[] actions={"上一页","下一页","榜单与分类","刷新本页"};
  grid(section,rank?"方向键　选择　　 OK　打开　　 菜单　切榜　　 翻页键　换页":"方向键　选择　　 OK　打开　　 返回　上一级",n+(rank?4:0),2,selected,i->{
   if(i>=n)return new String[]{actions[i-n]};
   JSONArray b=books.optJSONArray(i);return new String[]{b.optString(1),section.equals(LOCAL)?note(b):b.optString(2)};
  },i->{
   if(i<n){selected=i;open(books.optJSONArray(i));return;}
   switch(i-n){case 0:loadRank(ranking,rankPage-1);break;case 1:loadRank(ranking,rankPage+1);break;case 2:chooseRank();break;case 3:loadRank(ranking,rankPage);}
  });
 }
