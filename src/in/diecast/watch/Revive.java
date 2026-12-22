package in.diecast.watch;
import android.app.job.*;
public class Revive extends JobService {
    @Override public boolean onStartJob(JobParameters p) { if (Data.on(this) && !WatchService.alive) Data.startWatch(this, "start"); return false; }
    @Override public boolean onStopJob(JobParameters p) { return false; }
}
