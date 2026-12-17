package dev.tapwing;

import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import android.widget.Toast;
import java.io.*;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.zip.*;
import org.vosk.Model;

/** Microphone lifetime is tied to the user-started foreground session. */
public final class Listening extends Service {
    static volatile Listening instance;
    static volatile String status="";
    private static final String CHANNEL="voice";
    private static final int NOTIFICATION=81;
    private static final ExecutorService AUDIO=Executors.newSingleThreadExecutor();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private volatile boolean ended;
    private volatile int generation;
    private NotificationManager nm;
    private final BroadcastReceiver lockEvents=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){generation++;}
    };
    public IBinder onBind(Intent intent){return null;}
    public void onCreate(){
        super.onCreate();
        instance=this;
        nm=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Hands-free listening",NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);nm.createNotificationChannel(channel);
        IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);f.addAction(Intent.ACTION_USER_PRESENT);
        registerReceiver(lockEvents,f);
    }
    public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null||"stop".equals(intent.getAction())||WingService.instance==null||!WingService.instance.live){
            if(WingService.instance!=null)WingService.instance.stop();
            stopSelf();return START_NOT_STICKY;
        }
        if(startId==1){
            status="Preparing offline voice…";
            try{startForeground(NOTIFICATION,notice(status));}
            catch(RuntimeException denied){failed("Microphone unavailable. Start again with Tapwing open.");return START_NOT_STICKY;}
            AUDIO.execute(this::listen);
        }
        return START_NOT_STICKY;
    }
    private Notification notice(String line){
        int flags=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,Listening.class).setAction("stop"),flags);
        PendingIntent open=PendingIntent.getActivity(this,2,new Intent(this,MainActivity.class),flags);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.mic)
            .setContentTitle("Tapwing • Hands-free").setContentText(line).setOngoing(true)
            .setContentIntent(open).setOnlyAlertOnce(true).setShowWhen(false)
            .addAction(new Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this,R.drawable.mic),"Stop session",stop).build()).build();
    }
    private void update(String line){
        ui.post(()->{
            if(!ended&&instance==this&&!status.equals(line)){
                status=line;nm.notify(NOTIFICATION,notice(line));
            }
        });
    }
    private boolean unlocked(){
        return getSystemService(PowerManager.class).isInteractive()&&!getSystemService(KeyguardManager.class).isKeyguardLocked();
    }
    private void failed(String message){
        ui.post(()->{if(!ended&&instance==this){
            Toast.makeText(this,message,Toast.LENGTH_LONG).show();stopSelf();
        }});
    }
    private void listen(){
        try(Model model=new Model(prepare().getAbsolutePath())){
            while(!ended){
                if(!unlocked()){
                    update("Paused until you unlock");
                    Thread.sleep(400);continue;
                }
                final int token=generation;
                try(WakeEngine engine=new WakeEngine(model,new WakeEngine.Events(){
                    public void listening(boolean awake){
                        update(awake?"Listening for your command…":"Say “Hey Tapwing”");
                        if(awake)ui.post(()->{if(!ended&&token==generation&&unlocked())
                            Toast.makeText(Listening.this,"Listening…",Toast.LENGTH_SHORT).show();});
                    }
                    public void missed(){
                        ui.post(()->{
                            if(!ended&&instance==Listening.this&&generation==token&&unlocked())
                                Toast.makeText(Listening.this,"No clear command. Try “Hey Tapwing, open YouTube”.",Toast.LENGTH_LONG).show();
                        });
                    }
                    public void heard(String s){
                        ui.post(()->{
                            WingService wing=WingService.instance;
                            if(!ended&&instance==Listening.this&&generation==token&&wing!=null&&wing.live&&unlocked())wing.spoken(s);
                        });
                    }
                })){
                    int min=AudioRecord.getMinBufferSize(WakeEngine.RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
                    if(min<=0)throw new IOException("PCM unavailable");
                    AudioRecord mic=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,WakeEngine.RATE,
                        AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min*2,96000));
                    short[] frame=new short[1600];
                    try{
                        if(ended||generation!=token||!unlocked())continue;
                        mic.startRecording();
                        if(mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException("mic");
                        update("Say “Hey Tapwing”");
                        while(!ended&&generation==token&&unlocked()){
                            int got=mic.read(frame,0,frame.length);
                            if(got<=0)throw new IOException("mic stopped");
                            if(!ended&&generation==token)engine.feed(frame,got);
                        }
                    }finally{
                        Arrays.fill(frame,(short)0);mic.release();
                    }
                }
            }
        }catch(Exception|LinkageError e){failed("Voice stopped. Check microphone access and free space, then retry.");}
    }
    private File prepare() throws IOException {
        File base=getNoBackupFilesDir(),folder=new File(base,"vosk-model-small-en-us-0.15");
        File ready=new File(folder,"ready");
        if(ready.isFile())return folder;
        String root=folder.getCanonicalPath()+File.separator;
        try(ZipInputStream in=new ZipInputStream(new BufferedInputStream(getAssets().open("speech.zip")))){
            byte[] data=new byte[65536];
            ZipEntry entry;
            while((entry=in.getNextEntry())!=null){
                if(entry.isDirectory())continue;
                File target=new File(base,entry.getName());
                if(!target.getCanonicalPath().startsWith(root))throw new IOException("Invalid asset");
                File d=target.getParentFile();
                if(!d.isDirectory()&&!d.mkdirs())throw new IOException("Storage");
                try(FileOutputStream out=new FileOutputStream(target)){
                    int n;
                    while((n=in.read(data))!=-1){if(ended)throw new IOException("Cancelled");out.write(data,0,n);}
                }
            }
        }
        if(!new File(folder,"am/final.mdl").isFile()||!ready.createNewFile())throw new IOException("Model");
        return folder;
    }
    static void end(Context c){
        Listening current=instance;
        if(current!=null)current.ended=true;
        c.stopService(new Intent(c,Listening.class));
    }
    public void onDestroy(){
        ended=true;ui.removeCallbacksAndMessages(null);
        if(instance==this){instance=null;status="";}
        unregisterReceiver(lockEvents);
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
