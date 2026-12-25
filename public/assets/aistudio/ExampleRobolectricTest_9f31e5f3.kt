package com.example

import android.content.Context
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.domain.i18n.CallingNameResolver
import com.example.domain.model.KinshipKey
import com.example.domain.model.ResolvedRelation
import com.example.ui.components.RelationNameStackBlock
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.RelateYouTheme
import org.junit.Assert.assertEquals
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Ignore("Offline build container does not have Robolectric android-all-instrumented SDK JAR cached")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app name matches Relate-Me`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Relate-Me", appName)
    }

    @Test
    fun `auth screen renders google sign in and guest mode buttons`() {
        composeRule.setContent {
            RelateYouTheme {
                AuthScreen(
                    isSigningIn = false,
                    errorMessage = null,
                    onGoogleSignInClick = {},
                    onContinueAsGuestClick = {}
                )
            }
        }
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithTag("guest_mode_button").assertIsDisplayed()
        composeRule.onNodeWithText("Every Relationship Has a Name.").assertIsDisplayed()
    }

    @Test
    fun `multiple relation names for one person stack down below`() {
        val rel1 = ResolvedRelation(
            kinshipKey = KinshipKey.CROSS_COUSIN_MALE,
            displayTitle = "Cross-Cousin (Male)",
            chainDescription = "Self → Mother → Maternal Uncle → Arjun",
            explanation = "Mother's brother's son",
            steps = emptyList()
        )
        val rel2 = ResolvedRelation(
            kinshipKey = KinshipKey.BROTHER_IN_LAW,
            displayTitle = "Brother-in-Law",
            chainDescription = "Self → Sister → Arjun",
            explanation = "Sister's husband",
            steps = emptyList()
        )
        val rel3 = ResolvedRelation(
            kinshipKey = KinshipKey.CUSTOM,
            displayTitle = "Childhood Mentor",
            chainDescription = "Self → Arjun",
            explanation = "Custom link",
            steps = emptyList(),
            customRelationId = "c1",
            customForwardOrInverseLabel = "Childhood Mentor"
        )
        val calling = CallingNameResolver.resolveAllCallingNamesForPerson(
            relations = listOf(rel1, rel2, rel3),
            personId = "arjun",
            languages = listOf("en", "ta"),
            regionCode = "IN-TN",
            customNames = emptyList()
        )

        composeRule.setContent {
            RelateYouTheme {
                RelationNameStackBlock(
                    relations = listOf(rel1, rel2, rel3),
                    callingPairs = calling,
                    compact = false
                )
            }
        }

        composeRule.onNodeWithText("3 relationship names").assertIsDisplayed()
        composeRule.onNodeWithText("1. Cross-Cousin (Male)").assertIsDisplayed()
        composeRule.onNodeWithText("2. Brother-in-Law").assertIsDisplayed()
        composeRule.onNodeWithText("3. Childhood Mentor").assertIsDisplayed()
    }

    @Test
    fun `rtl mode propagates LayoutDirection Rtl`() {
        var observedDir: LayoutDirection? = null
        composeRule.setContent {
            RelateYouTheme(forceRtl = true) {
                observedDir = LocalLayoutDirection.current
            }
        }
        composeRule.runOnIdle {
            assertEquals(LayoutDirection.Rtl, observedDir)
        }
    }
}
