 ThemePalette theme=ThemePalette.of(false);
 final Map<GradientDrawable,int[]> themeInks=new WeakHashMap<>();
 final Set<AlertDialog> themeDialogs=Collections.newSetFromMap(new WeakHashMap<AlertDialog,Boolean>());
 boolean clockResumed,clockRegistered;
 String readerTime="";
 boolean isNightTheme(){return theme.night;}
 void initTheme(){
  theme=ThemePalette.of(ThemePalette.resolve(prefs.getString("theme_mode",""),prefs.getBoolean("light",true)));
  setPaletteFields();
 }
 void setPaletteFields(){RED=theme.accent;PAPER=theme.paper;TEXT=theme.text;MUTED=theme.muted;EDGE=theme.edge;SURFACE=theme.surface;SELECTION=theme.selection;PRIMARY_TEXT=theme.primaryText;}
 Context themeContext(){return new ContextThemeWrapper(this,isNightTheme()?android.R.style.Theme_Material:android.R.style.Theme_Material_Light);}
 AlertDialog.Builder dialogBuilder(){
  return new AlertDialog.Builder(themeContext()){
   @Override public AlertDialog create(){AlertDialog d=super.create();themeDialogs.add(d);d.setOnShowListener(v->styleThemeDialog(d));return d;}
  };
 }
 void styleThemeDialog(AlertDialog d){
  if(d.getWindow()==null)return;
  d.getWindow().setBackgroundDrawable(new ColorDrawable(PAPER));
  styleThemeForm(d.getWindow().getDecorView());
  for(int id:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL})if(d.getButton(id)!=null)d.getButton(id).setTextColor(RED);
 }
 void styleThemeForm(View view){
  if(view instanceof TextView){TextView t=(TextView)view;boolean known=false;for(int c:theme.colors())if(c==t.getCurrentTextColor())known=true;if(!known)t.setTextColor(TEXT);t.setHintTextColor(MUTED);}
  if(view instanceof EditText){view.setBackgroundTintList(android.content.res.ColorStateList.valueOf(EDGE));}
  if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)styleThemeForm(group.getChildAt(i));}
 }
 void recolorView(View view,ThemePalette old){
  if(view==null)return;
  if(view instanceof TextView){TextView t=(TextView)view;t.setTextColor(old.map(t.getCurrentTextColor(),theme));t.setHintTextColor(old.map(t.getCurrentHintTextColor(),theme));}
  if(view.getBackground() instanceof ColorDrawable){ColorDrawable d=(ColorDrawable)view.getBackground();d.setColor(old.map(d.getColor(),theme));}
  if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)recolorView(group.getChildAt(i),old);}
  view.invalidate();
 }
 void setNightTheme(boolean night){
  if(theme.night==night)return;
  ThemePalette old=theme;theme=ThemePalette.of(night);setPaletteFields();
  prefs.edit().putString("theme_mode",night?ThemePalette.NIGHT:ThemePalette.DAY).putBoolean("light",!night).apply();
  for(Map.Entry<GradientDrawable,int[]> e:new ArrayList<>(themeInks.entrySet())){
   GradientDrawable drawable=e.getKey();int[] spec=e.getValue();if(drawable==null||spec==null)continue;
   spec[0]=old.map(spec[0],theme);spec[1]=old.map(spec[1],theme);drawable.setColor(spec[0]);if(spec[2]>0)drawable.setStroke(dp(spec[2]),spec[1]);
  }
  recolorView(root,old);
  if(busy instanceof LoadingIndicator)((LoadingIndicator)busy).setTheme(night);
  if(reader!=null)reader.invalidate();
  if(readerSettings!=null&&readerSettings.isShowing())recolorView(readerSettings.getWindow().getDecorView(),old);
  for(AlertDialog d:new ArrayList<>(themeDialogs))if(d!=null&&d!=readerSettings&&d.isShowing())styleThemeDialog(d);
  refreshReaderControls();applyWebTheme(session);
 }
 void toggleTheme(){setNightTheme(!isNightTheme());}
 void applyWebTheme(GeckoSession target){
  if(runtime!=null)runtime.getSettings().setPreferredColorScheme(isNightTheme()?GeckoRuntimeSettings.COLOR_SCHEME_DARK:GeckoRuntimeSettings.COLOR_SCHEME_LIGHT);
  if(web!=null)web.setBackgroundColor(PAPER);
 }
 final Runnable readerClockTick=new Runnable(){public void run(){
  h.removeCallbacks(this);
  if(!clockResumed||reader==null||current!=reader||website||reader.getVisibility()!=View.VISIBLE){readerClockChangedView();return;}
  readerTime=android.text.format.DateFormat.getTimeFormat(Main.this).format(new Date());reader.invalidate();
  h.postDelayed(this,ThemePalette.nextMinuteDelay(System.currentTimeMillis()));
 }};
 final BroadcastReceiver readerTimeReceiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){readerClockTick.run();}};
 void readerClockChangedView(){
  h.removeCallbacks(readerClockTick);boolean active=clockResumed&&reader!=null&&current==reader&&!website&&reader.getVisibility()==View.VISIBLE;
  if(active&&!clockRegistered){IntentFilter f=new IntentFilter();f.addAction(Intent.ACTION_TIME_CHANGED);f.addAction(Intent.ACTION_TIMEZONE_CHANGED);f.addAction(Intent.ACTION_TIME_TICK);registerReceiver(readerTimeReceiver,f);clockRegistered=true;}
  if(!active&&clockRegistered){unregisterReceiver(readerTimeReceiver);clockRegistered=false;}
  if(active)readerClockTick.run();
 }
 void readerClockResume(){clockResumed=true;readerClockChangedView();}
 void readerClockPause(){clockResumed=false;readerClockChangedView();}
 void readerClockDestroy(){readerClockPause();}
