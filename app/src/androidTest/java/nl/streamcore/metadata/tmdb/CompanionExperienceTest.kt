package nl.streamcore.metadata.tmdb

import android.content.Intent
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Synthetic fresh install only; never use real tokens or provider network in UI tests. */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class CompanionExperienceTest {
    @get:Rule val compose=createEmptyComposeRule()
    private val instrumentation get()=InstrumentationRegistry.getInstrumentation()
    private fun capture(name:String,en:String,nl:String){
        val context=instrumentation.targetContext
        val title=if(context.resources.configuration.locales[0].language=="nl")nl else en
        compose.onNodeWithText(title).assertIsDisplayed()
        compose.waitForIdle()
        instrumentation.waitForIdleSync()
        // Capture the synchronized Compose root, not a potentially stale system compositor frame.
        val image=compose.onRoot().captureToImage().asAndroidBitmap()
        // Public Downloads on the disposable API 29 emulator survives Gradle uninstall.
        // Only synthetic fresh-install screenshots, never credentials or production data.
        val resolver=context.contentResolver
        val uri=checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,ContentValues().apply{
            put(MediaStore.MediaColumns.DISPLAY_NAME,"$name.png")
            put(MediaStore.MediaColumns.MIME_TYPE,"image/png")
            put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/streamcore-ux")
            put(MediaStore.MediaColumns.IS_PENDING,1)
        }))
        try{
            checkNotNull(resolver.openOutputStream(uri)).use{check(image.compress(Bitmap.CompressFormat.PNG,100,it))}
            check(resolver.update(uri,ContentValues().apply{put(MediaStore.MediaColumns.IS_PENDING,0)},null,null)==1)
        }finally{image.recycle()}
    }
    /** Without an app that asks, extras alone must not open the short page, choose a language or switch the demo on. */
    @Test fun extrasWithoutACallerDoNothing(){
        val context=instrumentation.targetContext
        context.getSharedPreferences("companion_experience",0).edit().clear().commit()
        val before=DemoMode.on
        val intent=Intent(Intent.ACTION_MAIN).setClass(context,LookupActivity::class.java)
            .putExtra("nl.streamcore.extra.ONBOARDING",true).putExtra("nl.streamcore.extra.APP_LANGUAGE","nl").putExtra("nl.streamcore.extra.DEMO_CATALOG",true)
        ActivityScenario.launch<LookupActivity>(intent).use{
            compose.onNodeWithTag("onboarding-next").assertIsDisplayed()
            compose.onNodeWithTag("together-allow").assertDoesNotExist()
        }
        check(DemoMode.on==before && !context.getSharedPreferences("companion_experience",0).contains("language"))
    }
    @Test fun onboardingPersistsAndDashboardIsReachableWithoutProviders(){
        val context=instrumentation.targetContext
        context.getSharedPreferences("companion_experience",0).edit().clear().commit()
        context.getSharedPreferences("trailer_sources",0).edit().clear().commit()
        val intent=Intent(Intent.ACTION_MAIN).setClass(context,LookupActivity::class.java)
        ActivityScenario.launch<LookupActivity>(intent).use{scenario->
            compose.onNodeWithTag("onboarding-next").assertIsDisplayed()
            // Version and build stand at the top of every page, the way StreamCore shows them.
            val own=context.packageManager.getPackageInfo(context.packageName,0)
            compose.onNodeWithTag("app-version").assertIsDisplayed().assertTextContains("${own.versionName} · build ${own.longVersionCode}",substring=true)
            capture("01-welcome","Bring your catalog to life","Breng je catalogus tot leven")
            compose.onNodeWithTag("onboarding-next").performClick()
            capture("02-metadata","Connect your TMDB account","Verbind je TMDB-account")
            scenario.recreate()
            compose.onNodeWithTag("onboarding-next").assertIsDisplayed()
            // Locale-independent primary navigation; the next screen must still be step 2.
            check(compose.onAllNodesWithText("TMDB",substring=true).fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithTag("onboarding-next").performClick()
            compose.onNodeWithText("Digital Digest").assertExists()
            capture("03-trailers","Trailers and subtitles","Trailers en ondertitels")
            // Opening another app is off until the user chooses it here, and the choice survives.
            compose.onNodeWithTag("source-youtube").performScrollTo().assertIsOff().performClick().assertIsOn()
            check(TrailerSources(context).descriptors(false).isEmpty() && TrailerSources(context).descriptors(true).single().id=="youtube")
            scenario.recreate()
            compose.onNodeWithTag("source-youtube").performScrollTo().assertIsOn().performClick().assertIsOff()
            check(TrailerSources(context).descriptors(true).isEmpty())
            compose.onNodeWithTag("onboarding-next").performClick()
            capture("04-pair","Pair with StreamCore","Koppelen met StreamCore")
            compose.onNodeWithTag("onboarding-next").performClick()
            capture("05-summary","Ready to use","Klaar voor gebruik")
            compose.onNodeWithTag("onboarding-next").performClick()
            compose.onNodeWithText("Artwork").assertExists()
            capture("06-dashboard","Overview","Overzicht")
            // The switch is stored; nothing is fetched by looking at it.
            compose.onNodeWithTag("section-series").performScrollTo().performClick()
            compose.onNodeWithTag("series-updates").performScrollTo().assertIsOn().performClick().assertIsOff()
            check(!SeriesList(context).enabled)
            compose.onNodeWithTag("support-open").performScrollTo().assertIsDisplayed()
            scenario.recreate()
            compose.onNodeWithTag("onboarding-next").assertDoesNotExist()
            SeriesList(context).enabled=true
        }
    }
}
