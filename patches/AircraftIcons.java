package tw.skyradar.ar;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.util.EnumMap;

/** Original lightweight vector silhouettes, schematic rather than scale drawings. */
final class AircraftIcons {
    private static final EnumMap<AircraftIconType,Path> SHAPES=new EnumMap<>(AircraftIconType.class);
    private static final Paint PAINT=new Paint(Paint.ANTI_ALIAS_FLAG);
    static {
        // body length/width, wing half-span, root, sweep, tip chord, tail span, engine count, nacelle positions and size.
        put(AircraftIconType.B748,49,5.7f,45,-8,15,3,18,4,16,32,3.2f,8.8f,false,true,false);
        put(AircraftIconType.B747,47,6.3f,43,-8,17,4,17,4,15,30,3.4f,9,false,true,false);
        put(AircraftIconType.A380,45,7.6f,49,-8,11,4,19,4,18,35,3.8f,9,false,true,false);
        put(AircraftIconType.A340,49,5.0f,40,-8,16,3,16,4,14,28,2.7f,8,false,false,false);
        put(AircraftIconType.A350,48,6.0f,45,-9,12,3,17,2,20,0,4.1f,10,false,true,false);
        put(AircraftIconType.B787,45,5.8f,47,-9,17,2,16,2,19,0,4.0f,10,false,true,false);
        put(AircraftIconType.B777,49,6.2f,44,-8,13,4,17,2,20,0,4.5f,11,false,false,false);
        put(AircraftIconType.A330,46,5.8f,41,-8,14,4,17,2,17,0,3.7f,9,false,true,false);
        put(AircraftIconType.B767,45,5.7f,38,-8,13,4,16,2,16,0,3.5f,9,false,false,false);
        put(AircraftIconType.B757,49,4.2f,34,-10,13,3,14,2,15,0,3.0f,9,false,true,false);
        put(AircraftIconType.A320,44,5.5f,36,-8,11,4,15,2,15,0,3.3f,8,false,true,false);
        put(AircraftIconType.B737,45,4.8f,37,-7,15,4,15,2,15,0,3.4f,8,false,true,false);
        put(AircraftIconType.A220,44,5.0f,39,-9,12,3,15,2,17,0,3.5f,8,false,false,false);
        put(AircraftIconType.DC10,46,6.5f,42,-8,14,4,16,3,18,0,3.8f,9,false,false,false);
        put(AircraftIconType.MD80,49,4.4f,35,-5,12,4,15,2,8,0,3.0f,8,true,false,false);
        put(AircraftIconType.EJET,45,4.8f,37,-8,10,3,14,2,15,0,3.0f,8,false,true,false);
        put(AircraftIconType.CRJ,49,4.1f,33,-6,13,3,15,2,8,0,2.8f,7,true,true,false);
        put(AircraftIconType.ATR,40,5.0f,46,-7,-3,6,16,2,18,0,3.0f,10,false,false,true);
        put(AircraftIconType.DASH8,46,4.8f,45,-8,-4,6,16,2,18,0,3.0f,11,false,false,true);
        put(AircraftIconType.LIGHT_TWIN,39,4.8f,43,-7,-2,7,16,2,17,0,3.3f,10,false,false,true);
        put(AircraftIconType.LIGHT_SINGLE,39,4.7f,45,-7,-3,7,16,1,0,0,3.0f,8,false,false,true);
        put(AircraftIconType.GENERIC,46,5.0f,40,-8,12,4,16,0,0,0,0,0,false,false,false);
        SHAPES.put(AircraftIconType.HELI,helicopter());
    }
    private static void union(Path dst,Path part){dst.op(part,Path.Op.UNION);}
    private static Path poly(float... xy){
        Path p=new Path();p.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);p.close();return p;
    }
    private static Path rounded(float l,float t,float r,float b,float radius){
        Path p=new Path();p.addRoundRect(new RectF(l,t,r,b),radius,radius,Path.Direction.CW);return p;
    }
    private static void put(AircraftIconType kind,float len,float body,float span,float root,float sweep,float tipChord,float tail,
                            int engines,float inner,float outer,float engineW,float engineL,boolean rear,boolean winglet,boolean prop){
        Path p=new Path();
        // Positive Y is aft. A rounded nose and tapered tail, with proportions specific to the family.
        p.moveTo(0,-len);p.cubicTo(-body*.85f,-len,-body,-len*.84f,-body,-len*.66f);
        p.lineTo(-body,len*.52f);p.quadTo(-body*.9f,len*.77f,-body*.25f,len);p.quadTo(0,len+1,body*.25f,len);
        p.quadTo(body*.9f,len*.77f,body,len*.52f);p.lineTo(body,-len*.66f);p.cubicTo(body,-len*.84f,body*.85f,-len,0,-len);p.close();
        for(int side:new int[]{-1,1}){
            float tipY=root+sweep;
            union(p,poly(side*(body*.7f),root,side*span,tipY,side*(span-(winglet?1:2)),tipY+tipChord,side*(body*.75f),root+17));
            if(winglet)union(p,poly(side*(span-3),tipY+2,side*span,tipY-4,side*span,tipY+tipChord,side*(span-3),tipY+tipChord+1));
            float tailRoot=len*.60f;
            union(p,poly(side*body*.55f,tailRoot,side*tail,len*.83f,side*(tail-1),len*.93f,side*body*.45f,len*.86f));
            if(engines>=2){
                float ey=rear?len*.42f:root+(sweep*inner/span)-engineL*.30f;
                union(p,rounded(side*inner-engineW,ey-engineL,side*inner+engineW,ey+engineL,engineW));
                if(prop)union(p,rounded(side*inner-8,ey-engineL-2,side*inner+8,ey-engineL+1.7f,1.3f));
            }
            if(engines==4){
                float ey=root+(sweep*outer/span)-engineL*.30f;
                union(p,rounded(side*outer-engineW*.9f,ey-engineL,side*outer+engineW*.9f,ey+engineL,engineW*.9f));
            }
        }
        if(engines==3)union(p,rounded(-body*.53f,len*.35f,body*.53f,len*.87f,2));
        if(engines==1&&prop)union(p,rounded(-12,-len-2,12,-len+2,1.7f));
        SHAPES.put(kind,p);
    }
    private static Path helicopter(){
        Path p=rounded(-7,-30,7,17,7);
        union(p,poly(-3,13,-1,47,4,47,4,13));
        union(p,rounded(-8,40,12,45,2));
        union(p,rounded(-43,-8,43,-3,2));
        union(p,rounded(-3,-46,3,36,2));
        return p;
    }
    /** UI-thread drawing only; immutable paths are built once and reused. */
    static void draw(Canvas c,float x,float y,float size,AircraftIconType kind,int color){
        Path p=SHAPES.get(kind);if(p==null)p=SHAPES.get(AircraftIconType.GENERIC);
        c.save();c.translate(x,y);c.scale(size/100f,size/100f);
        PAINT.setStrokeJoin(Paint.Join.ROUND);PAINT.setStrokeCap(Paint.Cap.ROUND);PAINT.setStyle(Paint.Style.STROKE);
        PAINT.setColor(0xdf071824);PAINT.setStrokeWidth(5.2f);c.drawPath(p,PAINT);
        PAINT.setStyle(Paint.Style.FILL);PAINT.setColor(color);c.drawPath(p,PAINT);
        c.restore();
    }
}
