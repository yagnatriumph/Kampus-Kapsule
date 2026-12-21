package com.campusweb.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.campusweb.app.MainActivity
import org.junit.Rule
import org.junit.Test

class CampusNavigationTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomBarDisplaysFiveTabsAndNavigates() {
        composeTestRule.onNodeWithText("Home").assertIsDisplayed()
        composeTestRule.onNodeWithText("Timetable").assertIsDisplayed()
        composeTestRule.onNodeWithText("Attendance").assertIsDisplayed()
        composeTestRule.onNodeWithText("Marks").assertIsDisplayed()
        composeTestRule.onNodeWithText("More").assertIsDisplayed()

        composeTestRule.onNodeWithText("Attendance").performClick()
        composeTestRule.onNodeWithText("Foresight Calendar").assertIsDisplayed()

        composeTestRule.onNodeWithText("Marks").performClick()
        composeTestRule.onNodeWithText("Marks & GPA").assertIsDisplayed()

        composeTestRule.onNodeWithText("More").performClick()
        composeTestRule.onNodeWithText("Holidays & Exam Days").assertIsDisplayed()
    }
}
