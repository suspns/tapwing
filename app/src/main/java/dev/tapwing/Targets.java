package dev.tapwing;

import android.accessibilityservice.AccessibilityService;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.accessibility.*;
import java.util.*;
import static android.view.accessibility.AccessibilityNodeInfo.*;
import static dev.tapwing.Command.Kind.*;

/** Only look up the foreground application on request. Never cache live nodes for future actions. */
final class Targets {
    final String app;
    final int window;
    final List<Item> items=new ArrayList<>();
    private int budget=320;
    static final class Item {
        final Rect box=new Rect();
        final String name,id,path;
        final AccessibilityNodeInfo node;
        Item(AccessibilityNodeInfo n,String label,String route) {
            n.getBoundsInScreen(box);
            node=n; name=label; path=route;
            id=n.getClassName()+"|"+n.getViewIdResourceName();
        }
        boolean same(Item b){
            return box.equals(b.box)&&name.equals(b.name)&&path.equals(b.path)&&id.equals(b.id);
        }
    }
    static boolean protectedApp(String p){
        String key=p.toLowerCase(Locale.ROOT);
        return key.equals("android")||key.contains("systemui")||key.contains("permissioncontroller")
          ||key.contains("packageinstaller")||key.contains("settings")||key.contains("keyguard")
          ||key.contains("securitycenter")||key.contains("authenticator")||key.contains("password")
          ||key.contains("bank")||key.contains("wallet")||key.contains("paytm")||key.contains("phonepe")
          ||key.contains("com.google.android.apps.nbu.paisa")||key.contains("bitwarden");
    }
    static Targets read(AccessibilityService s,Command.Kind kind) {
        AccessibilityNodeInfo root=null;
        for(AccessibilityWindowInfo w:s.getWindows()) {
            int type=w.getType();
            if(type==AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY || type==AccessibilityWindowInfo.TYPE_INPUT_METHOD) continue;
            if(type!=AccessibilityWindowInfo.TYPE_APPLICATION) {
                if(w.isFocused()||w.isActive()) return null;
                continue;
            }
            if(w.isFocused()||w.isActive()){root=w.getRoot();break;}
        }
        if(root==null||root.getPackageName()==null||protectedApp(root.getPackageName().toString())) return null;
        return new Targets(root,kind);
    }
    private Targets(AccessibilityNodeInfo root,Command.Kind k) {
        app=root.getPackageName().toString(); window=root.getWindowId();
        visit(root,k,"0",0,null,"");
    }
    private void visit(AccessibilityNodeInfo n,Command.Kind k,String path,int depth,AccessibilityNodeInfo parent,String route){
        if(n==null || depth>32 || budget--<=0 || items.size()>=36 || n.isPassword()) return;
        if(n.isVisibleToUser() && n.isEnabled() && app.contentEquals(String.valueOf(n.getPackageName()))) {
            if(k==TYPE){
                if(n.isEditable() && n.isFocused() && n.getActionList().contains(AccessibilityAction.ACTION_SET_TEXT))
                    items.add(new Item(n,"Focused text field",path));
            } else if(k==DOWN||k==UP) {
                if(n.isScrollable()&&n.getActionList().contains(k==DOWN?AccessibilityAction.ACTION_SCROLL_FORWARD:AccessibilityAction.ACTION_SCROLL_BACKWARD))
                    items.add(new Item(n,"Scrollable area",path));
            } else {
                if(n.isClickable()){ parent=n;route=path; }
                if(parent!=null && !n.isEditable()){
                    CharSequence raw=n.getContentDescription();
                    if(raw==null||raw.length()==0) raw=n.getText();
                    if(raw!=null && raw.length()>0 && raw.length()<=90) {
                        String label=raw.toString().replaceAll("[\\p{Cc}\\p{Cf}]"," ").trim();
                        if(!Command.key(label).isEmpty()) {
                            Item x=new Item(parent,label,route);
                            boolean seen=false;
                            for(Item b:items) if(b.same(x)){seen=true;break;}
                            if(!seen&&!x.box.isEmpty())items.add(x);
                        }
                    }
                }
            }
        }
        for(int i=0;i<n.getChildCount() && budget>0 && items.size()<36;i++)
            visit(n.getChild(i),k,path+"."+i,depth+1,parent,route);
    }
    static boolean execute(AccessibilityService s,Command cmd,Targets old,Item item){
        Targets now=read(s,cmd.kind);
        if(now==null || now.window!=old.window || !now.app.equals(old.app))return false;
        for(Item target:now.items) if(target.same(item) && target.node.equals(item.node)){
            AccessibilityNodeInfo node=target.node;
            if(cmd.kind==TYPE) {
                Bundle args=new Bundle();
                args.putCharSequence(ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,cmd.arg);
                return node.performAction(ACTION_SET_TEXT,args);
            }
            if(cmd.kind==UP||cmd.kind==DOWN) return node.performAction(cmd.kind==DOWN?ACTION_SCROLL_FORWARD:ACTION_SCROLL_BACKWARD);
            return node.performAction(ACTION_CLICK);
        }
        return false;
    }
}
