package app.chompass.services.label

import app.chompass.services.ai.NutritionLabelAnalysis
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.min

/** A nutrient line the parser knows, with the unit the app stores it in. */
enum class LabelField(val target: LabelUnit) {
    ENERGY(LabelUnit.KCAL),
    FAT(LabelUnit.G),
    SATURATED_FAT(LabelUnit.G),
    MONO_FAT(LabelUnit.G),
    POLY_FAT(LabelUnit.G),
    TRANS_FAT(LabelUnit.G),
    OMEGA_3(LabelUnit.G),
    CARBS(LabelUnit.G),
    SUGARS(LabelUnit.G),
    ADDED_SUGARS(LabelUnit.G),
    FIBER(LabelUnit.G),
    PROTEIN(LabelUnit.G),
    SALT(LabelUnit.G),
    SODIUM(LabelUnit.MG),
    CHOLESTEROL(LabelUnit.MG),
    POTASSIUM(LabelUnit.MG),
    CALCIUM(LabelUnit.MG),
    IRON(LabelUnit.MG),
    MAGNESIUM(LabelUnit.MG),
    ZINC(LabelUnit.MG),
    VITAMIN_A(LabelUnit.UG),
    VITAMIN_C(LabelUnit.MG),
    VITAMIN_D(LabelUnit.UG),
    VITAMIN_E(LabelUnit.MG),
    VITAMIN_K(LabelUnit.UG),
    VITAMIN_B12(LabelUnit.UG),
    FOLATE(LabelUnit.UG),
    CAFFEINE(LabelUnit.MG),

    /** Lines that look like a nutrient but must not be read as one (polyols, starch…). */
    IGNORED(LabelUnit.G),
}

enum class LabelUnit { G, MG, UG, KCAL, KJ, ML }

/** What the label's numbers were given for. */
enum class LabelBasis {
    /** « pour 100 g », « 100 grammes », « per 100 g »… */
    PER_100G,

    /** « pour 100 ml »: drinks, read as per 100 g. */
    PER_100ML,

    /** Only a per-portion column with its weight: converted to 100 g. */
    FROM_SERVING,

    /** No heading read: the first column is taken, as EU labels put 100 g first. */
    ASSUMED_100G,
}

/** The parsed label: values per 100 g, how they were found, and what was read. */
data class NutritionLabelReading(
    val per100g: NutritionLabelAnalysis,
    val basis: LabelBasis,
    val servingGrams: Double?,
    val fields: Set<LabelField>,
    /** Energy read on the label is far from 4·protein + 4·carbs + 9·fat. */
    val energyMismatch: Boolean,
    /** Energy computed from the macros because no energy line was read. */
    val energyComputed: Boolean,
) {
    /** How many useful nutrients were read: used to pick the best OCR pass. */
    val score: Int
        get() = fields.count { it != LabelField.IGNORED } +
            (if (LabelField.ENERGY in fields) 3 else 0) -
            (if (energyMismatch) 2 else 0)
}

/**
 * Reads OCR text of a nutrition table as « clé : valeur » pairs, without AI.
 *
 * Each line is split into segments (words, then numbers with their unit). The
 * words are matched to a [LabelField] in French, English, German, Italian and
 * Spanish, accents and OCR slips tolerated (« Proteines », « Matieres grasses »,
 * « energie/kcals : 555 »…). The numbers are matched to the « 100 g » column
 * found in the heading (« 100 g », « 100g », « 100 grammes », « 100 ml »); a
 * per-portion column is converted when its weight is printed. % RI columns are
 * dropped. Values are then converted to the app's units (salt → sodium mg)
 * and checked: per 100 g no macro exceeds 100 g (a lost decimal comma is put
 * back) and energy is recomputed from the macros when it is missing.
 */
object NutritionLabelParser {

    fun parse(text: String): NutritionLabelReading? {
        val lines = text.lines().map { prepare(it) }.filter { it.isNotBlank() }
        if (lines.isEmpty()) return null

        val columns = detectColumns(lines)
        val serving = detectServingGrams(lines.joinToString("\n"))

        // field → values per column, in reading order.
        val read = LinkedHashMap<LabelField, MutableList<Value>>()
        val energy = EnergyColumns()
        val pending = ArrayDeque<LabelField>() // labels read before their numbers
        var lastField: LabelField? = null

        for (line in lines) {
            if (isHeading(line)) continue
            for (segment in segments(line)) {
                val field = segment.label.takeIf { it.isNotBlank() }?.let { matchField(it) }
                val values = segment.values.filter { !it.percent }
                when {
                    // An unknown word (title, brand, OCR noise): its numbers are not ours.
                    field == null && segment.label.length > 4 -> Unit
                    field == null && values.isEmpty() -> Unit
                    field == null -> {
                        // Numbers with no label: the column layout put keys and
                        // values apart, or « 555 kcal » wrapped under « Énergie ».
                        val target = when {
                            lastField == LabelField.ENERGY && values.any { it.unit == LabelUnit.KCAL || it.unit == LabelUnit.KJ } ->
                                LabelField.ENERGY
                            pending.isNotEmpty() -> pending.removeFirst()
                            lastField != null && read[lastField].isNullOrEmpty() -> lastField
                            else -> null
                        } ?: continue
                        pending.remove(target)
                        record(target, values, segment.label, read, energy)
                        lastField = target
                    }
                    values.isEmpty() -> {
                        if (field != LabelField.IGNORED && field !in read) pending.addLast(field)
                        lastField = field
                    }
                    else -> {
                        pending.remove(field)
                        record(field, values, segment.label, read, energy)
                        lastField = field
                    }
                }
            }
        }

        return build(read, energy, columns, serving)
    }

    // -- Text preparation ---------------------------------------------------

    /** Lower case, no accents, OCR slips in numbers fixed, vitamin names glued. */
    internal fun prepare(raw: String): String {
        var s = Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase()
            .replace('’', '\'')
            .replace("µ", "u")
            .replace("μ", "u")
        // O/o read for 0 and l/I/| for 1 inside numbers: « 1O,5 », « 0,l ».
        s = s.replace(Regex("(?<=\\d)[o](?=[\\d.,]|\\s|$)"), "0")
            .replace(Regex("(?<=[.,])o"), "0")
            .replace(Regex("(?<=\\s|^)o(?=[.,]\\d)"), "0")
            .replace(Regex("(?<=\\d)[l|i](?=[\\d.,])"), "1")
            .replace(Regex("(?<=[.,])[l|i](?=\\d|\\s|$)"), "1")
        // « 2 318 kJ » / « 2.318 kJ »: thousands before an energy unit.
        s = s.replace(Regex("\\b(\\d{1,2})[ .](\\d{3})(?=\\s*(kj|kcal))"), "$1$2")
        // Columns run together: « 555 kcal696 kJ » → « 555 kcal 696 kJ ».
        s = s.replace(Regex("(?<=\\d|\\d )(kcal|kj|mg|g)(?=\\d)"), "$1 ")
        // « 7,6g » read « 7,69 »: a glued g turns into a trailing 9. Only for
        // values of 1 or more with one decimal before the 9 and no unit after.
        s = s.replace(Regex("(?<![\\d.,])([1-9]\\d{0,2}[.,]\\d)9(?=\\s*$|\\s+(?!(?:g|gr|mg|ug|mcg|kcal|kj|ml)\\b))"), "$1 g")
        // Names with a digit or letter that must not be read as a value.
        s = s.replace(Regex("vitamine?\\s*-?\\s*b\\s*-?\\s*12"), "vitb12")
            .replace(Regex("vitamine?\\s*-?\\s*([acdek])\\b"), "vit$1")
            .replace(Regex("omega\\s*-?\\s*3"), "omega3")
            .replace(Regex("omega\\s*-?\\s*6"), "omega6")
            .replace(Regex("(?<![a-z])b\\s*12\\b"), "vitb12")
        return s.trim()
    }

    // -- Segments -----------------------------------------------------------

    internal data class Value(
        val number: Double,
        val unit: LabelUnit? = null,
        val percent: Boolean = false,
        val lessThan: Boolean = false,
    )

    internal data class Segment(val label: String, val values: List<Value>)

    private val TOKEN = Regex("<=?|≤|%|\\d+(?:[.,]\\d+)?|[a-z_][a-z0-9_]*")

    private val UNIT_WORDS = mapOf(
        "g" to LabelUnit.G, "gr" to LabelUnit.G, "grs" to LabelUnit.G,
        "gramme" to LabelUnit.G, "grammes" to LabelUnit.G, "gram" to LabelUnit.G, "grams" to LabelUnit.G,
        "mg" to LabelUnit.MG, "ug" to LabelUnit.UG, "mcg" to LabelUnit.UG,
        "kcal" to LabelUnit.KCAL, "kcals" to LabelUnit.KCAL, "cal" to LabelUnit.KCAL, "kca1" to LabelUnit.KCAL,
        "kcai" to LabelUnit.KCAL, "kj" to LabelUnit.KJ, "kjs" to LabelUnit.KJ,
        "ml" to LabelUnit.ML,
        // OCR slips on units: « 7,6 q », « 167 kcaB ».
        "q" to LabelUnit.G, "kcab" to LabelUnit.KCAL, "kcat" to LabelUnit.KCAL, "keal" to LabelUnit.KCAL,
    )

    private val ZERO_WORDS = setOf("traces", "trace", "tr", "nd", "neant")

    /** Splits « Matières grasses 30 g dont saturés 12 g » into two segments. */
    internal fun segments(line: String): List<Segment> {
        val out = mutableListOf<Segment>()
        val label = StringBuilder()
        val values = mutableListOf<Value>()
        var lessThan = false
        var lastWasNumber = false

        fun flush() {
            if (label.isNotBlank() || values.isNotEmpty()) out += Segment(label.toString().trim(), values.toList())
            label.clear()
            values.clear()
        }

        for (match in TOKEN.findAll(line)) {
            val t = match.value
            when {
                t == "<" || t == "<=" || t == "≤" -> lessThan = true
                t == "%" -> {
                    if (lastWasNumber && values.isNotEmpty()) values[values.lastIndex] = values.last().copy(percent = true)
                    lastWasNumber = false
                }
                t[0].isDigit() -> {
                    val n = t.replace(',', '.').toDoubleOrNull() ?: continue
                    // « 12,5 9 »: a lone 9 after a number without unit is a misread « g ».
                    if (t == "9" && lastWasNumber && values.isNotEmpty() && values.last().unit == null &&
                        line.substring(0, match.range.first).trimEnd().last().isDigit()
                    ) {
                        values[values.lastIndex] = values.last().copy(unit = LabelUnit.G)
                        lastWasNumber = false
                        continue
                    }
                    values += Value(n, lessThan = lessThan)
                    lessThan = false
                    lastWasNumber = true
                }
                else -> {
                    val unit = UNIT_WORDS[t]
                    if (unit != null && lastWasNumber && values.isNotEmpty() && values.last().unit == null) {
                        values[values.lastIndex] = values.last().copy(unit = unit)
                        // keep lastWasNumber: « 2318 kj 555 kcal » stays one segment
                    } else if (t in ZERO_WORDS && (label.isNotBlank() || values.isNotEmpty())) {
                        values += Value(0.0)
                        lastWasNumber = true
                    } else if (unit != null && values.isNotEmpty()) {
                        // a unit after its value already got one: ignore (« g g »)
                    } else {
                        if (values.isNotEmpty()) flush()
                        label.append(t).append(' ')
                        lastWasNumber = false
                    }
                }
            }
        }
        flush()
        return out
    }

    // -- Field matching -----------------------------------------------------

    private class Key(val field: LabelField, phrase: String) {
        val words = phrase.split(' ')
        val compact = phrase.replace(" ", "")
    }

    /**
     * Checked in this order, so the specific key wins: « acides gras saturés »
     * before « matières grasses », « sucres ajoutés » before « sucres »,
     * « polyols » (ignored) before « polyinsaturés ».
     */
    private val KEYS: List<Key> = listOf(
        LabelField.IGNORED to listOf(
            "polyols", "polyalcools", "amidon", "starch", "starke", "amido", "almidon",
            "erythritol", "valeurs nutritionnelles", "nutrition facts", "naehrwerte", "nahrwerte",
            "apport de reference", "apports de reference", "reference intake", "omega6",
        ),
        LabelField.SATURATED_FAT to listOf(
            "acides gras satures", "dont satures", "satures", "saturated fat", "saturated", "saturates",
            "gesattigte fettsauren", "gesattigte", "grassi saturi", "saturi", "acidos grasos saturados", "saturados",
        ),
        LabelField.MONO_FAT to listOf(
            "monoinsatures", "mono insatures", "acides gras monoinsatures", "monounsaturated", "monounsaturates",
            "einfach ungesattigte", "monoinsaturi", "monoinsaturados",
        ),
        LabelField.POLY_FAT to listOf(
            "polyinsatures", "poly insatures", "acides gras polyinsatures", "polyunsaturated", "polyunsaturates",
            "mehrfach ungesattigte", "polinsaturi", "poliinsaturados",
        ),
        LabelField.TRANS_FAT to listOf("acides gras trans", "trans fat", "trans"),
        LabelField.OMEGA_3 to listOf("omega3"),
        LabelField.FAT to listOf(
            "matieres grasses", "matiere grasse", "lipides", "graisses", "total fat", "fat", "fett",
            "grassi", "grasas", "grassi totali", "vetten",
        ),
        LabelField.ADDED_SUGARS to listOf("sucres ajoutes", "added sugars", "added sugar", "includes added sugars"),
        LabelField.SUGARS to listOf(
            "dont sucres", "sucres", "sucre", "sugars", "sugar", "total sugars", "zucker", "zuccheri", "azucares", "suikers",
        ),
        LabelField.FIBER to listOf(
            "fibres alimentaires", "fibres", "fibre", "fiber", "dietary fibre", "dietary fiber",
            "ballaststoffe", "fibra", "fibre alimentari", "vezels",
        ),
        LabelField.CARBS to listOf(
            "glucides", "carbohydrate", "carbohydrates", "total carbohydrate", "kohlenhydrate", "carboidrati",
            "hidratos de carbono", "carbs", "koolhydraten",
        ),
        LabelField.PROTEIN to listOf(
            "proteines", "proteine", "protein", "proteins", "eiweiss", "eiweib", "proteinas", "eiwitten",
        ),
        LabelField.SODIUM to listOf("sodium", "natrium", "sodio"),
        LabelField.SALT to listOf("sel", "salt", "salz", "sale", "sal", "zout"),
        LabelField.CHOLESTEROL to listOf("cholesterol", "cholesterin", "colesterolo", "colesterol"),
        LabelField.POTASSIUM to listOf("potassium", "kalium", "potasio", "potassio"),
        LabelField.CALCIUM to listOf("calcium", "calcio", "kalzium"),
        LabelField.MAGNESIUM to listOf("magnesium", "magnesio"),
        LabelField.IRON to listOf("fer", "iron", "eisen", "ferro", "hierro"),
        LabelField.ZINC to listOf("zinc", "zink", "zinco"),
        LabelField.VITAMIN_B12 to listOf("vitb12", "cobalamine"),
        LabelField.VITAMIN_A to listOf("vita", "retinol"),
        LabelField.VITAMIN_C to listOf("vitc", "acide ascorbique"),
        LabelField.VITAMIN_D to listOf("vitd"),
        LabelField.VITAMIN_E to listOf("vite"),
        LabelField.VITAMIN_K to listOf("vitk"),
        LabelField.FOLATE to listOf("folates", "folate", "acide folique", "folic acid", "folsaure", "vitamine b9"),
        LabelField.CAFFEINE to listOf("cafeine", "caffeine", "koffein"),
        LabelField.ENERGY to listOf(
            "valeur energetique", "energie", "energy", "energia", "brennwert", "energetische waarde",
            "calories", "kcal", "kj", "kcals",
        ),
    ).flatMap { (field, phrases) -> phrases.map { Key(field, it) } }

    internal fun matchField(label: String): LabelField? {
        val words = label.split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return null
        val compact = words.joinToString("")
        for (key in KEYS) {
            // Short keys, and names carrying a digit or a vitamin letter, only as whole words.
            if (key.compact.length < 5 || key.compact.any { it.isDigit() } || key.compact.startsWith("vit")) {
                if (containsWords(words, key.words)) return key.field
            } else {
                val maxDist = if (key.compact.length >= 9) 2 else 1
                if (fuzzyContains(compact, key.compact, maxDist)) return key.field
            }
        }
        return null
    }

    private fun containsWords(words: List<String>, key: List<String>): Boolean {
        if (key.size > words.size) return false
        for (i in 0..words.size - key.size) {
            if (key.indices.all { words[i + it] == key[it] }) return true
        }
        return false
    }

    /** True when [key] sits in [text] with at most [maxDist] edits. */
    internal fun fuzzyContains(text: String, key: String, maxDist: Int): Boolean {
        if (text.contains(key)) return true
        if (text.length < key.length - maxDist) return false
        for (len in (key.length - maxDist)..(key.length + maxDist)) {
            if (len <= 0 || len > text.length) continue
            for (start in 0..text.length - len) {
                if (levenshtein(text.substring(start, start + len), key, maxDist) <= maxDist) return true
            }
        }
        return false
    }

    private fun levenshtein(a: String, b: String, cap: Int): Int {
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            var rowMin = cur[0]
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = min(min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
                if (cur[j] < rowMin) rowMin = cur[j]
            }
            if (rowMin > cap) return cap + 1
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    // -- Columns and serving ------------------------------------------------

    private enum class ColumnKind { PER_100G, PER_100ML, PORTION }

    internal data class Columns(val per100Index: Int, val basis: LabelBasis, val portionOnly: Boolean)

    private val PER_100 = Regex("\\b100\\s*(g|gr|grs|grammes?|grams?|gramm)\\b|/\\s*100\\s*g")
    private val PER_100ML = Regex("\\b100\\s*(ml|millilitres?|milliliters?|cl)\\b")
    private val PORTION = Regex("\\b(portion|portions|serving|per serve|portie|porzione|porcion|par part|une part|pro portion|par unite|per pack|par sachet|par biscuit)\\b")

    private fun columnKinds(line: String): List<ColumnKind> {
        val marks = mutableListOf<Pair<Int, ColumnKind>>()
        PER_100.findAll(line).forEach { marks += it.range.first to ColumnKind.PER_100G }
        PER_100ML.findAll(line).forEach { marks += it.range.first to ColumnKind.PER_100ML }
        PORTION.findAll(line).forEach { marks += it.range.first to ColumnKind.PORTION }
        return marks.sortedBy { it.first }.map { it.second }
    }

    /** A heading line: column markers and no nutrient value of its own. */
    private fun isHeading(line: String): Boolean {
        val kinds = columnKinds(line)
        if (kinds.isEmpty()) return false
        val field = segments(line).firstOrNull()?.label?.let { matchField(it) }
        return field == null || field == LabelField.IGNORED
    }

    internal fun detectColumns(lines: List<String>): Columns {
        for (line in lines) {
            if (!isHeading(line)) continue
            val kinds = columnKinds(line)
            val idx = kinds.indexOfFirst { it == ColumnKind.PER_100G || it == ColumnKind.PER_100ML }
            if (idx >= 0) {
                val basis = if (kinds[idx] == ColumnKind.PER_100ML) LabelBasis.PER_100ML else LabelBasis.PER_100G
                return Columns(idx, basis, portionOnly = false)
            }
        }
        val anyPortion = lines.any { isHeading(it) && ColumnKind.PORTION in columnKinds(it) }
        // A « 100 g » written anywhere (« Valeurs pour 100 g : ») still sets the basis.
        val anywhere100 = lines.any { PER_100.containsMatchIn(it) }
        return when {
            anywhere100 -> Columns(0, LabelBasis.PER_100G, portionOnly = false)
            anyPortion -> Columns(0, LabelBasis.FROM_SERVING, portionOnly = true)
            else -> Columns(0, LabelBasis.ASSUMED_100G, portionOnly = false)
        }
    }

    private val SERVING_PATTERNS = listOf(
        Regex("\\b(?:portion|serving|portie|porzione|porcion|part)\\b[^\\d\\n]{0,24}(\\d+(?:[.,]\\d+)?)\\s*(?:g|gr|grammes?|grams?|ml)\\b"),
        Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:g|gr|grammes?|grams?|ml)\\s*\\)?\\s*=?\\s*(?:1\\s*)?(?:portion|serving|part)\\b"),
        Regex("\\bpour\\s+(\\d+(?:[.,]\\d+)?)\\s*(?:g|gr|grammes?|ml)\\b"),
        Regex("\\bper\\s+(\\d+(?:[.,]\\d+)?)\\s*(?:g|grams?|ml)\\b"),
    )

    internal fun detectServingGrams(text: String): Double? {
        for (p in SERVING_PATTERNS) {
            for (m in p.findAll(text)) {
                val v = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: continue
                if (v > 0 && v != 100.0 && v < 2000) return v
            }
        }
        return null
    }

    // -- Values -------------------------------------------------------------

    private class EnergyColumns {
        val kcal = mutableListOf<Double>()
        val kj = mutableListOf<Double>()
        val unitless = mutableListOf<Double>()
    }

    private fun record(
        field: LabelField,
        values: List<Value>,
        label: String,
        read: MutableMap<LabelField, MutableList<Value>>,
        energy: EnergyColumns,
    ) {
        if (field == LabelField.IGNORED) return
        if (field == LabelField.ENERGY) {
            val labelHasKj = Regex("\\bkj\\b").containsMatchIn(label)
            val labelHasKcal = Regex("\\bkcals?\\b|\\bcalories\\b").containsMatchIn(label)
            val unitless = values.filter { it.unit == null }.map { it.number }
            values.forEach {
                when (it.unit) {
                    LabelUnit.KCAL -> energy.kcal += it.number
                    LabelUnit.KJ -> energy.kj += it.number
                    else -> Unit
                }
            }
            when {
                unitless.isEmpty() -> Unit
                labelHasKj && labelHasKcal -> {
                    // « Énergie (kJ/kcal) 2318/555 696/167 »: pairs in label order.
                    val kjFirst = label.indexOf("kj") < label.indexOf("kcal").let { if (it < 0) Int.MAX_VALUE else it }
                    unitless.chunked(2).forEach { pair ->
                        if (pair.size == 2) {
                            if (kjFirst) { energy.kj += pair[0]; energy.kcal += pair[1] } else { energy.kcal += pair[0]; energy.kj += pair[1] }
                        } else energy.unitless += pair[0]
                    }
                }
                labelHasKj -> energy.kj += unitless
                labelHasKcal -> energy.kcal += unitless
                else -> energy.unitless += unitless
            }
            read.getOrPut(field) { mutableListOf() }.addAll(values)
            return
        }
        val list = read.getOrPut(field) { mutableListOf() }
        if (list.isEmpty()) list.addAll(values)
    }

    private fun pick(values: List<Double>, idx: Int): Double? = values.getOrNull(idx) ?: values.firstOrNull()

    /** [v] in [from] (or the field's own unit when unknown) expressed in [to]. */
    private fun convert(v: Double, from: LabelUnit?, to: LabelUnit): Double {
        val f = from ?: to
        val grams = when (f) {
            LabelUnit.G, LabelUnit.ML -> v
            LabelUnit.MG -> v / 1000.0
            LabelUnit.UG -> v / 1_000_000.0
            else -> return v
        }
        return when (to) {
            LabelUnit.G -> grams
            LabelUnit.MG -> grams * 1000.0
            LabelUnit.UG -> grams * 1_000_000.0
            else -> v
        }
    }

    private fun build(
        read: Map<LabelField, List<Value>>,
        energy: EnergyColumns,
        columns: Columns,
        servingGrams: Double?,
    ): NutritionLabelReading? {
        val idx = columns.per100Index
        val scale = if (columns.portionOnly) {
            if (servingGrams == null) return null
            100.0 / servingGrams
        } else 1.0
        val basis = if (columns.portionOnly) LabelBasis.FROM_SERVING else columns.basis

        fun valueOf(field: LabelField): Double? {
            val vals = read[field]?.takeIf { it.isNotEmpty() } ?: return null
            val v = vals.getOrNull(idx) ?: vals.first()
            var x = convert(v.number, v.unit, field.target) * scale
            if (field.target == LabelUnit.G) {
                // Per 100 g no macro is above 100 g: a lost decimal comma (« 125 » for 12,5).
                while (x > 100.0) x /= 10.0
            }
            return x
        }

        val fat = valueOf(LabelField.FAT)
        val carbs = valueOf(LabelField.CARBS)
        val protein = valueOf(LabelField.PROTEIN)
        val fiber = valueOf(LabelField.FIBER)

        var kcal = pick(energy.kcal, idx)
            ?: pick(energy.kj, idx)?.let { it / 4.184 }
            ?: pick(energy.unitless, idx)?.let { if (it > 900) it / 4.184 else it }
        kcal = kcal?.let { it * scale }
        if (kcal != null && kcal > 900) kcal /= 4.184 // a kJ value read as kcal
        val fromMacros = if (fat != null || carbs != null || protein != null) {
            4 * (protein ?: 0.0) + 4 * (carbs ?: 0.0) + 9 * (fat ?: 0.0) + 2 * (fiber ?: 0.0)
        } else null
        val energyComputed = kcal == null && fromMacros != null
        if (kcal == null) kcal = fromMacros

        val macrosFound = listOf(fat, carbs, protein).count { it != null }
        if (kcal == null || (LabelField.ENERGY !in read && energy.kcal.isEmpty() && macrosFound < 2)) return null
        if (macrosFound == 0) return null

        val mismatch = fromMacros != null && macrosFound == 3 && kcal > 20 &&
            abs(fromMacros - kcal) / kcal > 0.35

        val saltG = valueOf(LabelField.SALT)
        val sodiumMg = valueOf(LabelField.SODIUM) ?: saltG?.let { it * 400.0 }

        val analysis = NutritionLabelAnalysis(
            name = "",
            caloriesPer100g = kcal,
            proteinPer100g = protein ?: 0.0,
            carbsPer100g = carbs ?: 0.0,
            fatPer100g = fat ?: 0.0,
            servingSizeGrams = servingGrams,
            sugarPer100g = valueOf(LabelField.SUGARS),
            addedSugarPer100g = valueOf(LabelField.ADDED_SUGARS),
            fiberPer100g = fiber,
            saturatedFatPer100g = valueOf(LabelField.SATURATED_FAT),
            monounsaturatedFatPer100g = valueOf(LabelField.MONO_FAT),
            polyunsaturatedFatPer100g = valueOf(LabelField.POLY_FAT),
            cholesterolPer100g = valueOf(LabelField.CHOLESTEROL),
            sodiumPer100g = sodiumMg,
            potassiumPer100g = valueOf(LabelField.POTASSIUM),
            transFatPer100g = valueOf(LabelField.TRANS_FAT),
            calciumPer100g = valueOf(LabelField.CALCIUM),
            ironPer100g = valueOf(LabelField.IRON),
            magnesiumPer100g = valueOf(LabelField.MAGNESIUM),
            zincPer100g = valueOf(LabelField.ZINC),
            vitaminAPer100g = valueOf(LabelField.VITAMIN_A),
            vitaminCPer100g = valueOf(LabelField.VITAMIN_C),
            vitaminDPer100g = valueOf(LabelField.VITAMIN_D),
            vitaminB12Per100g = valueOf(LabelField.VITAMIN_B12),
            vitaminEPer100g = valueOf(LabelField.VITAMIN_E),
            vitaminKPer100g = valueOf(LabelField.VITAMIN_K),
            folatePer100g = valueOf(LabelField.FOLATE),
            omega3Per100g = valueOf(LabelField.OMEGA_3),
            caffeinePer100g = valueOf(LabelField.CAFFEINE),
        )
        val fields = read.filterValues { it.isNotEmpty() }.keys +
            (if (energy.kcal.isNotEmpty() || energy.kj.isNotEmpty() || energy.unitless.isNotEmpty()) setOf(LabelField.ENERGY) else emptySet())
        return NutritionLabelReading(
            per100g = analysis,
            basis = basis,
            servingGrams = servingGrams,
            fields = fields,
            energyMismatch = mismatch,
            energyComputed = energyComputed,
        )
    }
}
