  SpeechReader narration; String speechKey=""; boolean speechPreview; int speechWantedChapter=-1; AlertDialog speechVoiceDialog;
 SpeechReader speaker(){
  if(narration==null)narration=new SpeechReader(this,new SpeechReader.Listener(){
   public void position(int offset){if(!speechPreview&&reader!=null&&current==reader)reader.revealSpeech(offset);}
   public void range(int start,int end){if(reader!=null&&(!speechPreview||start<0)){reader.highlightSpeech(start,end);logState("speech highlight start="+start+" end="+end);}}
    public void changed(){if(reader!=null)reader.invalidate();refreshReaderControls();}
    public void finished(){toast(speechPreview?"试音结束":"连续朗读完成");speechPreview=false;speechWantedChapter=-1;}
    public void error(String message){speechPreview=false;speechWantedChapter=-1;toast(message);}
    public void requestChapter(int index){requestNarrationChapter(index);}
    public void chapterStarted(int index,String body){displayNarrationChapter(index,body);}
  });return narration;
 }
  void stopNarration(){if(narration!=null)narration.stop();speechPreview=false;speechWantedChapter=-1;}
 void pauseNarration(){if(narration!=null)narration.pause();}
   protected void onPause(){if(readerSettings!=null)readerSettings.dismiss();if(narration!=null)narration.cancelVoicePreparation();if(speechVoiceDialog!=null){speechVoiceDialog.dismiss();speechVoiceDialog=null;}pauseNarration();super.onPause();}
  String speechStatus(){return narration!=null&&narration.active()?narration.status():"";}
  void requestNarrationChapter(int index){
   if(speechPreview||narration==null||!narration.active()||index!=chapter+1)return;
   if(chapters==null||index<0||index>=chapters.length()){narration.chapterUnavailable("本书可读章节已读完");return;}
   JSONArray row=chapters.optJSONArray(index);if(row==null||row.optBoolean(2)){narration.chapterUnavailable("下一章已锁定或无法读取，连续朗读已停止");return;}
   if(id().equals("demo")){narration.prepareChapter(index,sample(index));return;}
   if(chapterCache.contains(index)){narration.prepareChapter(index,chapterCache.get(index));return;}
   speechWantedChapter=index;
   if(prefetchJob!=null&&prefetchJob.index!=index){prefetchCancel("speech-next-priority");}
   prefetchTried.remove(index);scheduleChapterPrefetch();
  }
  void displayNarrationChapter(int index,String body){
   if(!narration.active()||index<0||index>=chapters.length())return;
   chapter=index;toc=false;store(true);Reader nextReader=new Reader(body,0);
   if(current!=null)root.removeView(current);current=reader=nextReader;root.addView(nextReader,-1,-1);nextReader.requestFocus();bar();readerClockChangedView();chapterCacheEnter(index,body);
  }
 void speechControls(){
   SpeechReader s=speaker();
   String rateLabel=prefs.getInt("speech_protocol",0)==MiMoSpeech.PROTOCOL?"语速与停顿：通过情感提示词设置":"语速："+prefs.getFloat("speech_rate",1f)+" 倍";
   String[] items={s.active()?(s.paused()?"继续朗读":"暂停朗读"):"从当前页开始朗读","停止朗读","AI 接口设置","朗读音色与情感",rateLabel,"AI 试音（约 50 字）"};
   readerChoices("听书设置",s.status(),items,i->{
    if(i==0)toggleNarration();
    else if(i==1)stopNarration();else if(i==2)configureSpeech();else if(i==3)speechStyle();else if(i==4)speechRate();else beginNarration(true);
   });
 }
 EditText speechInput(LinearLayout box,String title,String value,boolean secret){
  TextView label=label(title,17,TEXT);box.addView(label,-1,px(35));
  EditText input=new EditText(themeContext());input.setTextSize(18);input.setTextColor(TEXT);input.setHintTextColor(MUTED);input.setSingleLine(true);input.setInputType(secret?android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD:android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);input.setText(value);box.addView(input,-1,px(48));return input;
 }
 void configureSpeech(){
  stopNarration();
  if(speechKey.isEmpty())try{speechKey=SpeechSecret.load(this,prefs,prefs.getString("speech_url",""));}catch(Exception e){toast("已保存的 Key 无法解密，请重新填写");}
  LinearLayout box=stack(1);box.setPadding(px(24),px(10),px(24),px(10));
   TextView tip=label("支持小米 MiMo 与 OpenAI 兼容语音接口；需要联网和对应平台 Key，费用以平台为准。Key 仅加密保存在本机。",15,TEXT);tip.setSingleLine(false);box.addView(tip,-1,px(72));
   EditText endpoint=speechInput(box,"完整语音 API 地址（HTTPS）",prefs.getString("speech_url",MiMoSpeech.ENDPOINT),false);
  EditText key=speechInput(box,"API Key",speechKey,true);key.setSaveEnabled(false);
   EditText model=speechInput(box,"语音模型（不是聊天模型）",prefs.getString("speech_model",MiMoSpeech.MODEL),false);
   EditText voice=speechInput(box,"音色 ID（支持服务商的自定义音色 ID）",prefs.getString("speech_voice",MiMoSpeech.VOICE),false);
   TextView protocol=label("接口与情感协议",17,TEXT);box.addView(protocol,-1,px(35));
   Spinner format=new Spinner(themeContext());String[] formats={"标准兼容（不传情感指令）","CosyVoice2：情感前缀","OpenAI：instructions 参数","小米 MiMo：JSON 内嵌 WAV"};format.setAdapter(new ArrayAdapter<String>(themeContext(),android.R.layout.simple_spinner_dropdown_item,formats){
    View styled(View v){if(v instanceof TextView){((TextView)v).setTextColor(TEXT);v.setBackgroundColor(PAPER);}return v;}
    public View getView(int position,View convert,ViewGroup parent){return styled(super.getView(position,convert,parent));}
    public View getDropDownView(int position,View convert,ViewGroup parent){return styled(super.getDropDownView(position,convert,parent));}
   });format.setSelection(prefs.getInt("speech_protocol",MiMoSpeech.PROTOCOL));box.addView(format,-1,px(48));
   Button mimoPreset=new Button(themeContext());mimoPreset.setText("使用小米 MiMo 预设（视频同类方案）");box.addView(mimoPreset,-1,px(48));mimoPreset.setOnClickListener(v->{if(!endpoint.getText().toString().trim().equals(MiMoSpeech.ENDPOINT))key.setText("");endpoint.setText(MiMoSpeech.ENDPOINT);model.setText(MiMoSpeech.MODEL);voice.setText(MiMoSpeech.VOICE);format.setSelection(MiMoSpeech.PROTOCOL);});
   Button preset=new Button(themeContext());preset.setText("使用硅基流动 CosyVoice2 预设");box.addView(preset,-1,px(48));preset.setOnClickListener(v->{if(!endpoint.getText().toString().trim().equals("https://api.siliconflow.cn/v1/audio/speech"))key.setText("");endpoint.setText("https://api.siliconflow.cn/v1/audio/speech");model.setText("FunAudioLLM/CosyVoice2-0.5B");voice.setText("FunAudioLLM/CosyVoice2-0.5B:claire");format.setSelection(1);});
  ScrollView scroll=new ScrollView(this);scroll.addView(box);
  AlertDialog dialog=dialogBuilder().setTitle("AI 朗读接口").setView(scroll).setPositiveButton("保存并启用",null).setNeutralButton("清除 Key",null).setNegativeButton("取消",null).create();dialog.show();dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{speechKey="";key.setText("");prefs.edit().remove("speech_secret").apply();toast("本机保存的 Key 已清除");});
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   String url=endpoint.getText().toString().trim(),token=key.getText().toString().trim(),m=model.getText().toString().trim(),voiceId=voice.getText().toString().trim();
   if(!SpeechReader.validEndpoint(url)){endpoint.setError("请填写完整 HTTPS 地址，不含账号密码、查询串或片段");endpoint.requestFocus();return;}
   if(token.isEmpty()||token.indexOf('\n')>=0||token.indexOf('\r')>=0){key.setError("请填写有效 Key");key.requestFocus();return;}
   if(m.isEmpty()){model.setError("请填写语音模型名");model.requestFocus();return;}
   if(voiceId.isEmpty()){voice.setError("请填写音色 ID");voice.requestFocus();return;}
   try{SpeechSecret.save(this,prefs,url,token);}catch(Exception ex){toast("本机安全存储不可用，未保存；请检查系统密钥库");return;}
    speechKey=token;android.content.SharedPreferences.Editor saved=prefs.edit().putString("speech_url",url).putString("speech_model",m).putString("speech_voice",voiceId).putInt("speech_protocol",format.getSelectedItemPosition()).putBoolean("speech_ai",true).remove("speech_consent");
    if(!MiMoSpeech.ENDPOINT.equals(url)||format.getSelectedItemPosition()!=MiMoSpeech.PROTOCOL||!MiMoSpeech.CLONE_MODEL.equals(m)||!voiceId.equals(prefs.getString("speech_voice","")))saved.remove("speech_profile");
    saved.apply();dialog.dismiss();toast("已保存 AI 接口；选择 AI 试音可检查连接");
  });
 }
   String speechInstruction(){MiMoVoices.Profile profile=MiMoVoices.find(prefs.getString("speech_profile",""));return prefs.getString("speech_instruction",profile==null?"请用自然中等偏快的普通话连贯朗读，句间短停，字尾干净，不拖腔，忠实朗读正文，不增加内容。":profile.defaultInstruction());}
 void speechStyle(){
    String[] styles={"自然叙述","温柔讲述","故事演绎","悬疑氛围","自定义情感提示词","填写音色 ID","小米 MiMo 内置音色","书童专属音色"};
  String[] instructions={"请用自然流畅的普通话朗读，忠实朗读原文，不增加内容。","请用温柔、自然的普通话朗读，语句之间适当停顿，忠实朗读正文，不增加内容。","请像讲故事一样朗读，根据上下文表达喜怒哀乐，对话与旁白略有区分，不夸张，不增加内容。","请用低缓、克制且略有悬念的语气朗读，适当停顿，不增加内容。"};
   dialogBuilder().setTitle("AI 情感（效果取决于模型）").setItems(styles,(d,i)->{
     if(i==7){exclusiveSpeechVoices();return;}
     if(i==6){if(prefs.getInt("speech_protocol",0)!=MiMoSpeech.PROTOCOL){toast("请先在 AI 接口设置中选择小米 MiMo 预设");return;}dialogBuilder().setTitle("小米 MiMo 音色").setItems(MiMoSpeech.VOICES,(a,b)->{stopNarration();prefs.edit().putString("speech_voice",MiMoSpeech.VOICES[b]).putString("speech_model",MiMoSpeech.MODEL).remove("speech_profile").apply();toast("已选择："+MiMoSpeech.VOICES[b]);}).setNegativeButton("返回",null).show();return;}
   if(i<4){stopNarration();prefs.edit().putString("speech_instruction",instructions[i]).apply();toast("已设置："+styles[i]);return;}
   LinearLayout box=stack(1);box.setPadding(px(20),px(10),px(20),px(10));EditText input=speechInput(box,i==4?"情感要求":"音色 ID",i==4?speechInstruction():prefs.getString("speech_voice","FunAudioLLM/CosyVoice2-0.5B:claire"),false);
   if(i==4){input.setSingleLine(false);input.setMinLines(3);}
    dialogBuilder().setTitle(styles[i]).setView(box).setPositiveButton("保存",(a,b)->{String value=input.getText().toString().trim();if(value.length()>500){toast("请控制在 500 字以内");return;}stopNarration();android.content.SharedPreferences.Editor saved=prefs.edit().putString(i==4?"speech_instruction":"speech_voice",value);if(i==5){saved.remove("speech_profile");if(prefs.getInt("speech_protocol",0)==MiMoSpeech.PROTOCOL)saved.putString("speech_model",MiMoSpeech.MODEL);}saved.apply();}).setNegativeButton("取消",null).show();
  }).setNegativeButton("返回",null).show();
  }
  void exclusiveSpeechVoices(){
   stopNarration();
   AlertDialog waiting=dialogBuilder().setTitle("书童专属音色").setMessage("正在本机检查参考样音，无需 Key…").setNegativeButton("取消",(d,i)->{speaker().cancelVoicePreparation();speechVoiceDialog=null;}).create();
   speechVoiceDialog=waiting;waiting.setOnCancelListener(d->{speaker().cancelVoicePreparation();speechVoiceDialog=null;});waiting.show();
   speaker().voiceStates(states->{
    if(speechVoiceDialog!=waiting||isFinishing())return;waiting.dismiss();
    String selected=prefs.getString("speech_profile","");String[] choices=new String[MiMoVoices.ALL.length];
    for(int i=0;i<choices.length;i++){MiMoVoices.Profile p=MiMoVoices.ALL[i];choices[i]=p.name+(p.id.equals(selected)?" · 当前":"")+"\n"+states[i];}
    AlertDialog list=dialogBuilder().setTitle("书童专属音色").setItems(choices,(d,i)->{speechVoiceDialog=null;prepareExclusiveSpeechVoice(MiMoVoices.ALL[i]);}).setNegativeButton("返回",(d,i)->speechVoiceDialog=null).create();
    speechVoiceDialog=list;list.setOnCancelListener(d->speechVoiceDialog=null);list.show();
   });
  }
  SpeechReader.Cloud speechCloud(String url,String profile){
   return new SpeechReader.Cloud(url,speechKey,prefs.getString("speech_model",""),prefs.getString("speech_voice",""),speechInstruction(),prefs.getInt("speech_protocol",0),profile,()->SpeechSecret.load(getApplicationContext(),prefs,url));
  }
  void prepareExclusiveSpeechVoice(MiMoVoices.Profile profile){
   String url=prefs.getString("speech_url","");
   if(!MiMoSpeech.ENDPOINT.equals(url)||prefs.getInt("speech_protocol",0)!=MiMoSpeech.PROTOCOL){toast("请先在 AI 接口设置中保存小米 MiMo 官方预设，再选择专属音色");return;}
   AlertDialog progress=dialogBuilder().setTitle(profile.name).setMessage("正在检查本机参考样音…").setNegativeButton("取消",(d,i)->{speaker().cancelVoicePreparation();speechVoiceDialog=null;}).create();
   speechVoiceDialog=progress;progress.setOnCancelListener(d->{speaker().cancelVoicePreparation();speechVoiceDialog=null;});progress.show();
   speaker().prepareVoice(profile,speechCloud(url,""),new SpeechReader.VoiceListener(){
    public void progress(String message){if(speechVoiceDialog==progress)progress.setMessage(message);}
    public void ready(boolean generated){
     if(speechVoiceDialog!=progress||isFinishing())return;progress.dismiss();speechVoiceDialog=null;stopNarration();
      prefs.edit().putString("speech_profile",profile.id).putString("speech_model",MiMoSpeech.CLONE_MODEL).putString("speech_instruction",profile.defaultInstruction()).putBoolean("speech_ai",true).apply();
     AlertDialog success=dialogBuilder().setTitle("专属音色已就绪").setMessage("已选择："+profile.name+"\n"+(generated?"参考样音已保存，以后直接复用，无需再次创建。":"已复用本机参考样音，无需再次创建。")+"\nAI 试音将使用此参考样音克隆朗读。").setPositiveButton("AI 试音",(d,i)->{speechVoiceDialog=null;beginNarration(true);}).setNegativeButton("返回音色列表",(d,i)->{speechVoiceDialog=null;exclusiveSpeechVoices();}).create();speechVoiceDialog=success;success.setOnCancelListener(d->speechVoiceDialog=null);success.show();
    }
    public void error(String message){if(speechVoiceDialog!=progress||isFinishing())return;progress.dismiss();speechVoiceDialog=null;dialogBuilder().setTitle("专属音色未创建").setMessage(message+"\n\n原音色和设置未改变，可稍后重新选择。").setPositiveButton("知道了",null).show();}
   });
  }
  void speechRate(){if(prefs.getInt("speech_protocol",0)==MiMoSpeech.PROTOCOL){speechStyle();return;}final float[] values={.75f,1f,1.15f,1.3f,1.5f};dialogBuilder().setTitle("朗读速度").setItems(new String[]{"0.75 倍","1.0 倍","1.15 倍","1.3 倍","1.5 倍"},(d,i)->{stopNarration();prefs.edit().putFloat("speech_rate",values[i]).apply();toast("语速已更新，重新开始朗读后生效");}).show();}
 void beginNarration(boolean preview){
  if(!preview&&(reader==null||current!=reader||loading||website))return;
   String url=prefs.getString("speech_url","");
    if(!SpeechReader.validEndpoint(url)||(!prefs.contains("speech_secret")&&speechKey.isEmpty())){configureSpeech();return;}
    String profile=prefs.getString("speech_profile","");if(!profile.isEmpty()&&(!MiMoSpeech.ENDPOINT.equals(url)||prefs.getInt("speech_protocol",0)!=MiMoSpeech.PROTOCOL)){toast("专属音色仅支持已配置的小米 MiMo 官方接口，请重新选择音色");return;}
    if(!url.equals(prefs.getString("speech_consent",""))||(!preview&&!prefs.getBoolean("speech_continuous_consent",false))){dialogBuilder().setTitle("使用 AI 生成语音").setMessage("正在朗读的正文会分段发送到：\n"+Uri.parse(url).getHost()+"\n\n连续朗读会在播放本章时额外生成下一章全部语音，生成内容只暂存于本机，可能增加请求量及服务费用；可随时暂停或停止。").setPositiveButton("同意并开始",(d,i)->{SharedPreferences.Editor consent=prefs.edit().putString("speech_consent",url);if(!preview)consent.putBoolean("speech_continuous_consent",true);consent.apply();beginNarration(preview);}).setNegativeButton("取消",null).show();return;}
  stopNarration();speechPreview=preview;
   SpeechReader.Cloud cloud=speechCloud(url,prefs.getString("speech_profile",""));
   if(preview)speaker().start("夜色渐渐笼罩海面。她轻轻推开木门，微笑着说：“你终于回来了。”远处的灯塔亮了，像一个温柔的回答。",0,prefs.getFloat("speech_rate",1f),cloud);
   else speaker().start(reader.body,reader.position(),prefs.getFloat("speech_rate",1f),cloud,chapter,chapters==null?0:chapters.length());
 }
