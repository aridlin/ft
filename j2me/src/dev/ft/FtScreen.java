package dev.ft;

import javax.microedition.lcdui.*;

/** Small retained Canvas. Create rows once and update them on the display thread. */
public abstract class FtScreen extends Canvas implements CommandListener {
    private static final int FIELD=1, RANGE=2, BUTTON=3;
    private static final int BG=0x12161f, INK=0xf1f5fc, MUTED=0xacb9ce,
        ACCENT=0x80baff, BORDER=0x3c495e, FACE=0x283346, INPUT=0x151b26;
    private final Display display;
    private final String heading;
    private final Font font=Font.getFont(Font.FACE_SYSTEM,Font.STYLE_PLAIN,Font.SIZE_SMALL);
    private final Font bold=Font.getFont(Font.FACE_SYSTEM,Font.STYLE_BOLD,Font.SIZE_SMALL);
    private final int line=Math.max(font.getHeight(),bold.getHeight());
    private final Command save=new Command("Save",Command.OK,1);
    private final Command cancel=new Command("Cancel",Command.CANCEL,2);
    private final Row[] rows;
    private int count,focus,scroll,pressed=-1;
    private int startY,startScroll;
    private boolean manualScroll;
    private String status="";
    private TextBox editor;

    public static final class Row {
        private final int type;
        private final String label;
        private String value="";
        private int n,min,max,constraints;
        private Row(int kind,String name) { type=kind; label=name; }
        public String text() { return value; }
        public int number() { return n; }
    }

    protected FtScreen(Display display,String heading,int capacity) {
        this.display=display;
        this.heading=heading;
        rows=new Row[capacity];
        setCommandListener(this);
    }
    private Row add(int kind,String label) {
        Row r=new Row(kind,label);
        rows[count++]=r;
        return r;
    }
    protected final Row input(String label,String initial,int limit,int constraints) {
        Row r=add(FIELD,label);
        r.value=initial; r.max=limit; r.constraints=constraints;
        return r;
    }
    protected final Row slider(String label,int initial,int min,int max) {
        if (min>=max || initial<min || initial>max) throw new IllegalArgumentException();
        Row r=add(RANGE,label);
        r.n=initial; r.min=min; r.max=max;
        return r;
    }
    protected final Row button(String label) { return add(BUTTON,label); }
    protected final void status(String message) { status=message; repaint(); }
    protected abstract void clicked(Row button);
    protected void command(Command c) {}
    protected void changed(Row row) {}

    public final void commandAction(Command c,Displayable source) {
        if (source==this) { command(c); return; }
        if (source!=editor) return;
        if (c==save) {
            rows[focus].value=editor.getString();
            changed(rows[focus]);
        }
        editor=null;
        display.setCurrent(this);
    }
    private int height(Row r) { return (r.type==BUTTON?line:2*line)+16; }
    private int top() { return line+10; }
    private int bottom() { return getHeight()-(status.length()==0?0:line+8); }

    protected final void paint(Graphics g) {
        int w=getWidth(), h=getHeight(), y=top(), end=bottom(), selected=y;
        for (int i=0;i<count;i++) {
            if (i==focus) selected=y;
            y+=height(rows[i]);
        }
        scroll=Math.max(0,Math.min(scroll,y-end));
        if (!manualScroll && count>0) scroll=Math.max(0,Math.min(selected-top(),
                Math.max(scroll,selected+height(rows[focus])-end)));
        g.setColor(BG); g.fillRect(0,0,w,h);
        g.setFont(bold); g.setColor(INK);
        g.drawString(heading,7,3,Graphics.LEFT|Graphics.TOP);
        g.setColor(BORDER); g.drawLine(7,top()-2,w-8,top()-2);
        g.setClip(0,top(),w,Math.max(0,end-top()));
        y=top()-scroll;
        for (int i=0;i<count;i++) {
            Row r=rows[i];
            int rh=height(r);
            if (y+rh>top() && y<end) {
                boolean active=i==focus;
                g.setColor(r.type==BUTTON?FACE:INPUT);
                g.fillRoundRect(6,y+3,w-12,rh-6,9,9);
                g.setColor(active?ACCENT:BORDER);
                g.drawRoundRect(6,y+3,w-13,rh-7,9,9);
                g.setFont(bold);
                if (r.type==BUTTON) {
                    g.setColor(INK);
                    g.drawString(r.label,w/2,y+7,Graphics.HCENTER|Graphics.TOP);
                } else {
                    if (!active) g.setColor(MUTED);
                    g.drawString(r.label,13,y+7,Graphics.LEFT|Graphics.TOP);
                    g.setColor(INK);
                    if (r.type==FIELD) {
                        g.setFont(font);
                        g.clipRect(13,y+7+line,w-26,line);
                        g.drawString((r.constraints&TextField.PASSWORD)!=0 && r.value.length()>0
                                ?"****":r.value,13,y+7+line,Graphics.LEFT|Graphics.TOP);
                        g.setClip(0,top(),w,Math.max(0,end-top()));
                    } else {
                        g.drawString(Integer.toString(r.n),w-13,y+7,Graphics.RIGHT|Graphics.TOP);
                        int ty=y+7+line+line/2;
                        int dx=(int)((long)(w-34)*(r.n-r.min)/(r.max-r.min));
                        g.setColor(BORDER); g.fillRect(17,ty-1,w-34,3);
                        g.setColor(ACCENT); g.fillRect(17,ty-1,dx,3);
                        g.fillArc(13+dx,ty-4,9,9,0,360);
                    }
                }
            }
            y+=rh;
        }
        g.setClip(0,0,w,h);
        if (y>end || scroll>0) {
            g.setColor(BORDER);
            int length=y+scroll-top(), view=end-top();
            g.fillRect(w-3,top()+scroll*view/length,2,Math.max(3,view*view/length));
        }
        g.setFont(font); g.setColor(ACCENT);
        g.drawString(status,7,end+3,Graphics.LEFT|Graphics.TOP);
    }
    private void activate(Row r) {
        if (r.type==BUTTON) clicked(r);
        else if (r.type==FIELD) {
            editor=new TextBox(r.label,r.value,r.max,r.constraints);
            editor.addCommand(save); editor.addCommand(cancel);
            editor.setCommandListener(this);
            display.setCurrent(editor);
        }
    }
    protected final void keyPressed(int key) {
        if (count==0) return;
        manualScroll=false;
        int a=getGameAction(key);
        Row r=rows[focus];
        if (a==UP && focus>0) focus--;
        else if (a==DOWN && focus<count-1) focus++;
        else if (a==FIRE) activate(r);
        else if (r.type==RANGE && (a==LEFT || a==RIGHT)) {
            r.n=Math.min(r.max,Math.max(r.min,r.n+(a==LEFT?-1:1)));
            changed(r);
        }
        repaint();
    }
    protected final void keyRepeated(int key) {
        if (getGameAction(key)!=FIRE) keyPressed(key);
    }
    private int hit(int x,int y) {
        if (x<6 || x>=getWidth()-6 || y<top() || y>=bottom()) return -1;
        int pos=top()-scroll;
        for (int i=0;i<count;i++) {
            pos+=height(rows[i]);
            if (y<pos) return i;
        }
        return -1;
    }
    protected final void pointerPressed(int x,int y) {
        pressed=hit(x,y);
        startY=y;
        startScroll=scroll;
        manualScroll=true;
        if (pressed>=0) { focus=pressed; pointerDragged(x,y); repaint(); }
    }
    protected final void pointerDragged(int x,int y) {
        if (pressed<0 || rows[pressed].type!=RANGE) {
            if (Math.abs(y-startY)>5 || pressed==-2) {
                pressed=-2;
                scroll=startScroll+startY-y;
                repaint();
            }
            return;
        }
        Row r=rows[pressed];
        int width=Math.max(1,getWidth()-34);
        r.n=r.min+(Math.min(width,Math.max(0,x-17))*(r.max-r.min)+width/2)/width;
        changed(r); repaint();
    }
    protected final void pointerReleased(int x,int y) {
        int i=pressed;
        pressed=-1;
        if (i>=0 && hit(x,y)==i) {
            manualScroll=false;
            activate(rows[i]);
            repaint();
        }
    }
}
