package com.example

import com.example.data.local.DiagnosticStatus
import com.example.ui.DiagnosticCategories
import com.example.ui.defaultDiagnosticCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun diagnosticCatalog_hasAllCategoriesAndUniqueIds() {
    val catalog = defaultDiagnosticCatalog()
    assertTrue(catalog.size >= 20)
    assertEquals(catalog.size, catalog.map { it.testId }.distinct().size)
    assertTrue(catalog.all { it.status == DiagnosticStatus.UNTESTED })
    val categories = catalog.map { it.category }.toSet()
    assertTrue(categories.contains(DiagnosticCategories.DISPLAY))
    assertTrue(categories.contains(DiagnosticCategories.HARDWARE))
    assertTrue(categories.contains(DiagnosticCategories.BATTERY_THERMAL))
    assertTrue(categories.contains(DiagnosticCategories.SENSORS))
    assertTrue(categories.contains(DiagnosticCategories.CONNECTIVITY))
    assertTrue(categories.contains(DiagnosticCategories.PHYSICAL))
    assertTrue(categories.contains(DiagnosticCategories.PERFORMANCE))
  }
}
