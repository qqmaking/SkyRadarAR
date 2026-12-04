#!/usr/bin/env python3
"""SkyRadar AR 2.0.3: offline AI detection and conservative ADS-B association."""
from pathlib import Path
import shutil
root=Path("SkyRadarAR")
java=root/"app/src/main/java/tw/skyradar/ar"
def replace(s,old,new):
    if s.count(old)!=1: raise RuntimeError("Patch mismatch: "+old[:150])
    return s.replace(old,new,1)
p=root/"app/build.gradle"
s=p.read_text()
s=replace(s,"versionCode 4","versionCode 5")
s=replace(s,"versionName '2.0.2'","versionName '2.0.3'")
s=replace(s,"versionCode 5","versionCode 5\n        ndk { abiFilters 'arm64-v8a' }")
s+="\nandroid { androidResources { noCompress += ['onnx'] } }\ndependencies { implementation 'com.microsoft.onnxruntime:onnxruntime-android:1.23.2' }\n"
p.write_text(s)
shutil.copyfile("patches/VisionEngine.java",java/"VisionEngine.java")
p=java/"MainActivity.java"
s=p.read_text(encoding="utf-8")
s=replace(s,"private android.content.SharedPreferences prefs;",'''private android.content.SharedPreferences prefs;
    private final ExecutorService visionWorker=Executors.newSingleThreadExecutor();
    private VisionEngine visionEngine;
    private VisionEngine.Frame visionFrame;
    private boolean visionBusy=false;
    private long nextVision=0;
    private int visionGeneration=0;
    private String visionStatus="AI 等待鏡頭",visualMatch="";
    private void invalidateVision(){visionGeneration++;visionFrame=null;visualMatch="";visionStatus="AI 暫停";}
    private void maybeVision(){
        if(!active||radar||camera==null||preview==null||!preview.isAvailable()||visionBusy||!prefs.getBoolean("visionEnabled",true))return;
        long now=SystemClock.elapsedRealtime();if(now<nextVision)return;
        boolean slow=false;
        if(Build.VERSION.SDK_INT>=29){
            PowerManager power=getSystemService(PowerManager.class);
            int thermal=power==null?0:power.getCurrentThermalStatus();
            if(thermal>=PowerManager.THERMAL_STATUS_CRITICAL){nextVision=now+5000;visionFrame=null;visionStatus="AI 過熱暫停";return;}
            slow=thermal>=PowerManager.THERMAL_STATUS_SEVERE;
        }
        int vw=preview.getWidth(),vh=preview.getHeight();
        if(vw<2||vh<2||sky==null)return;
        float scale=Math.min(1f,1280f/Math.max(vw,vh));
        Bitmap bitmap;
        try{bitmap=preview.getBitmap(Math.max(2,Math.round(vw*scale)),Math.max(2,Math.round(vh*scale)));}catch(Exception|OutOfMemoryError e){nextVision=now+3000;return;}
        if(bitmap==null)return;
        float top=header==null?0:header.getBottom()-sky.getTop(),bottom=card==null?sky.getHeight():card.getTop()-sky.getTop();
        float y=Math.max(top+dp(8),Math.min(bottom-dp(8),sky.getHeight()*.5f));
        float ax=(sky.getWidth()*.5f+sky.getLeft()-preview.getLeft())/vw;
        float ay=(y+sky.getTop()-preview.getTop())/vh;
        final float[] capturedPose=pose?matrix.clone():null;
        final int generation=visionGeneration;
        final boolean backup=prefs.getBoolean("visionBackup",true),thermalSlow=slow;
        visionBusy=true;nextVision=now+(slow?2500:650);
        visionWorker.execute(()->{
            VisionEngine.Frame result=null;
            try{if(visionEngine==null)visionEngine=new VisionEngine(this);
                result=visionEngine.detect(bitmap,capturedPose,now,ax,ay,backup,thermalSlow);
            }catch(Exception|LinkageError|OutOfMemoryError e){}
            finally{bitmap.recycle();}
            final VisionEngine.Frame frame=result;
            main.post(()->{
                visionBusy=false;
                if(isDestroyed()||generation!=visionGeneration||!active||radar)return;
                if(frame==null){visionFrame=null;visionStatus="AI 暫不可用";nextVision=SystemClock.elapsedRealtime()+10000;return;}
                visionFrame=frame;
                visionStatus=frame.status+" "+frame.detections.size()+"架 · "+frame.latency+"ms";
                nextVision=SystemClock.elapsedRealtime()+(thermalSlow?1800:Math.max(250,Math.min(1500,frame.latency/2)));
                if(sky!=null)sky.invalidate();
            });
        });
    }
''')
s=replace(s,"public void onSurfaceTextureUpdated(SurfaceTexture s){}","public void onSurfaceTextureUpdated(SurfaceTexture s){maybeVision();}")
s=replace(s,"private void closeCamera(){if(camera!=null)","private void closeCamera(){invalidateVision();if(camera!=null)")
s=replace(s,"@Override protected void onDestroy(){positions.shutdownNow();","@Override protected void onDestroy(){visionWorker.execute(()->{if(visionEngine!=null)visionEngine.close();});visionWorker.shutdown();positions.shutdownNow();")
s=replace(s,'compass+" · "+cameraStatus);','compass+" · "+cameraStatus+(radar||!prefs.getBoolean("visionEnabled",true)?"":"\\n"+visionStatus));')
s=replace(s,'technical.setText(type+(reg.isEmpty()?"":" · "+reg)+"\\n高度 "','technical.setText(type+(reg.isEmpty()?"":" · "+reg)+"\\n"+(!radar&&key(a).equals(visualMatch)?"影像＋ADS-B 位置相符（推定）":"ADS-B 航班座標（未經影像配對）")+"\\n高度 "')
s=replace(s,'scroll.addView(l);l.addView(text("搜尋範圍','''scroll.addView(l);CheckBox ai=new CheckBox(this);ai.setText("本機 AI 飛機偵測（RTMDet-tiny）");ai.setChecked(prefs.getBoolean("visionEnabled",true));l.addView(ai);CheckBox backup=new CheckBox(this);backup.setText("RF-DETR Nano 高精度備援（較耗電）");backup.setChecked(prefs.getBoolean("visionBackup",true));l.addView(backup);l.addView(text("模型只辨識飛機物體；航班和機型依 ADS-B 配對。小型遠距離目標可能漏辨。",12,MUTED,false));l.addView(text("搜尋範圍''')
s=replace(s,'prefs.edit().putInt("radius",radius).putString("fareKey"','prefs.edit().putBoolean("visionEnabled",ai.isChecked()).putBoolean("visionBackup",backup.isChecked()).putInt("radius",radius).putString("fareKey"')
s=replace(s,'nextFetch=0;updateCard();}).show();}','invalidateVision();nextVision=0;nextFetch=0;updateCard();}).show();}')
s=replace(s,'        SkyView(){super(MainActivity.this);','''        private final class VisionChoice {boolean near;Flights.Aircraft plane;}
        private VisionChoice drawVision(Canvas c,float w,float top,float bottom,float cx,float aimY){
            VisionChoice choice=new VisionChoice();visualMatch="";
            VisionEngine.Frame frame=visionFrame;
            if(!prefs.getBoolean("visionEnabled",true)||frame==null||!pose||!frame.fresh(matrix,SystemClock.elapsedRealtime())||preview==null)return choice;
            int vw=preview.getWidth(),vh=preview.getHeight();
            if(vw<1||vh<1)return choice;
            float px=preview.getLeft()-getLeft(),py=preview.getTop()-getTop();
            Set<String> claimed=new HashSet<>();
            double bestAim=Double.POSITIVE_INFINITY;
            for(VisionEngine.Detection d:frame.detections){
                float l=px+d.l*vw,t=py+d.t*vh,r=px+d.r*vw,b=py+d.b*vh;
                float x=(l+r)*.5f,y=(t+b)*.5f;
                if(x<0||x>w||y<top||y>bottom)continue;
                Hit best=null;double first=Double.POSITIVE_INFINITY,second=Double.POSITIVE_INFINITY;
                if(fx>0&&fy>0&&accuracy!=SensorManager.SENSOR_STATUS_UNRELIABLE&&fix!=null&&fix.getAccuracy()<200){
                    for(Hit hit:hits){
                        double delta=Math.toDegrees(Math.atan(Math.hypot((hit.x-x)/fx,(hit.y-y)/fy)));
                        if(delta<first){second=first;first=delta;best=hit;}else if(delta<second)second=delta;
                    }
                }
                boolean matched=best!=null&&first<=3&&second-first>=1.3&&!claimed.contains(key(best.plane));
                String name=matched?best.plane.label()+" · 影像配對":"AI 飛機 · 航班待確認";
                if(matched){claimed.add(key(best.plane));if(selected!=null&&key(selected).equals(key(best.plane)))visualMatch=key(best.plane);}
                int color=matched?MINT:0xffffd36a;
                float cl=Math.max(1,l),ct=Math.max(top,t),cr=Math.min(w-1,r),cb=Math.min(bottom,b);
                p.setStyle(Paint.Style.STROKE);p.setColor(color);p.setStrokeWidth(dp(2));c.drawRect(cl,ct,cr,cb,p);p.setStyle(Paint.Style.FILL);
                label(c,name+" "+Math.round(d.score*100)+"%",Math.max(dp(3),Math.min(w-dp(150),cl)),Math.max(top+dp(14),ct-dp(4)),color,11);
                if(matched)line(c,x,y,best.x,best.y,color);
                double aim=fx>0&&fy>0?Math.toDegrees(Math.atan(Math.hypot((x-cx)/fx,(y-aimY)/fy))):99;
                if(aim<=7&&aim<bestAim){bestAim=aim;choice.near=true;choice.plane=matched?best.plane:null;}
            }
            return choice;
        }
        SkyView(){super(MainActivity.this);''')
s=replace(s,"if(!pinned&&nearest!=null&&accuracy",'''VisionChoice visual=drawVision(c,w,top,bottom,cx,aimY);
                if(visual.near)nearest=visual.plane;
                if(!pinned&&nearest!=null&&accuracy''')
p.write_text(s,encoding="utf-8")
print("Applied SkyRadar AR 2.0.3 vision model integration.")
