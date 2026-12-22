package nl.streamcore.metadata.tmdb

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Synthetic fresh install only; never use real tokens or provider network in UI tests. */
@RunWith(AndroidJUnit4::class)
class CompanionExperienceTest {
    @get:Rule val compose=createEmptyComposeRule()
    private val instrumentation get()=InstrumentationRegistry.getInstrumentation()
    private fun capture(name:String){
        compose.waitForIdle()
        val context=instrumentation.targetContext
        val directory=File(context.filesDir,"ux-evidence").apply{mkdirs()}
        val image=checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        File(directory,"$name.png").outputStream().use{check(image.compress(Bitmap.CompressFormat.PNG,100,it))}
        image.recycle()
    }
    @Test fun onboardingPersistsAndDashboardIsReachableWithoutProviders(){
        val context=instrumentation.targetContext
        context.getSharedPreferences("companion_experience",0).edit().clear().commit()
        val intent=Intent(Intent.ACTION_MAIN).setClass(context,LookupActivity::class.java)
        ActivityScenario.launch<LookupActivity>(intent).use{scenario->
            compose.onNodeWithTag("onboarding-next").assertIsDisplayed()
            capture("01-welcome")
            compose.onNodeWithTag("onboarding-next").performClick()
            capture("02-metadata")
            scenario.recreate()
            compose.onNodeWithTag("onboarding-next").assertIsDisplayed()
            // Locale-independent primary navigation; the next screen must still be step 2.
            check(compose.onAllNodesWithText("TMDB",substring=true).fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithTag("onboarding-next").performClick()
            compose.onNodeWithText("Digital Digest").assertExists()
            capture("03-trailers")
            compose.onNodeWithTag("onboarding-next").performClick()
            capture("04-pair")
            compose.onNodeWithTag("onboarding-next").performClick()
            capture("05-summary")
            compose.onNodeWithTag("onboarding-next").performClick()
            compose.onNodeWithText("Artwork").assertExists()
            capture("06-dashboard")
            scenario.recreate()
            compose.onNodeWithTag("onboarding-next").assertDoesNotExist()
        }
    }
}
