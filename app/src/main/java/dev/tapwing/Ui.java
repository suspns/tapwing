package dev.tapwing;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.view.*;
import android.widget.*;

final class Ui {
    static final int ink=0xff1d1938,purple=0xff5234cc,muted=0xff585772,
        paper=0xfff7f7fc,pale=0xffeae7ff,white=0xffffffff,green=0xff116348,
        mint=0xffbdffe2,red=0xffa53148;
    static int dp(Context c,int n){ return Math.round(c.getResources().getDisplayMetrics().density*n); }
    static GradientDrawable bg(Context c,int color,int r) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(c,r)); return d;
    }
    static void pad(View v,int x,int y) {
        int a=dp(v.getContext(),x),b=dp(v.getContext(),y); v.setPadding(a,b,a,b);
    }
    static LinearLayout box(Context c,boolean row) {
        LinearLayout l=new LinearLayout(c);l.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(row) l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    static <T extends View> T add(LinearLayout l,T v,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=dp(l.getContext(),top); l.addView(v,p); return v;
    }
    static void flex(LinearLayout l,View v,int weight,int margin){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,weight);
        p.setMarginStart(dp(l.getContext(),margin)); l.addView(v,p);
    }
    static TextView text(Context c,String s,int size,int color,boolean bold){
        TextView t=new TextView(c); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",0));
        t.setLineSpacing(0,1.09f);
        return t;
    }
    static TextView button(Context c,String s,int color,int fg,View.OnClickListener click){
        TextView b=text(c,s,15,fg,true); b.setGravity(Gravity.CENTER); pad(b,14,10);
        b.setMinHeight(dp(c,48)); b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x225234cc),bg(c,color,16),null));
        b.setOnClickListener(click); b.setFocusable(true);
        b.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(host,info); info.setClassName("android.widget.Button");
            }
        });
        return b;
    }
    static LinearLayout page(Activity a){
        if(Build.VERSION.SDK_INT<35) a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        ScrollView sc=new ScrollView(a); sc.setFillViewport(true); sc.setBackgroundColor(paper);
        LinearLayout l=box(a,false);
        sc.addView(l); pad(l,22,26);
        if(Build.VERSION.SDK_INT>=35) sc.setOnApplyWindowInsetsListener((v,i)->{
            Insets r=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(r.left,r.top,r.right,r.bottom);return i;
        });
        a.setContentView(sc); return l;
    }
    static LinearLayout header(Activity c,LinearLayout l,String title) {
        LinearLayout h=add(l,box(c,true),0);
        ImageView icon=new ImageView(c); icon.setImageResource(R.drawable.wing);
        h.addView(icon,dp(c,36),dp(c,36));
        flex(h,text(c,title,22,ink,true),1,10); return h;
    }
    static void example(LinearLayout l,String command,String caption){
        Context c=l.getContext();
        LinearLayout line=add(l,box(c,false),10); pad(line,16,12); line.setBackground(bg(c,white,16));
        add(line,text(c,command,17,ink,true),0);add(line,text(c,caption,14,muted,false),3);
    }
    static class Flight extends View {
        Flight(Context c) {super(c);}
        protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight(); Paint p=new Paint(3);
            p.setShader(new LinearGradient(0,h,w,0,purple,0xff886aff,Shader.TileMode.CLAMP));
            c.drawRoundRect(0,0,w,h,h*.18f,h*.18f,p);
            p.setShader(null);
            c.save(); c.clipRect(0,h*.18f,w,h*.82f);
            p.setColor(0x45ffffff);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(h*.008f);
            for(int i=0;i<5;i++) c.drawCircle(w*.8f,h*.36f,h*(.35f+.115f*i),p);
            c.restore();
            c.scale(h/100f,h/100f);
            float x=w*100/h;
            p.setColor(mint);p.setStrokeWidth(1.6f);p.setPathEffect(new DashPathEffect(new float[]{4,4},0));
            Path trail=new Path(); trail.moveTo(8,69); trail.cubicTo(x*.48f,100,x*.56f,16,x*.38f,38);
            trail.cubicTo(x*.23f,58,x*.44f,94,x-58,52); c.drawPath(trail,p);
            p.setPathEffect(null); p.setStyle(Paint.Style.FILL);
            c.translate(x-90,0);
            polygon(c,p,white,2,37,74,15,28,47);
            polygon(c,p,0xffb8adff,28,47,74,15,28,68);
            polygon(c,p,mint,34,52,74,15,52,78);
            c.translate(90-x,0);
            for(int i=0;i<3;i++){
                float sx=i==0?23:i==1?x*.6f:x*.25f,sy=i==0?30:i==1?76:53;
                p.setColor(white); c.drawOval(sx-1,sy-5,sx+1,sy+5,p); c.drawOval(sx-5,sy-1,sx+5,sy+1,p);
            }
        }
        void polygon(Canvas c,Paint p,int color,float... f){
            p.setColor(color);Path shape=new Path();shape.moveTo(f[0],f[1]);
            for(int j=2;j<f.length;j+=2) shape.lineTo(f[j],f[j+1]); shape.close();c.drawPath(shape,p);
        }
    }
}
