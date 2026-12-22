package in.diecast.watch;
import android.content.*;
public class Wake extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Data.safetyNet(c);
        if (Data.on(c)) Data.startWatch(c, "tick".equals(i.getAction()) ? "tick" : "start");
    }
}
