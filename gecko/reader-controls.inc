 AlertDialog readerSettings;
 TextView readerPlay,readerPlayback,readerFont,readerColumns,readerPaper;
 void toggleNarration(){
  if(reader==null||current!=reader||loading||website||toc)return;
  SpeechReader s=speaker();
  if(speechPreview){stopNarration();beginNarration(false);}
  else if(!s.active())beginNarration(false);
  else if(s.paused())s.resume();else s.pause();
  logState("reader speech shortcut active="+s.active()+" paused="+s.paused()+" "+s.diagnostics());
 }
  // OK on the reader body only pauses / resumes an already running narration; it never starts one.
 void pauseToggleNarration(){
  if(reader==null||current!=reader||loading||website||toc)return;
  if(narration==null||!narration.active())return;
  if(narration.paused())narration.resume();else narration.pause();
  logState("reader ok shortcut active="+narration.active()+" paused="+narration.paused()+" "+narration.diagnostics());
 }
 String readerVoiceName(){MiMoVoices.Profile p=MiMoVoices.find(prefs.getString("speech_profile",""));return p!=null?p.name:prefs.getString("speech_voice",MiMoSpeech.VOICE);}
 void refreshReaderControls(){
  if(readerSettings==null||readerPlay==null)return;
  boolean active=narration!=null&&narration.active(),paused=active&&narration.paused();
  readerPlay.setText(speechPreview?"开始正文朗读":active?(paused?"继续朗读":"暂停朗读"):"开始朗读");
  readerPlayback.setText((speechPreview?"试音中，点击开始正文朗读":active?narration.status():"从当前页开始听书")+"　 ·　 "+readerVoiceName());
  if(reader!=null){readerFont.setText(reader.size==23?"默认":"字号 "+reader.size);readerColumns.setText(reader.cols==1?"单栏":"双栏");readerPaper.setText(isNightTheme()?"黑夜（全局）":"日间（全局）");}
 }
 TextView readerButton(FrameLayout f,String text,int x,int y,int width,boolean primary,Runnable run){
  TextView b=tap(txt(f,text,x,y,width,76,28,primary?PRIMARY_TEXT:TEXT,false),run);b.setGravity(Gravity.CENTER);b.setTypeface(Typeface.DEFAULT_BOLD);b.setBackground(highlight(primary?RED:0,TEXT,primary?0:1));b.setId(View.generateViewId());return b;
 }
 void readerDialog(AlertDialog d,FrameLayout f,int width,int height,View focus){
  readerSettings=d;
  d.setOnDismissListener(v->{if(readerSettings==d){readerSettings=null;readerPlay=readerPlayback=readerFont=readerColumns=readerPaper=null;}if(current==reader&&panel==null)reader.requestFocus();});
  // Inside the panel the menu key only closes it; OK stays with the focused button and never touches narration.
   d.setOnKeyListener((v,k,e)->{if(!ReaderKeys.menu(k))return false;if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)d.dismiss();return true;});
  d.show();Window w=d.getWindow();w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setLayout(dp(width),dp(height));w.setDimAmount(.55f);w.getDecorView().setSystemUiVisibility(5894);focus.requestFocus();
 }
 void saveReaderAppearance(){prefs.edit().putInt("cols",reader.cols).putInt("size",reader.size).apply();refreshReaderControls();}
 void readerSize(int delta){int pos=reader.position();reader.size=Math.max(20,Math.min(52,reader.size+delta));reader.layoutText(pos);saveReaderAppearance();}
 void menu(){
  if(reader==null||current!=reader||loading||toc||website)return;
  if(readerSettings!=null&&readerSettings.isShowing())return;
  FrameLayout f=new FrameLayout(this);f.setBackground(ink(PAPER,EDGE,1));
  txt(f,"阅读设置",52,28,850,74,46,TEXT,true);txt(f,reader.title,52,108,1090,46,24,MUTED,false);
  AlertDialog d=dialogBuilder().setView(f).create();
  TextView close=readerButton(f,"返回阅读",1160,44,224,false,d::dismiss);
  rule(f,52,182,1336,1,EDGE);
  txt(f,"听书",52,208,170,46,30,TEXT,true);
  readerPlayback=txt(f,"",52,270,850,52,26,MUTED,false);
  readerPlay=readerButton(f,"开始朗读",960,218,200,true,()->toggleNarration());
  TextView stop=readerButton(f,"停止",1184,218,200,false,this::stopNarration);
  rule(f,52,350,1336,1,EDGE);
  txt(f,"正文字号",52,376,310,76,30,TEXT,false);
  readerFont=txt(f,"",640,376,250,76,28,MUTED,false);
  TextView smaller=readerButton(f,"减小",960,376,200,false,()->readerSize(-2));
  TextView larger=readerButton(f,"增大",1184,376,200,false,()->readerSize(2));
  txt(f,"页面排版",52,478,310,76,30,TEXT,false);
  readerColumns=txt(f,"",640,478,250,76,28,MUTED,false);
  TextView columns=readerButton(f,"切换单双栏",960,478,424,false,()->{int pos=reader.position();reader.cols=3-reader.cols;reader.layoutText(pos);saveReaderAppearance();});
  txt(f,"界面与阅读主题",52,580,310,76,30,TEXT,false);
  readerPaper=txt(f,"",640,580,250,76,28,MUTED,false);
  TextView paper=readerButton(f,"切换日间 / 黑夜",960,580,424,false,this::toggleTheme);
  rule(f,52,686,1336,1,EDGE);
  TextView directory=readerButton(f,"章节目录",52,712,252,false,()->{d.dismiss();contents(chapter);});
  TextView voices=readerButton(f,"朗读音色",328,712,252,false,()->{d.dismiss();exclusiveSpeechVoices();});
  TextView more=readerButton(f,"听书设置",604,712,252,false,()->{d.dismiss();speechControls();});
  TextView shelfButton=readerButton(f,"返回书架",1132,712,252,false,()->{d.dismiss();showShelf();});
  txt(f,"方向键选择　 ·　 OK 确认　 ·　 菜单键 / 返回 关闭",52,812,1336,46,24,MUTED,false);
  readerDialog(d,f,1440,900,readerPlay);refreshReaderControls();
  // Explicit vertical lanes keep the four-way remote out of passive labels.
  View[] lane={readerPlay,smaller,columns,paper,more};
  for(int i=0;i<lane.length;i++){if(i>0)lane[i].setNextFocusUpId(lane[i-1].getId());if(i+1<lane.length)lane[i].setNextFocusDownId(lane[i+1].getId());}
  readerPlay.setNextFocusUpId(close.getId());close.setNextFocusDownId(readerPlay.getId());
  stop.setNextFocusDownId(larger.getId());larger.setNextFocusDownId(columns.getId());shelfButton.setNextFocusUpId(paper.getId());
  logState("reader settings opened");
 }
 void readerChoices(String title,String subtitle,String[] items,Pick pick){
  FrameLayout f=new FrameLayout(this);f.setBackground(ink(PAPER,EDGE,1));
  txt(f,title,48,24,1000,74,46,TEXT,true);txt(f,subtitle,48,104,1000,50,26,MUTED,false);rule(f,48,174,1000,1,EDGE);
  AlertDialog d=dialogBuilder().setView(f).create();TextView first=null;
  for(int i=0;i<items.length;i++){final int j=i;TextView row=readerButton(f,items[i],48,200+i*84,1000,i==0,()->{d.dismiss();pick.pick(j);});row.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);row.setPadding(dp(24),0,dp(24),0);if(i==0)first=row;}
  readerButton(f,"返回阅读",48,220+items.length*84,1000,false,d::dismiss);
  readerDialog(d,f,1096,330+items.length*84,first);
 }
