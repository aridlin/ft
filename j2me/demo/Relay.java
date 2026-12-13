package demo;

import java.io.*;
import javax.microedition.io.*;

final class Relay {
    static boolean validHost(String host) {
        int split=host.indexOf(':');
        if (split<1 || split==host.length()-1) return false;
        int port=0;
        for (int i=0;i<host.length();i++) {
            char c=host.charAt(i);
            boolean digit=c>='0' && c<='9';
            if (i<split && !digit && !(c>='a' && c<='z') && !(c>='A' && c<='Z')
                    && c!='.' && c!='-') return false;
            if (i>split) {
                if (!digit) return false;
                port=port*10+c-'0';
                if (port>65535) return false;
            }
        }
        return port>0;
    }
    static String send(String address,String pin,int rating,String text) {
        HttpConnection http=null;
        OutputStream out=null;
        try {
            http=(HttpConnection)Connector.open("http://"+address+"/review",Connector.READ_WRITE,true);
            http.setRequestMethod(HttpConnection.POST);
            http.setRequestProperty("Content-Type","text/plain; charset=utf-8");
            http.setRequestProperty("X-FT-Code",pin);
            http.setRequestProperty("X-FT-Stars",Integer.toString(rating));
            byte[] data=text.getBytes("UTF-8");
            http.setRequestProperty("Content-Length",Integer.toString(data.length));
            out=http.openOutputStream();
            out.write(data);
            out.close(); out=null;
            switch (http.getResponseCode()) {
                case 201: return "Preview saved";
                case 204: return "Sent to printer";
                case 403: return "Check code";
                case 400: return "Check review";
                default: return "Check CP1 host";
            }
        } catch (SecurityException e) { return "Network denied"; }
        catch (IOException e) { return "Check connection"; }
        catch (IllegalArgumentException e) { return "Check address"; }
        finally {
            if (out!=null) try { out.close(); } catch (IOException ignored) {}
            if (http!=null) try { http.close(); } catch (IOException ignored) {}
        }
    }
}
