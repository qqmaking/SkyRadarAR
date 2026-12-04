#!/usr/bin/env python3
"""2.1.0: Add a live 3D globe to the verified 2.0.7 build, without replacing AR."""
from pathlib import Path
import shutil
root=Path("SkyRadarAR")
java=root/"app/src/main/java/tw/skyradar/ar"
assets=root/"app/src/main/assets"
def rep(s,old,new):
    if s.count(old)!=1:raise RuntimeError("Patch mismatch: "+old[:120])
    return s.replace(old,new,1)
for name in ("GlobeMath.java","GlobeLand.java","FlightGlobeView.java"):
    shutil.copyfile("patches/"+name,java/name)
shutil.copyfile("patches/GlobeMathTest.java",root/"tests/GlobeMathTest.java")
shutil.copyfile("patches/globe_land_025.txt",assets/"globe_land_025.txt")
p=java/"MainActivity.java"
s=p.read_text(encoding="utf-8")
s=rep(s,'addButton(tabs,button("附近航班",this::showNearby));','addButton(tabs,button("附近航班",this::showNearby));addButton(tabs,button("3D 地球",this::showGlobe));')
s=rep(s,'private void showNearby(){','''private Dialog globeDialog;
    private void showGlobe(){
        if(globeDialog!=null&&globeDialog.isShowing())return;
        Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(0xff081924);layout.setPadding(dp(10),dp(10),dp(10),dp(8));
        LinearLayout top=row();
        TextView heading=text("3D 球形地球",19,WHITE,true);
        top.addView(heading,new LinearLayout.LayoutParams(0,-2,1));top.addView(button("返回 AR",dialog::dismiss));layout.addView(top);
        layout.addView(text("拖曳旋轉 · 雙指縮放 · 點飛機查看航班",12,MUTED,false));
        TextView summary=text("共用附近 ADS-B 航班資料",12,MINT,false);
        summary.setMinLines(3);summary.setMaxLines(4);
        FlightGlobeView view=new FlightGlobeView(this,new FlightGlobeView.Source(){
            public List<Flights.Aircraft> planes(){return MainActivity.this.planes;}
            public Flights.Aircraft selected(){return MainActivity.this.selected;}
            public Flights.Info info(Flights.Aircraft a){return infoCache.get(key(a));}
            public Location location(){return fix;}
            public void select(Flights.Aircraft a){MainActivity.this.select(a,true);}
            public void summary(String s){if(!s.contentEquals(summary.getText()))summary.setText(s);}
        });
        LinearLayout controls=row();
        addButton(controls,button("全球",view::global));addButton(controls,button("我的位置",view::focusUser));addButton(controls,button("選中航班",view::focusFlight));
        layout.addView(controls);
        layout.addView(view,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout lower=row();addButton(lower,button("＋",()->view.zoomBy(1.5)));addButton(lower,button("－",()->view.zoomBy(1/1.5)));layout.addView(lower);
        layout.addView(summary);
        layout.addView(text("青綠虛線：5 分鐘航向預估｜淡藍：目的地大圓示意（非實際航管計畫）\\n地理輪廓：Natural Earth 1:110m（公共領域）。僅顯示已載入的附近航班，不是全球航班資料庫。",10,MUTED,false));
        dialog.setContentView(layout);globeDialog=dialog;
        closeCamera();cameraStatus="地球模式 · 鏡頭暫停";sky.setVisibility(View.INVISIBLE);
        dialog.setOnDismissListener(d->{view.dispose();globeDialog=null;if(!isDestroyed()&&!isFinishing()){sky.setVisibility(View.VISIBLE);if(active&&!radar)openCamera();sky.invalidate();}});
        dialog.show();
        if(dialog.getWindow()!=null){dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xff081924));dialog.getWindow().setLayout(-1,-1);}
    }
    private void showNearby(){''')
s=rep(s,"if(!active||radar||camera!=null||preview==null||!preview.isAvailable())return;","if(!active||radar||globeDialog!=null||camera!=null||preview==null||!preview.isAvailable())return;")
s=rep(s,"@Override protected void onDestroy(){visionWorker.execute","@Override protected void onDestroy(){if(globeDialog!=null)globeDialog.dismiss();visionWorker.execute")
p.write_text(s,encoding="utf-8")
p=root/"app/build.gradle"
s=p.read_text()
s=rep(s,"versionCode 9","versionCode 10")
s=rep(s,"versionName '2.0.7'","versionName '2.1.0'")
p.write_text(s)
print("Applied 2.1.0 live native spherical Earth, preserving 2.0.7 AR and model features.")
