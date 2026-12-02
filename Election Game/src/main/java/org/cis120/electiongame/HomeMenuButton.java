package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JPanel;

/** Union Blue controls on the Pewter Shelf home screen and its Quick Play submenu. */
final class HomeMenuButton extends JButton {
    private final BufferedImage idle, hover, pressed;
    private boolean wasPressed;

    HomeMenuButton(String label, Runnable clickSound) {
        super(label);
        String path = "files/home-menu/" + label + ".png";
        BufferedImage source = null;
        try (InputStream input = RunElectionGameCombined.loadImage(path)) {
            if (input != null) source = ImageIO.read(input);
        } catch (IOException ex) {
            System.err.println("Could not load " + path + ": " + ex.getMessage());
        }
        BufferedImage base = source == null ? null : tint(source, .29, .62);
        BufferedImage shadow = source == null ? null : shadow(source);
        idle = face(base, shadow, source, false);
        hover = source == null ? null : face(base, shadow, tint(source, .90, 1.09), false);
        pressed = source == null ? null : face(base, shadow, tint(source, .78, 1.15), true);
        setPreferredSize(new Dimension(400,100));
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setForeground(new Color(0xffeaca));
        getAccessibleContext().setAccessibleName(label);
        getModel().addChangeListener(e -> {
            boolean down = getModel().isPressed();
            if (down && !wasPressed) clickSound.run();
            wasPressed = down;
        });
    }

    /** Artwork already includes its lettering. Keep the Swing label for navigation and accessibility. */
    @Override protected void paintComponent(Graphics graphics) {
        if (idle == null) {
            super.paintComponent(graphics);
            return;
        }
        boolean down = getModel().isArmed() && getModel().isPressed();
        BufferedImage art = down ? pressed : ButtonFocus.isHighlighted(this) ? hover : idle;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(art, 0, 0, getWidth(), getHeight(), null);
        g.dispose();
    }

    // Match the depth and sRGB brightness/saturation changes from the approved interactive preview.
    private static BufferedImage tint(BufferedImage source, double brightness, double saturation) {
        int w=source.getWidth(), h=source.getHeight();
        int[] pixels=source.getRGB(0,0,w,h,null,0,w);
        for (int i=0; i<pixels.length; i++) {
            int pixel=pixels[i], r=(pixel>>>16)&255, g=(pixel>>>8)&255, b=pixel&255;
            double gray=.213*r+.715*g+.072*b;
            pixels[i]=(pixel&0xff000000) | (channel(gray,r,brightness,saturation)<<16)
                    | (channel(gray,g,brightness,saturation)<<8) | channel(gray,b,brightness,saturation);
        }
        BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0,0,w,h,pixels,0,w);
        return result;
    }

    private static int channel(double gray, int channel, double brightness, double saturation) {
        return Math.max(0,Math.min(255,(int)Math.round(brightness*(gray+saturation*(channel-gray)))));
    }

    private static BufferedImage shadow(BufferedImage source) {
        int w=source.getWidth(), h=source.getHeight();
        int[] pixels=source.getRGB(0,0,w,h,null,0,w);
        for (int i=0; i<pixels.length; i++) {
            int alpha=(pixels[i]>>>24)*130/255;
            pixels[i]=(alpha<<24)|0x27160a;
        }
        BufferedImage im=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        im.setRGB(0,0,w,h,pixels,0,w);
        float[] weights={.0625f,.25f,.375f,.25f,.0625f};
        BufferedImage horizontal=new ConvolveOp(new Kernel(5,1,weights)).filter(im,null);
        return new ConvolveOp(new Kernel(1,5,weights)).filter(horizontal,null);
    }

    private static BufferedImage face(BufferedImage base,BufferedImage shadow,BufferedImage source,boolean down) {
        if (source==null) return null;
        int w=source.getWidth(), h=source.getHeight();
        BufferedImage result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(shadow,0,down ? 1 : 3,null);
        g.drawImage(base,1,1,w-2,h+1,null);
        int faceW=down ? (int)Math.round(.973*w) : w;
        int faceH=down ? (int)Math.round(.91*h) : h;
        g.drawImage(source,(w-faceW)/2,down ? (h-faceH)/2+1 : 0,faceW,faceH,null);
        g.dispose();
        return result;
    }

    /** Position both stacks on the title painting's 1920 × 1200 design coordinates. */
    static JPanel stack() {
        JPanel panel=new JPanel(null) {
            @Override public void doLayout() {
                int count=getComponentCount();
                double scale=Math.min(getWidth()/1920.0,getHeight()/1200.0);
                int w=(int)Math.round(400*scale), h=(int)Math.round(100*scale);
                int initialY=count==2 ? 500 : 297;
                for (int i=0; i<count; i++) {
                    int y=(int)Math.round(getHeight()*(initialY+155*i)/1200.0);
                    getComponent(i).setBounds((getWidth()-w)/2,y,w,h);
                }
            }
        };
        panel.setOpaque(false);
        return panel;
    }
}
