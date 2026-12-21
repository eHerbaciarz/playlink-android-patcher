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
        var controller=Robolectric.buildActivity(Main.class).setup();
        AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
        assertTrue(dialog.isShowing());
        dialog.dismiss();
        Main main=controller.get();
        View root=main.findViewById(android.R.id.content);
        assertTrue(find(root,"English").isSelected());
        assertTrue(find(root,"Polski").isShown());
        find(root,"Polski").performClick();
        assertNotNull(find(root,"Wybierz uniwersalny APK"));
        controller.pause().stop().destroy();
        Lang.polish=false;
        Main next=Robolectric.buildActivity(Main.class).setup().get();
        root=next.findViewById(android.R.id.content);
        assertTrue(find(root,"Polski").isSelected());
        find(root,"English").performClick();
        assertNotNull(find(root,"Choose a standalone APK"));
    }
}
