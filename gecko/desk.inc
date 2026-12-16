 FrameLayout panel; View previous; EditText field;
 void dismissPanel(){
  if(panel==null)return;
  if(field!=null){((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(field.getWindowToken(),0);field=null;}
  root.removeView(panel);panel=null;current.setVisibility(View.VISIBLE);if(previous!=null)previous.requestFocus();previous=null;
 }
 FrameLayout panel(int tab,String code){
  dismissPanel();previous=current.findFocus();current.setVisibility(View.INVISIBLE);
  panel=sheet(tab,code,"方向键　选择　　 OK　确认　　 返回　关闭");root.addView(panel,-1,-1);bar();return panel;
 }
 void extras(){desk(0,false);}
 void desk(int item,boolean enter){
  String[] actions={"搜索作品","起点账号","榜单与分类","我的书架","离线试读","界面主题","返回"};
  FrameLayout f=panel(-1,"菜单　/　"+actions[item]);
  txt(f,"快捷菜单",88,200,500,110,76,TEXT,true);rule(f,639,210,1,700,EDGE);
  FrameLayout[] rows=new FrameLayout[actions.length];
  for(int i=0;i<rows.length;i++){
   int j=i;FrameLayout row=rows[i]=at(f,new FrameLayout(this),88,337+80*i,479,80);
   rule(row,0,79,479,1,EDGE);if(j==item){rule(row,0,0,479,80,SELECTION);rule(row,0,0,6,80,RED);}
   txt(row,two(i+1),24,0,64,80,24,MUTED,false).setTypeface(Typeface.MONOSPACE);txt(row,actions[i],90,0,360,80,30,j==item?RED:TEXT,false);
   tap(row,()->{if(j==0)desk(0,true);else if(j==1)checkAccount();else if(j==2)chooseRank();else if(j==3)showShelf();else if(j==4){dismissPanel();open(demo());}else if(j==5)desk(5,true);else dismissPanel();});row.setForeground(highlight(0,0,0));row.setContentDescription(actions[i]);
   row.setOnFocusChangeListener((v,focus)->{if(focus&&j!=item&&panel==f)h.post(()->{if(panel==f&&v.hasFocus())desk(j,false);});});
  }
  art(f,1212,600,620,310);View first;
  if(item==0){
   tick(f,"起点中文网　 /　 作品检索",732,245,800);txt(f,actions[0],732,300,1000,108,76,TEXT,true);
   txt(f,"输入书名、作者名或数字书号。",732,425,1000,58,30,MUTED,false);
   EditText q=field=at(f,new EditText(this),732,520,800,96);first=q;q.setSingleLine();q.setHint("书名、作者或书号");q.setText(query);q.setSelection(query.length());q.setTextSize(0,dp(39));q.setTextColor(TEXT);q.setHintTextColor(MUTED);q.setPadding(dp(20),0,dp(20),0);q.setBackground(highlight(0,0,0));rule(f,732,614,800,2,TEXT);
   Runnable run=()->{String s=q.getText().toString().trim();if(s.isEmpty()){toast("请输入书名、作者或书号");q.requestFocus();return;}query=s;dismissPanel();if(query.matches("[0-9]{4,15}"))open(new JSONArray().put(query).put(query));else fetchList("搜索 · "+query,"/so/"+Uri.encode(query)+".html");};
   q.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);q.setOnEditorActionListener((v,a,e)->{if(e==null||e.getAction()==KeyEvent.ACTION_DOWN)run.run();return true;});button(f,"搜索",1562,530,true,run);
   if(enter)q.post(()->{if(panel==f)((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(q,0);});
  }else if(item==1){
   tick(f,"起点中文网　 /　 账号状态",732,245,850);
   boolean yes=accountState.equals("yes");String status=yes?"已登录":accountState.equals("no")?"未登录":accountState.equals("unknown")?"暂时无法确认":accountState.equals("verify")?"需要官网验证":"检查登录状态";
   txt(f,status,732,300,1080,110,76,TEXT,true);
   boolean verify=accountState.equals("verify");
   txt(f,yes?"起点官网已确认本机登录。":verify?"如已扫码，请选择「官网验证」完成检查。":"请用起点读书 App 扫码，随后在手机上确认。",732,425,1090,50,30,MUTED,false);
   txt(f,yes?"可重新检查状态，或进入官网管理账号。":"若未自动返回，请按返回键检查登录状态。",732,476,1090,50,30,MUTED,false);
   first=button(f,yes?"起点官网":"扫码登录",732,571,true,this::login);button(f,"重新检查",980,571,false,this::checkAccount);
   if(verify)button(f,"官网验证",1228,571,false,this::verifyHome);
   if(yes)button(f,"起点书架",1228,571,false,this::showShelf);
   txt(f,"起点书架只读，阅读进度保存在本机。",732,681,478,58,24,MUTED,false);
  }else if(item==5){
   tick(f,"书童　 /　 全局主题",732,245,800);txt(f,isNightTheme()?"黑夜模式":"日间模式",732,300,1000,108,76,TEXT,true);
   txt(f,"书城、书架、阅读与起点网页跟随同一主题。",732,425,1090,58,30,MUTED,false);
   txt(f,"选择会保存在本机，下次打开自动恢复。",732,483,1090,50,24,MUTED,false);
   first=button(f,isNightTheme()?"切换日间":"切换黑夜",732,571,true,()->{toggleTheme();desk(5,true);});
  }else{
   tick(f,"书童　 /　 快捷菜单",732,245,800);txt(f,actions[item],732,300,1000,108,76,TEXT,true);
   txt(f,new String[]{"","","按题材查看月票榜、畅销榜等作品榜单。","查看起点账号书架，或切换到本机书架。","阅读书童原创样章《山海邮局》。","","关闭菜单，返回刚才的页面。"}[item],732,425,1090,58,30,MUTED,false);
   first=button(f,item==6?"返回":"打开",732,540,true,()->rows[item].performClick());
  }
  View target=first;rows[item].setOnKeyListener((v,k,e)->{if(k!=KEYCODE_DPAD_RIGHT)return false;if(e.getAction()==0)target.requestFocus();return true;});
  if(enter)first.requestFocus();else rows[item].requestFocus();logState("desk item="+item);
 }
