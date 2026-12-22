package in.diecast.watch;
import android.app.job.*;
public class Revive extends JobService {
    @Override public boolean onStartJob(JobParameters p) { if (!Data.on(this)) Data.safetyNet(this); else Data.startWatch(this, "start"); return false; }
    @Override public boolean onStopJob(JobParameters p) { return false; }
}
