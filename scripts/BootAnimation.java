// SPDX-License-Identifier: Apache-2.0
// Standalone build-time generator for Android bootanimation. Requires a JDK, no Android APIs.
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.zip.*;
import javax.imageio.ImageIO;

public final class BootAnimation {
    private static final int W = 360, H = 264, INTRO = 42, CYCLE = 42;
    private static final Color ICE = new Color(0xa0fff2), MINT = new Color(0x5ae7c4);
    private static final double TAU = Math.PI * 2;
    private static float ease(double t) {
        t = Math.max(0, Math.min(t, 1));
        return (float)(t * t * (3 - 2 * t));
    }

    // Draw the wordmark as paths so output doesn't depend on fonts installed on the host.
    private static void word(Graphics2D g) {
        g.setStroke(new BasicStroke(4.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0xf2f7ff));
        Path2D p = new Path2D.Float();
        p.moveTo(0, 29); p.lineTo(0, 0); p.lineTo(11, 0);
        p.curveTo(24, 0, 24, 17, 11, 17); p.lineTo(0, 17);
        p.moveTo(11, 17); p.lineTo(21, 29);
        p.moveTo(28, 18); p.lineTo(46, 18);
        p.curveTo(46, 5, 27, 5, 27, 19); p.curveTo(27, 30, 38, 33, 45, 26);
        p.moveTo(55, 10); p.lineTo(55, 29);
        g.fill(new Ellipse2D.Float(52.25f, -1.8f, 5.5f, 5.5f));
        p.append(new Ellipse2D.Float(64, 9, 19, 20), false);
        p.moveTo(83, 10); p.lineTo(83, 30); p.curveTo(83, 39, 73, 42, 66, 37);
        p.moveTo(93, 10); p.lineTo(93, 29);
        p.moveTo(93, 18); p.curveTo(93, 7, 111, 5, 111, 17); p.lineTo(111, 29);
        g.draw(p);
        g.setPaint(new GradientPaint(123, 0, ICE, 174, 27, MINT));
        g.draw(new Ellipse2D.Float(120, 0, 27, 29));
        p.reset();
        p.moveTo(174, 4); p.curveTo(168, -3, 154, -1, 155, 8);
        p.curveTo(156, 16, 175, 12, 175, 22);
        p.curveTo(175, 31, 161, 32, 154, 25);
        g.draw(p);
    }

    private static void crown(Graphics2D g, float draw, float beam) {
        Path2D p = new Path2D.Float();
        p.moveTo(-57,-30); p.lineTo(-24,-6); p.lineTo(0,-46); p.lineTo(24,-6);
        p.lineTo(57,-30); p.lineTo(42,25); p.lineTo(-42,25); p.closePath();
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(ICE);
        g.setComposite(AlphaComposite.SrcOver.derive(draw));
        g.draw(p);
        g.clip(new Rectangle2D.Double(-64, 46-98*draw, 128, 100));
        g.setPaint(new GradientPaint(-18,-46, ICE, 39,39, new Color(0x24c6b0)));
        g.fill(p);
        g.fill(new Polygon(new int[]{-41,41,38,-38}, new int[]{33,33,42,42},4));
        g.clip(p);
        g.setColor(new Color(39,83,172,55));
        g.fill(new Polygon(new int[]{-57,-24,0,-42}, new int[]{-30,-6,26,26},4));
        g.fill(new Polygon(new int[]{57,24,0,42}, new int[]{-30,-6,26,26},4));
        g.setColor(new Color(255,255,255,54));
        g.fill(new Polygon(new int[]{-24,0,24,0},new int[]{-6,-46,-6,26},4));
        float x = -102+204*beam;
        g.setPaint(new LinearGradientPaint(x-40,0,x+40,25, new float[]{0,.5f,1},
                new Color[]{new Color(255,255,255,0), new Color(255,255,255,117),
                        new Color(255,255,255,0)}));
        g.fillRect(-64,-52,128,104);
    }

    private static byte[] frame(int i) throws IOException {
        BufferedImage image = new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
        boolean intro = i < INTRO;
        double phase = intro ? (i-INTRO)*TAU/INTRO : (i-INTRO)*TAU/CYCLE;
        float pulse = (float)(.5-.5*Math.cos(phase));
        float show = ease(i/19.0), title = ease((i-16)/18.0);
        g.translate(180,101);
        g.setComposite(AlphaComposite.SrcOver.derive(show*(.72f+.28f*pulse)));
        g.setPaint(new RadialGradientPaint(0,0,100,new float[]{0,.4f,1},
                new Color[]{new Color(0x00505a),new Color(0x062429),Color.BLACK}));
        g.fillRect(-100,-100,200,200);
        Graphics2D ring = (Graphics2D)g.create();
        ring.rotate(-.18);
        ring.setStroke(new BasicStroke(1.1f));
        ring.setColor(new Color(96,242,215,55));
        ring.draw(new Ellipse2D.Double(-110,-42,220,84));
        for (int j=0;j<2;j++) {
            double a = phase+j*Math.PI;
            Color light = j==0 ? ICE : new Color(0x7da1fa);
            for (int k=0;k<18;k++) {
                double x = 110*Math.cos(a-.025*k), y = 42*Math.sin(a-.025*k);
                double r = k==0 ? 2.6 : 1.3-k*.06;
                ring.setComposite(AlphaComposite.SrcOver.derive(show*(1-k/18f)));
                ring.setColor(light);
                ring.fill(new Ellipse2D.Double(x-r,y-r,2*r,2*r));
            }
        }
        ring.dispose();
        Graphics2D mark = (Graphics2D)g.create();
        mark.translate(0,14*(1-show));
        double scale = .74+.26*show+.018*pulse;
        mark.scale(scale,scale);
        crown(mark, ease((i-3)/19.0),intro ? ease((i-18)/20.0) : ease((i-INTRO-4)/30.0));
        mark.dispose();
        g.translate(-87.5,87+12*(1-title));
        g.setComposite(AlphaComposite.SrcOver.derive(title));
        word(g);
        g.dispose();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        if (!ImageIO.write(image,"png",bytes)) throw new IOException("PNG writer missing");
        return bytes.toByteArray();
    }

    private static void add(ZipOutputStream zip, String name, byte[] bytes) throws IOException {
        CRC32 crc = new CRC32();
        crc.update(bytes);
        ZipEntry entry = new ZipEntry(name);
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
        Path out = Path.of(args[0]);
        try (ZipOutputStream zip = new ZipOutputStream(
                new BufferedOutputStream(Files.newOutputStream(out, StandardOpenOption.CREATE_NEW)))) {
            String desc = W+" "+H+" 24\np 1 0 part0\np 0 0 part1\n";
            add(zip, "desc.txt", desc.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            for (int i=0; i<INTRO+CYCLE; i++) {
                String name = String.format(Locale.ROOT, "part%d/%04d.png", i<INTRO?0:1, i);
                add(zip, name, frame(i));
            }
        }
    }
}
