package com.example

import com.example.data.CellCoord
import com.example.engine.FormulaEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormulaEngineTest {

    @Test
    fun evaluatesArithmeticAndSumAverage() {
        val cells = mapOf(
            CellCoord(0, 0) to "10",
            CellCoord(1, 0) to "20",
            CellCoord(2, 0) to "30",
            CellCoord(3, 0) to "=SUM(A1:A3)",
            CellCoord(4, 0) to "=AVERAGE(A1:A3)",
            CellCoord(0, 1) to "=A1*2+A2",
        )
        val result = FormulaEngine.evaluateAll(cells)
        assertEquals("60", result[CellCoord(3, 0)]?.toDisplayString())
        assertEquals("20", result[CellCoord(4, 0)]?.toDisplayString())
        assertEquals("40", result[CellCoord(0, 1)]?.toDisplayString())
    }

    @Test
    fun evaluatesIfAndHandlesDivideByZero() {
        val cells = mapOf(
            CellCoord(0, 0) to "10",
            CellCoord(1, 0) to "0",
            CellCoord(2, 0) to "=A1/A2",
            CellCoord(3, 0) to "=IF(A2=0, 0, A1/A2)",
            CellCoord(4, 0) to "=IF(A1>=10, \"OK\", \"Low\")",
        )
        val result = FormulaEngine.evaluateAll(cells)
        assertEquals("#DIV/0!", result[CellCoord(2, 0)]?.toDisplayString())
        assertEquals("0", result[CellCoord(3, 0)]?.toDisplayString())
        assertEquals("OK", result[CellCoord(4, 0)]?.toDisplayString())
    }

    @Test
    fun detectsCircularReference() {
        val cells = mapOf(
            CellCoord(0, 0) to "=B1+1",
            CellCoord(0, 1) to "=A1+1",
        )
        val result = FormulaEngine.evaluateAll(cells)
        assertEquals("#CYCLE!", result[CellCoord(0, 0)]?.toDisplayString())
    }

    @Test
    fun columnLetterConversionRoundTrip() {
        assertEquals("A", CellCoord.colToLetter(0))
        assertEquals("Z", CellCoord.colToLetter(25))
        assertEquals("AA", CellCoord.colToLetter(26))
        assertEquals(26, CellCoord.letterToCol("AA"))
        assertTrue(CellCoord.parseAddress("\$B\$12") == CellCoord(11, 1))
    }
}
