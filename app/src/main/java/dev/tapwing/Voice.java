package dev.tapwing;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import java.util.ArrayList;

public class Voice extends Activity {
    private int token;
    protected void onCreate(Bundle b){
        super.onCreate(b);
        token=getIntent().getIntExtra("token",-1);
        if(b!=null) return;
        Intent request=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
            .putExtra(RecognizerIntent.EXTRA_PROMPT,"Say a command for Tapwing");
        try { startActivityForResult(request,5); }
        catch(RuntimeException ex){ done("", "Speech unavailable. Type a command."); }
    }
    protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        ArrayList<String> words=result==RESULT_OK && data!=null?data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS):null;
        done(words==null||words.isEmpty()?"":words.get(0),"Check your words, then choose Run.");
    }
    private void done(String phrase,String hint){
        finishAndRemoveTask();
        if(WingService.instance!=null)WingService.instance.voiceResult(token,phrase,hint);
    }
}
