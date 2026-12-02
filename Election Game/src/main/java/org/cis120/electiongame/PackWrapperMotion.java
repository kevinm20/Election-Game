package org.cis120.electiongame;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/** The selected Rally Lights tear, projected from the actual wrapper's printed stock. */
final class PackWrapperMotion {
    private static final int WIDTH = 365;
    private static final int HEIGHT = 525;
    private static final int STRIPS = 52;
    private static final double RIP_START = .62, RIP_END = 1.02;
    static final Rectangle2D SEALED_BOUNDS = bodyPose(0)
            .createTransformedShape(new Rectangle2D.Double(0, 0, WIDTH, HEIGHT)).getBounds2D();
    private final BufferedImage printed, sleeve;
    private final BufferedImage[] stripImages;

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }

    private static double transition(double start, double end, double t) {
        double p = clamp((t - start) / (end - start));
        return p * p * (3 - 2 * p);
    }

    private static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    private static double tornY(double u) {
        // The tear remains inside the unprinted band above the pack title.
        return 35 - 2.8 * u + 1.05 * Math.sin(u*109) + .55 * Math.sin(u*227);
    }

    PackWrapperMotion(BufferedImage pack) {
        // WIDTH and HEIGHT place the bag on the stage. Keep the original pixels for painting.
        int w = pack.getWidth(), h = pack.getHeight();
        int left = w * 84 / 1100, top = h * 31 / 1400;
        int pixelWidth = Math.round(w * (1015f / 1100)) - left;
        int pixelHeight = Math.round(h * (1369f / 1400)) - top;
        printed = pack.getSubimage(left, top, pixelWidth, pixelHeight);
        sleeve = new BufferedImage(pixelWidth, pixelHeight, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D graphics = sleeve.createGraphics();
        graphics.drawImage(printed, 0, 0, null);
        graphics.dispose();

        double pixelsPerUnitY = pixelHeight / (double) HEIGHT;
        int bandHeight = (int) Math.ceil(40 * pixelsPerUnitY);
        BufferedImage crimp = new BufferedImage(pixelWidth, bandHeight, BufferedImage.TYPE_INT_ARGB_PRE);
        for (int x = 0; x < pixelWidth; x++) {
            double edge = tornY((x + .5) / pixelWidth) * pixelsPerUnitY;
            for (int y = 0; y < bandHeight; y++) {
                int rgb = printed.getRGB(x, y);
                double part = clamp(edge - y);
                int alpha = rgb >>> 24;
                crimp.setRGB(x, y, (rgb & 0xffffff) | ((int) Math.round(alpha * part) << 24));
                sleeve.setRGB(x, y, (rgb & 0xffffff) | ((int) Math.round(alpha * (1 - part)) << 24));
            }
        }
        stripImages = new BufferedImage[Math.min(STRIPS, pixelWidth)];
        for (int i = 0; i < stripImages.length; i++) {
            int start = stripBoundary(i);
            int end = Math.min(pixelWidth, stripBoundary(i + 1) + 1);
            stripImages[i] = crimp.getSubimage(start, 0, end - start, bandHeight);
        }
    }

    private int stripBoundary(int index) {
        return Math.round(index * printed.getWidth() / (float) stripImages.length);
    }

    private static void ellipseShadow(Graphics2D g, double x, double y, double rx, double ry, int opacity) {
        Graphics2D s = (Graphics2D)g.create();
        s.translate(x,y);
        s.scale(rx,ry);
        s.setPaint(new RadialGradientPaint(0,0,1,new float[]{0,.5f,1},
                new Color[]{new Color(20,13,9,opacity),new Color(20,13,9,opacity/2),new Color(20,13,9,0)}));
        s.fill(new Ellipse2D.Double(-1,-1,2,2));
        s.dispose();
    }

    /** Draw only the still-covered cards, frontmost card centered on cx,cy. */
    static void drawStack(Graphics2D canvas, BufferedImage back, double cx, double cy,
                                 double width, double height, int count) {
        if (count<=0 || width<.01 || height<.01) return;
        Graphics2D g = (Graphics2D)canvas.create();
        quality(g);
        double pitch = width*.011;
        int visible = Math.min(6,count);
        double left=cx-width/2, top=cy-height/2;
        for (int i=visible-1;i>=0;i--) {
            double px=left+i*pitch,py=top-i*pitch;
            g.setColor(new Color(16,14,13,Math.max(35,70-i*5)));
            g.fill(new Rectangle2D.Double(px+2.7,py+3.2,width,height));
            g.setColor(i==0?new Color(215,204,178):new Color(172+i*5,162+i*5,144+i*5));
            g.fill(new Rectangle2D.Double(px-.6,py-.6,width+1.2,height+1.3));
            AffineTransform tr=AffineTransform.getTranslateInstance(px,py);
            tr.scale(width/back.getWidth(),height/back.getHeight());
            g.drawImage(back,tr,null);
            if(i>0) {
                g.setColor(new Color(53,47,37,25+i*3));
                g.fill(new Rectangle2D.Double(px,py,width,height));
            }
        }
        g.dispose();
    }

    private static AffineTransform bodyPose(double t) {
        double lift=transition(.38,.6,t);
        double release=transition(1.02,1.26,t);
        double pull=transition(1.21,1.84,t);
        double kick=t<=RIP_END?0:Math.sin((t-RIP_END)*30)*Math.exp(-12*(t-RIP_END));
        double foot=795-8*lift+8*release+600*pull;
        AffineTransform m=AffineTransform.getTranslateInstance(720-1.4*lift+7*kick-114*pull,foot);
        m.rotate(Math.toRadians(-.7*lift+.65*release+1.4*kick-13*pull));
        m.scale(1-.075*pull,1-.13*pull);
        m.translate(-WIDTH/2.0,-HEIGHT);
        return m;
    }

    private static void mouth(Graphics2D g,double rip,double opened) {
        // Only the free section of the seam can expose its shadowed inner stock.
        int start=(int)Math.round((1-rip)*(WIDTH-5))+2;
        if(start>=WIDTH-3) return;
        Graphics2D s=(Graphics2D)g.create();
        s.clip(new Rectangle2D.Double(start,0,WIDTH-2-start,55));
        double depth=2+15*opened;
        Path2D lip=new Path2D.Double();
        lip.moveTo(2,34);
        lip.quadTo(WIDTH*.48,33-depth*1.7,WIDTH-3,31);
        lip.lineTo(WIDTH-3,37);
        lip.quadTo(WIDTH*.55,41,2,36);
        lip.closePath();
        s.setPaint(new GradientPaint(0,32-(float)depth,new Color(142,131,111),0,35,new Color(35,31,29)));
        s.fill(lip);
        s.setColor(new Color(203,193,172,175));
        s.setStroke(new BasicStroke(.9f));
        Path2D ridge=new Path2D.Double();
        ridge.moveTo(3,34);
        ridge.quadTo(WIDTH*.48,33-depth*1.7,WIDTH-4,31);
        s.draw(ridge);
        s.dispose();
    }

    private static Point2D stripPoint(double u,double t,double rip) {
        double hinge=1-rip, part=Math.max(0,u-hinge);
        double f=rip<.0001?0:part/rip;
        double pressure=transition(.40,.61,t)*(1-transition(.63,.81,t));
        double corner=Math.pow(Math.max(0,(u-.84)/.16),2);
        // Beyond the tearing point the strip doubles back and separates from
        // the flat packet; the fixed run ahead of the tearing point stays flat.
        double x=WIDTH*u-62*part*f+8*rip*Math.sin(Math.PI*f);
        double y=tornY(u)-5*corner*pressure-rip*(80*f-12*Math.sin(2*Math.PI*f));
        return new Point2D.Double(x,y);
    }

    private void tearingStrip(Graphics2D g,double t,double rip) {
        if(t>=1.38) return;
        Graphics2D s=(Graphics2D)g.create();
        if(t>RIP_END) {
            double flight=clamp((t-RIP_END)/.36);
            s.setComposite(AlphaComposite.SrcOver.derive((float)(1-transition(1.12,1.37,t))));
            s.translate(190*flight,-77*flight+65*flight*flight);
            s.rotate(Math.toRadians(-26*flight),WIDTH*.73,-20);
            s.scale(1-.15*flight,1-.15*flight);
        }
        int previous=0;
        for (int i = 1; i <= stripImages.length; i++) {
            int next=stripBoundary(i);
            double u0 = previous / (double) printed.getWidth(), u1 = next / (double) printed.getWidth();
            Point2D a=stripPoint(u0,t,rip), b=stripPoint(u1,t,rip);
            double peeled=clamp(((u0+u1)*.5-(1-rip))/Math.max(.0001,rip));
            double dx=(b.getX()-a.getX())/(next-previous);
            // Correct for the existing torn contour. Only bending is applied
            // to the photo, so the crimped silver highlights follow the piece.
            double dy=(b.getY()-a.getY()-tornY(u1)+tornY(u0))/(next-previous);
            double thickness=1-.49*rip*Math.sin(Math.PI*peeled);
            double scaleY = thickness * HEIGHT / printed.getHeight();
            AffineTransform tr=new AffineTransform(dx,dy,0,scaleY,a.getX(),
                    a.getY()-thickness*tornY(u0));
            s.drawImage(stripImages[i - 1],tr,null);
            previous=next;
        }
        s.dispose();
    }

    /** Paint the opening in a 1440 by 900 coordinate system, measured in seconds. */
    void paint(Graphics2D canvas, BufferedImage back, double t, int cardCount) {
        Graphics2D g=(Graphics2D)canvas.create();
        quality(g);
        double rip=transition(RIP_START,RIP_END,t);
        double exit=transition(1.21,1.84,t);
        if(exit<1) {
            ellipseShadow(g,724-30*exit,797,209,17,(int)(119*(1-exit)));
            ellipseShadow(g,722,795,186,5,(int)(167*(1-exit)));
        }
        AffineTransform pose=bodyPose(t);
        if(t>=RIP_START && exit<1) {
            Graphics2D inner=(Graphics2D)g.create();
            inner.transform(pose);
            mouth(inner,rip,transition(.68,1.11,t));
            inner.dispose();
        }
        if(t>=.96) {
            // A short lift frees the cards from the wrapper; after the bag
            // drops, the still face-down stack settles into the flip position.
            double lift=transition(.99,1.54,t);
            double settle=transition(1.53,1.95,t);
            double cy=549-124*lift+50*settle;
            double cx=720+7*lift-7*settle;
            drawStack(g, back, cx, cy, 315, 420, cardCount);
        }
        if (exit<1) {
            Graphics2D body=(Graphics2D)g.create();
            body.transform(pose);
            if(t<.40) {
                body.drawImage(printed, 0, 0, WIDTH, HEIGHT, null);
            } else {
                body.drawImage(sleeve, 0, 0, WIDTH, HEIGHT, null);
                if(rip>0) {
                    Path2D edge=new Path2D.Double();
                    double from=1-rip;
                    edge.moveTo(from*WIDTH,tornY(from)+.3);
                    for(int x=(int)(from*WIDTH)+1;x<WIDTH-2;x+=2) {
                        edge.lineTo(x,tornY(x/(double)WIDTH)+.3);
                    }
                    body.setStroke(new BasicStroke(.8f));
                    body.setColor(new Color(132,121,102,160));
                    body.draw(edge);
                }
                tearingStrip(body,t,rip);
            }
            body.dispose();
        }
        g.dispose();
    }
}
