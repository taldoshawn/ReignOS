// SPDX-License-Identifier: Apache-2.0
// Original ReignOS boot mark. All rendering happens on the JDK build host.
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.zip.*;
import javax.imageio.ImageIO;

public final class BootAnimation {
    static final int W=432, H=352, FPS=30, INTRO=90, CYCLE=54, SS=3;
    static final double TURN = Math.PI * 2;
    static final Color PAPER = new Color(0xf5f9fc);
    static double ease(double t) {
        double a=Math.max(0,Math.min(1,t));
        return a*a*a*(10+a*(6*a-15));
    }
    static Color alpha(int rgb, double opacity) {
        return new Color((Math.max(0,Math.min(255,(int)Math.round(opacity*255)))<<24)|rgb,true);
    }
    static LinearGradientPaint satin(float x,float y,float u,float v,int... rgb) {
        float[] stops=new float[rgb.length];
        Color[] palette=new Color[rgb.length];
        for (int i=0;i<rgb.length;i++) {
            stops[i]=(float)i/(rgb.length-1);
            palette[i]=new Color(rgb[i]);
        }
        return new LinearGradientPaint(x,y,u,v,stops,palette);
    }
    // The same silhouette drives the travelling highlight and the cut of the folds.
    static Path2D outline() {
        Path2D p=new Path2D.Double();
        p.moveTo(0,49);
        p.curveTo(-18,49,-36,51,-52,56);
        p.curveTo(-59,58,-63,55,-65,48);
        p.lineTo(-91,-37);
        p.curveTo(-93,-45,-87,-47,-82,-43);
        p.lineTo(-39,-10);
        p.curveTo(-35,-7,-32,-8,-30,-12);
        p.lineTo(-6,-62);
        p.curveTo(-3,-69,3,-69,6,-62);
        p.lineTo(30,-12);
        p.curveTo(32,-8,35,-7,39,-10);
        p.lineTo(82,-43);
        p.curveTo(87,-47,93,-45,91,-37);
        p.lineTo(65,48);
        p.curveTo(63,55,59,58,52,56);
        p.curveTo(36,51,18,49,0,49);
        p.closePath();
        return p;
    }
    // Arc-length sampling keeps the pen moving evenly across straight and curved segments.
    static final class Trace {
        final double[] x=new double[2048],y=new double[2048],length=new double[2048];
        int n;
        Trace(Path2D shape) {
            double[] c=new double[6];
            for (PathIterator it=shape.getPathIterator(null,.04);!it.isDone();it.next()) {
                if (it.currentSegment(c)==PathIterator.SEG_CLOSE) continue;
                x[n]=c[0];y[n]=c[1];
                if (n>0) length[n]=length[n-1]+Math.hypot(x[n]-x[n-1],y[n]-y[n-1]);
                n++;
            }
        }
        Path2D until(double k) {
            Path2D p=new Path2D.Double(); p.moveTo(x[0],y[0]);
            double d=length[n-1]*k;
            for (int j=1;j<n;j++) {
                double r=Math.min(1,(d-length[j-1])/(length[j]-length[j-1]));
                p.lineTo(x[j-1]+(x[j]-x[j-1])*r,y[j-1]+(y[j]-y[j-1])*r);
                if (r<1) break;
            }
            return p;
        }
    }
    static final Path2D MARK=outline();
    static final Trace EDGE=new Trace(MARK);
    static void pen(Graphics2D g,double t) {
        double k=.26*t+.74*(1-Math.cos(t*Math.PI))*.5;
        Path2D line=EDGE.until(k);
        Point2D head=line.getCurrentPoint();
        g.setStroke(new BasicStroke(1.55f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setPaint(satin(-84,35,70,-47,0x416782,0x8ef1df,0xf4fffa,0x8dc7fe));
        g.draw(line);
        g.setPaint(new RadialGradientPaint(head,21,new float[]{0,.2f,1},
                new Color[]{PAPER,alpha(0x69fbe7,.46),alpha(0x45afdc,0)}));
        g.fill(new Ellipse2D.Double(head.getX()-21,head.getY()-21,42,42));
        g.setColor(Color.WHITE);
        g.fill(new Ellipse2D.Double(head.getX()-2,head.getY()-2,4,4));
    }
    static void facet(Graphics2D g,Path2D p,Paint ramp) {
        g.setPaint(ramp);g.fill(p);
    }
    static void crown(Graphics2D target,double fold,double sweep,double phase) {
        Graphics2D g=(Graphics2D)target.create();
        g.clip(MARK);
        g.setPaint(satin(-44,-63,52,51,0xe1fffa,0x83f9da,0x21cbbf,0x0c8ba5,0x194571));
        g.fillRect(-100,-72,200,140);
        // A changing fold runs from the apex to the lower rim.
        double offset=30*(1-fold);
        Path2D back=new Path2D.Double();
        back.moveTo(0,-74);
        back.curveTo(2,-28,17+offset,2,62,62);
        back.lineTo(103,62);back.lineTo(103,-74);back.closePath();
        facet(g,back,satin(8,-70,34,39,0xf6fffc,0x99eddc,0x30a4af,0x073556));
        Path2D a=new Path2D.Double();
        a.moveTo(-98,-55); a.curveTo(-36,-7,-27+offset,11,57,58);
        a.lineTo(-100,66);a.closePath();
        facet(g,a,satin(-89,-43,-32,65,0xfffaff,0xcae1ff,0x83a4f8,0x415cba,0x162454));
        Path2D b=new Path2D.Double();
        b.moveTo(100,-60);b.curveTo(49,-11,20,18+offset,-68,58);
        b.lineTo(98,70);b.closePath();
        facet(g,b,satin(84,-44,44,62,0xf1fffc,0xb5fcf2,0x54e7d5,0x12b0be,0x16859e));
        Path2D front=new Path2D.Double();
        front.moveTo(-96,-53);
        front.curveTo(-77,23+offset,-21,52,72,57);
        front.lineTo(70,78);front.lineTo(-100,78);front.closePath();
        facet(g,front,satin(-62,-15,12,64,0xedfbff,0x9acfff,0x738de3,0x394899,0x182c66));
        Path2D wing=new Path2D.Double();
        wing.moveTo(96,-55);wing.curveTo(76,14+offset,41,42,-64,57);
        wing.lineTo(-62,70);wing.lineTo(100,70);wing.closePath();
        facet(g,wing,satin(99,-29,47,65,0xfaffff,0xbbf5ff,0x62e4f8,0x3398d8,0x15578e));
        g.setStroke(new BasicStroke(.85f));
        g.setColor(alpha(0xffffff,.63));g.draw(b);g.draw(wing);
        float x=(float)(-166+335*sweep);
        g.setPaint(new LinearGradientPaint(x-51,0,x+51,36,new float[]{0,.36f,.51f,.54f,1},
            new Color[]{alpha(0xffffff,0),alpha(0xffffff,.19),alpha(0xffffff,.52),
                        alpha(0xffffff,.24),alpha(0xffffff,0)}));
        g.fillRect(-100,-76,200,150);
        g.setColor(alpha(0xbaffff,.055*(1-Math.cos(phase+.7))));
        g.fillRect(-100,-76,200,150);
        g.dispose();
        target.setStroke(new BasicStroke(.75f));
        target.setColor(alpha(0xedffff,.58));target.draw(MARK);
    }
    static void baseline(Graphics2D g,double open,double phase) {
        Path2D p=new Path2D.Double();
        p.moveTo(-52,67);p.curveTo(-22,58,22,58,52,67);
        g.setStroke(new BasicStroke(6.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        Graphics2D slot=(Graphics2D)g.create();
        slot.clip(new Rectangle2D.Double(-58*open,51,116*open,26));
        slot.setPaint(satin(-52,55,53,58,0x657ac4,0x89d4fb,0xa4ffec,0x42bdbd));
        slot.draw(p);
        float x=(float)(-78+156*phase/TURN);
        slot.setPaint(new GradientPaint(x-18,0,alpha(0xffffff,0),x,0,alpha(0xffffff,1),true));
        slot.clip(new Rectangle2D.Double(x-18,51,36,26));slot.draw(p);slot.dispose();
    }
    // Seven hand-drawn glyphs. No installed fonts, font engine or external glyph artwork.
    static Shape[] letters() {
        Path2D r=new Path2D.Double();
        r.moveTo(0,34);r.lineTo(0,0);r.lineTo(13,0);
        r.curveTo(28,0,28,20,13,20);r.lineTo(0,20);
        r.moveTo(12,20);r.lineTo(23.5,34);
        Path2D e=new Path2D.Double();
        e.moveTo(31,21.5); e.lineTo(52,21.5);
        e.curveTo(52,6,30,6,30,22.5);e.curveTo(30,35.6,43,38.6,50.6,31);
        Path2D i=new Path2D.Double();
        i.moveTo(61,11.6); i.lineTo(61,34);
        Path2D g=new Path2D.Double();
        g.append(new Ellipse2D.Double(70.4,10.55,22,23.8),false);
        g.moveTo(92.4,11.4);g.lineTo(92.4,34);
        g.curveTo(92.4,46,80.5,48.3,72.7,42);
        Path2D n=new Path2D.Double();
        n.moveTo(103,11.6);n.lineTo(103,34);n.moveTo(103,21.2);
        n.curveTo(103,8,123.7,5.5,123.7,21);n.lineTo(123.7,34);
        Shape o=new Ellipse2D.Double(134,-.2,32,34.8);
        Path2D s=new Path2D.Double();
        s.moveTo(197,4);s.curveTo(189,-4,174.1,.1,174.1,8.8);
        s.curveTo(174.1,19.5,198,14.8,198,25.6);
        s.curveTo(198,35,182,38,173.2,29.8);
        return new Shape[]{r,e,i,g,n,o,s};
    }
    static final Shape[] TYPE=letters();
    static void word(Graphics2D target,double i) {
        for (int j=0;j<TYPE.length;j++) {
            double t=ease((i-45-2.5*j)/22);
            if (t==0) continue;
            Graphics2D g=(Graphics2D)target.create();
            g.translate(-124+((j-3)*(1-t)*3),83+22*(1-t));
            g.scale(1.25,1.25);
            g.setComposite(AlphaComposite.SrcOver.derive((float)t));
            g.setStroke(new BasicStroke(j<5?5.2f:3.25f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            g.setColor(j<5?PAPER:new Color(0xb3efe6));
            g.draw(TYPE[j]);
            if (j==2) g.fill(new Ellipse2D.Double(57.76,-2,6.48,6.48));
            g.dispose();
        }
    }
    static BufferedImage frame(int i) {
        BufferedImage high=new BufferedImage(W*SS,H*SS,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=high.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
        g.scale(SS,SS);g.translate(W*.5,H*.5);
        double move=ease((i-32)/31.0);
        double roll=TURN*((i-INTRO+CYCLE*2)%CYCLE)/CYCLE;
        double phase=i<INTRO ? TURN*(i-INTRO)/CYCLE : roll;
        Graphics2D mark=(Graphics2D)g.create();
        mark.translate(0,-39*move);
        double size=1.12-.12*move;
        mark.scale(size,size);
        double fill=ease((i-23)/20.0);
        if (i<42) {
            Graphics2D edge=(Graphics2D)mark.create();
            edge.setComposite(AlphaComposite.SrcOver.derive((float)((1-fill)*ease((i+1)/7.0))));
            pen(edge,Math.min(1,i/32.0));
            edge.dispose();
        }
        if (fill>0) {
            mark.setComposite(AlphaComposite.SrcOver.derive((float)fill));
            crown(mark,ease((i-22)/28.0),ease((i-37)/36.0),phase);
            baseline(mark,ease((i-42)/17.0),phase);
        }
        mark.dispose();
        word(g,i);
        g.dispose();
        BufferedImage low=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
        Graphics2D down=low.createGraphics();
        down.drawImage(high.getScaledInstance(W,H,Image.SCALE_AREA_AVERAGING),0,0,null);
        down.dispose();
        return low;
    }

    static BufferedImage trim(BufferedImage frame,StringBuilder offsets) {
        int left=W,top=H,right=0,bottom=0;
        for (int y=0;y<H;y++) for (int x=0;x<W;x++) {
            if ((frame.getRGB(x,y)&0xffffff)==0) continue;
            left=Math.min(left,x);right=Math.max(right,x);
            top=Math.min(top,y);bottom=Math.max(bottom,y);
        }
        if (left>right) throw new IllegalArgumentException("Blank frame");
        left=Math.max(0,(left-2)&~3);
        top=Math.max(0,(top-2)&~3);
        int width=Math.min(W,(right+6)&~3)-left;
        int height=Math.min(H,(bottom+6)&~3)-top;
        offsets.append(width).append("x").append(height).append("+")
            .append(left).append("+").append(top).append("\n");
        return frame.getSubimage(left,top,width,height);
    }
    static void add(ZipOutputStream zip,String name,byte[] bytes) throws IOException {
        CRC32 crc=new CRC32();
        crc.update(bytes);
        ZipEntry entry=new ZipEntry(name);
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(bytes.length);
        entry.setCrc(crc.getValue());
        entry.setTimeLocal(LocalDateTime.of(2000,1,1,0,0));
        zip.putNextEntry(entry);
        zip.write(bytes);
        zip.closeEntry();
    }
    public static void main(String[] args) throws IOException {
        if (args.length!=1) throw new IllegalArgumentException("Expected new output filename");
        ImageIO.setUseCache(false);
        Path out=Path.of(args[0]);
        try (ZipOutputStream zip=new ZipOutputStream(
                new BufferedOutputStream(Files.newOutputStream(out,StandardOpenOption.CREATE_NEW)))) {
            String desc=W+" "+H+" "+FPS+"\np 1 0 part0\np 0 0 part1\n";
            add(zip,"desc.txt",desc.getBytes(StandardCharsets.US_ASCII));
            for (int part=0;part<2;part++) {
                StringBuilder offsets=new StringBuilder();
                int start=part==0?0:INTRO, end=part==0?INTRO:INTRO+CYCLE;
                for (int i=start;i<end;i++) {
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    if (!ImageIO.write(trim(frame(i),offsets),"png",bytes))
                        throw new IOException("PNG writer missing");
                    add(zip,String.format(Locale.ROOT,"part%d/%04d.png",part,i),bytes.toByteArray());
                }
                add(zip,"part"+part+"/trim.txt",offsets.toString().getBytes(StandardCharsets.US_ASCII));
            }
        }
    }
}
