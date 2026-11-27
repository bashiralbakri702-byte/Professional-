package com.example.php.engine

sealed class PhpValue {
    abstract fun toBool(): Boolean
    abstract fun toInt(): Long
    abstract fun toFloat(): Double
    abstract fun toPhpString(): String
    abstract fun typeName(): String

    open fun isEmpty(): Boolean = !toBool()
    open fun deepCopy(): PhpValue = this
}

object PhpNull : PhpValue() {
    override fun toBool(): Boolean = false
    override fun toInt(): Long = 0L
    override fun toFloat(): Double = 0.0
    override fun toPhpString(): String = ""
    override fun typeName(): String = "NULL"
    override fun toString(): String = "null"
}

data class PhpBool(val value: Boolean) : PhpValue() {
    override fun toBool(): Boolean = value
    override fun toInt(): Long = if (value) 1L else 0L
    override fun toFloat(): Double = if (value) 1.0 else 0.0
    override fun toPhpString(): String = if (value) "1" else ""
    override fun typeName(): String = "boolean"
}

data class PhpInt(val value: Long) : PhpValue() {
    override fun toBool(): Boolean = value != 0L
    override fun toInt(): Long = value
    override fun toFloat(): Double = value.toDouble()
    override fun toPhpString(): String = value.toString()
    override fun typeName(): String = "integer"
}

data class PhpFloat(val value: Double) : PhpValue() {
    override fun toBool(): Boolean = value != 0.0 && !value.isNaN()
    override fun toInt(): Long = value.toLong()
    override fun toFloat(): Double = value
    override fun toPhpString(): String {
        return if (value % 1.0 == 0.0 && value in Long.MIN_VALUE.toDouble()..Long.MAX_VALUE.toDouble()) {
            value.toString()
        } else {
            value.toString()
        }
    }
    override fun typeName(): String = "double"
}

data class PhpString(val value: String) : PhpValue() {
    override fun toBool(): Boolean = value.isNotEmpty() && value != "0"
    override fun toInt(): Long = parseLeadingNumber(value).toLong()
    override fun toFloat(): Double = parseLeadingNumber(value)
    override fun toPhpString(): String = value
    override fun typeName(): String = "string"

    companion object {
        private val numPrefixRegex = Regex("^\\s*[+-]?(?:\\d+\\.\\d*|\\.\\d+|\\d+)(?:[eE][+-]?\\d+)?")
        fun parseLeadingNumber(s: String): Double {
            val match = numPrefixRegex.find(s) ?: return 0.0
            return match.value.trim().toDoubleOrNull() ?: 0.0
        }

        fun isNumeric(s: String): Boolean {
            return s.trim().matches(Regex("^[+-]?(?:\\d+\\.\\d*|\\.\\d+|\\d+)(?:[eE][+-]?\\d+)?$"))
        }
    }
}

class PhpArray(
    initialEntries: Map<String, PhpValue> = emptyMap(),
) : PhpValue() {
    val entries: LinkedHashMap<String, PhpValue> = LinkedHashMap()
    private var nextIndex: Long = 0L

    init {
        for ((k, v) in initialEntries) {
            set(k, v)
        }
    }

    fun push(value: PhpValue) {
        val key = nextIndex.toString()
        nextIndex++
        entries[key] = value
    }

    fun set(key: String?, value: PhpValue) {
        if (key == null) {
            push(value)
            return
        }
        val num = key.toLongOrNull()
        if (num != null && num >= nextIndex) {
            nextIndex = num + 1
        }
        entries[key] = value
    }

    fun get(key: String): PhpValue = entries[key] ?: PhpNull

    fun containsKey(key: String): Boolean = entries.containsKey(key)

    fun remove(key: String) {
        entries.remove(key)
    }

    fun size(): Int = entries.size

    fun isListLike(): Boolean {
        var expected = 0L
        for (k in entries.keys) {
            val num = k.toLongOrNull() ?: return false
            if (num != expected) return false
            expected++
        }
        return true
    }

    override fun toBool(): Boolean = entries.isNotEmpty()
    override fun toInt(): Long = if (entries.isEmpty()) 0L else 1L
    override fun toFloat(): Double = if (entries.isEmpty()) 0.0 else 1.0
    override fun toPhpString(): String = "Array"
    override fun typeName(): String = "array"
    override fun deepCopy(): PhpValue {
        val copy = PhpArray()
        for ((k, v) in entries) {
            copy.set(k, v.deepCopy())
        }
        return copy
    }
}

class PhpObject(
    val className: String,
    val properties: LinkedHashMap<String, PhpValue> = LinkedHashMap(),
    var nativeTag: Any? = null,
) : PhpValue() {
    override fun toBool(): Boolean = true
    override fun toInt(): Long = 1L
    override fun toFloat(): Double = 1.0
    override fun toPhpString(): String {
        val toStr = properties["__toString_cached"]
        if (toStr is PhpString) return toStr.value
        return "[object $className]"
    }
    override fun typeName(): String = "object"
}

class PhpClosure(
    val params: List<ParamDef>,
    val body: List<Stmt>,
    val capturedVars: MutableMap<String, PhpValue> = mutableMapOf(),
    val boundThis: PhpObject? = null,
    val boundClassName: String? = null,
) : PhpValue() {
    override fun toBool(): Boolean = true
    override fun toInt(): Long = 1L
    override fun toFloat(): Double = 1.0
    override fun toPhpString(): String = "Closure"
    override fun typeName(): String = "object"
}

object PhpOps {
    fun add(a: PhpValue, b: PhpValue): PhpValue {
        if (a is PhpArray && b is PhpArray) {
            val merged = a.deepCopy() as PhpArray
            for ((k, v) in b.entries) {
                if (!merged.containsKey(k)) merged.set(k, v.deepCopy())
            }
            return merged
        }
        return if (isFloatOp(a, b)) PhpFloat(a.toFloat() + b.toFloat()) else PhpInt(a.toInt() + b.toInt())
    }

    fun sub(a: PhpValue, b: PhpValue): PhpValue =
        if (isFloatOp(a, b)) PhpFloat(a.toFloat() - b.toFloat()) else PhpInt(a.toInt() - b.toInt())

    fun mul(a: PhpValue, b: PhpValue): PhpValue =
        if (isFloatOp(a, b)) PhpFloat(a.toFloat() * b.toFloat()) else PhpInt(a.toInt() * b.toInt())

    fun div(a: PhpValue, b: PhpValue, file: String, line: Int): PhpValue {
        val denom = b.toFloat()
        if (denom == 0.0) throw PhpRuntimeException("Division by zero", file, line)
        val num = a.toFloat()
        return if (a is PhpInt && b is PhpInt && b.value != 0L && a.value % b.value == 0L) {
            PhpInt(a.value / b.value)
        } else {
            PhpFloat(num / denom)
        }
    }

    fun mod(a: PhpValue, b: PhpValue, file: String, line: Int): PhpValue {
        val denom = b.toInt()
        if (denom == 0L) throw PhpRuntimeException("Modulo by zero", file, line)
        return PhpInt(a.toInt() % denom)
    }

    fun pow(a: PhpValue, b: PhpValue): PhpValue {
        val res = Math.pow(a.toFloat(), b.toFloat())
        return if (a is PhpInt && b is PhpInt && b.value >= 0 && res in Long.MIN_VALUE.toDouble()..Long.MAX_VALUE.toDouble()) {
            PhpInt(res.toLong())
        } else {
            PhpFloat(res)
        }
    }

    private fun isFloatOp(a: PhpValue, b: PhpValue): Boolean {
        if (a is PhpFloat || b is PhpFloat) return true
        if (a is PhpString && (a.value.contains('.') || a.value.contains('e', true))) return true
        if (b is PhpString && (b.value.contains('.') || b.value.contains('e', true))) return true
        return false
    }

    fun looseEquals(a: PhpValue, b: PhpValue): Boolean {
        if (a is PhpNull && b is PhpNull) return true
        if (a is PhpBool || b is PhpBool) return a.toBool() == b.toBool()
        if (a is PhpNull) return b.isEmpty()
        if (b is PhpNull) return a.isEmpty()
        if (a is PhpString && b is PhpString) {
            if (PhpString.isNumeric(a.value) && PhpString.isNumeric(b.value)) {
                return a.toFloat() == b.toFloat()
            }
            return a.value == b.value
        }
        if (a is PhpNumberOrNumeric && b is PhpNumberOrNumeric) {
            return a.toFloat() == b.toFloat()
        }
        if ((a is PhpInt || a is PhpFloat) || (b is PhpInt || b is PhpFloat)) {
            val aNum = (a is PhpInt || a is PhpFloat || (a is PhpString && PhpString.isNumeric(a.value)))
            val bNum = (b is PhpInt || b is PhpFloat || (b is PhpString && PhpString.isNumeric(b.value)))
            if (aNum && bNum) return a.toFloat() == b.toFloat()
            return false
        }
        if (a is PhpArray && b is PhpArray) {
            if (a.entries.size != b.entries.size) return false
            return a.entries.all { (k, v) -> b.entries.containsKey(k) && looseEquals(v, b.get(k)) }
        }
        if (a is PhpObject && b is PhpObject) return a === b
        return a.toPhpString() == b.toPhpString()
    }

    private interface PhpNumberOrNumeric

    fun strictEquals(a: PhpValue, b: PhpValue): Boolean {
        if (a::class != b::class) return false
        return when (a) {
            is PhpNull -> true
            is PhpBool -> a.value == (b as PhpBool).value
            is PhpInt -> a.value == (b as PhpInt).value
            is PhpFloat -> a.value == (b as PhpFloat).value
            is PhpString -> a.value == (b as PhpString).value
            is PhpArray -> {
                val other = b as PhpArray
                if (a.entries.size != other.entries.size) return false
                val iterA = a.entries.entries.iterator()
                val iterB = other.entries.entries.iterator()
                while (iterA.hasNext() && iterB.hasNext()) {
                    val ea = iterA.next()
                    val eb = iterB.next()
                    if (ea.key != eb.key || !strictEquals(ea.value, eb.value)) return false
                }
                true
            }
            is PhpObject -> a === b
            is PhpClosure -> a === b
        }
    }

    fun compare(a: PhpValue, b: PhpValue): Int {
        if (a is PhpString && b is PhpString && !(PhpString.isNumeric(a.value) && PhpString.isNumeric(b.value))) {
            return a.value.compareTo(b.value)
        }
        val fa = a.toFloat()
        val fb = b.toFloat()
        return fa.compareTo(fb)
    }
}

class PhpParseException(message: String, val file: String, val line: Int) : RuntimeException(message)
class PhpRuntimeException(message: String, val file: String, val line: Int) : RuntimeException(message)

internal class ReturnSignal(val value: PhpValue) : RuntimeException()
internal class BreakSignal(val levels: Int = 1) : RuntimeException()
internal class ContinueSignal(val levels: Int = 1) : RuntimeException()
internal class ExitSignal(val code: Int = 0) : RuntimeException()
internal class ThrowSignal(val exceptionObj: PhpValue, val file: String, val line: Int) : RuntimeException()
