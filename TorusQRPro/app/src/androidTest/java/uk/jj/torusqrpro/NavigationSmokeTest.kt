// SPDX-License-Identifier: GPL-3.0-only
// Torus QR Pro – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package uk.jj.torusqrpro

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class NavigationSmokeTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    @Test fun fiveSectionDock(){rule.waitUntil(20_000){rule.activity.model.ready};rule.waitForIdle();rule.onNodeWithText("Create",substring=false).performClick();rule.onNodeWithText("Build, verify and export professional codes.").assertExists();rule.onNodeWithText("Analyse",substring=false).performClick();rule.onNodeWithText("Understand what a code contains before acting.").assertExists();rule.onNodeWithText("Settings",substring=false).performClick();rule.onNodeWithText("Privacy dashboard").assertExists()}
}
