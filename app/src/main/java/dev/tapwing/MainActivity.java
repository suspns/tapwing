package dev.tapwing;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.provider.Settings;
import android.widget.*;
import static android.Manifest.permission.*;
import static dev.tapwing.Ui.*;

public class MainActivity extends Activity {
    private TextView status,primary,subtitle,manual,testVideo;
    private String rendered="";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable poll=new Runnable(){ public void run(){refresh();handler.postDelayed(this,700);} };
    @Override protected void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=page(this),h=header(this,l,"Tapwing");
        status=text(this,"",12,purple,true);pad(status,12,7);h.addView(status);
        add(l,new Flight(this),20).getLayoutParams().height=dp(this,102);
        add(l,text(this,"Hey Tapwing",31,ink,true),18);
        subtitle=add(l,text(this,"",16,muted,false),6);
        primary=add(l,button(this,"",purple,white,v->handsFree()),16);
        manual=add(l,button(this,"",pale,purple,v->toggle()),8);
        add(l,text(this,"Try a command",19,ink,true),22);
        example(l,"“Open YouTube, search MrBeast and play a video”","Opens the first clear video match.");
        testVideo=add(l,button(this,"Test YouTube  ·  Play MrBeast",pale,purple,v->{
            WingService s=WingService.instance;
            if(s!=null&&s.live)s.spoken("open youtube and search mister beast and play a video");
            else Toast.makeText(this,"Start a session first.",Toast.LENGTH_SHORT).show();
        }),10);
        testVideo.setVisibility(android.view.View.GONE);
        example(l,"“Play Blinding Lights on Spotify”","Try a title or say “Play a random song on Spotify”.");
        example(l,"“Pause music”  ·  “Next song”","Controls your current media player.");
        example(l,"“Open Clock”  ·  “Scroll down”","Moves through your phone without a preview.");
        add(l,text(this,"While listening",19,ink,true),22);
        add(l,text(this,"Start once and say “Hey Tapwing” before each command. The microphone stays on while the phone is unlocked. Audio is processed locally. Anyone nearby or a recording can trigger a command. Stop by saying “Hey Tapwing, stop listening”, holding the wing, or using the notification.",15,muted,false),8);
        add(l,text(this,"Media searches go to YouTube or Spotify. Playback depends on their app, account and search results. Random picks come from a built-in list. Use the floating wing for typing and other taps, which still show a preview.",14,muted,false),12);
        add(l,button(this,"Try the practice screen",white,purple,v->startActivity(new Intent(this,Practice.class))),16);
        add(l,button(this,"Accessibility settings",white,purple,v->disclose()),9);
        add(l,text(this,"Tapwing 0.3   •   On-device voice",12,muted,false),18);
    }
    protected void onResume(){super.onResume();poll.run();}
    protected void onPause(){handler.removeCallbacks(poll);super.onPause();}
    private void refresh(){
        WingService s=WingService.instance; boolean live=s!=null&&s.live;
        boolean mic=Listening.instance!=null;
        String value=mic?"Voice on":live?"Active":s!=null?"Ready":"Setup";
        String snapshot=value+"|"+Listening.status;
        if(rendered.equals(snapshot))return;
        rendered=snapshot;
        status.setText(value);status.setTextColor(live?green:purple);status.setBackground(bg(this,live?mint:pale,20));
        primary.setText(mic?"Stop hands-free session":s!=null?"Start hands-free":"Set up screen controls");
        manual.setVisibility(s==null||mic?android.view.View.GONE:android.view.View.VISIBLE);
        testVideo.setVisibility(live?android.view.View.VISIBLE:android.view.View.GONE);
        manual.setText(live?"Stop session":"Use floating wing only");
        subtitle.setText(mic?Listening.status:live?"Tap the wing to type a command. Start hands-free to use your voice anywhere.":s==null?
            "Enable Accessibility to open apps and select media. Then come back and start hands-free.":
            "Start once, then say “Hey Tapwing” and your command while your phone is unlocked.");
    }
    private void toggle(){
        WingService s=WingService.instance;
        if(s==null){disclose();return;}
        if(s.live)s.stop();else s.begin();refresh();
    }
    private boolean granted(String permission){return checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED;}
    private void handsFree(){
        if(Listening.instance!=null){
            if(WingService.instance!=null)WingService.instance.stop();else Listening.end(this);
            refresh();return;
        }
        if(WingService.instance==null){disclose();return;}
        if(!granted(RECORD_AUDIO)||(Build.VERSION.SDK_INT>=33&&!granted(POST_NOTIFICATIONS))){
            new AlertDialog.Builder(this).setTitle("Listen for “Hey Tapwing”?")
                .setMessage("Hands-free mode uses the microphone while your phone is unlocked, even in other apps. Audio stays on this phone. Anyone nearby can trigger playback or navigation. The notification lets you stop at any time. The microphone can increase battery use.")
                .setNegativeButton("Cancel",null).setPositiveButton("Continue",(d,w)->requestPermissions(
                   Build.VERSION.SDK_INT>=33?new String[]{RECORD_AUDIO,POST_NOTIFICATIONS}:new String[]{RECORD_AUDIO},14)).show();
        }else startListening();
    }
    public void onRequestPermissionsResult(int code,String[] names,int[] states){
        super.onRequestPermissionsResult(code,names,states);
        if(code==14)startListening();
    }
    private void startListening(){
        WingService s=WingService.instance;
        if(s==null){disclose();return;}
        if(!granted(RECORD_AUDIO)||!getSystemService(NotificationManager.class).areNotificationsEnabled()){
            Toast.makeText(this,"Allow microphone and notifications in App info for hands-free mode.",Toast.LENGTH_LONG).show();return;
        }
        if(!s.live)s.begin();
        if(s.live)try{startForegroundService(new Intent(this,Listening.class));}
        catch(RuntimeException e){Toast.makeText(this,"Open Tapwing and try again.",Toast.LENGTH_LONG).show();}
    }
    private void disclose(){
        new AlertDialog.Builder(this).setTitle("Enable screen controls?")
        .setMessage("Android Accessibility gives Tapwing access to screen content and controls. During a session it can launch apps, navigate, scroll and select matching media automatically. Other taps and text changes require review. Avoid sensitive screens.\n\nTapwing has no internet permission. Your keyboard, manual voice provider and media apps may use the internet.\n\nEnable Tapwing in Accessibility, then return here. You can revoke access there anytime.")
        .setNegativeButton("Cancel",null).setPositiveButton("Open settings",(d,w)->{
            try {startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));}
            catch(ActivityNotFoundException e){Toast.makeText(this,"Open Accessibility in Android settings.",Toast.LENGTH_LONG).show();}
        }).show();
    }
}
