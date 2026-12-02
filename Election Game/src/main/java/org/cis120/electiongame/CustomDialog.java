package org.cis120.electiongame;

import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.text.View;
import javax.swing.plaf.basic.BasicHTML;

/** Modal game menu shared by match play and the campaign. */
public class CustomDialog extends JDialog {
    private static SoundtrackPlayer globalPlayer;
    private static int globalFontSize = 19;
    private static double scaleFactor = 1;
    private final double scale;
    private int selectedOption = -1;
    private String inputText = "";
    private JTextField inputField;
    private RoundReveal counting;
    private final List<JCheckBox> checkBoxes = new ArrayList<>();
    private final List<String> selectedTags = new ArrayList<>();

    public CustomDialog(Container parent, String message, String title, String[] options, String type) {
        this(parent, message, title, options, type, 1, 1, 0);
    }

    public CustomDialog(Container parent, String message, String title, String[] options, String type,
            double heightRatio, double widthRatio) {
        this(parent, message, title, options, type, heightRatio, widthRatio, 0);
    }

    public CustomDialog(Container parent, String message, String title, String[] options, String type,
            double heightRatio, double widthRatio, int offset) {
        this(parent, message, title, options, type, heightRatio, widthRatio, offset, null);
    }

    CustomDialog(Container parent, String message, String title, String[] options, String type,
            double heightRatio, double widthRatio, int offset, String[] fullNames) {
        this(parent, message, title, options, type, heightRatio, widthRatio, offset, fullNames, null, 0);
    }

    private CustomDialog(Container parent, String message, String title, String[] options, String type,
            double heightRatio, double widthRatio, int offset, String[] fullNames, JComponent body, int defaultIndex) {
        this(parent, message, title, options, type, heightRatio, widthRatio, offset, fullNames, body, defaultIndex, null, null, null);
    }

    private CustomDialog(Container parent, String message, String title, String[] options, String type,
            double heightRatio, double widthRatio, int offset, String[] fullNames, JComponent body, int defaultIndex,
            RoundReveal reveal, Supplier<String> announce, RoundInspectionPane inspection) {
        super(owner(parent), MatchedWalnutArt.titleName(title), ModalityType.APPLICATION_MODAL);
        String heading = MatchedWalnutArt.titleName(title);
        String prompt = message == null ? "" : message;
        int w = Math.max(320,(int)Math.round(900*widthRatio));
        int h = Math.max(245,(int)Math.round(600*heightRatio));
        GraphicsConfiguration screen = getGraphicsConfiguration();
        Rectangle available = screen.getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(screen);
        double fit = Math.min(scaleFactor, Math.min((available.width-insets.left-insets.right)/(double)w,
                (available.height-insets.top-insets.bottom)/(double)h));
        scale = reveal == null ? fit : Math.min(fit, available.height / 1200.0);
        boolean result = "round".equalsIgnoreCase(type);
        boolean compact = h <= 400;
        boolean tags = "checkbox".equals(type);
        boolean input = "input".equals(type);
        boolean shortCopy = !prompt.contains("\n") && !prompt.toLowerCase(Locale.ROOT).contains("<img")
                && prompt.length() < 105;
        boolean reading = "help".equalsIgnoreCase(type) && w >= 1300;
        String resultArt = !result ? null : compact ? "files/election-result-summary.png" : "files/election-result-detail.png";

        setUndecorated(true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel board = new JPanel(null) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                MatchedWalnutArt.paintBoard(g,getWidth(),getHeight(),scale,resultArt);
            }
        };
        board.setBackground(new Color(0xc79d76));
        setContentPane(board);
        MouseAdapter drag = dragHandler();
        draggable(board,drag);
        if (!result && !heading.isEmpty()) {
            JComponent plaque = MatchedWalnutArt.title(heading,compact);
            place(board,plaque,(w-355)/2,compact ? 10 : 24,355,compact ? 54 : 72);
            draggable(plaque,drag);
        }

        JButton close = MatchedWalnutArt.action("Close",null,true,px(58),px(58));
        close.addActionListener(e -> cancel());
        place(board,close,w-(result ? 76 : 92),result ? 15 : 37,58,58);

        String[] choices = tags || options == null || options.length == 0 ? new String[]{"Ok"} : options;
        int maxColumns=Math.max(1,(w-110+26)/228);
        int cols=Math.min(maxColumns,choices.length<=3 ? choices.length : (choices.length+1)/2);
        int rows=(choices.length+cols-1)/cols;
        int buttonWidth=Math.min(225,(w-110-(cols-1)*30)/cols);
        int buttonHeight=Math.round(buttonWidth/3f);
        int actionWidth=cols*buttonWidth+(cols-1)*30;
        int visibleRows=Math.min(rows,h>=470 ? 2 : 1);
        int actionHeight=visibleRows*buttonHeight+(visibleRows-1)*30;
        int actionY=h-h/10-actionHeight;
        if (rows==1 && shortCopy && !tags && !input && body==null && !result) {
            actionY=Math.min(actionY,(int)Math.round(h*(compact ? .62 : .60333)));
        }
        if (result) actionY=compact ? 195 : 465;

        JPanel grid = new JPanel(new GridLayout(rows,cols,px(30),px(30)));
        grid.setOpaque(false);
        List<JButton> buttons = new ArrayList<>();
        for (int i=0; i<choices.length; i++) {
            final int index=i;
            String name=fullNames!=null && i<fullNames.length ? fullNames[i] : null;
            JButton button=MatchedWalnutArt.action(choices[i],name,false,px(buttonWidth),px(buttonHeight));
            button.addActionListener(e -> accept(index));
            buttons.add(button);
            grid.add(button);
        }
        int actionX=(w-actionWidth)/2;
        if (rows>visibleRows) {
            JScrollPane scroll=scroll(grid);
            int rail=scroll.getVerticalScrollBar().getPreferredSize().width;
            scroll.setBounds(px(actionX),px(actionY),px(actionWidth)+rail,px(actionHeight));
            board.add(scroll);
        } else {
            place(board,grid,actionX,actionY,actionWidth,actionHeight);
        }

        int left=(int)Math.round(w/12.);
        int copyWidth=w-2*left;
        int top=compact ? 103 : 120;
        int bottom=actionY-24;
        if (reading) { top=180; bottom=Math.min(bottom,630); }
        if ("help".equalsIgnoreCase(type) && choices.length==2 && "Hint".equals(choices[0])
                && "Instructions".equals(choices[1]) && w==900 && h==600) {
            // The Help artwork places its short question immediately above these two actions.
            top=246;
            bottom=320;
        }
        if (result) {
            left=65; copyWidth=w-(compact ? 170 : 160);
            top=compact ? 113 : 126; bottom=compact ? 181 : 430;
        }
        if (input) {
            int fieldWidth=Math.min(620,(int)Math.round(copyWidth*.84));
            int fieldY=(top+actionY)/2+3;
            inputField=MatchedWalnutArt.field(scale);
            inputField.getAccessibleContext().setAccessibleName(prompt);
            place(board,inputField,(w-fieldWidth)/2,fieldY,fieldWidth,54);
            bottom=fieldY-15;
        } else if (tags) {
            int boxHeight=Math.min(156, Math.max(48,bottom-top-50));
            int boxY=(actionY+top-boxHeight)/2+25;
            JPanel tagGrid=tagGrid(options,copyWidth);
            int rowsOfTags=(tagGrid.getComponentCount()+3)/4;
            int tagHeight=rowsOfTags*48;
            if (tagHeight<=boxHeight) {
                place(board,tagGrid,left,boxY+(boxHeight-tagHeight)/2,copyWidth,tagHeight);
            } else {
                place(board,scroll(tagGrid),left,boxY,copyWidth,boxHeight);
            }
            bottom=boxY-7;
        } else if (body!=null) {
            int bodyTop=prompt.isEmpty() ? top : top+Math.min(104,(bottom-top)/3);
            place(board,body,left,bodyTop,copyWidth,bottom-bodyTop);
            bottom=bodyTop-8;
        }
        if (!prompt.isEmpty()) {
            boolean centered=shortCopy && !reading && !result;
            int fontSize=centered ? (compact ? 26 : 32) : 19;
            addCopy(board,prompt,left,top,copyWidth,Math.max(15,bottom-top),centered,fontSize,drag);
        }
        board.setComponentZOrder(close,0);
        JButton defaultButton=buttons.get(Math.max(0,Math.min(buttons.size()-1,defaultIndex)));
        getRootPane().setDefaultButton(defaultButton);
        installShortcuts(defaultButton);
        addWindowListener(new WindowAdapter() {
            @Override public void windowOpened(WindowEvent event) {
                if (inputField!=null) inputField.requestFocusInWindow();
            }
        });
        setSize(px(w),px(h));
        setLocationRelativeTo(parent);
        if (result && offset!=0) setLocation(getX(),getY()+px(offset));
        if (reveal != null) {
            // Keep the whole plaque on the current monitor, above the candidates whenever possible.
            setLocation(getX(), Math.max(available.y + insets.top, getY()));
            counting = reveal;
            grid.setVisible(false);
            JButton skip = MatchedWalnutArt.action("Skip", px(buttonWidth), px(buttonHeight));
            place(board, skip, (w - buttonWidth) / 2, actionY, buttonWidth, buttonHeight);
            skip.addActionListener(e -> { click(); reveal.finish(); });
            JLabel criterion = new JLabel("", SwingConstants.CENTER);
            criterion.setForeground(MatchedWalnutArt.INK);
            place(board, criterion, left, top, copyWidth, bottom - top);
            draggable(criterion, drag);
            getRootPane().setDefaultButton(skip);
            setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
            addWindowListener(new WindowAdapter() {
                @Override public void windowClosing(WindowEvent event) { cancel(); }
            });

            reveal.start(text -> {
                Font font = GameFonts.font(Font.BOLD, Math.max(12, px(28)));
                while (font.getSize() > 10 && criterion.getFontMetrics(font).stringWidth(text) > criterion.getWidth()) {
                    font = font.deriveFont((float) (font.getSize() - 1));
                }
                criterion.setFont(font);
                criterion.setText(text);
            }, () -> {
                counting = null;
                String winner = announce.get();
                skip.setVisible(false);
                criterion.setVisible(false);
                addCopy(board, winner, 65, 113, w - 170, 68, false, 19, drag);
                grid.setVisible(true);
                getRootPane().setDefaultButton(defaultButton);
                defaultButton.requestFocusInWindow();
                board.repaint();
            });
        }
        playSoundEffect(type);
        try {
            if (inspection == null) setVisible(true);
            else inspection.showPlaque(this);
        } finally {
            if (counting != null) counting.finish();
        }
    }

    private static Window owner(Container parent) {
        return parent instanceof Window ? (Window)parent : parent==null ? null : SwingUtilities.getWindowAncestor(parent);
    }

    private int px(double value) { return (int)Math.round(value*scale); }

    private void place(JPanel panel,JComponent item,int x,int y,int w,int h) {
        item.setBounds(px(x),px(y),Math.max(1,px(x+w)-px(x)),Math.max(1,px(y+h)-px(y)));
        panel.add(item);
    }

    /** Center short copy vertically; wrapped instructions and receipts grow in a scrolling viewport. */
    private void addCopy(JPanel board,String text,int x,int y,int w,int h,boolean center,int fontSize,MouseAdapter drag) {
        String html = text.replaceFirst("(?i)^\\s*<html>","").replaceFirst("(?i)</html>\\s*$","");
        // The game's receipt markup includes inline Political Capital pins and escaped names.
        if (!html.matches("(?is).*(?:<(?:img|br|b|p|center|nobr|span)\\b|&(?:amp|lt|gt|quot|#39);).*")) {
            html=PoliticalCapitalDisplay.htmlText(html);
        }
        html=html.replace("\r\n","\n").replace("\n","<br>");
        JLabel label = new JLabel("<html><div"+(center ? " align='center'" : "")+">"+html+"</div></html>");
        label.setForeground(MatchedWalnutArt.INK);
        label.setFont(GameFonts.font(Font.BOLD,Math.max(1,px(fontSize))));
        label.setHorizontalAlignment(center ? SwingConstants.CENTER : SwingConstants.LEFT);
        JScrollPane scroll=scroll(label);
        int width=px(w);
        int height=px(h);
        View htmlView=(View)label.getClientProperty(BasicHTML.propertyKey);
        htmlView.setSize(width,0);
        if (htmlView.getPreferredSpan(View.Y_AXIS)>height) {
            width=Math.max(1,width-scroll.getVerticalScrollBar().getPreferredSize().width);
            htmlView.setSize(width,0);
        }
        label.setPreferredSize(new Dimension(width,Math.max(height,(int)Math.ceil(htmlView.getPreferredSpan(View.Y_AXIS)))));
        label.setVerticalAlignment(SwingConstants.CENTER);
        draggable(label,drag);
        draggable(scroll.getViewport(),drag);
        place(board,scroll,x,y,w,h);
    }

    private JScrollPane scroll(JComponent view) {
        JScrollPane scroll=new JScrollPane(view,JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setViewportBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUI(new GameScrollBarUI(px(275)));
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        return scroll;
    }

    private JPanel tagGrid(String[] tags,int gridWidth) {
        JPanel grid=new JPanel(new GridLayout(0,4,px(4),0));
        grid.setOpaque(false);
        if (tags!=null) {
            for (String tag:tags) {
                if ("Select All".equals(tag)) continue;
                JCheckBox box=new JCheckBox(tag);
                MatchedWalnutArt.styleCheckBox(box,scale);
                box.setPreferredSize(new Dimension(px(145),px(48)));
                checkBoxes.add(box);
                grid.add(box);
            }
        }
        JCheckBox all=new JCheckBox("Select All");
        MatchedWalnutArt.styleCheckBox(all,scale);
        all.addActionListener(e -> checkBoxes.forEach(box -> box.setSelected(all.isSelected())));
        for (JCheckBox box:checkBoxes) {
            box.addActionListener(e -> all.setSelected(checkBoxes.stream().allMatch(AbstractButton::isSelected)));
        }
        grid.add(all);
        // Keep the longest live tag fully readable within its quarter of the board.
        int cellWidth=(px(gridWidth)-3*px(4))/4;
        int labelWidth=Math.max(1,cellWidth-all.getIcon().getIconWidth()-all.getIconTextGap()-3);
        Font font=all.getFont();
        for (Component c:grid.getComponents()) {
            String text=((JCheckBox)c).getText();
            while (font.getSize()>10 && c.getFontMetrics(font).stringWidth(text)>labelWidth) {
                font=font.deriveFont((float)font.getSize()-1);
            }
        }
        for (Component c:grid.getComponents()) c.setFont(font);
        return grid;
    }

    private MouseAdapter dragHandler() {
        return new MouseAdapter() {
            private Point offset;
            @Override public void mousePressed(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) offset=new Point(e.getXOnScreen()-getX(),e.getYOnScreen()-getY());
            }
            @Override public void mouseDragged(MouseEvent e) {
                if (offset!=null && (e.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK)!=0)
                    setLocation(e.getXOnScreen()-offset.x,e.getYOnScreen()-offset.y);
            }
            @Override public void mouseReleased(MouseEvent e) { offset=null; }
        };
    }

    private static void draggable(Component c, MouseAdapter drag) {
        c.addMouseListener(drag);
        c.addMouseMotionListener(drag);
    }

    private void accept(int index) {
        selectedOption=index;
        if (inputField!=null) inputText=inputField.getText();
        for (JCheckBox box:checkBoxes) if (box.isSelected()) selectedTags.add(box.getText());
        click();
        dispose();
    }

    private void cancel() {
        if (counting != null) {
            click();
            counting.finish();
            return;
        }
        selectedOption=-1;
        click();
        dispose();
    }

    private void installShortcuts(JButton defaultButton) {
        JRootPane root=getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ENTER"),"chooseDefault");
        root.getActionMap().put("chooseDefault",new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                JButton current = root.getDefaultButton();
                if (current != null && current.isShowing() && current.isEnabled()) current.doClick(0);
            }
        });
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"),"cancelMenu");
        root.getActionMap().put("cancelMenu",new AbstractAction() {
            public void actionPerformed(ActionEvent e) { cancel(); }
        });
        if (inputField!=null) inputField.addActionListener(e -> defaultButton.doClick());
    }

    private static void click() { if (globalPlayer!=null) globalPlayer.playSoundEffect("files/playbutton.MP3"); }

    private static void playSoundEffect(String type) {
        if (globalPlayer==null) return;
        if ("error".equalsIgnoreCase(type) || "resign".equalsIgnoreCase(type)) globalPlayer.playSoundEffect("files/error.MP3");
        else if (!"round".equalsIgnoreCase(type)) globalPlayer.playSoundEffect("files/menu.MP3");
    }

    public static void setGlobalPlayer(SoundtrackPlayer player) { globalPlayer=player; }
    public static void setGlobalFontSize(int size) { globalFontSize=Math.max(1,size); }
    public static void setGlobalScale(double scale) { if (scale>0 && Double.isFinite(scale)) scaleFactor=scale; }
    static int getDialogFontSize() { return Math.max(1,(int)(globalFontSize*scaleFactor)); }
    static int getSlotFontSize() { return Math.min(getDialogFontSize(),Math.max(1,(int)(19*scaleFactor))); }
    static int getSlotCaptionWidth() { return Math.max(1,(int)(225*scaleFactor)-14); }
    public static void preloadImages() { MatchedWalnutArt.preload(); }
    public int getSelectedOption() { return selectedOption; }
    public String getInputText() { return inputText; }
    public List<String> getSelectedTags() { return selectedTags; }

    public static int showCustomDialog(Container parent,String message,String title,String[] options,String type) {
        return new CustomDialog(parent,message,title,options,type).getSelectedOption();
    }

    public static int showCustomDialog(Container parent,String message,String title,String[] options,String type,
            double heightRatio,double widthRatio) {
        return new CustomDialog(parent,message,title,options,type,heightRatio,widthRatio).getSelectedOption();
    }

    public static int showCustomDialog(Container parent,String message,String title,String[] options,String type,
            double heightRatio,double widthRatio,int offset) {
        return new CustomDialog(parent,message,title,options,type,heightRatio,widthRatio,offset).getSelectedOption();
    }

    static int showElectionReveal(Container parent, RoundReveal reveal, Supplier<String> announce, RoundInspectionPane inspection) {
        return new CustomDialog(parent, "", null, new String[]{"Ok", "Details"}, "round", .5, 1, -450,
                null, null, 0, reveal, announce, inspection).getSelectedOption();
    }

    static void showElectionDetails(Container parent, String message, RoundInspectionPane inspection) {
        new CustomDialog(parent, message, null, new String[]{"Ok"}, "round", 1, 1, 275,
                null, null, 0, null, null, inspection);
    }

    public static String showInputDialog(Container parent,String message,String title) {
        return new CustomDialog(parent,message,title,null,"input").getInputText();
    }

    static String showCancelableInputDialog(Container parent,String message,String title) {
        CustomDialog dialog=new CustomDialog(parent,message,title,new String[]{"Ok","Cancel"},"input");
        return dialog.getSelectedOption()==0 ? dialog.getInputText() : null;
    }

    public static List<String> showCheckboxDialog(Container parent,String message,String[] options,String title) {
        return new CustomDialog(parent,message,title,options,"checkbox").getSelectedTags();
    }

    static int showContentDialog(Container parent,String message,String title,JComponent body,String[] options,int defaultIndex) {
        return new CustomDialog(parent,message,title,options,"settings",1,1,0,null,body,defaultIndex).getSelectedOption();
    }
}
