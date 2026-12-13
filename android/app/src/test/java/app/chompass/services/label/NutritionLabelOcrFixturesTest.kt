package app.chompass.services.label

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Raw Tesseract 5 output (fra+eng fast models, the app's three page modes) of
 * rendered, blurred labels, in src/test/resources/label_ocr. Every mode must
 * read the « 100 g » values despite the slips it really makes: « kcal696 »,
 * « kcaB », « 7,69 » for « 7,6g », « 7,6 q », keys and values in two blocks.
 */
class NutritionLabelOcrFixturesTest {
    private fun ocr(name: String): String =
        requireNotNull(javaClass.classLoader!!.getResource("label_ocr/$name.txt")) { name }.readText()

    private fun read(name: String): NutritionLabelReading =
        assertNotNull(name, NutritionLabelParser.parse(ocr(name))).let { NutritionLabelParser.parse(ocr(name))!! }

    private fun near(what: String, expected: Double, actual: Double?, tol: Double = 0.05) {
        assertNotNull(what, actual)
        assertEquals(what, expected, actual!!, tol)
    }

    @Test
    fun frenchTwoColumns_everyMode() {
        for (psm in listOf(6, 4, 3)) {
            val r = read("fr_two_columns.psm$psm")
            val m = "psm $psm"
            near("$m kcal", 555.0, r.per100g.caloriesPer100g)
            near("$m fat", 30.0, r.per100g.fatPer100g)
            near("$m sat", 12.0, r.per100g.saturatedFatPer100g)
            near("$m carbs", 60.0, r.per100g.carbsPer100g)
            near("$m sugar", 45.0, r.per100g.sugarPer100g)
            near("$m fiber", 3.2, r.per100g.fiberPer100g)
            near("$m protein", 7.6, r.per100g.proteinPer100g)
            near("$m sodium", 100.0, r.per100g.sodiumPer100g, 0.5)
        }
    }

    @Test
    fun hundredGrammes_everyMode() {
        for (psm in listOf(6, 4, 3)) {
            val r = read("fr_100_grammes.psm$psm")
            val m = "psm $psm"
            // The kcal figure is lost by OCR here: 1590 kJ / 4.184 ≈ 380 (label 377).
            near("$m kcal", 378.0, r.per100g.caloriesPer100g, 5.0)
            near("$m fat", 2.1, r.per100g.fatPer100g)
            near("$m carbs", 76.0, r.per100g.carbsPer100g)
            near("$m sugar", 3.5, r.per100g.sugarPer100g)
            near("$m protein", 11.0, r.per100g.proteinPer100g)
            near("$m sodium", 8.0, r.per100g.sodiumPer100g, 0.5)
        }
    }

    @Test
    fun keyValue_everyMode() {
        for (psm in listOf(6, 4, 3)) {
            val r = read("key_value.psm$psm")
            val m = "psm $psm"
            near("$m kcal", 555.0, r.per100g.caloriesPer100g)
            near("$m fat", 30.0, r.per100g.fatPer100g)
            near("$m carbs", 60.0, r.per100g.carbsPer100g)
            near("$m protein", 7.6, r.per100g.proteinPer100g)
            near("$m sodium", 100.0, r.per100g.sodiumPer100g, 0.5)
        }
    }
}
