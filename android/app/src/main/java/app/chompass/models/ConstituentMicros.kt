package app.chompass.models

/**
 * Micronutrient sums over a meal's constituent rows.
 *
 * AvenCals: a logged recipe keeps every ingredient's micros on its
 * constituents, so the meal's micros can follow ingredient amount edits.
 */
object ConstituentMicros {

    /** Per field: sum of the rows that carry a value; null when no row does. */
    fun sumPresent(rows: List<FoodConstituent>): MicronutrientValues {
        var out = MicronutrientValues()
        for (field in MicronutrientField.entries) {
            val present = rows.mapNotNull { MicronutrientValues.from(it)[field] }
            out = out.with(field, if (present.isEmpty()) null else present.sum())
        }
        return out
    }

    /**
     * Recomputes [current] from [rows] for every field that **every** row
     * carries (the sum is then complete and authoritative); fields some row
     * lacks keep their [current] value, so a partially estimated AI meal
     * never loses a meal-level micro it had.
     */
    fun recomputeCovered(current: MicronutrientValues, rows: List<FoodConstituent>): MicronutrientValues {
        if (rows.isEmpty()) return current
        var out = current
        for (field in MicronutrientField.entries) {
            val values = rows.map { MicronutrientValues.from(it)[field] }
            if (values.all { it != null }) {
                out = out.with(field, values.sumOf { it!! })
            }
        }
        return out
    }
}
