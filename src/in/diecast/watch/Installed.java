package in.diecast.watch;
import android.content.*;
import android.content.pm.PackageInstaller;
/** Android's answer while installing an update: first it asks the person to confirm. */
public class Installed extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (i.getIntExtra(PackageInstaller.EXTRA_STATUS, 1) != PackageInstaller.STATUS_PENDING_USER_ACTION) return;
        Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
        if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
