package dev.plume

import android.content.Intent
import android.content.pm.*
import android.view.KeyEvent
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-w960dp-h540dp-land-television-xhdpi")
class NovaRemoteSetupTest {
    @Test fun learnOptionalKeyThenOpenOnceAndRestoreNativeBehavior(){
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try{
            val a=ctrl.get();shadowOf(android.os.Looper.getMainLooper()).idle()
            val r=a.remote;val k=KeyEvent.KEYCODE_PROG_BLUE
            fun press(code:Int,action:Int,repeat:Int=0)=r.key(KeyEvent(1,2,action,code,repeat))
            assertFalse(press(k,0));a.go("settings:youtube");r.learn()
            for(code in listOf(KeyEvent.KEYCODE_HOME,KeyEvent.KEYCODE_BACK,KeyEvent.KEYCODE_VOLUME_UP,KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_2,KeyEvent.KEYCODE_A,KeyEvent.KEYCODE_UNKNOWN))
                assertFalse(press(code,0))
            assertTrue(press(k,0));assertTrue(press(k,0,1));assertTrue(press(k,1))
            a.dialog!!.window!!.decorView.findViewWithTag<View>("menu:0").performClick()
            assertNotNull(r.mapping)
            val pkg=NovaRemoteSetup.YOUTUBE
            val app=ApplicationInfo().apply {packageName=pkg;enabled=true}
            val act=ActivityInfo().apply {packageName=pkg;name=pkg+".Tv";applicationInfo=app;enabled=true;exported=true}
            val pm=shadowOf(a.packageManager)
            pm.installPackage(PackageInfo().apply {packageName=pkg;applicationInfo=app;activities=arrayOf(act)})
            pm.addResolveInfoForIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER).setPackage(pkg),
                ResolveInfo().apply {activityInfo=act;isDefault=true})
            a.go("home");assertTrue(press(k,0));assertTrue(press(k,0,2));assertTrue(press(k,1))
            assertEquals(pkg,shadowOf(a).nextStartedActivity.component!!.packageName)
            assertFalse(press(k,1));assertNull(shadowOf(a).nextStartedActivity)
            r.native();assertFalse(press(k,0));assertNull(r.mapping)
            assertFalse(a.launchApp("tv.missing.app"))
        }finally{ctrl.pause().stop().destroy()}
    }
    @Test fun systemHomeSetupUsesAvailableRoleOrSettingsAndReturnsToAccueil(){
        val ctrl=Robolectric.buildActivity(NovaHomeActivity::class.java).setup()
        try {
            val a=ctrl.get();shadowOf(android.os.Looper.getMainLooper()).idle();val remote=a.remote
            assertFalse(remote.roleAvailable);a.go("settings:homebutton")
            assertNotNull(a.ui.findViewWithTag<View>("home:restore"))
            remote.configureHome()
            assertEquals(android.provider.Settings.ACTION_HOME_SETTINGS,shadowOf(a).nextStartedActivity.action)
            a.go("apps");ctrl.newIntent(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
            assertEquals("home",a.page)
            remote.testHome();assertTrue(shadowOf(a).nextStartedActivity.hasCategory(Intent.CATEGORY_HOME))
            val manager=a.getSystemService(android.app.role.RoleManager::class.java)
            shadowOf(manager).addAvailableRole(android.app.role.RoleManager.ROLE_HOME);assertTrue(remote.roleAvailable)
            remote.configureHome()
            assertEquals(manager.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME).action,shadowOf(a).nextStartedActivity.action)
            shadowOf(manager).addHeldRole(android.app.role.RoleManager.ROLE_HOME);assertTrue(remote.holdsHomeRole)
            assertEquals(remote.defaultHome==a.packageName,remote.isHome)
        }finally{ctrl.pause().stop().destroy()}
    }
}
