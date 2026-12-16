 String sample(int chapterIndex){
  if(chapterIndex==0)return "风从山口吹来，邮差把小船系在老榕树旁。今天只有一封信，信封上没有地址，只有一道蓝色的潮线。\n她找遍岛上的门牌，又把信封翻过来。那条细细的线在她掌心里慢慢移动。\n远处的灯塔亮了一下，潮线正指着那里。";
  if(chapterIndex==2)return "清早，海水退去，台阶上留下一枚贝壳。邮差把回信放进旧邮筒，听见远方传来一声汽笛。\n她把贝壳放在窗前。从那天起，每逢涨潮，信箱里便会响起细细的沙声。\n偶尔，也有一封写着明天日期的来信。";
  return "灯塔每隔七秒亮一次。她在第七次闪光时打开木门，发现门后是一条没有在地图上画出的街道。\n她退回门外，扭头看了一眼来时的路。小船还系在榕树下，白色的邮袋搁在船头。潮水正在涨。\n再有半个钟头，回去的石阶就要淹没了。她把信往怀里一揣，跨过了门槛。\n街上很静。每家门口都立着一只漆成深绿色的信箱，黄铜名牌上没有姓名，只有日期。\n她挨个儿读过去。最靠近灯塔的那一只写着昨天，下一只写着今天。第三只的箱口衔着半枚贝壳，像一张刚要说话的嘴。\n她认出了贝壳上的缺口。小时候，父亲教她用这样的贝壳吹哨。只要一声，渡船就会从对岸回来。\n远处忽然响起了一声汽笛。\n她从信箱上取下贝壳，试着吹了一声。隔着街口的薄雾，一条小船慢慢靠岸，船上只放着一只邮袋。\n邮袋里是一封封回信。她翻到最底下，看见父亲熟悉的笔迹，一笔一画，写着她小时候的名字。\n灯塔又亮了。这一次，门那边已经能看见老榕树。她把邮袋搭上肩，赶在潮水没过最后一级石阶之前，跨回了自己的小岛。";
 }
 class Reader extends View{
  final String body,title;
  int size=prefs.getInt("size",23),cols=prefs.getInt("cols",2),p,initial,w,step;
   int speechStart=-1,speechEnd=-1;
  final TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
  StaticLayout layout;final ArrayList<Integer> starts=new ArrayList<>();
  Reader(String text,int pos){super(Main.this);body=text;initial=pos;
   title=id().equals("demo")?new String[]{"第一章　潮声","第二章　灯塔","第三章　归信"}[chapter]:chapters.optJSONArray(chapter).optString(1);
   setFocusable(true);setKeepScreenOn(true);setOnClickListener(v->{if(narration!=null&&narration.active())pauseToggleNarration();else menu();});paint.setTypeface(song);
  }
  protected void onSizeChanged(int x,int y,int ox,int oy){layoutText(layout==null?initial:position());}
  int gap(int line){return line>0&&body.charAt(layout.getLineStart(line)-1)=='\n'?dp(26):0;}
  void layoutText(int pos){
   w=(getWidth()-dp(248)-(cols-1)*dp(104))/cols;int height=getHeight()-dp(345);if(w<=0||height<=0)return;
   paint.setTextSize(size==23?dp(34):px(size));step=Math.round(paint.getTextSize()*1.9f);
   layout=new StaticLayout(body,paint,w,Layout.Alignment.ALIGN_NORMAL,1,0,false);
   starts.clear();int top=dp(114);starts.add(0);
   int split=id().equals("demo")&&chapter==1&&cols==2&&size==23?body.indexOf("街上很静"): -1;
   int next=split>=0?body.indexOf("她从信箱上"):-1;
   for(int i=0;i<layout.getLineCount();i++){
    int offset=layout.getLineStart(i);if(offset>=body.length())break;
    if(i>0&&(offset==split||offset==next||top+gap(i)+step>height)){starts.add(i);top=0;}else top+=gap(i);
    top+=step;
   }
   int line=layout.getLineForOffset(pos<0?body.length():Math.min(body.length(),pos));
   int j=Collections.binarySearch(starts,line);p=(j<0?-j-2:j)/cols*cols;save();invalidate();
  }
  int position(){return starts.isEmpty()?0:layout.getLineStart(starts.get(p));}
  String numbering(){return two(p/cols+1)+"　/　"+two((starts.size()+cols-1)/cols);}
  void save(){logState("folio reader chapter="+chapter+" page="+numbering());prefs.edit().putString("cid"+id(),chapters.optJSONArray(chapter).optString(0)).putInt("pos"+id(),position()).putString("note"+id(),chapters.optJSONArray(chapter).optString(1)+"   ·   "+numbering()).putLong("read_at"+id(),System.currentTimeMillis()).apply();}
   void revealSpeech(int offset){if(layout==null||starts.isEmpty())return;int line=layout.getLineForOffset(Math.min(body.length(),offset));int j=Collections.binarySearch(starts,line);int target=(j<0?-j-2:j)/cols*cols;if(target!=p){p=target;save();}invalidate();}
   void highlightSpeech(int start,int end){speechStart=start;speechEnd=end;invalidate();}
  void turn(int dir){stopNarration();if(starts.isEmpty())return;int n=p+dir*cols;if(n<0||n>=starts.size()){read(chapter+dir,dir<0?-1:0);return;}p=n;save();invalidate();}
  void drawLabel(Canvas c,TextPaint t,String text,int x,int y,int max){c.drawText(TextUtils.ellipsize(text,t,dp(max),TextUtils.TruncateAt.END).toString(),dp(x),dp(y),t);}
  protected void onDraw(Canvas c){
   int fg=TEXT,accent=RED;c.drawColor(PAPER);if(starts.isEmpty())return;
   TextPaint m=new TextPaint(Paint.ANTI_ALIAS_FLAG);m.setColor(fg);m.setTextSize(dp(24));
   drawLabel(c,m,"←　"+book.optString(1),124,110,510);m.setTextAlign(Paint.Align.RIGHT);drawLabel(c,m,readerTime,1796,110,200);
   c.drawRect(dp(124),dp(149),dp(1796),dp(151),m);c.drawRect(dp(124),dp(153),dp(1796),dp(155),m);c.drawRect(dp(88),dp(988),dp(1832),dp(990),m);
    m.setTextAlign(Paint.Align.LEFT);m.setColor(MUTED);String speech=speechStatus();drawLabel(c,m,speech.isEmpty()?"左右键 翻页　 上下键 换章　 OK / 菜单键 阅读设置":speech+"　 /　 OK 暂停·继续　 菜单键 阅读设置",88,1035,1340);
   m.setColor(accent);m.setTextAlign(Paint.Align.RIGHT);drawLabel(c,m,numbering(),1832,1035,410);
   m.setTextAlign(Paint.Align.CENTER);m.setTypeface(song);drawLabel(c,m,"━━　"+(id().equals("demo")?"第 "+two(chapter+1)+" 章　/　"+shortChapter(chapters.optJSONArray(chapter).optString(1)):title),960,110,628);
   m.setColor(fg);m.setTextAlign(Paint.Align.LEFT);m.setTextSize(dp(54));
   if(p==0)drawLabel(c,m,title,124,272,Math.round(w*1.5f/unit));
   paint.setColor(fg);Paint.FontMetrics fm=paint.getFontMetrics();
   for(int j=0;j<cols&&p+j<starts.size();j++){
    int first=starts.get(p+j),end=p+j+1<starts.size()?starts.get(p+j+1):layout.getLineCount();int x=dp(124)+j*(w+dp(104)),y=dp(first==0?327:213);
    for(int l=first;l<end;l++){
     if(l!=first)y+=gap(l);int a=layout.getLineStart(l),b=layout.getLineEnd(l);if(b>a&&body.charAt(b-1)=='\n')b--;
      float baseline=y+(step-fm.ascent-fm.descent)/2;
      int redStart=Math.max(a,speechStart),redEnd=Math.min(b,speechEnd);
      if(redStart<redEnd){
       paint.setColor(fg);c.drawText(body,a,redStart,x,baseline,paint);
       float redX=x+paint.measureText(body,a,redStart);paint.setColor(accent);c.drawText(body,redStart,redEnd,redX,baseline,paint);
       float tailX=x+paint.measureText(body,a,redEnd);paint.setColor(fg);c.drawText(body,redEnd,b,tailX,baseline,paint);
      }else{paint.setColor(fg);c.drawText(body,a,b,x,baseline,paint);}
      y+=step;
    }
   }
   if(cols==2){m.setAlpha(50);c.drawLine(getWidth()/2,dp(213),getWidth()/2,dp(840),m);}
  }
 }
