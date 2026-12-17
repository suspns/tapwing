package dev.tapwing;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import static android.view.WindowManager.LayoutParams.*;
import static dev.tapwing.Ui.*;
import static dev.tapwing.Command.Kind.*;

public final class WingService extends AccessibilityService {
    static WingService instance;
    volatile boolean live;
    private WindowManager wm;
    private View dock,mark;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService workers=Executors.newSingleThreadExecutor();
    private Future<?> job;
    private MatcherAI model;
    private volatile int epoch;
    private int bx=-1,by=-1;
    void mediaCheck(int stamp,Runnable task){
        if(!ok(stamp)||workers.isShutdown())return;
        job=workers.submit(()->{
            if(ok(stamp)&&!Thread.currentThread().isInterrupted())task.run();
        });
    }
    private final BroadcastReceiver screenOff=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){
            if(!live)return;
            if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){
                if(Listening.instance!=null)reset();else stop();
            }else if(!locked()&&dock==null)bubble();
        }
    };
    protected void onServiceConnected(){
        super.onServiceConnected();
        wm=getSystemService(WindowManager.class);
        if(instance!=this){
            IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
            f.addAction(Intent.ACTION_USER_PRESENT);f.addAction(Intent.ACTION_SCREEN_ON);
            registerReceiver(screenOff,f);
        }
        instance=this;
    }
    public void onAccessibilityEvent(AccessibilityEvent event) { /* No event text or history. */ }
    public void onInterrupt(){stop();}
    public void onDestroy(){
        stop(); workers.shutdown();
        if(instance==this){ unregisterReceiver(screenOff); instance=null; }
        super.onDestroy();
    }
    public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);
        if(live&&!locked()){ bx=by=-1; bubble(); }
    }
    private boolean locked(){
        return getSystemService(KeyguardManager.class).isKeyguardLocked()||!getSystemService(PowerManager.class).isInteractive();
    }
    boolean ok(int id){return live&&epoch==id&&!locked();}
    private void reset(){
        epoch++; main.removeCallbacksAndMessages(null);
        if(job!=null){job.cancel(true);job=null;}
        if(dock!=null){
            if(dock.findFocus() instanceof EditText) getSystemService(InputMethodManager.class).hideSoftInputFromWindow(dock.getWindowToken(),0);
            if(dock.isAttachedToWindow())wm.removeViewImmediate(dock); dock=null;
        }
        if(mark!=null){if(mark.isAttachedToWindow())wm.removeViewImmediate(mark);mark=null;}
    }
    void stop(){
        live=false; reset(); Listening.end(this);
        if(!workers.isShutdown()) workers.execute(()->{
            if(model!=null){ try{model.close();} catch(Exception ignored){} model=null; }
        });
    }
    void begin(){ if(!locked()){ live=true; bubble(); } }
    private int w(){return getResources().getDisplayMetrics().widthPixels;}
    private int h(){return getResources().getDisplayMetrics().heightPixels;}
    private WindowManager.LayoutParams params(int width,int height,boolean input){
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(width,height,TYPE_ACCESSIBILITY_OVERLAY,
             FLAG_NOT_TOUCH_MODAL|FLAG_SECURE|(input?0:FLAG_NOT_FOCUSABLE),PixelFormat.TRANSLUCENT);
        p.setTitle("Tapwing controls");
        p.gravity=Gravity.TOP|Gravity.LEFT;p.softInputMode=SOFT_INPUT_ADJUST_RESIZE;
        return p;
    }
    private void show(View v,WindowManager.LayoutParams p){
        if(!live||locked()){stop();return;}
        try {wm.addView(v,p);dock=v;}
        catch(RuntimeException e){stop();tell("Can’t show controls. Restart the session.");}
    }
    void tell(String message){ Toast.makeText(this,message,Toast.LENGTH_SHORT).show(); }
    private void bubble(){
        reset();if(!live)return;
        ImageView iv=new ImageView(this);iv.setImageResource(R.drawable.wing);iv.setContentDescription("Tapwing commands");
        int side=dp(this,52);
        WindowManager.LayoutParams p=params(side,side,false);
        p.x=bx<0?w()-side-dp(this,10):bx;p.y=by<0?h()/3:by;
        iv.setOnClickListener(v->composer("","Media and navigation run immediately. Other actions show a preview."));
        iv.setOnLongClickListener(v->{stop();tell("Session stopped");return true;});
        iv.setOnTouchListener(new View.OnTouchListener(){
            float x,y;int a,b;boolean drag;
            public boolean onTouch(View v,MotionEvent e){
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:x=e.getRawX();y=e.getRawY();a=p.x;b=p.y;drag=false;return false;
                    case MotionEvent.ACTION_MOVE:
                        int dx=(int)(e.getRawX()-x),dy=(int)(e.getRawY()-y);
                        if(Math.abs(dx)+Math.abs(dy)>dp(WingService.this,7))drag=true;
                        if(drag&&dock==v){
                            v.cancelLongPress(); v.setPressed(false);
                            p.x=bx=Math.max(0,Math.min(w()-side,a+dx));
                            p.y=by=Math.max(0,Math.min(h()-side-dp(WingService.this,70),b+dy));
                            wm.updateViewLayout(v,p);return true;
                        }break;
                    case MotionEvent.ACTION_UP: return drag;
                }
                return false;
            }
        });
        show(iv,p);
    }
    private LinearLayout panel(String title){
        LinearLayout l=box(this,false);pad(l,15,14); l.setBackground(bg(this,paper,22));
        LinearLayout row=add(l,box(this,true),0);
        flex(row,text(this,title,18,ink,true),1,0);
        row.addView(button(this,"Hide",pale,purple,v->bubble()));
        row.addView(button(this,"Stop",paper,red,v->stop()));
        return l;
    }
    private void present(LinearLayout l,boolean keyboard,boolean bottom){
        int width=Math.min(w()-dp(this,20),dp(this,430));
        ScrollView sc=new ScrollView(this);sc.addView(l);sc.setBackground(bg(this,paper,22));
        sc.setElevation(dp(this,6));
        sc.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec((int)(h()*(keyboard?.48:.68)),View.MeasureSpec.AT_MOST));
        WindowManager.LayoutParams p=params(width,sc.getMeasuredHeight(),keyboard);
        p.gravity=(bottom?Gravity.BOTTOM:Gravity.TOP)|Gravity.CENTER_HORIZONTAL;
        p.y=dp(this,bottom?52:32);
        show(sc,p);
    }
    private void composer(String words,String hint){
        reset();LinearLayout l=panel("Tapwing");
        add(l,text(this,hint,14,muted,false),6);
        EditText input=add(l,new EditText(this),10);
        input.setSingleLine();input.setHint("Tap Search or describe a goal");input.setTextSize(16);
        input.setTextColor(ink);input.setHintTextColor(muted);
        input.setImeOptions(EditorInfo.IME_ACTION_GO|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(240)});
        input.setBackground(bg(this,white,14));pad(input,12,14);
        input.setText(words);input.setSelection(input.length());
        LinearLayout row=add(l,box(this,true),10);
        flex(row,button(this,"Voice",pale,purple,v->speak()),1,0);
        flex(row,button(this,"Run",purple,white,v->submit(input.getText().toString())),2,10);
        input.setOnEditorActionListener((v,id,e)->{if(id==EditorInfo.IME_ACTION_GO||id==EditorInfo.IME_ACTION_DONE||
                (e!=null&&e.getKeyCode()==KeyEvent.KEYCODE_ENTER)){
                if(e==null||e.getAction()==KeyEvent.ACTION_UP)submit(input.getText().toString());
                return true;
            }
            return false;});
        present(l,true,false);
        input.requestFocus(); int id=epoch;
        main.postDelayed(()->{if(ok(id))getSystemService(InputMethodManager.class).showSoftInput(input,0);},180);
    }
    private void speak(){
        if(Listening.instance!=null){bubble();tell("Say Hey Tapwing followed by a command.");return;}
        bubble();int id=epoch;
        try{ startActivity(new Intent(this,Voice.class).putExtra("token",id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch(RuntimeException e){ composer("","Use the keyboard. Speech is unavailable."); }
    }
    void voiceResult(int id,String phrase,String hint){
        main.postDelayed(()->{
            if(!ok(id))return;
            if(HandsFree.parse(phrase).op!=HandsFree.Op.NONE)submit(phrase);
            else composer(phrase,hint);
        },350);
    }
    void spoken(String raw){
        if(!live||locked())return;
        if(HandsFree.parse(raw).op==HandsFree.Op.NONE){
            tell("Try Open YouTube or Play a song on Spotify.");return;
        }
        submit(raw);
    }
    private void submit(String raw){
        HandsFree quick=HandsFree.parse(raw);
        if(quick.op!=HandsFree.Op.NONE){
            if(quick.op==HandsFree.Op.STOP){stop();return;}
            bubble();int stamp=epoch;
            main.postDelayed(()->{
                if(!ok(stamp))return;
                try{
                    switch(quick.op){
                        case OPEN:launch(quick.query);break;
                        case BACK:case HOME:
                            if(!performGlobalAction(quick.op==HandsFree.Op.HOME?GLOBAL_ACTION_HOME:GLOBAL_ACTION_BACK))tell("Navigation unavailable.");
                            break;
                        case UP:case DOWN:
                            Command scroll=new Command(quick.op==HandsFree.Op.UP?UP:DOWN,"");
                            Targets t=Targets.read(this,scroll.kind);
                            if(t==null||t.items.isEmpty()||!Targets.execute(this,scroll,t,t.items.get(0)))tell("No scrollable area here.");
                            break;
                        default:new Playback(this,main).start(quick,stamp);
                    }
                }catch(RuntimeException ex){tell("Command unavailable in this app.");}
            },320);
            return;
        }
        Command c=Command.parse(raw);
        if(c.kind==STOP){stop();return;}
        if(c.kind==UNKNOWN){composer("","Try “Open YouTube” or “Scroll down”.");return;}
        bubble();int id=epoch;
        main.postDelayed(()->{
            if(!ok(id))return;
            try{
                if(c.kind==OPEN){ launch(c.arg);return; }
                if(c.kind==HOME||c.kind==BACK){
                    confirm(c.kind==BACK?"Go back":"Go home","Android navigation",null,
                        ()->performGlobalAction(c.kind==BACK?GLOBAL_ACTION_BACK:GLOBAL_ACTION_HOME)); return;
                }
                Targets t=Targets.read(this,c.kind);
                if(t==null){ tell("This screen is protected or unavailable.");return; }
                if(t.items.isEmpty()){tell(c.kind==TYPE?"Select a regular text field first.":"No usable controls here.");return;}
                if(c.kind==UP||c.kind==DOWN||c.kind==TYPE) { preview(c,t,t.items.get(0));return;}
                List<Integer> matches=new ArrayList<>();
                String key=Command.key(c.arg);
                for(int i=0;i<t.items.size();i++)if(Command.key(t.items.get(i).name).equals(key))matches.add(i);
                if(matches.size()==1){preview(c,t,t.items.get(matches.get(0)));return;}
                if(!matches.isEmpty()){choices(c,t,matches,"Choose a match");return;}
                if(c.kind==TAP){tell("No exact match. Try “Find "+c.arg+"”.");return;}
                rank(c,t);
            }catch(RuntimeException e){bubble();tell("Screen unavailable. Try again.");}
        },420);
    }
    private void launch(String name){
        PackageManager pm=getPackageManager();
        if(name.equals("youtube")||name.equals("spotify")){
            Intent openMedia=pm.getLaunchIntentForPackage(name.equals("youtube")?"com.google.android.youtube":"com.spotify.music");
            if(openMedia==null){tell("Install "+name+" to use this command.");return;}
            startActivity(openMedia.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return;
        }
        Intent browse=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> apps=pm.queryIntentActivities(browse,0);
        List<ResolveInfo> exact=new ArrayList<>();
        for(ResolveInfo r:apps)if(Command.key(r.loadLabel(pm).toString()).equals(Command.key(name)))exact.add(r);
        if(exact.size()!=1){tell("Use a unique app name as shown on your phone.");return;}
        ResolveInfo r=exact.get(0);
        Intent open=Intent.makeMainActivity(new ComponentName(r.activityInfo.packageName,r.activityInfo.name)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if(Targets.protectedApp(r.activityInfo.packageName)){
            confirm("Open "+r.loadLabel(pm),r.activityInfo.packageName,null,()->{startActivity(open);return true;});
        }else startActivity(open);
    }
    private interface Step { boolean run(); }
    private void confirm(String title,String details,Rect bounds,Step action){
        reset();int id=epoch;
        LinearLayout l=panel("Review");
        add(l,text(this,title,18,ink,true),8);
        add(l,text(this,details,14,muted,false),5);
        add(l,button(this,"Confirm",purple,white,v->{
            if(!ok(id)){stop();return;}
            boolean success;
            try{success=action.run();}catch(RuntimeException e){success=false;}
            bubble();
            if(!success)tell("Target changed or action unavailable. Try again.");
        }),12);
        if(bounds!=null)highlight(bounds);
        present(l,false,bounds!=null&&bounds.centerY()<h()/2);
        main.postDelayed(()->{if(ok(id)){bubble();tell("Preview expired.");}},25000);
    }
    private void highlight(Rect b){
        View border=new View(this){
            final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
            protected void onDraw(Canvas canvas){
                int[] pos=new int[2];getLocationOnScreen(pos);
                RectF r=new RectF(b);r.offset(-pos[0],-pos[1]);r.inset(4,4);
                pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(dp(getContext(),5));pen.setColor(white);
                canvas.drawRoundRect(r,24,24,pen);pen.setColor(purple);pen.setStrokeWidth(dp(getContext(),3));
                canvas.drawRoundRect(r,24,24,pen);
            }
        };
        WindowManager.LayoutParams p=params(-1,-1,false);p.flags|=FLAG_NOT_TOUCHABLE;
        wm.addView(border,p);mark=border;
    }
    private void preview(Command c,Targets t,Targets.Item item){
        String title=c.kind==TYPE?"Replace field with “"+c.arg+"”":c.kind==UP?"Scroll up":
            c.kind==DOWN?"Scroll down":"Tap “"+item.name+"”";
        confirm(title,t.app+"  •  Check the outlined area",item.box,()->Targets.execute(this,c,t,item));
    }
    private void choices(Command c,Targets t,List<Integer> matches,String heading){
        reset();LinearLayout l=panel(heading);
        add(l,text(this,"Select a button to preview it. Suggestions can be wrong.",14,muted,false),8);
        for(int index:matches.subList(0,Math.min(4,matches.size()))){
            Targets.Item option=t.items.get(index);
            add(l,button(this,option.name,white,purple,v->preview(c,t,option)),8);
        }
        present(l,false,true);
    }
    private void rank(Command c,Targets t){
        reset();int id=epoch;
        LinearLayout l=panel("Finding matches");
        add(l,text(this,"Comparing "+t.items.size()+" controls on this phone…",14,muted,false),8);
        present(l,false,true);
        List<String> labels=new ArrayList<>();for(Targets.Item item:t.items)labels.add(item.name);
        job=workers.submit(()->{
            try {
                if(model==null){
                    byte[] data;
                    try(InputStream in=getAssets().open("model_quantized.onnx");ByteArrayOutputStream out=new ByteArrayOutputStream()){
                        byte[] chunk=new byte[65536]; int n;
                        while((n=in.read(chunk))!=-1)out.write(chunk,0,n);
                        data=out.toByteArray();
                    }
                    model=new MatcherAI(getAssets().open("vocab.txt"),data);
                }
                List<Integer> order=model.rank(c.arg,labels);
                main.post(()->{if(ok(id))choices(c,t,order,"AI suggestions");});
            } catch(Exception|LinkageError e){
                main.post(()->{if(ok(id)){bubble();tell("AI unavailable. Use Tap plus the exact label.");}});
            }
        });
    }
}
