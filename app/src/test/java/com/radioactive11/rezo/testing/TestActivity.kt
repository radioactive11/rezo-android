package com.radioactive11.rezo.testing

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * A Compose test rule for tests that draw composables with Robolectric, plus the one step it needs
 * here: Compose tests open a plain ComponentActivity, which isn't in the app's manifest, so
 * Robolectric is told about it first. Use [composeRule] as the compose rule and [rules] as the
 * test's @get:Rule:
 *
 * ```
 * private val compose = composeRule()
 * @get:Rule val rules = compose.withTestActivity()
 * ```
 */
fun composeRule(): AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity> =
    createAndroidComposeRule<ComponentActivity>()

fun TestRule.withTestActivity(): TestRule = RuleChain.outerRule(RegisterTestActivity).around(this)

private object RegisterTestActivity : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            val app = RuntimeEnvironment.getApplication()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app, ComponentActivity::class.java))
            base.evaluate()
        }
    }
}
