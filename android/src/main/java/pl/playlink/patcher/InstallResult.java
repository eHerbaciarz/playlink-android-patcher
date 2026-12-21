package pl.playlink.patcher;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.os.Bundle;
import android.widget.Toast;

public class InstallResult extends Activity {
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        Intent data=getIntent();
        int status=data.getIntExtra(PackageInstaller.EXTRA_STATUS,-2);
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
            Intent prompt=data.getParcelableExtra(Intent.EXTRA_INTENT);
            if(prompt!=null)startActivity(prompt);
        }else Toast.makeText(this,status==PackageInstaller.STATUS_SUCCESS?"Zainstalowano":
            data.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE),Toast.LENGTH_LONG).show();
        finish();
    }
}
