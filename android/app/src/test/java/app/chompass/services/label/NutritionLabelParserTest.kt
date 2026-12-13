package app.chompass.services.label

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionLabelParserTest {
    private fun parse(text: String) = assertNotNull(NutritionLabelParser.parse(text.trimIndent()))
        .let { NutritionLabelParser.parse(text.trimIndent())!! }

    private fun near(expected: Double, actual: Double?, tol: Double = 0.05) {
        assertNotNull(actual)
        assertEquals(expected, actual!!, tol)
    }

    @Test
    fun frenchTwoColumns_per100gFirst() {
        val r = parse(
            """
            VALEURS NUTRITIONNELLES pour 100 g par portion (30 g) %AR*
            Énergie 2318 kJ / 555 kcal 696 kJ / 167 kcal 8 %
            Matières grasses 30 g 9,0 g 13 %
            dont acides gras saturés 12 g 3,6 g 18 %
            Glucides 60 g 18 g 7 %
            dont sucres 45 g 13,5 g 15 %
            Fibres alimentaires 3,2 g 1,0 g
            Protéines 7,6 g 2,3 g 5 %
            Sel 0,25 g 0,08 g 1 %
            *Apport de référence pour un adulte-type (8400 kJ/2000 kcal)
            """,
        )
        assertEquals(LabelBasis.PER_100G, r.basis)
        near(555.0, r.per100g.caloriesPer100g)
        near(30.0, r.per100g.fatPer100g)
        near(12.0, r.per100g.saturatedFatPer100g)
        near(60.0, r.per100g.carbsPer100g)
        near(45.0, r.per100g.sugarPer100g)
        near(3.2, r.per100g.fiberPer100g)
        near(7.6, r.per100g.proteinPer100g)
        near(100.0, r.per100g.sodiumPer100g, 0.5) // 0,25 g salt → 100 mg sodium
        near(30.0, r.servingGrams)
        assertFalse(r.energyMismatch)
    }

    @Test
    fun hundredGrammesWritten() {
        val r = parse(
            """
            Informations nutritionnelles pour 100 grammes
            Energie 1590 kJ 377 kcal
            Lipides 2,1 g
            Glucides 76 g
            Proteines 11 g
            """,
        )
        assertEquals(LabelBasis.PER_100G, r.basis)
        near(377.0, r.per100g.caloriesPer100g)
        near(2.1, r.per100g.fatPer100g)
        near(76.0, r.per100g.carbsPer100g)
        near(11.0, r.per100g.proteinPer100g)
    }

    @Test
    fun keyValueWithColons() {
        val r = parse(
            """
            energie/kcals : 555
            matieres grasses : 30
            glucides : 60
            proteines : 7.6
            """,
        )
        near(555.0, r.per100g.caloriesPer100g)
        near(30.0, r.per100g.fatPer100g)
        near(60.0, r.per100g.carbsPer100g)
        near(7.6, r.per100g.proteinPer100g)
        assertEquals(LabelBasis.ASSUMED_100G, r.basis)
    }

    @Test
    fun ocrSlips_areFixed() {
        val r = parse(
            """
            Pour 100g
            Énergie 1O48 kJ 25O kcal
            Matieres grasses 125 g
            Glucides 2O,5 9
            Protéines 6,l g
            """,
        )
        near(250.0, r.per100g.caloriesPer100g)
        near(12.5, r.per100g.fatPer100g) // lost comma put back
        near(20.5, r.per100g.carbsPer100g) // « 9 » read as « g »
        near(6.1, r.per100g.proteinPer100g)
    }

    @Test
    fun portionColumnFirst_picks100gColumn() {
        val r = parse(
            """
            Par portion (250 ml) Pour 100 ml
            Énergie 450 kJ 105 kcal 180 kJ 42 kcal
            Matières grasses 0 g 0 g
            Glucides 26,5 g 10,6 g
            dont sucres 26,5 g 10,6 g
            Protéines 0 g 0 g
            Sel 0,03 g 0,01 g
            """,
        )
        assertEquals(LabelBasis.PER_100ML, r.basis)
        near(42.0, r.per100g.caloriesPer100g)
        near(10.6, r.per100g.carbsPer100g)
        near(10.6, r.per100g.sugarPer100g)
        near(0.0, r.per100g.fatPer100g)
    }

    @Test
    fun portionOnly_isConvertedTo100g() {
        val r = parse(
            """
            Nutrition Facts
            Serving size 1 portion (40 g)
            Calories 160
            Total Fat 8 g
            Saturated Fat 1 g
            Sodium 120 mg
            Total Carbohydrate 20 g
            Dietary Fiber 2 g
            Total Sugars 6 g
            Includes Added Sugars 4 g
            Protein 2 g
            """,
        )
        // No « 100 g » heading but a serving weight: read as given, then scaled.
        near(40.0, r.servingGrams)
        assertTrue(LabelField.ADDED_SUGARS in r.fields)
        assertTrue(LabelField.SODIUM in r.fields)
    }

    @Test
    fun keysAndValuesInSeparateBlocks() {
        val r = parse(
            """
            pour 100 g
            Énergie
            Matières grasses
            Glucides
            Protéines
            Sel
            1650 kJ
            393 kcal
            9,5 g
            67 g
            8,1 g
            1,2 g
            """,
        )
        near(393.0, r.per100g.caloriesPer100g)
        near(9.5, r.per100g.fatPer100g)
        near(67.0, r.per100g.carbsPer100g)
        near(8.1, r.per100g.proteinPer100g)
        near(480.0, r.per100g.sodiumPer100g, 1.0)
    }

    @Test
    fun energyOnlyInKj_isConverted() {
        val r = parse(
            """
            pour 100 g
            Énergie 2092 kJ
            Lipides 20 g
            Glucides 50 g
            Protéines 10 g
            """,
        )
        near(500.0, r.per100g.caloriesPer100g, 1.0)
    }

    @Test
    fun germanLabel() {
        val r = parse(
            """
            Nährwerte pro 100 g
            Brennwert 1977 kJ / 472 kcal
            Fett 21 g
            davon gesättigte Fettsäuren 13 g
            Kohlenhydrate 62 g
            davon Zucker 55 g
            Eiweiß 6,3 g
            Salz 0,24 g
            """,
        )
        near(472.0, r.per100g.caloriesPer100g)
        near(21.0, r.per100g.fatPer100g)
        near(13.0, r.per100g.saturatedFatPer100g)
        near(62.0, r.per100g.carbsPer100g)
        near(55.0, r.per100g.sugarPer100g)
        near(6.3, r.per100g.proteinPer100g)
    }

    @Test
    fun lessThanAndTraces() {
        val r = parse(
            """
            pour 100 g
            Énergie 1500 kJ 358 kcal
            Matières grasses <0,5 g
            Glucides 79 g
            Protéines 7 g
            Sel traces
            """,
        )
        near(0.5, r.per100g.fatPer100g)
        near(0.0, r.per100g.sodiumPer100g)
    }

    @Test
    fun polyolsAndStarch_doNotOverwriteMacros() {
        val r = parse(
            """
            pour 100 g
            Énergie 1200 kJ 287 kcal
            Matières grasses 10 g
            Glucides 50 g
            dont polyols 30 g
            dont amidon 5 g
            Protéines 3 g
            """,
        )
        near(10.0, r.per100g.fatPer100g)
        near(50.0, r.per100g.carbsPer100g)
        assertNull(r.per100g.polyunsaturatedFatPer100g)
    }

    @Test
    fun vitaminsAndOmega3() {
        val r = parse(
            """
            pour 100 g
            Énergie 600 kJ 143 kcal
            Matières grasses 5 g
            dont oméga-3 1,2 g
            Glucides 10 g
            Protéines 14 g
            Vitamine D 2,5 µg
            Vitamine B12 0,9 µg
            Calcium 120 mg
            """,
        )
        near(1.2, r.per100g.omega3Per100g)
        near(2.5, r.per100g.vitaminDPer100g)
        near(0.9, r.per100g.vitaminB12Per100g)
        near(120.0, r.per100g.calciumPer100g)
    }

    @Test
    fun unreadableText_isNull() {
        assertNull(NutritionLabelParser.parse("Ingrédients : farine de blé, sucre, huile de palme."))
        assertNull(NutritionLabelParser.parse(""))
    }

    @Test
    fun energyMissing_isComputedFromMacros() {
        val r = parse(
            """
            pour 100 g
            Lipides 10 g
            Glucides 20 g
            Protéines 5 g
            """,
        )
        assertTrue(r.energyComputed)
        near(190.0, r.per100g.caloriesPer100g, 0.5)
    }

    @Test
    fun matchField_toleratesAccentsAndSlips() {
        val p = NutritionLabelParser
        assertEquals(LabelField.PROTEIN, p.matchField(p.prepare("Protéines")))
        assertEquals(LabelField.PROTEIN, p.matchField(p.prepare("Proteinss")))
        assertEquals(LabelField.FAT, p.matchField(p.prepare("Matieres grases")))
        assertEquals(LabelField.SATURATED_FAT, p.matchField(p.prepare("dont acides gras saturés")))
        assertEquals(LabelField.ADDED_SUGARS, p.matchField(p.prepare("dont sucres ajoutés")))
        assertEquals(LabelField.SUGARS, p.matchField(p.prepare("dont sucres")))
        assertEquals(LabelField.SALT, p.matchField(p.prepare("Sel")))
        assertEquals(LabelField.ENERGY, p.matchField(p.prepare("Valeur énergétique")))
    }
}
