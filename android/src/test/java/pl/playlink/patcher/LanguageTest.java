package pl.playlink.patcher;

import android.app.AlertDialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class LanguageTest {
    private View find(View v,String label){
        if(v instanceof TextView && label.contentEquals(((TextView)v).getText()))return v;
        if(v instanceof ViewGroup){
            ViewGroup group=(ViewGroup)v;
            for(int i=0;i<group.getChildCount();i++){
                View found=find(group.getChildAt(i),label);
                if(found!=null)return found;
            }
        }
        return null;
    }
    @Test public void switchAndRestoreLanguage(){
        android.content.pm.PackageInfo game=new android.content.pm.PackageInfo();
        game.packageName="com.playstation.hiddenagenda";
        game.applicationInfo=new android.content.pm.ApplicationInfo();
        game.applicationInfo.packageName=game.packageName;
        game.applicationInfo.nonLocalizedLabel="Ukryty Plan";
        game.applicationInfo.sourceDir="/data/app/hiddenagenda/base.apk";
        org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication().getPackageManager()).installPackage(game);
        org.robolectric.android.controller.ActivityController<Main> controller=Robolectric.buildActivity(Main.class).setup();
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(dialog.isShowing());
        dialog.dismiss();
        Main main=controller.get();
        View root=main.findViewById(android.R.id.content);
        View green=find(root,"Hidden Agenda • No patch needed");
        assertNotNull(green);
        assertEquals(0xffc9f3d9,green.getBackgroundTintList().getDefaultColor());
        assertTrue(find(root,"English").isSelected());
        assertTrue(find(root,"Polski").isShown());
        find(root,"Polski").performClick();
        assertNotNull(find(root,"Wybierz plik APK"));
        find(root,"Ukryty Plan • Nie wymaga poprawki").performClick();
        AlertDialog info=ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(info.isShowing());
        assertNotNull(find(info.getWindow().getDecorView(),"Ta gra nie wymaga poprawki."));
        info.dismiss();
        main.getSharedPreferences("jobs",0).edit().putString("replace",game.packageName)
            .putString("removing",game.packageName).commit();
        main.onActivityResult(Main.REMOVE_GAME,0,null);
        assertTrue(main.installed(game.packageName));
        assertNull(main.getSharedPreferences("jobs",0).getString("removing",null));
        assertEquals(game.packageName,main.getSharedPreferences("jobs",0).getString("replace",null));
        controller.pause().stop().destroy();
        Lang.polish=false;
        Main next=Robolectric.buildActivity(Main.class).setup().get();
        root=next.findViewById(android.R.id.content);
        assertTrue(find(root,"Polski").isSelected());
        find(root,"English").performClick();
        assertNotNull(find(root,"Choose an APK file"));
        String error="INSTALL_FAILED_UPDATE_INCOMPATIBLE: Existing package com.playstation.knowledge";
        new InstallResult().onReceive(next,new android.content.Intent()
            .putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS,android.content.pm.PackageInstaller.STATUS_FAILURE_CONFLICT)
            .putExtra("gamePackage","com.playstation.knowledge")
            .putExtra(android.content.pm.PackageInstaller.EXTRA_STATUS_MESSAGE,error));
        next.draw();
        assertNotNull(find(root,"Copy details"));
        assertTrue(next.getSharedPreferences("jobs",0).getString("installResult","").endsWith(error));
    }
}
