package com.example.php.engine

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt
import kotlin.random.Random

object PhpStdLib {

    val globalConstants: Map<String, PhpValue> = mapOf(
        "PHP_VERSION" to PhpString("8.3.0-android"),
        "PHP_OS" to PhpString("Android"),
        "PHP_EOL" to PhpString("\n"),
        "DIRECTORY_SEPARATOR" to PhpString("/"),
        "JSON_PRETTY_PRINT" to PhpInt(128),
        "JSON_UNESCAPED_UNICODE" to PhpInt(256),
        "JSON_UNESCAPED_SLASHES" to PhpInt(64),
        "ENT_QUOTES" to PhpInt(3),
        "ENT_HTML5" to PhpInt(48),
        "PASSWORD_DEFAULT" to PhpInt(1),
        "PASSWORD_BCRYPT" to PhpInt(1),
        "SORT_REGULAR" to PhpInt(0),
        "SORT_NUMERIC" to PhpInt(1),
        "SORT_STRING" to PhpInt(2),
        "FILE_APPEND" to PhpInt(8),
        "LOCK_EX" to PhpInt(2),
        "PATHINFO_DIRNAME" to PhpInt(1),
        "PATHINFO_BASENAME" to PhpInt(2),
        "PATHINFO_EXTENSION" to PhpInt(4),
        "PATHINFO_FILENAME" to PhpInt(8),
        "PREG_SPLIT_NO_EMPTY" to PhpInt(1),
    )

    fun callBuiltin(
        name: String,
        args: List<PhpValue>,
        ctx: PhpExecutionContext,
        invoker: (PhpValue, List<PhpValue>) -> PhpValue,
        file: String,
        line: Int,
    ): PhpValue? {
        return when (name.lowercase()) {
            // Core / Info
            "phpversion" -> PhpString("8.3.0-android")
            "print" -> {
                ctx.writeOutput(args.getOrNull(0)?.toPhpString() ?: "")
                PhpInt(1)
            }
            "var_dump" -> {
                val sb = StringBuilder()
                args.forEach { dumpValue(it, sb, 0) }
                ctx.writeOutput(sb.toString())
                PhpNull
            }
            "print_r" -> {
                val v = args.getOrNull(0) ?: PhpNull
                val ret = args.getOrNull(1)?.toBool() ?: false
                val sb = StringBuilder()
                printRValue(v, sb, 0)
                if (ret) PhpString(sb.toString()) else {
                    ctx.writeOutput(sb.toString())
                    PhpBool(true)
                }
            }
            "error_log" -> {
                val msg = args.getOrNull(0)?.toPhpString() ?: ""
                ctx.logConsole(msg, file, line)
                PhpBool(true)
            }
            "define" -> {
                val constName = args.getOrNull(0)?.toPhpString() ?: return PhpBool(false)
                val valExpr = args.getOrNull(1) ?: PhpNull
                ctx.constants[constName] = valExpr
                PhpBool(true)
            }
            "defined" -> PhpBool(ctx.constants.containsKey(args.getOrNull(0)?.toPhpString() ?: ""))
            "function_exists" -> {
                val fnName = args.getOrNull(0)?.toPhpString()?.lowercase() ?: ""
                PhpBool(ctx.functions.containsKey(fnName) || supportedBuiltins.contains(fnName))
            }
            "class_exists" -> {
                val cls = args.getOrNull(0)?.toPhpString()?.lowercase() ?: ""
                PhpBool(ctx.classes.containsKey(cls) || cls in setOf("pdo", "pdostatement", "pdoexception", "sqlite3", "stdclass", "exception"))
            }
            "gettype" -> PhpString(args.getOrNull(0)?.typeName() ?: "NULL")
            "is_null" -> PhpBool(args.getOrNull(0) is PhpNull)
            "is_bool" -> PhpBool(args.getOrNull(0) is PhpBool)
            "is_int", "is_integer", "is_long" -> PhpBool(args.getOrNull(0) is PhpInt)
            "is_float", "is_double", "is_real" -> PhpBool(args.getOrNull(0) is PhpFloat)
            "is_string" -> PhpBool(args.getOrNull(0) is PhpString)
            "is_array" -> PhpBool(args.getOrNull(0) is PhpArray)
            "is_object" -> PhpBool(args.getOrNull(0) is PhpObject)
            "is_numeric" -> {
                val v = args.getOrNull(0)
                PhpBool(v is PhpInt || v is PhpFloat || (v is PhpString && PhpString.isNumeric(v.value)))
            }
            "intval" -> PhpInt(args.getOrNull(0)?.toInt() ?: 0L)
            "floatval", "doubleval" -> PhpFloat(args.getOrNull(0)?.toFloat() ?: 0.0)
            "strval" -> PhpString(args.getOrNull(0)?.toPhpString() ?: "")
            "boolval" -> PhpBool(args.getOrNull(0)?.toBool() ?: false)

            // HTTP & Sessions & Output Buffering
            "header" -> {
                val hdr = args.getOrNull(0)?.toPhpString() ?: ""
                val idx = hdr.indexOf(':')
                if (idx > 0) {
                    val k = hdr.substring(0, idx).trim()
                    val v = hdr.substring(idx + 1).trim()
                    ctx.responseHeaders[k] = v
                    if (k.equals("Location", ignoreCase = true) && ctx.statusCode == 200) {
                        ctx.statusCode = 302
                    }
                }
                PhpNull
            }
            "http_response_code" -> {
                val prev = ctx.statusCode
                val newCode = args.getOrNull(0)?.toInt()?.toInt()
                if (newCode != null && newCode in 100..599) ctx.statusCode = newCode
                PhpInt(prev.toLong())
            }
            "setcookie" -> {
                val cookieName = args.getOrNull(0)?.toPhpString() ?: return PhpBool(false)
                val cookieVal = args.getOrNull(1)?.toPhpString() ?: ""
                ctx.setCookies += "$cookieName=$cookieVal; Path=/"
                PhpBool(true)
            }
            "session_start" -> {
                ctx.startSession()
                PhpBool(true)
            }
            "session_destroy" -> {
                ctx.destroySession()
                PhpBool(true)
            }
            "session_id" -> PhpString(ctx.sessionId)
            "ob_start" -> {
                ctx.pushOutputBuffer()
                PhpBool(true)
            }
            "ob_get_clean" -> PhpString(ctx.popOutputBuffer())
            "ob_get_contents" -> PhpString(ctx.peekOutputBuffer())
            "ob_end_clean" -> { ctx.popOutputBuffer(); PhpBool(true) }

            // Strings
            "strlen" -> PhpInt((args.getOrNull(0)?.toPhpString() ?: "").length.toLong())
            "mb_strlen" -> PhpInt((args.getOrNull(0)?.toPhpString() ?: "").length.toLong())
            "strtolower", "mb_strtolower" -> PhpString((args.getOrNull(0)?.toPhpString() ?: "").lowercase())
            "strtoupper", "mb_strtoupper" -> PhpString((args.getOrNull(0)?.toPhpString() ?: "").uppercase())
            "ucfirst" -> {
                val s = args.getOrNull(0)?.toPhpString() ?: ""
                PhpString(s.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() })
            }
            "ucwords" -> {
                val s = args.getOrNull(0)?.toPhpString() ?: ""
                PhpString(s.split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.titlecase() } })
            }
            "trim" -> {
                val s = args.getOrNull(0)?.toPhpString() ?: ""
                val chars = args.getOrNull(1)?.toPhpString()
                PhpString(if (chars == null) s.trim() else s.trim { it in chars })
            }
            "ltrim" -> {
                val s = args.getOrNull(0)?.toPhpString() ?: ""
                val chars = args.getOrNull(1)?.toPhpString()
                PhpString(if (chars == null) s.trimStart() else s.trimStart { it in chars })
            }
            "rtrim", "chop" -> {
                val s = args.getOrNull(0)?.toPhpString() ?: ""
                val chars = args.getOrNull(1)?.toPhpString()
                PhpString(if (chars == null) s.trimEnd() else s.trimEnd { it in chars })
            }
            "substr", "mb_substr" -> {
                val s = args.getOrNull(0)?.toPhpString() ?: ""
                var start = (args.getOrNull(1)?.toInt() ?: 0L).toInt()
                if (start < 0) start = (s.length + start).coerceAtLeast(0)
                if (start >= s.length) return PhpString("")
                val lenArg = args.getOrNull(2)?.toInt()?.toInt()
                val end = when {
                    lenArg == null -> s.length
                    lenArg >= 0 -> (start + lenArg).coerceAtMost(s.length)
                    else -> (s.length + lenArg).coerceAtLeast(start)
                }
                PhpString(s.substring(start, end))
            }
            "strpos" -> {
                val hay = args.getOrNull(0)?.toPhpString() ?: ""
                val needle = args.getOrNull(1)?.toPhpString() ?: ""
                val offset = (args.getOrNull(2)?.toInt() ?: 0L).toInt().coerceAtLeast(0)
                val idx = hay.indexOf(needle, offset)
                if (idx == -1) PhpBool(false) else PhpInt(idx.toLong())
            }
            "stripos" -> {
                val hay = args.getOrNull(0)?.toPhpString() ?: ""
                val needle = args.getOrNull(1)?.toPhpString() ?: ""
                val offset = (args.getOrNull(2)?.toInt() ?: 0L).toInt().coerceAtLeast(0)
                val idx = hay.indexOf(needle, offset, ignoreCase = true)
                if (idx == -1) PhpBool(false) else PhpInt(idx.toLong())
            }
            "str_contains" -> {
                val hay = args.getOrNull(0)?.toPhpString() ?: ""
                val needle = args.getOrNull(1)?.toPhpString() ?: ""
                PhpBool(hay.contains(needle))
            }
            "str_starts_with" -> {
                val hay = args.getOrNull(0)?.toPhpString() ?: ""
                val needle = args.getOrNull(1)?.toPhpString() ?: ""
                PhpBool(hay.startsWith(needle))
            }
            "str_ends_with" -> {
                val hay = args.getOrNull(0)?.toPhpString() ?: ""
                val needle = args.getOrNull(1)?.toPhpString() ?: ""
                PhpBool(hay.endsWith(needle))
            }
            "str_replace" -> strReplace(args, ignoreCase = false)
            "str_ireplace" -> strReplace(args, ignoreCase = true)
            "str_repeat" -> {
                val s = args.getOrNull(0)?.toPhpString() ?: ""
                val times = (args.getOrNull(1)?.toInt() ?: 0L).toInt().coerceIn(0, 10000)
                PhpString(s.repeat(times))
            }
            "str_pad" -> {
                val s = args.getOrNull(0)?.toPhpString() ?: ""
                val len = (args.getOrNull(1)?.toInt() ?: 0L).toInt()
                val pad = args.getOrNull(2)?.toPhpString()?.firstOrNull() ?: ' '
                PhpString(s.padEnd(len.coerceAtLeast(s.length), pad))
            }
            "explode" -> {
                val delim = args.getOrNull(0)?.toPhpString() ?: ","
                val str = args.getOrNull(1)?.toPhpString() ?: ""
                val arr = PhpArray()
                if (delim.isEmpty()) return PhpBool(false)
                str.split(delim).forEach { arr.push(PhpString(it)) }
                arr
            }
            "implode", "join" -> {
                val first = args.getOrNull(0)
                val second = args.getOrNull(1)
                val (glue, arr) = if (first is PhpArray) {
                    "" to first
                } else {
                    (first?.toPhpString() ?: "") to (second as? PhpArray ?: PhpArray())
                }
                PhpString(arr.entries.values.joinToString(glue) { it.toPhpString() })
            }
            "htmlspecialchars", "htmlentities" -> {
                val s = args.getOrNull(0)?.toPhpString() ?: ""
                PhpString(
                    s.replace("&", "&amp;")
                        .replace("<", "&lt;")
                        .replace(">", "&gt;")
                        .replace("\"", "&quot;")
                        .replace("'", "&#039;"),
                )
            }
            "nl2br" -> {
                val s = args.getOrNull(0)?.toPhpString() ?: ""
                PhpString(s.replace("\r\n", "<br>\n").replace("\n", "<br>\n"))
            }
            "urlencode" -> PhpString(java.net.URLEncoder.encode(args.getOrNull(0)?.toPhpString() ?: "", "UTF-8"))
            "urldecode" -> PhpString(java.net.URLDecoder.decode(args.getOrNull(0)?.toPhpString() ?: "", "UTF-8"))
            "sprintf" -> {
                val fmt = args.getOrNull(0)?.toPhpString() ?: ""
                PhpString(formatSprintf(fmt, args.drop(1)))
            }
            "printf" -> {
                val fmt = args.getOrNull(0)?.toPhpString() ?: ""
                val out = formatSprintf(fmt, args.drop(1))
                ctx.writeOutput(out)
                PhpInt(out.length.toLong())
            }
            "number_format" -> {
                val num = args.getOrNull(0)?.toFloat() ?: 0.0
                val dec = (args.getOrNull(1)?.toInt() ?: 0L).toInt().coerceIn(0, 10)
                PhpString(String.format(Locale.US, "%,.${dec}f", num))
            }
            "md5" -> PhpString(hashBytes("MD5", args.getOrNull(0)?.toPhpString() ?: ""))
            "sha1" -> PhpString(hashBytes("SHA-1", args.getOrNull(0)?.toPhpString() ?: ""))
            "hash" -> {
                val algo = when ((args.getOrNull(0)?.toPhpString() ?: "sha256").lowercase()) {
                    "md5" -> "MD5"
                    "sha1" -> "SHA-1"
                    "sha512" -> "SHA-512"
                    else -> "SHA-256"
                }
                PhpString(hashBytes(algo, args.getOrNull(1)?.toPhpString() ?: ""))
            }
            "base64_encode" -> PhpString(Base64.getEncoder().encodeToString((args.getOrNull(0)?.toPhpString() ?: "").toByteArray()))
            "base64_decode" -> {
                val raw = args.getOrNull(0)?.toPhpString() ?: ""
                runCatching { PhpString(String(Base64.getDecoder().decode(raw))) }.getOrDefault(PhpBool(false))
            }
            "password_hash" -> {
                val pwd = args.getOrNull(0)?.toPhpString() ?: ""
                val salt = Random.nextBytes(8).joinToString("") { "%02x".format(it) }
                val digest = hashBytes("SHA-256", "$salt:$pwd")
                PhpString("\$sha256\$$salt\$$digest")
            }
            "password_verify" -> {
                val pwd = args.getOrNull(0)?.toPhpString() ?: ""
                val stored = args.getOrNull(1)?.toPhpString() ?: ""
                if (stored.startsWith("\$sha256\$")) {
                    val parts = stored.removePrefix("\$sha256\$").split("$")
                    if (parts.size == 2) {
                        PhpBool(hashBytes("SHA-256", "${parts[0]}:$pwd") == parts[1])
                    } else PhpBool(false)
                } else {
                    PhpBool(false)
                }
            }

            // Regex
            "preg_match" -> {
                val pattern = parsePhpRegex(args.getOrNull(0)?.toPhpString() ?: "") ?: return PhpInt(0)
                val subject = args.getOrNull(1)?.toPhpString() ?: ""
                val m = pattern.find(subject)
                PhpInt(if (m != null) 1L else 0L)
            }
            "preg_replace" -> {
                val pattern = parsePhpRegex(args.getOrNull(0)?.toPhpString() ?: "") ?: return args.getOrNull(2) ?: PhpString("")
                val rep = args.getOrNull(1)?.toPhpString() ?: ""
                val subject = args.getOrNull(2)?.toPhpString() ?: ""
                PhpString(pattern.replace(subject, rep))
            }
            "preg_split" -> {
                val pattern = parsePhpRegex(args.getOrNull(0)?.toPhpString() ?: "") ?: return PhpArray()
                val subject = args.getOrNull(1)?.toPhpString() ?: ""
                val arr = PhpArray()
                pattern.split(subject).forEach { arr.push(PhpString(it)) }
                arr
            }

            // Arrays
            "count", "sizeof" -> {
                val a = args.getOrNull(0) as? PhpArray
                PhpInt((a?.size() ?: 0).toLong())
            }
            "array_push" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return PhpInt(0)
                args.drop(1).forEach { arr.push(it) }
                PhpInt(arr.size().toLong())
            }
            "array_pop" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return PhpNull
                val lastKey = arr.entries.keys.lastOrNull() ?: return PhpNull
                val v = arr.get(lastKey)
                arr.remove(lastKey)
                v
            }
            "array_shift" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return PhpNull
                val firstKey = arr.entries.keys.firstOrNull() ?: return PhpNull
                val v = arr.get(firstKey)
                arr.remove(firstKey)
                v
            }
            "array_keys" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return PhpArray()
                val res = PhpArray()
                arr.entries.keys.forEach { k ->
                    val num = k.toLongOrNull()
                    res.push(if (num != null) PhpInt(num) else PhpString(k))
                }
                res
            }
            "array_values" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return PhpArray()
                val res = PhpArray()
                arr.entries.values.forEach { res.push(it) }
                res
            }
            "array_key_exists", "key_exists" -> {
                val k = args.getOrNull(0)?.toPhpString() ?: ""
                val arr = args.getOrNull(1) as? PhpArray ?: return PhpBool(false)
                PhpBool(arr.containsKey(k))
            }
            "in_array" -> {
                val needle = args.getOrNull(0) ?: PhpNull
                val arr = args.getOrNull(1) as? PhpArray ?: return PhpBool(false)
                val strict = args.getOrNull(2)?.toBool() ?: false
                val found = arr.entries.values.any {
                    if (strict) PhpOps.strictEquals(needle, it) else PhpOps.looseEquals(needle, it)
                }
                PhpBool(found)
            }
            "array_search" -> {
                val needle = args.getOrNull(0) ?: PhpNull
                val arr = args.getOrNull(1) as? PhpArray ?: return PhpBool(false)
                val strict = args.getOrNull(2)?.toBool() ?: false
                for ((k, v) in arr.entries) {
                    val eq = if (strict) PhpOps.strictEquals(needle, v) else PhpOps.looseEquals(needle, v)
                    if (eq) return k.toLongOrNull()?.let { PhpInt(it) } ?: PhpString(k)
                }
                PhpBool(false)
            }
            "array_merge" -> {
                val merged = PhpArray()
                for (arg in args) {
                    val a = arg as? PhpArray ?: continue
                    for ((k, v) in a.entries) {
                        if (k.toLongOrNull() != null) merged.push(v) else merged.set(k, v)
                    }
                }
                merged
            }
            "array_map" -> {
                val cb = args.getOrNull(0) ?: return PhpArray()
                val arr = args.getOrNull(1) as? PhpArray ?: return PhpArray()
                val res = PhpArray()
                for ((k, v) in arr.entries) {
                    res.set(k, invoker(cb, listOf(v)))
                }
                res
            }
            "array_filter" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return PhpArray()
                val cb = args.getOrNull(1)
                val res = PhpArray()
                for ((k, v) in arr.entries) {
                    val keep = if (cb != null) invoker(cb, listOf(v)).toBool() else v.toBool()
                    if (keep) res.set(k, v)
                }
                res
            }
            "array_reduce" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return args.getOrNull(2) ?: PhpNull
                val cb = args.getOrNull(1) ?: return PhpNull
                var acc = args.getOrNull(2) ?: PhpNull
                for (v in arr.entries.values) {
                    acc = invoker(cb, listOf(acc, v))
                }
                acc
            }
            "array_slice" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return PhpArray()
                val offset = (args.getOrNull(1)?.toInt() ?: 0L).toInt().coerceAtLeast(0)
                val len = args.getOrNull(2)?.toInt()?.toInt()
                val list = arr.entries.entries.toList()
                val slice = if (offset >= list.size) emptyList()
                else if (len == null) list.subList(offset, list.size)
                else list.subList(offset, (offset + len).coerceAtMost(list.size))
                val res = PhpArray()
                slice.forEach { (k, v) -> if (k.toLongOrNull() != null) res.push(v) else res.set(k, v) }
                res
            }
            "array_unique" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return PhpArray()
                val seen = mutableSetOf<String>()
                val res = PhpArray()
                for ((k, v) in arr.entries) {
                    val key = v.toPhpString()
                    if (seen.add(key)) res.set(k, v)
                }
                res
            }
            "array_reverse" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return PhpArray()
                val res = PhpArray()
                arr.entries.entries.reversed().forEach { (k, v) ->
                    if (k.toLongOrNull() != null) res.push(v) else res.set(k, v)
                }
                res
            }
            "sort", "rsort" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return PhpBool(false)
                val desc = name.lowercase() == "rsort"
                val sorted = arr.entries.values.sortedWith { a, b ->
                    val cmp = PhpOps.compare(a, b)
                    if (desc) -cmp else cmp
                }
                arr.entries.clear()
                sorted.forEachIndexed { idx, v -> arr.set(idx.toString(), v) }
                PhpBool(true)
            }
            "usort" -> {
                val arr = args.getOrNull(0) as? PhpArray ?: return PhpBool(false)
                val cb = args.getOrNull(1) ?: return PhpBool(false)
                val sorted = arr.entries.values.sortedWith { a, b ->
                    invoker(cb, listOf(a, b)).toInt().toInt()
                }
                arr.entries.clear()
                sorted.forEachIndexed { idx, v -> arr.set(idx.toString(), v) }
                PhpBool(true)
            }
            "range" -> {
                val start = args.getOrNull(0)?.toInt() ?: 0L
                val end = args.getOrNull(1)?.toInt() ?: 0L
                val step = (args.getOrNull(2)?.toInt() ?: 1L).coerceAtLeast(1L)
                val arr = PhpArray()
                var cur = start
                var guard = 0
                if (start <= end) {
                    while (cur <= end && guard++ < 10000) { arr.push(PhpInt(cur)); cur += step }
                } else {
                    while (cur >= end && guard++ < 10000) { arr.push(PhpInt(cur)); cur -= step }
                }
                arr
            }

            // JSON
            "json_encode" -> {
                val v = args.getOrNull(0) ?: PhpNull
                val flags = args.getOrNull(1)?.toInt()?.toInt() ?: 0
                val pretty = (flags and 128) != 0
                val jsonVal = toJsonAny(v)
                val text = when (jsonVal) {
                    is JSONObject -> if (pretty) jsonVal.toString(2) else jsonVal.toString()
                    is JSONArray -> if (pretty) jsonVal.toString(2) else jsonVal.toString()
                    is String -> JSONObject.quote(jsonVal)
                    null -> "null"
                    else -> jsonVal.toString()
                }
                PhpString(text)
            }
            "json_decode" -> {
                val raw = args.getOrNull(0)?.toPhpString()?.trim() ?: return PhpNull
                val assoc = args.getOrNull(1)?.toBool() ?: false
                runCatching { parseJsonToPhp(raw, assoc) }.getOrDefault(PhpNull)
            }

            // Math & Date/Time
            "abs" -> {
                val v = args.getOrNull(0) ?: PhpInt(0)
                if (v is PhpFloat) PhpFloat(abs(v.value)) else PhpInt(abs(v.toInt()))
            }
            "round" -> {
                val v = args.getOrNull(0)?.toFloat() ?: 0.0
                val prec = (args.getOrNull(1)?.toInt() ?: 0L).toInt()
                val factor = 10.0.pow(prec)
                val r = round(v * factor) / factor
                if (prec == 0) PhpFloat(r) else PhpFloat(r)
            }
            "ceil" -> PhpFloat(ceil(args.getOrNull(0)?.toFloat() ?: 0.0))
            "floor" -> PhpFloat(floor(args.getOrNull(0)?.toFloat() ?: 0.0))
            "sqrt" -> PhpFloat(sqrt(args.getOrNull(0)?.toFloat() ?: 0.0))
            "min" -> {
                val items = if (args.size == 1 && args[0] is PhpArray) (args[0] as PhpArray).entries.values.toList() else args
                items.minWithOrNull { a, b -> PhpOps.compare(a, b) } ?: PhpNull
            }
            "max" -> {
                val items = if (args.size == 1 && args[0] is PhpArray) (args[0] as PhpArray).entries.values.toList() else args
                items.maxWithOrNull { a, b -> PhpOps.compare(a, b) } ?: PhpNull
            }
            "rand", "mt_rand", "random_int" -> {
                val minV = args.getOrNull(0)?.toInt() ?: 0L
                val maxV = args.getOrNull(1)?.toInt() ?: Int.MAX_VALUE.toLong()
                if (minV >= maxV) PhpInt(minV) else PhpInt(Random.nextLong(minV, maxV + 1))
            }
            "time" -> PhpInt(System.currentTimeMillis() / 1000L)
            "microtime" -> {
                val asFloat = args.getOrNull(0)?.toBool() ?: false
                val ms = System.currentTimeMillis()
                if (asFloat) PhpFloat(ms / 1000.0) else PhpString("${(ms % 1000) / 1000.0} ${ms / 1000}")
            }
            "date" -> {
                val fmt = args.getOrNull(0)?.toPhpString() ?: "Y-m-d H:i:s"
                val ts = (args.getOrNull(1)?.toInt() ?: (System.currentTimeMillis() / 1000L)) * 1000L
                PhpString(formatPhpDate(fmt, Date(ts)))
            }

            // Filesystem (sandboxed to project root)
            "file_get_contents" -> {
                val path = args.getOrNull(0)?.toPhpString() ?: return PhpBool(false)
                if (path == "php://input") return PhpString(ctx.rawRequestBody)
                val target = resolveProjectFile(ctx.projectRoot, ctx.currentDir, path) ?: return PhpBool(false)
                if (!target.isFile) PhpBool(false) else PhpString(target.readText())
            }
            "file_put_contents" -> {
                val path = args.getOrNull(0)?.toPhpString() ?: return PhpBool(false)
                val data = args.getOrNull(1)?.toPhpString() ?: ""
                val flags = args.getOrNull(2)?.toInt()?.toInt() ?: 0
                val target = resolveProjectFile(ctx.projectRoot, ctx.currentDir, path) ?: return PhpBool(false)
                target.parentFile?.mkdirs()
                if ((flags and 8) != 0) target.appendText(data) else target.writeText(data)
                PhpInt(data.toByteArray().size.toLong())
            }
            "file_exists" -> {
                val target = resolveProjectFile(ctx.projectRoot, ctx.currentDir, args.getOrNull(0)?.toPhpString() ?: "")
                PhpBool(target?.exists() == true)
            }
            "is_file" -> {
                val target = resolveProjectFile(ctx.projectRoot, ctx.currentDir, args.getOrNull(0)?.toPhpString() ?: "")
                PhpBool(target?.isFile == true)
            }
            "is_dir" -> {
                val target = resolveProjectFile(ctx.projectRoot, ctx.currentDir, args.getOrNull(0)?.toPhpString() ?: "")
                PhpBool(target?.isDirectory == true)
            }
            "mkdir" -> {
                val target = resolveProjectFile(ctx.projectRoot, ctx.currentDir, args.getOrNull(0)?.toPhpString() ?: "")
                PhpBool(target?.mkdirs() == true)
            }
            "unlink" -> {
                val target = resolveProjectFile(ctx.projectRoot, ctx.currentDir, args.getOrNull(0)?.toPhpString() ?: "")
                PhpBool(target?.delete() == true)
            }
            "scandir" -> {
                val target = resolveProjectFile(ctx.projectRoot, ctx.currentDir, args.getOrNull(0)?.toPhpString() ?: "")
                if (target == null || !target.isDirectory) return PhpBool(false)
                val arr = PhpArray()
                arr.push(PhpString("."))
                arr.push(PhpString(".."))
                target.list()?.sorted()?.forEach { arr.push(PhpString(it)) }
                arr
            }
            "basename" -> PhpString(File(args.getOrNull(0)?.toPhpString() ?: "").name)
            "dirname" -> PhpString(File(args.getOrNull(0)?.toPhpString() ?: "").parent ?: ".")
            "realpath" -> {
                val target = resolveProjectFile(ctx.projectRoot, ctx.currentDir, args.getOrNull(0)?.toPhpString() ?: "")
                if (target != null && target.exists()) PhpString(target.canonicalPath) else PhpBool(false)
            }
            "pathinfo" -> {
                val f = File(args.getOrNull(0)?.toPhpString() ?: "")
                PhpArray(
                    mapOf(
                        "dirname" to PhpString(f.parent ?: "."),
                        "basename" to PhpString(f.name),
                        "extension" to PhpString(f.extension),
                        "filename" to PhpString(f.nameWithoutExtension),
                    ),
                )
            }
            else -> null
        }
    }

    private val supportedBuiltins = setOf(
        "phpversion", "print", "var_dump", "print_r", "error_log", "define", "defined",
        "function_exists", "class_exists", "gettype", "is_null", "is_bool", "is_int",
        "is_float", "is_string", "is_array", "is_object", "is_numeric", "intval", "floatval",
        "strval", "boolval", "header", "http_response_code", "setcookie", "session_start",
        "session_destroy", "session_id", "ob_start", "ob_get_clean", "ob_get_contents",
        "ob_end_clean", "strlen", "mb_strlen", "strtolower", "strtoupper", "ucfirst", "ucwords",
        "trim", "ltrim", "rtrim", "substr", "strpos", "stripos", "str_contains", "str_starts_with",
        "str_ends_with", "str_replace", "str_ireplace", "str_repeat", "str_pad", "explode",
        "implode", "join", "htmlspecialchars", "htmlentities", "nl2br", "urlencode", "urldecode",
        "sprintf", "printf", "number_format", "md5", "sha1", "hash", "base64_encode",
        "base64_decode", "password_hash", "password_verify", "preg_match", "preg_replace",
        "preg_split", "count", "sizeof", "array_push", "array_pop", "array_shift", "array_keys",
        "array_values", "array_key_exists", "in_array", "array_search", "array_merge",
        "array_map", "array_filter", "array_reduce", "array_slice", "array_unique",
        "array_reverse", "sort", "rsort", "usort", "range", "json_encode", "json_decode",
        "abs", "round", "ceil", "floor", "sqrt", "min", "max", "rand", "mt_rand", "random_int",
        "time", "microtime", "date", "file_get_contents", "file_put_contents", "file_exists",
        "is_file", "is_dir", "mkdir", "unlink", "scandir", "basename", "dirname", "realpath", "pathinfo",
    )

    fun resolveProjectFile(projectRoot: File, currentDir: File, rawPath: String): File? {
        if (rawPath.isBlank()) return null
        val rootCanonical = projectRoot.canonicalFile
        val candidate = File(rawPath)
        val resolved = if (candidate.isAbsolute) candidate.canonicalFile else File(currentDir, rawPath).canonicalFile
        return if (resolved.path == rootCanonical.path || resolved.path.startsWith(rootCanonical.path + File.separator)) {
            resolved
        } else {
            null
        }
    }

    private fun strReplace(args: List<PhpValue>, ignoreCase: Boolean): PhpValue {
        val search = args.getOrNull(0) ?: PhpString("")
        val replace = args.getOrNull(1) ?: PhpString("")
        var subject = args.getOrNull(2)?.toPhpString() ?: ""
        if (search is PhpArray) {
            val reps = if (replace is PhpArray) replace.entries.values.toList() else emptyList()
            search.entries.values.forEachIndexed { i, sVal ->
                val repStr = if (replace is PhpArray) reps.getOrNull(i)?.toPhpString() ?: "" else replace.toPhpString()
                subject = subject.replace(sVal.toPhpString(), repStr, ignoreCase)
            }
        } else {
            subject = subject.replace(search.toPhpString(), replace.toPhpString(), ignoreCase)
        }
        return PhpString(subject)
    }

    private fun parsePhpRegex(pattern: String): Regex? {
        if (pattern.length < 2) return null
        val delim = pattern.first()
        val lastIdx = pattern.lastIndexOf(delim)
        if (lastIdx <= 0) return null
        val body = pattern.substring(1, lastIdx)
        val mods = pattern.substring(lastIdx + 1)
        val opts = mutableSetOf<RegexOption>()
        if ('i' in mods) opts += RegexOption.IGNORE_CASE
        if ('m' in mods) opts += RegexOption.MULTILINE
        if ('s' in mods) opts += RegexOption.DOT_MATCHES_ALL
        return runCatching { Regex(body, opts) }.getOrNull()
    }

    private fun formatSprintf(fmt: String, args: List<PhpValue>): String {
        val out = StringBuilder()
        var argIdx = 0
        var i = 0
        while (i < fmt.length) {
            if (fmt[i] == '%' && i + 1 < fmt.length) {
                if (fmt[i + 1] == '%') {
                    out.append('%'); i += 2; continue
                }
                val valArg = args.getOrNull(argIdx++) ?: PhpNull
                when (fmt[i + 1]) {
                    's' -> { out.append(valArg.toPhpString()); i += 2 }
                    'd', 'i' -> { out.append(valArg.toInt()); i += 2 }
                    'f' -> { out.append(valArg.toFloat()); i += 2 }
                    else -> { out.append(fmt[i]); i++ }
                }
            } else {
                out.append(fmt[i]); i++
            }
        }
        return out.toString()
    }

    private fun hashBytes(algo: String, input: String): String {
        val digest = MessageDigest.getInstance(algo).digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun formatPhpDate(phpFmt: String, date: Date): String {
        val sb = StringBuilder()
        val javaPatternMap = mapOf(
            'Y' to "yyyy",
            'y' to "yy",
            'm' to "MM",
            'n' to "M",
            'd' to "dd",
            'j' to "d",
            'H' to "HH",
            'h' to "hh",
            'G' to "H",
            'i' to "mm",
            's' to "ss",
            'A' to "a",
            'a' to "a",
            'D' to "EEE",
            'l' to "EEEE",
            'M' to "MMM",
            'F' to "MMMM",
        )
        for (ch in phpFmt) {
            val mapped = javaPatternMap[ch]
            if (mapped != null) {
                sb.append(SimpleDateFormat(mapped, Locale.US).format(date))
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun toJsonAny(value: PhpValue): Any? {
        return when (value) {
            is PhpNull -> JSONObject.NULL
            is PhpBool -> value.value
            is PhpInt -> value.value
            is PhpFloat -> value.value
            is PhpString -> value.value
            is PhpArray -> {
                if (value.isListLike()) {
                    JSONArray().apply {
                        value.entries.values.forEach { put(toJsonAny(it)) }
                    }
                } else {
                    JSONObject().apply {
                        value.entries.forEach { (k, v) -> put(k, toJsonAny(v)) }
                    }
                }
            }
            is PhpObject -> JSONObject().apply {
                value.properties.forEach { (k, v) -> put(k, toJsonAny(v)) }
            }
            is PhpClosure -> JSONObject()
        }
    }

    private fun parseJsonToPhp(raw: String, assoc: Boolean): PhpValue {
        return when {
            raw.startsWith("{") -> jsonObjToPhp(JSONObject(raw), assoc)
            raw.startsWith("[") -> jsonArrToPhp(JSONArray(raw), assoc)
            raw == "true" -> PhpBool(true)
            raw == "false" -> PhpBool(false)
            raw == "null" -> PhpNull
            raw.startsWith("\"") -> PhpString(JSONArray("[$raw]").getString(0))
            raw.toLongOrNull() != null -> PhpInt(raw.toLong())
            raw.toDoubleOrNull() != null -> PhpFloat(raw.toDouble())
            else -> PhpNull
        }
    }

    private fun jsonObjToPhp(obj: JSONObject, assoc: Boolean): PhpValue {
        return if (assoc) {
            val arr = PhpArray()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                arr.set(k, jsonAnyToPhp(obj.get(k), true))
            }
            arr
        } else {
            val props = LinkedHashMap<String, PhpValue>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                props[k] = jsonAnyToPhp(obj.get(k), false)
            }
            PhpObject("stdClass", props)
        }
    }

    private fun jsonArrToPhp(arr: JSONArray, assoc: Boolean): PhpArray {
        val out = PhpArray()
        for (i in 0 until arr.length()) {
            out.push(jsonAnyToPhp(arr.get(i), assoc))
        }
        return out
    }

    private fun jsonAnyToPhp(v: Any?, assoc: Boolean): PhpValue {
        return when (v) {
            null, JSONObject.NULL -> PhpNull
            is Boolean -> PhpBool(v)
            is Int -> PhpInt(v.toLong())
            is Long -> PhpInt(v)
            is Double -> PhpFloat(v)
            is Float -> PhpFloat(v.toDouble())
            is String -> PhpString(v)
            is JSONObject -> jsonObjToPhp(v, assoc)
            is JSONArray -> jsonArrToPhp(v, assoc)
            else -> PhpString(v.toString())
        }
    }

    private fun dumpValue(v: PhpValue, sb: StringBuilder, indent: Int) {
        val pad = "  ".repeat(indent)
        when (v) {
            is PhpNull -> sb.append("${pad}NULL\n")
            is PhpBool -> sb.append("${pad}bool(${v.value})\n")
            is PhpInt -> sb.append("${pad}int(${v.value})\n")
            is PhpFloat -> sb.append("${pad}float(${v.value})\n")
            is PhpString -> sb.append("${pad}string(${v.value.length}) \"${v.value}\"\n")
            is PhpArray -> {
                sb.append("${pad}array(${v.size()}) {\n")
                for ((k, item) in v.entries) {
                    sb.append("$pad  [\"$k\"]=>\n")
                    dumpValue(item, sb, indent + 1)
                }
                sb.append("$pad}\n")
            }
            is PhpObject -> {
                sb.append("${pad}object(${v.className}) {\n")
                for ((k, item) in v.properties) {
                    sb.append("$pad  [\"$k\"]=>\n")
                    dumpValue(item, sb, indent + 1)
                }
                sb.append("$pad}\n")
            }
            is PhpClosure -> sb.append("${pad}object(Closure)\n")
        }
    }

    private fun printRValue(v: PhpValue, sb: StringBuilder, indent: Int) {
        val pad = "    ".repeat(indent)
        when (v) {
            is PhpArray -> {
                sb.append("Array\n$pad(\n")
                for ((k, item) in v.entries) {
                    sb.append("$pad    [$k] => ")
                    printRValue(item, sb, indent + 1)
                    sb.append("\n")
                }
                sb.append("$pad)\n")
            }
            is PhpObject -> {
                sb.append("${v.className} Object\n$pad(\n")
                for ((k, item) in v.properties) {
                    sb.append("$pad    [$k] => ")
                    printRValue(item, sb, indent + 1)
                    sb.append("\n")
                }
                sb.append("$pad)\n")
            }
            else -> sb.append(v.toPhpString())
        }
    }
}
