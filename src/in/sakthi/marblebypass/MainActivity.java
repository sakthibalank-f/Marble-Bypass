package in.sakthi.marblebypass;

import android.app.Activity;
import android.app.StatusBarManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int MINT=0xff8fe7c4, INK=0xff101619, CARD=0xff1c272a,
        LIGHT=0xfff1f7f6, DIM=0xffb4c6c7, SOFT=0xff303f43, WARN=0xffffc28c;
    private LinearLayout root;
    private TextView mode, detail, amps, battery, context, tileNote;
    private Button start, restore, check, tile;
    private boolean active, waiting;
    private int state=-1;
    private final Handler handler=new Handler(Looper.getMainLooper());

    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color,int radius){
        GradientDrawable d=new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private <T extends View> T add(LinearLayout parent,T item,int margin){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(margin); parent.addView(item,lp); return item;
    }
    private TextView text(LinearLayout parent,String value,int size,int color,int top){
        TextView v=new TextView(this); v.setText(value); v.setTextSize(size);
        v.setTextColor(color); v.setIncludeFontPadding(false); v.setLineSpacing(dp(2),1);
        if(size>=20)v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return add(parent,v,top);
    }
    private Button button(String title,boolean primary,View.OnClickListener listener){
        Button b=new Button(this);
        b.setText(title); b.setAllCaps(false); b.setTextSize(16); b.setMinHeight(dp(54));
        b.setPadding(dp(16),dp(12),dp(16),dp(12)); b.setTextColor(primary?INK:LIGHT);
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33808080),
            bg(primary?MINT:SOFT,28),null));
        b.setFilterTouchesWhenObscured(true); b.setOnClickListener(listener);
        return add(root,b,12);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if((event.getFlags() & (MotionEvent.FLAG_WINDOW_IS_OBSCURED |
            MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED))!=0)return false;
        return super.dispatchTouchEvent(event);
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        getWindow().setDecorFitsSystemWindows(false);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            Insets z=i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            v.setPadding(z.left,z.top,z.right,z.bottom);return i;
        });
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22),dp(20),dp(22),dp(30));scroll.addView(root);
        setContentView(scroll);
        text(root,"Marble Bypass",30,LIGHT,0);
        LinearLayout panel=add(root,new LinearLayout(this),22);
        panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(21),dp(21),dp(21),dp(21));
        panel.setBackground(bg(CARD,26));
        text(panel,"BATTERY CURRENT",12,DIM,0).setLetterSpacing(.11f);
        amps=text(panel,"—",40,LIGHT,6);
        battery=text(panel,"Reading battery…",15,DIM,5);
        View line=add(panel,new View(this),18);line.setBackgroundColor(SOFT);line.getLayoutParams().height=dp(1);
        mode=text(panel,"Status unchecked",21,MINT,16);
        mode.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        detail=text(panel,"Check root access and SELinux before switching.",15,DIM,7);
        check=button("Check access",true,v->request(Controller.Action.CHECK));
        start=button("Enable bypass",true,v->request(Controller.Action.ENABLE));
        restore=button("Resume charging",false,v->request(Controller.Action.RESUME));
        context=text(root,"",14,DIM,14);
        tile=button("Add Quick Settings tile",false,v->addTile());
        tileNote=text(root,"",14,DIM,6);
        text(root,"Root access",18,LIGHT,22);
        text(root,"This app checks SELinux and reads smart_chg. Only a button or tile tap can write 3 (pause) or 2 (resume). KernelSU may grant wider access.",14,DIM,7);
        text(root,"A bypass request can remain active after you close the app. Resume charging when finished.",14,DIM,10);
        controls();
    }
    private void controls(){
        boolean ok=Controller.supported(), ready=Controller.ready(this);
        check.setText(ready?"Refresh status":"Check access");
        check.setEnabled(!waiting && ok);
        check.setAlpha(waiting||!ok?.45f:1f);
        start.setVisibility(ready?View.VISIBLE:View.GONE);
        restore.setVisibility(ready?View.VISIBLE:View.GONE);
        tile.setVisibility(ready?View.VISIBLE:View.GONE);
        start.setEnabled(!waiting && ok && state==0);
        restore.setEnabled(!waiting && ok);
        start.setAlpha(start.isEnabled()?1f:.45f);
        restore.setAlpha(restore.isEnabled()?1f:.45f);
        if(!ok){mode.setText("Unsupported device");detail.setText("Requires marble or marblein. No root request made.");}
    }
    private void request(Controller.Action action){
        if(waiting || !active)return;
        waiting=true;mode.setText(action==Controller.Action.CHECK?"Checking…":"Switching…");
        detail.setText("Waiting for root and verifying smart_chg.");
        context.setText("");controls();
        Controller.run(this,action,r->{
            if(isDestroyed()||isFinishing())return;
            waiting=false;state=r.mode;
            mode.setTextColor(state<0?WARN:MINT);
            mode.setText(state==2?"Bypass requested":state==0?"Bypass off":"Status unknown");
            detail.setText(state<0?r.message:state==2?"Check that battery current settles near zero.":"Normal charging is allowed by this control.");
            context.setText(state<0?"":"SELinux enforcing  ·  smart_chg = "+state+"\nRoot context  "+r.domain);
            controls();
        });
    }
    private void addTile(){
        try{
            getSystemService(StatusBarManager.class).requestAddTileService(
                new ComponentName(this,BypassTile.class),"Bypass charging",
                Icon.createWithResource(this,R.drawable.tile),getMainExecutor(),r->{
                    tileNote.setText(r==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
                        r==StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ?
                        "Tile added. Tap it to switch charging modes." :
                        "You can add Bypass charging from Quick Settings → Edit.");
                });
        }catch(RuntimeException e){tileNote.setText("Open Quick Settings → Edit → Bypass charging.");}
    }
    private final Runnable sample=new Runnable(){
        @Override public void run(){
            if(!active)return;
            BatteryManager bm=getSystemService(BatteryManager.class);
            int ua=bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
            amps.setText(ua==Integer.MIN_VALUE?"Unavailable":String.format(Locale.US,"%+.0f mA",ua/1000.0));
            Intent i=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if(i!=null){
                int p=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1), scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,100);
                int t=i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,-1000);
                battery.setText((p>=0&&scale>0?(p*100/scale)+"%   ·   ":"")+
                    (t>-1000?String.format(Locale.US,"%.1f °C   ·   ",t/10.0):"")+
                    (i.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)>0?"Plugged in":"Unplugged"));
            }
            handler.postDelayed(this,2000);
        }
    };
    @Override protected void onResume(){
        super.onResume();active=true;sample.run();
        if(!waiting && Controller.ready(this) && !Controller.busy.get())request(Controller.Action.CHECK);
    }
    @Override protected void onPause(){
        active=false;handler.removeCallbacks(sample);super.onPause();
    }
}
