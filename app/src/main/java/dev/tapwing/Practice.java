package dev.tapwing;
import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
import static dev.tapwing.Ui.*;
public class Practice extends Activity {
    protected void onCreate(Bundle b){
        super.onCreate(b);
        LinearLayout l=page(this);
        header(this,l,"Practice");
        add(l,text(this,"A safe place to try",26,ink,true),28);
        add(l,text(this,"Start a session on the home screen. Here, tap the wing and ask “Change my picture”. Then choose a suggestion and check the highlight.",16,muted,false),10);
        final TextView result=add(l,text(this,"These controls only change this demo.",15,green,true),20);
        result.setBackground(bg(this,mint,14)); pad(result,14,14);
        for(String name:new String[]{"Edit profile photo","Notifications","Language"}){
            add(l,button(this,name,white,purple,v->result.setText("You selected "+name+".")),10);
        }
        add(l,text(this,"Try typing",19,ink,true),22);
        add(l,text(this,"Select this field, then tell the wing “Type Hello”.",15,muted,false),6);
        EditText note=add(l,new EditText(this),10);
        note.setHint("Practice note"); note.setSingleLine(); note.setBackground(bg(this,white,14));pad(note,14,16);
        add(l,button(this,"Save draft",purple,white,v->result.setText("Demo only. Nothing was saved.")),12);
        add(l,button(this,"Go back",pale,purple,v->finish()),12);
    }
}
