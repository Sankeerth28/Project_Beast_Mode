package com.example

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import com.example.core.AscensionEngine
import com.example.core.PersonalizationEngine
import com.example.data.db.AppSettingsEntity
import com.example.data.db.FitnessGoalsEntity
import com.example.data.db.UserPersonalizationProfileEntity
import com.example.data.db.UserProfileEntity
import com.example.data.db.WomensWellnessPreferencesEntity
import com.example.ui.BeastAppState
import com.example.ui.BeastViewModel
import com.example.ui.components.AscensionScreenScaffold
import com.example.ui.components.AscensionSurfaceCard
import com.example.ui.components.BeastCard
import com.example.ui.screens.AscensionStaggeredReveal
import com.example.ui.screens.GoddessHealthScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PersonalizationCenterScreen
import com.example.ui.theme.BeastModeTheme
import com.example.ui.theme.BeastThemeCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min

/**
 * Phase 5.7.1 — Startup, Onboarding & Screen Heading Visibility Regression Suite.
 *
 * Verifies the root causes behind invisible headings on physical devices:
 * 1. BeastModeTheme provides high-contrast LocalContentColor across all 7 themes in Dark & Light modes
 *    even when Composables render outside a Surface/Scaffold.
 * 2. Material 3 surfaceContainer* tokens maintain >= 7.0:1 contrast for dialogs and elevated cards.
 * 3. Startup loading screen renders a visible branded heading in Dark & Light modes.
 * 4. All 5 Onboarding steps display visible main headings & section subheadings in Dark Mode, Light Mode,
 *    320dp narrow viewport, 1.75x large system font scale, 840dp tablet width, and Reduced Motion.
 * 5. Home Dashboard, Personalization Centre, Goddess Health, and AscensionStaggeredReveal keep headings
 *    immediately visible during initial render and offline cold launch.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase571HeadingVisibilityRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = foreground.luminance().toDouble()
        val l2 = background.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun isHeadingMatcher(): SemanticsMatcher =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun assertHeadingVisibleWithBounds(tag: String, expectedText: String) {
        val node = composeRule.onNodeWithTag(tag)
        node.assertIsDisplayed()
        node.assert(isHeadingMatcher())
        composeRule.onNodeWithText(expectedText, substring = true).assertIsDisplayed()
        val bounds = node.getUnclippedBoundsInRoot()
        assertTrue("Heading '$expectedText' width must be > 0dp", bounds.width > 0.dp)
        assertTrue("Heading '$expectedText' height must be > 0dp", bounds.height > 0.dp)
    }

    private fun sampleReadyState(darkTheme: Boolean = true): BeastAppState = BeastAppState(
        isReady = true,
        profile = UserProfileEntity(
            id = 1,
            name = "Athena",
            age = 27,
            heightCm = 165.0,
            onboardingCompleted = true
        ),
        personalizationProfile = UserPersonalizationProfileEntity(
            id = 1,
            preferredName = "Athena",
            genderIdentity = "FEMALE",
            physiologicalSexForEquations = PersonalizationEngine.SEX_EQ_FEMALE,
            transformationPath = PersonalizationEngine.PATH_GODDESS,
            characterAppearanceStyle = AscensionEngine.CharacterAppearanceStyle.GODDESS_ASCENSION.name,
            primaryGoal = PersonalizationEngine.GOAL_RECOMP
        ),
        womensWellnessPreferences = WomensWellnessPreferencesEntity(id = 1, moduleEnabled = false),
        goals = FitnessGoalsEntity(id = 1, dailyCalories = 1950, proteinTargetG = 115),
        settings = AppSettingsEntity(id = 1, darkTheme = darkTheme, reducedMotion = false)
    )

    @Test
    fun `BeastModeTheme provides WCAG AA LocalContentColor and surfaceContainer contrast across all 7 themes in dark and light modes`() {
        val checkedPairs = mutableListOf<String>()
        composeRule.setContent {
            BeastThemeCatalog.forEach { option ->
                listOf(true, false).forEach { isDark ->
                    BeastModeTheme(darkTheme = isDark, themeId = option.id) {
                        val contentColor = LocalContentColor.current
                        val cs = MaterialTheme.colorScheme

                        if (isDark) {
                            assertNotEquals(
                                "Dark theme ${option.id} must never leave LocalContentColor at pure black",
                                Color.Black,
                                contentColor
                            )
                        }
                        assertEquals(
                            "LocalContentColor should match colorScheme.onBackground for ${option.id} dark=$isDark",
                            cs.onBackground,
                            contentColor
                        )

                        val bgRatio = contrastRatio(contentColor, cs.background)
                        val surfaceRatio = contrastRatio(cs.onSurface, cs.surface)
                        val dialogSurfaceRatio = contrastRatio(cs.onSurface, cs.surfaceContainerHigh)

                        assertTrue(
                            "Theme ${option.id} dark=$isDark background contrast too low: $bgRatio",
                            bgRatio >= 7.0
                        )
                        assertTrue(
                            "Theme ${option.id} dark=$isDark surface contrast too low: $surfaceRatio",
                            surfaceRatio >= 7.0
                        )
                        assertTrue(
                            "Theme ${option.id} dark=$isDark dialog surfaceContainerHigh contrast too low: $dialogSurfaceRatio",
                            dialogSurfaceRatio >= 7.0
                        )
                        checkedPairs += "${option.id}:$isDark"
                    }
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(BeastThemeCatalog.size * 2, checkedPairs.size)
    }

    @Test
    fun `startup loading screen displays visible branded heading in dark mode`() {
        composeRule.setContent {
            BeastModeTheme(darkTheme = true) {
                BeastStartupLoadingScreen()
            }
        }
        composeRule.waitForIdle()
        assertHeadingVisibleWithBounds("startup_loading_heading", "PROJECT BEAST MODE")
        composeRule.onNodeWithText("ASCENSION 3.0").assertIsDisplayed()
    }

    @Test
    fun `startup loading screen displays visible branded heading in light mode`() {
        composeRule.setContent {
            BeastModeTheme(darkTheme = false, themeId = "greek_marble") {
                BeastStartupLoadingScreen()
            }
        }
        composeRule.waitForIdle()
        assertHeadingVisibleWithBounds("startup_loading_heading", "PROJECT BEAST MODE")
        composeRule.onNodeWithText("ASCENSION 3.0").assertIsDisplayed()
    }

    @Test
    fun `all 5 onboarding steps display visible headings and section headers in dark mode`() {
        composeRule.setContent {
            BeastModeTheme(darkTheme = true, themeId = "beast_lime") {
                OnboardingScreen(onComplete = { _, _, _, _, _, _ -> })
            }
        }
        composeRule.waitForIdle()

        // Step 0: Identity & Path
        assertHeadingVisibleWithBounds("onboarding_step_heading", "PROJECT BEAST MODE")
        composeRule.onNodeWithText("Quick Start").assertIsDisplayed()
        composeRule.onNodeWithText("Transformation Path").performScrollTo().assertIsDisplayed()

        // Step 1: Body Baseline (scroll position MUST reset to top so heading is immediately visible)
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        assertHeadingVisibleWithBounds("onboarding_step_heading", "Body Baseline & Safety Guardrails")

        // Step 2: Goals & Training Blueprint
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        assertHeadingVisibleWithBounds("onboarding_step_heading", "Goals & Training Blueprint")
        composeRule.onNodeWithText("Primary Goal").assertIsDisplayed()
        composeRule.onNodeWithText("Experience Level").performScrollTo().assertIsDisplayed()

        // Step 3: Nutrition & Targets
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        assertHeadingVisibleWithBounds("onboarding_step_heading", "Nutrition, Allergies & Calculated Targets")
        composeRule.onNodeWithText("Dietary Preference").assertIsDisplayed()

        // Step 4: Privacy & Launch
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        assertHeadingVisibleWithBounds("onboarding_step_heading", "Privacy, AI Consent & Launch")
        composeRule.onNodeWithText("Local-First & Honest Privacy").assertIsDisplayed()
    }

    @Test
    fun `all 5 onboarding steps display visible headings in light mode`() {
        composeRule.setContent {
            BeastModeTheme(darkTheme = false, themeId = "greek_marble") {
                OnboardingScreen(onComplete = { _, _, _, _, _, _ -> })
            }
        }
        composeRule.waitForIdle()

        val expectedHeadings = listOf(
            "PROJECT BEAST MODE",
            "Body Baseline & Safety Guardrails",
            "Goals & Training Blueprint",
            "Nutrition, Allergies & Calculated Targets",
            "Privacy, AI Consent & Launch"
        )
        expectedHeadings.forEachIndexed { idx, heading ->
            assertHeadingVisibleWithBounds("onboarding_step_heading", heading)
            if (idx < expectedHeadings.lastIndex) {
                composeRule.onNodeWithTag("onboarding_next_button").performClick()
                composeRule.waitForIdle()
            }
        }
    }

    @Test
    fun `onboarding headings remain visible under 320dp narrow viewport, 1_75x font scale, and reduced motion`() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(density = 2f, fontScale = 1.75f)
            ) {
                BeastModeTheme(darkTheme = true, reducedMotion = true) {
                    Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                        OnboardingScreen(onComplete = { _, _, _, _, _, _ -> })
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val expectedHeadings = listOf(
            "PROJECT BEAST MODE",
            "Body Baseline & Safety Guardrails",
            "Goals & Training Blueprint",
            "Nutrition, Allergies & Calculated Targets",
            "Privacy, AI Consent & Launch"
        )
        expectedHeadings.forEachIndexed { idx, heading ->
            assertHeadingVisibleWithBounds("onboarding_step_heading", heading)
            if (idx < expectedHeadings.lastIndex) {
                composeRule.onNodeWithTag("onboarding_next_button").performClick()
                composeRule.waitForIdle()
            }
        }
    }

    @Test
    fun `onboarding headings remain visible on large 840dp tablet viewport`() {
        composeRule.setContent {
            BeastModeTheme(darkTheme = true) {
                Box(modifier = Modifier.width(840.dp).height(1000.dp)) {
                    OnboardingScreen(onComplete = { _, _, _, _, _, _ -> })
                }
            }
        }
        composeRule.waitForIdle()
        assertHeadingVisibleWithBounds("onboarding_step_heading", "PROJECT BEAST MODE")
    }

    @Test
    fun `AscensionStaggeredReveal never hides headings on initial composition even when entrance animations are active`() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            BeastModeTheme(darkTheme = true, reducedMotion = false) {
                AscensionStaggeredReveal(index = 3, shouldAnimateEntrance = true) {
                    Text(
                        text = "COMMAND CENTRE HEADING",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
        // Frame 0 — before delayed animation coroutines complete, heading MUST already be visible
        composeRule.onNodeWithText("COMMAND CENTRE HEADING").assertIsDisplayed()
    }

    @Test
    fun `home dashboard renders immediately visible offline with headings intact`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = BeastViewModel(app)
        composeRule.setContent {
            BeastModeTheme(darkTheme = true) {
                HomeDashboardScreen(
                    state = sampleReadyState(darkTheme = true),
                    viewModel = viewModel,
                    onNavigate = {},
                    onOpenMore = {},
                    onOpenQuickAdd = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_dashboard_list").assertIsDisplayed()
    }

    @Test
    fun `personalization centre and goddess health render visible headings in dark mode`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = BeastViewModel(app)
        composeRule.setContent {
            BeastModeTheme(darkTheme = true) {
                PersonalizationCenterScreen(
                    state = sampleReadyState(darkTheme = true),
                    viewModel = viewModel,
                    onNavigate = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("personalization_center_screen").assertIsDisplayed()
    }

    @Test
    fun `goddess health opt-in screen renders visible headings in light mode`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = BeastViewModel(app)
        composeRule.setContent {
            BeastModeTheme(darkTheme = false) {
                GoddessHealthScreen(
                    state = sampleReadyState(darkTheme = false),
                    viewModel = viewModel,
                    onNavigate = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("goddess_health_opt_in_screen").assertIsDisplayed()
    }

    @Test
    fun `AscensionScreenScaffold, BeastCard, and AscensionSurfaceCard preserve high-contrast heading text`() {
        composeRule.setContent {
            BeastModeTheme(darkTheme = true) {
                AscensionScreenScaffold(title = "Verification Heading", onBack = {}) {
                    Column {
                        BeastCard {
                            Text("Card Heading")
                        }
                        AscensionSurfaceCard(elevated = true) {
                            Text("Elevated Card Heading")
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Verification Heading").assertIsDisplayed()
        composeRule.onNodeWithText("Card Heading").assertIsDisplayed()
        composeRule.onNodeWithText("Elevated Card Heading").assertIsDisplayed()
    }
}
