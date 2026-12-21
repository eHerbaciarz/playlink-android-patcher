package pl.playlink.patcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

public class InstallResult extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent data){
        Lang.polish=context.getSharedPreferences("jobs",Context.MODE_PRIVATE).getBoolean("polish",false);
        int status=data.getIntExtra(PackageInstaller.EXTRA_STATUS,-2);
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
            Intent prompt=data.getParcelableExtra(Intent.EXTRA_INTENT);
            if(prompt!=null)context.startActivity(prompt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }else Toast.makeText(context,status==PackageInstaller.STATUS_SUCCESS?Lang.t("Installed","Zainstalowano"):
            data.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE),Toast.LENGTH_LONG).show();
    }
}
