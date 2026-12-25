package com.example

import com.example.domain.engine.DateFormatHelper
import com.example.domain.model.AppDateFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DateFormatHelperTest {

    @Test
    fun `default format renders ISO dates as DD_MM_YYYY`() {
        assertEquals("14/05/1994", DateFormatHelper.formatDate("1994-05-14", AppDateFormat.DD_MM_YYYY))
        assertEquals("05/1994", DateFormatHelper.formatDate("1994-05", AppDateFormat.DD_MM_YYYY))
        assertEquals("1994", DateFormatHelper.formatDate("1994", AppDateFormat.DD_MM_YYYY))
        assertEquals("14/05", DateFormatHelper.formatDate("05-14", AppDateFormat.DD_MM_YYYY))
    }

    @Test
    fun `switching date formats renders MM_DD_YYYY and YYYY_MM_DD accurately`() {
        assertEquals("05/14/1994", DateFormatHelper.formatDate("1994-05-14", AppDateFormat.MM_DD_YYYY))
        assertEquals("1994-05-14", DateFormatHelper.formatDate("1994-05-14", AppDateFormat.YYYY_MM_DD))
        assertEquals("05/14", DateFormatHelper.formatDate("05-14", AppDateFormat.MM_DD_YYYY))
    }

    @Test
    fun `normalizeForStorage converts user input to canonical ISO`() {
        assertEquals(
            "1994-05-14",
            DateFormatHelper.normalizeForStorage("14/05/1994", AppDateFormat.DD_MM_YYYY)
        )
        assertEquals(
            "1994-05-14",
            DateFormatHelper.normalizeForStorage("05/14/1994", AppDateFormat.MM_DD_YYYY)
        )
        assertEquals(
            "1994-05-14",
            DateFormatHelper.normalizeForStorage("1994-05-14", AppDateFormat.YYYY_MM_DD)
        )
        assertEquals(
            "1994-05",
            DateFormatHelper.normalizeForStorage("05/1994", AppDateFormat.DD_MM_YYYY)
        )
        assertEquals(
            "05-14",
            DateFormatHelper.normalizeForStorage("14/05", AppDateFormat.DD_MM_YYYY)
        )
        assertEquals(
            "1994",
            DateFormatHelper.normalizeForStorage("1994", AppDateFormat.DD_MM_YYYY)
        )
    }

    @Test
    fun `extractYear and chronologicalSortKey handle both DD_MM_YYYY and ISO`() {
        assertEquals(1985, DateFormatHelper.extractYear("09/03/1985"))
        assertEquals(1985, DateFormatHelper.extractYear("1985-03-09"))
        assertNull(DateFormatHelper.extractYear(""))

        val keyDmy = DateFormatHelper.chronologicalSortKey("09/03/1985")
        val keyOlder = DateFormatHelper.chronologicalSortKey("14/05/1980")
        assertEquals("1985-03-09", keyDmy)
        assertEquals("1980-05-14", keyOlder)
        assertEquals(true, keyOlder < keyDmy)
    }

    @Test
    fun `AppDateFormat safeValueOf defaults to DD_MM_YYYY`() {
        assertEquals(AppDateFormat.DD_MM_YYYY, AppDateFormat.safeValueOf(null))
        assertEquals(AppDateFormat.DD_MM_YYYY, AppDateFormat.safeValueOf(""))
        assertEquals(AppDateFormat.DD_MM_YYYY, AppDateFormat.safeValueOf("INVALID"))
        assertEquals(AppDateFormat.MM_DD_YYYY, AppDateFormat.safeValueOf("MM_DD_YYYY"))
    }
}
