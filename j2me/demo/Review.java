package demo;

import dev.ft.FtScreen;
import javax.microedition.lcdui.*;
import javax.microedition.midlet.MIDlet;

public final class Review extends MIDlet {
    private Panel panel;
    protected void startApp() {
        Display d=Display.getDisplay(this);
        if (panel==null) {
            panel=new Panel(d);
            d.setCurrent(panel);
        }
    }
    protected void pauseApp() {}
    protected void destroyApp(boolean unconditional) {}

    private final class Panel extends FtScreen {
        private final Display display;
        private final Command exit=new Command("Exit",Command.EXIT,1);
        private final Row review=input("Review","Hello from FT!",160,TextField.ANY);
        private final Row stars=slider("Stars",5,1,5);
        private final Row host=input("CP1 host","127.0.0.1:8765",80,TextField.NON_PREDICTIVE);
        private final Row code=input("Pairing code","",8,TextField.NUMERIC|TextField.PASSWORD);
        private boolean busy;

        Panel(Display d) {
            super(d,"Paperang",5);
            display=d;
            button("Send to CP1");
            addCommand(exit);
        }
        protected void command(Command c) {
            if (c==exit) notifyDestroyed();
        }
        protected void changed(Row row) {
            if (!busy) status("");
        }
        protected void clicked(Row button) {
            if (busy) return;
            final String address=host.text().trim(), pin=code.text(), body=review.text().trim();
            final int rating=stars.number();
            if (body.length()==0) { status("Enter a review"); return; }
            if (!Relay.validHost(address)) { status("Use host:port"); return; }
            if (pin.length()!=8) { status("Enter 8 digits"); return; }
            busy=true;
            status("Sending...");
            new Thread(new Runnable() {
                public void run() {
                    final String result=Relay.send(address,pin,rating,body);
                    display.callSerially(new Runnable() {
                        public void run() { busy=false; status(result); }
                    });
                }
            }).start();
        }
    }
}
