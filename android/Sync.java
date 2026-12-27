package info.mourey.quotas;
import android.app.job.*;
public class Sync extends JobService {
 public boolean onStartJob(JobParameters p){new Thread(()->{Widget.sync(this);jobFinished(p,false);}).start();return true;}
 public boolean onStopJob(JobParameters p){return false;}
}
