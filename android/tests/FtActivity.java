package dev.ft;

import static java.nio.charset.StandardCharsets.UTF_8;
import java.util.ArrayList;
import java.util.List;

// Stand-in for the Android host. Exercise the actual JNI export and C++ demo.
public class FtActivity {
    private native void drawNative(byte[] key,float amount,byte[] value);
    final List<String> rows=new ArrayList<>();
    private void emit(int kind,byte[] label,float position,byte[] data,boolean enabled) {
        rows.add(kind+":"+new String(label,UTF_8)+":"+new String(data,UTF_8));
    }
    void render(String key,float amount,String text,String expected) {
        rows.clear();
        drawNative(key.getBytes(UTF_8),amount,text.getBytes(UTF_8));
        if (!rows.contains(expected)) throw new AssertionError(rows);
    }
    public static void main(String[] args) {
        System.loadLibrary("ftapp");
        FtActivity host=new FtActivity();
        host.render("",0,"","0:$48.30 each:");
        host.render("Bill amount",0,"100,00","0:$57.50 each:");
        host.render("Tip (%)",1,"","0:$65.00 each:");
        host.render("Split between two",0,"","0:$130.00 total:");
        host.render("Bill amount",0,"10.2","0:$13.26 total:");
        host.render("Round up to whole dollars",1,"","0:$14.00 total:");
        host.render("Bill amount",0,"12345678901234567🙂","5:Bill amount:12345678901234567");
        host.render("Reset",0,"","8:Values reset:");
        host.render("",0,"","0:$48.30 each:");
        System.out.println("FT Android JNI checks passed");
    }
}
