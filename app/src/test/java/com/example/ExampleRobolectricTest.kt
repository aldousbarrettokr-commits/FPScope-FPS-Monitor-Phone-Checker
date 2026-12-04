package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DiagnosticStatus
import com.example.ui.defaultDiagnosticCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `app name matches FPScope`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("FPScope", appName)
  }

  @Test
  fun `diagnostic catalog contains all expected categories and unique ids`() {
    val catalog = defaultDiagnosticCatalog()
    assertTrue(catalog.size >= 20)
    assertEquals(catalog.size, catalog.map { it.testId }.distinct().size)
    assertTrue(catalog.all { it.status == DiagnosticStatus.UNTESTED })
  }
}
