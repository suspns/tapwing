package dev.tapwing;

import android.app.SearchManager;
import android.content.*;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.KeyEvent;
import android.view.accessibility.*;
import java.util.*;

final class Playback {
    private static final String YT="com.google.android.youtube",SP="com.spotify.music";
    private final WingService owner;
    private final Handler handler;
    private final AudioManager audio;
    private String pkg,query;
    private boolean entered;
    private long deadline;
    private int epoch;
    Playback(WingService service,Handler h){
        owner=service;handler=h;audio=service.getSystemService(AudioManager.class);
    }
    private boolean open(Intent i) {
        try{owner.startActivity(i.setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return true;}
        catch(ActivityNotFoundException|SecurityException e){return false;}
    }
    void start(HandsFree request,int id){
        epoch=id;entered=false;deadline=SystemClock.elapsedRealtime()+22000;
        switch(request.op){
            case PAUSE:key(KeyEvent.KEYCODE_MEDIA_PAUSE);return;
            case RESUME:key(KeyEvent.KEYCODE_MEDIA_PLAY);return;
            case NEXT:key(KeyEvent.KEYCODE_MEDIA_NEXT);return;
            case PREVIOUS:key(KeyEvent.KEYCODE_MEDIA_PREVIOUS);return;
            default:break;
        }
        boolean youtube=request.op==HandsFree.Op.YOUTUBE;
        pkg=youtube?YT:SP;
        query=request.query.isEmpty()?HandsFree.surprise():request.query;
        if(youtube){
            Uri results=new Uri.Builder().scheme("https").authority("www.youtube.com")
                .path("/results").appendQueryParameter("search_query",query).build();
            if(!open(new Intent(Intent.ACTION_VIEW,results))&&!open(new Intent(Intent.ACTION_SEARCH).putExtra(SearchManager.QUERY,query))){
                owner.tell("YouTube search unavailable. Check the YouTube app.");return;
            }
            owner.tell("YouTube • "+(query.equals("mrbeast")?"MrBeast":query));
            if(request.play)waitForRow(0);
            return;
        }
        owner.tell((request.query.isEmpty()?"Random pick • ":"Spotify • ")+query);
        if(request.play){
            Intent direct=new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
                .putExtra(MediaStore.EXTRA_MEDIA_FOCUS,"vnd.android.cursor.item/audio")
                .putExtra(MediaStore.EXTRA_MEDIA_TITLE,query)
                .putExtra(SearchManager.QUERY,query);
            if(open(direct)){
                handler.postDelayed(()->owner.mediaCheck(epoch,()->{
                    if(!active()||audio.isMusicActive())return;
                    AccessibilityNodeInfo n=owner.getRootInActiveWindow();
                    if(n!=null&&SP.contentEquals(String.valueOf(n.getPackageName())))
                        handler.post(()->{if(active())spotifySearch(true);});
                }),3900);
                return;
            }
        }
        spotifySearch(request.play);
    }
    private void spotifySearch(boolean play){
        if(!open(new Intent(Intent.ACTION_VIEW,Uri.parse("spotify:search:"+Uri.encode(query))))){
            owner.tell("Spotify search unavailable. Check the Spotify app.");return;
        }
        if(play)waitForRow(0);
    }
    private void key(int code){
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
        audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));
    }
    private boolean active(){
        return owner.ok(epoch)&&!Thread.currentThread().isInterrupted()
            && SystemClock.elapsedRealtime()<deadline;
    }
    private void info(String message){
        handler.post(()->{if(owner.ok(epoch))owner.tell(message);});
    }
    private void waitForRow(int attempt){
        handler.postDelayed(()->owner.mediaCheck(epoch,()->{
            if(!active())return;
            try {
                AccessibilityNodeInfo root=owner.getRootInActiveWindow();
                if(root!=null&&pkg.contentEquals(String.valueOf(root.getPackageName()))){
                    entered=true;
                    budget=300;
                    Hit found=find(root,null,0);
                    if(found!=null){
                        // Fresh lookup protects against resorted results and app switches.
                        AccessibilityNodeInfo fresh=owner.getRootInActiveWindow();
                        if(fresh==null||!pkg.contentEquals(String.valueOf(fresh.getPackageName()))){
                            info("Screen changed. Select a result manually.");return;
                        }
                        budget=300;
                        Hit again=find(fresh,null,0);
                        if(again!=null&&active()&&again.target.equals(found.target)&&again.label.equals(found.label)&&
                                again.target.performAction(AccessibilityNodeInfo.ACTION_CLICK))return;
                    }
                }else if(entered)return;
                else if(attempt==6){
                    info(pkg.equals(YT)?"YouTube not detected. Try Test YouTube in Tapwing.":"Spotify not detected. Check the Spotify app.");
                    return;
                }
                if(active()&&attempt<25)waitForRow(attempt+1);
                else info("No clear media match. Choose a result on screen.");
            }catch(RuntimeException ex){info("Select the result in the app.");}
        }),attempt==0?950:750);
    }
    private int budget;
    private static final class Hit{
        AccessibilityNodeInfo target;String label;
        Hit(AccessibilityNodeInfo target,String label){this.target=target;this.label=label;}
    }
    private static String text(AccessibilityNodeInfo n){
        StringBuilder s=new StringBuilder();
        if(n.getText()!=null)s.append(n.getText());
        if(n.getContentDescription()!=null)s.append(' ').append(n.getContentDescription());
        return s.toString().trim();
    }
    private String rowInfo(AccessibilityNodeInfo target){
        StringBuilder s=new StringBuilder(text(target));
        if(target.getViewIdResourceName()!=null)s.append(' ').append(target.getViewIdResourceName());
        for(int i=0;i<Math.min(10,target.getChildCount());i++){
            AccessibilityNodeInfo child=target.getChild(i);
            if(child!=null&&!child.isEditable()&&!child.isPassword()&&child.isVisibleToUser()&&!child.isClickable())
                s.append(' ').append(text(child));
        }
        return s.toString();
    }
    private Hit find(AccessibilityNodeInfo node,AccessibilityNodeInfo clickable,int depth){
        if(Thread.currentThread().isInterrupted()||node==null||budget--<=0||depth>30||node.isPassword()||node.isEditable()||
            !pkg.contentEquals(String.valueOf(node.getPackageName())))return null;
        boolean visible=node.isVisibleToUser()&&node.isEnabled();
        if(node.isScrollable())clickable=null;
        if(visible&&node.isClickable()&&!node.isScrollable())clickable=node;
        if(visible&&clickable!=null){
            String s=text(node);
            if(!s.isEmpty()&&MediaRules.matches(pkg.equals(YT),query,s,rowInfo(clickable)))return new Hit(clickable,s);
        }
        for(int i=0;i<node.getChildCount()&&budget>0;i++){
            Hit found=find(node.getChild(i),clickable,depth+1);
            if(found!=null)return found;
        }
        return null;
    }
}
