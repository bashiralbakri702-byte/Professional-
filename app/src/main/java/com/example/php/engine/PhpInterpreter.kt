package com.example.php.engine

import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class PhpHttpRequest(
    val method: String,
    val requestUri: String,
    val scriptPath: String,
    val queryParams: Map<String, String>,
    val postParams: Map<String, String>,
    val cookies: Map<String, String>,
    val headers: Map<String, String>,
    val rawBody: String,
    val serverPort: Int,
)

data class PhpExecutionResult(
    val statusCode: Int,
    val headers: Map<String, String>,
    val setCookies: List<String>,
    val body: String,
    val errors: List<PhpLogItem>,
    val consoleLogs: List<PhpLogItem>,
    val sqlLogs: List<String>,
)

data class PhpLogItem(
    val isError: Boolean,
    val message: String,
    val fileRelativePath: String?,
    val line: Int?,
)

class PhpExecutionContext(
    val projectRoot: File,
    val rawRequestBody: String,
    val sessionStore: ConcurrentHashMap<String, MutableMap<String, PhpValue>>,
    incomingSessionId: String?,
    val displayErrors: Boolean,
) {
    val constants = linkedMapOf<String, PhpValue>().apply {
        putAll(PhpStdLib.globalConstants)
    }
    val functions = linkedMapOf<String, Stmt.FunctionDecl>()
    val classes = linkedMapOf<String, ClassDef>()
    val staticProps = linkedMapOf<String, MutableMap<String, PhpValue>>()
    val includedFiles = mutableSetOf<String>()

    val globalVars = linkedMapOf<String, PhpValue>()
    val outputBuffers = ArrayDeque<StringBuilder>().apply { addLast(StringBuilder()) }
    val responseHeaders = linkedMapOf<String, String>("Content-Type" to "text/html; charset=UTF-8")
    val setCookies = mutableListOf<String>()
    var statusCode: Int = 200

    var sessionId: String = incomingSessionId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
    var sessionStarted: Boolean = false

    var currentFile: File = projectRoot
    val currentDir: File get() = currentFile.parentFile ?: projectRoot
    var currentFunctionName: String = ""
    var currentClassName: String = ""

    val errors = mutableListOf<PhpLogItem>()
    val consoleLogs = mutableListOf<PhpLogItem>()
    val sqlLogs = mutableListOf<String>()

    val startTimeMs = System.currentTimeMillis()
    var stepCounter = 0

    fun writeOutput(text: String) {
        outputBuffers.last().append(text)
    }

    fun pushOutputBuffer() {
        outputBuffers.addLast(StringBuilder())
    }

    fun popOutputBuffer(): String {
        return if (outputBuffers.size > 1) outputBuffers.removeLast().toString() else ""
    }

    fun peekOutputBuffer(): String = outputBuffers.last().toString()

    fun startSession() {
        if (sessionStarted) return
        sessionStarted = true
        val map = sessionStore.getOrPut(sessionId) { ConcurrentHashMap() }
        val sessionArr = PhpArray()
        map.forEach { (k, v) -> sessionArr.set(k, v) }
        globalVars["_SESSION"] = sessionArr
        setCookies += "PHPSESSID=$sessionId; Path=/"
    }

    fun destroySession() {
        sessionStore.remove(sessionId)
        globalVars["_SESSION"] = PhpArray()
    }

    fun persistSession() {
        if (!sessionStarted) return
        val sessionArr = globalVars["_SESSION"] as? PhpArray ?: return
        val target = sessionStore.getOrPut(sessionId) { ConcurrentHashMap() }
        target.clear()
        sessionArr.entries.forEach { (k, v) -> target[k] = v }
    }

    fun logConsole(msg: String, file: String, line: Int) {
        consoleLogs += PhpLogItem(false, msg, relativePathOf(file), line)
    }

    fun logSql(sql: String) {
        sqlLogs += sql
    }

    fun relativePathOf(absPath: String): String {
        val rootPath = projectRoot.canonicalPath
        return if (absPath.startsWith(rootPath)) {
            absPath.removePrefix(rootPath).trimStart(File.separatorChar, '/')
        } else {
            absPath
        }
    }

    fun tickGuard(file: String, line: Int) {
        stepCounter++
        if ((stepCounter and 1023) == 0) {
            if (System.currentTimeMillis() - startTimeMs > 8000L) {
                throw PhpRuntimeException("تجاوز السكربت الحد الأقصى لوقت التنفيذ (8 ثوانٍ)", file, line)
            }
        }
    }
}

private class Scope(
    val locals: LinkedHashMap<String, PhpValue> = linkedMapOf(),
    val globalBindings: MutableSet<String> = mutableSetOf(),
    val thisObject: PhpObject? = null,
    val activeClassName: String? = null,
)

class PhpInterpreter(
    private val sessionStore: ConcurrentHashMap<String, MutableMap<String, PhpValue>>,
) {
    private val functionStaticVars = mutableMapOf<String, LinkedHashMap<String, PhpValue>>()

    fun executeScript(
        projectRoot: File,
        entryScript: File,
        request: PhpHttpRequest,
        displayErrors: Boolean,
    ): PhpExecutionResult {
        val ctx = PhpExecutionContext(
            projectRoot = projectRoot,
            rawRequestBody = request.rawBody,
            sessionStore = sessionStore,
            incomingSessionId = request.cookies["PHPSESSID"],
            displayErrors = displayErrors,
        )
        initSuperglobals(ctx, entryScript, request)
        val rootScope = Scope(locals = ctx.globalVars)

        try {
            runFile(entryScript, ctx, rootScope, line = 1)
        } catch (_: ExitSignal) {
            // Normal exit/die termination
        } catch (e: PhpParseException) {
            handleFatalError(ctx, "Parse error: ${e.message}", e.file, e.line)
        } catch (e: PhpRuntimeException) {
            handleFatalError(ctx, "Fatal error: ${e.message}", e.file, e.line)
        } catch (t: ThrowSignal) {
            val msg = (t.exceptionObj as? PhpObject)?.properties?.get("message")?.toPhpString() ?: t.exceptionObj.toPhpString()
            val cls = (t.exceptionObj as? PhpObject)?.className ?: "Throwable"
            handleFatalError(ctx, "Uncaught $cls: $msg", t.file, t.line)
        } catch (e: Exception) {
            handleFatalError(ctx, "Internal engine error: ${e.message}", ctx.currentFile.absolutePath, 1)
        } finally {
            ctx.persistSession()
        }

        return PhpExecutionResult(
            statusCode = ctx.statusCode,
            headers = ctx.responseHeaders,
            setCookies = ctx.setCookies,
            body = ctx.outputBuffers.first().toString(),
            errors = ctx.errors,
            consoleLogs = ctx.consoleLogs,
            sqlLogs = ctx.sqlLogs,
        )
    }

    private fun handleFatalError(ctx: PhpExecutionContext, msg: String, file: String, line: Int) {
        val rel = ctx.relativePathOf(file)
        ctx.errors += PhpLogItem(isError = true, message = msg, fileRelativePath = rel, line = line)
        if (ctx.statusCode == 200) ctx.statusCode = 500
        if (ctx.displayErrors) {
            ctx.writeOutput(
                """
                <div style="background:#2b1116;color:#fecaca;border:1px solid #ef4444;border-radius:10px;padding:14px;margin:12px;font-family:monospace;direction:ltr;text-align:left;">
                    <strong style="color:#f87171;">PHP Error:</strong> $msg<br>
                    <small style="color:#fca5a5;">in <b>$rel</b> on line <b>$line</b></small>
                </div>
                """.trimIndent(),
            )
        }
    }

    private fun initSuperglobals(ctx: PhpExecutionContext, entryScript: File, req: PhpHttpRequest) {
        val getArr = PhpArray().apply { req.queryParams.forEach { (k, v) -> set(k, PhpString(v)) } }
        val postArr = PhpArray().apply { req.postParams.forEach { (k, v) -> set(k, PhpString(v)) } }
        val cookieArr = PhpArray().apply { req.cookies.forEach { (k, v) -> set(k, PhpString(v)) } }
        val reqArr = PhpArray().apply {
            req.queryParams.forEach { (k, v) -> set(k, PhpString(v)) }
            req.postParams.forEach { (k, v) -> set(k, PhpString(v)) }
        }
        val serverArr = PhpArray().apply {
            set("REQUEST_METHOD", PhpString(req.method))
            set("REQUEST_URI", PhpString(req.requestUri))
            set("SCRIPT_FILENAME", PhpString(entryScript.absolutePath))
            set("SCRIPT_NAME", PhpString("/" + ctx.relativePathOf(entryScript.absolutePath)))
            set("PHP_SELF", PhpString("/" + ctx.relativePathOf(entryScript.absolutePath)))
            set("DOCUMENT_ROOT", PhpString(ctx.projectRoot.absolutePath))
            set("SERVER_NAME", PhpString("127.0.0.1"))
            set("SERVER_PORT", PhpInt(req.serverPort.toLong()))
            set("HTTP_HOST", PhpString(req.headers["host"] ?: "127.0.0.1:${req.serverPort}"))
            req.headers.forEach { (k, v) ->
                val norm = "HTTP_" + k.uppercase().replace('-', '_')
                set(norm, PhpString(v))
            }
        }
        ctx.globalVars["_GET"] = getArr
        ctx.globalVars["_POST"] = postArr
        ctx.globalVars["_COOKIE"] = cookieArr
        ctx.globalVars["_REQUEST"] = reqArr
        ctx.globalVars["_SERVER"] = serverArr
        ctx.globalVars["_SESSION"] = PhpArray()
        ctx.globalVars["_FILES"] = PhpArray()
    }

    private fun runFile(file: File, ctx: PhpExecutionContext, scope: Scope, line: Int): PhpValue {
        val canonical = file.canonicalFile
        ctx.includedFiles += canonical.absolutePath
        val prevFile = ctx.currentFile
        ctx.currentFile = canonical
        return try {
            val code = canonical.readText()
            val tokens = PhpLexer(code, canonical.absolutePath).tokenize(startInPhp = false)
            val stmts = PhpParser(tokens, canonical.absolutePath).parseProgram()
            execStatements(stmts, ctx, scope)
            PhpInt(1)
        } catch (r: ReturnSignal) {
            r.value
        } finally {
            ctx.currentFile = prevFile
        }
    }

    private fun execStatements(stmts: List<Stmt>, ctx: PhpExecutionContext, scope: Scope) {
        for (stmt in stmts) {
            execStatement(stmt, ctx, scope)
        }
    }

    private fun execStatement(stmt: Stmt, ctx: PhpExecutionContext, scope: Scope) {
        val file = ctx.currentFile.absolutePath
        ctx.tickGuard(file, stmt.line)
        when (stmt) {
            is Stmt.InlineHtml -> ctx.writeOutput(stmt.html)
            is Stmt.Echo -> stmt.exprs.forEach { ctx.writeOutput(evalExpr(it, ctx, scope).toPhpString()) }
            is Stmt.ExprStmt -> evalExpr(stmt.expr, ctx, scope)
            is Stmt.Block -> execStatements(stmt.stmts, ctx, scope)
            is Stmt.If -> {
                if (evalExpr(stmt.condition, ctx, scope).toBool()) {
                    execStatements(stmt.thenBranch, ctx, scope)
                } else {
                    var matched = false
                    for ((eCond, eBody) in stmt.elseIfs) {
                        if (evalExpr(eCond, ctx, scope).toBool()) {
                            execStatements(eBody, ctx, scope)
                            matched = true
                            break
                        }
                    }
                    if (!matched && stmt.elseBranch != null) {
                        execStatements(stmt.elseBranch, ctx, scope)
                    }
                }
            }
            is Stmt.While -> {
                while (evalExpr(stmt.condition, ctx, scope).toBool()) {
                    ctx.tickGuard(file, stmt.line)
                    try {
                        execStatements(stmt.body, ctx, scope)
                    } catch (c: ContinueSignal) {
                        if (c.levels > 1) throw ContinueSignal(c.levels - 1)
                    } catch (b: BreakSignal) {
                        if (b.levels > 1) throw BreakSignal(b.levels - 1)
                        break
                    }
                }
            }
            is Stmt.DoWhile -> {
                do {
                    ctx.tickGuard(file, stmt.line)
                    try {
                        execStatements(stmt.body, ctx, scope)
                    } catch (c: ContinueSignal) {
                        if (c.levels > 1) throw ContinueSignal(c.levels - 1)
                    } catch (b: BreakSignal) {
                        if (b.levels > 1) throw BreakSignal(b.levels - 1)
                        break
                    }
                } while (evalExpr(stmt.condition, ctx, scope).toBool())
            }
            is Stmt.For -> {
                stmt.init.forEach { evalExpr(it, ctx, scope) }
                while (stmt.cond.isEmpty() || stmt.cond.all { evalExpr(it, ctx, scope).toBool() }) {
                    ctx.tickGuard(file, stmt.line)
                    try {
                        execStatements(stmt.body, ctx, scope)
                    } catch (c: ContinueSignal) {
                        if (c.levels > 1) throw ContinueSignal(c.levels - 1)
                    } catch (b: BreakSignal) {
                        if (b.levels > 1) throw BreakSignal(b.levels - 1)
                        break
                    }
                    stmt.step.forEach { evalExpr(it, ctx, scope) }
                }
            }
            is Stmt.Foreach -> {
                val target = evalExpr(stmt.iterable, ctx, scope)
                val entries = when (target) {
                    is PhpArray -> target.entries.entries.toList()
                    is PhpObject -> target.properties.entries.toList()
                    else -> emptyList()
                }
                for ((k, v) in entries) {
                    ctx.tickGuard(file, stmt.line)
                    if (stmt.keyVar != null) {
                        val keyVal = k.toLongOrNull()?.let { PhpInt(it) } ?: PhpString(k)
                        setVar(stmt.keyVar, keyVal, ctx, scope)
                    }
                    setVar(stmt.valueVar, v, ctx, scope)
                    try {
                        execStatements(stmt.body, ctx, scope)
                    } catch (c: ContinueSignal) {
                        if (c.levels > 1) throw ContinueSignal(c.levels - 1)
                    } catch (b: BreakSignal) {
                        if (b.levels > 1) throw BreakSignal(b.levels - 1)
                        break
                    }
                }
            }
            is Stmt.Switch -> {
                val subj = evalExpr(stmt.subject, ctx, scope)
                var fallthrough = false
                var matched = false
                try {
                    for (caseItem in stmt.cases) {
                        if (!fallthrough && caseItem.matchExpr != null) {
                            val candidate = evalExpr(caseItem.matchExpr, ctx, scope)
                            if (PhpOps.looseEquals(subj, candidate)) {
                                fallthrough = true
                                matched = true
                            }
                        } else if (!fallthrough && caseItem.matchExpr == null && !matched) {
                            fallthrough = true
                        }
                        if (fallthrough) {
                            execStatements(caseItem.body, ctx, scope)
                        }
                    }
                } catch (b: BreakSignal) {
                    if (b.levels > 1) throw BreakSignal(b.levels - 1)
                }
            }
            is Stmt.Break -> throw BreakSignal(stmt.levels)
            is Stmt.Continue -> throw ContinueSignal(stmt.levels)
            is Stmt.Return -> throw ReturnSignal(stmt.expr?.let { evalExpr(it, ctx, scope) } ?: PhpNull)
            is Stmt.FunctionDecl -> ctx.functions[stmt.name.lowercase()] = stmt
            is Stmt.ClassDecl -> ctx.classes[stmt.classDef.name.lowercase()] = stmt.classDef
            is Stmt.ConstDecl -> ctx.constants[stmt.name] = evalExpr(stmt.valueExpr, ctx, scope)
            is Stmt.GlobalDecl -> {
                stmt.varNames.forEach { name ->
                    scope.globalBindings += name
                    if (!ctx.globalVars.containsKey(name)) ctx.globalVars[name] = PhpNull
                }
            }
            is Stmt.StaticVarDecl -> {
                val fnKey = "${ctx.currentFile.absolutePath}:${ctx.currentFunctionName}"
                val statics = functionStaticVars.getOrPut(fnKey) { linkedMapOf() }
                for ((name, initExpr) in stmt.declarations) {
                    if (!statics.containsKey(name)) {
                        statics[name] = initExpr?.let { evalExpr(it, ctx, scope) } ?: PhpNull
                    }
                    scope.locals[name] = statics[name] ?: PhpNull
                }
            }
            is Stmt.TryCatch -> {
                try {
                    execStatements(stmt.tryBody, ctx, scope)
                } catch (t: ThrowSignal) {
                    val thrownCls = (t.exceptionObj as? PhpObject)?.className?.lowercase() ?: "exception"
                    val matchingCatch = stmt.catches.firstOrNull { clause ->
                        clause.exceptionTypes.any {
                            val tLower = it.lowercase()
                            tLower == thrownCls || tLower == "throwable" || tLower == "exception"
                        }
                    }
                    if (matchingCatch != null) {
                        if (matchingCatch.varName != null) {
                            setVar(matchingCatch.varName, t.exceptionObj, ctx, scope)
                        }
                        execStatements(matchingCatch.body, ctx, scope)
                    } else {
                        throw t
                    }
                } finally {
                    stmt.finallyBody?.let { execStatements(it, ctx, scope) }
                }
            }
            is Stmt.ThrowStmt -> throw ThrowSignal(evalExpr(stmt.expr, ctx, scope), file, stmt.line)
            is Stmt.UnsetStmt -> stmt.targets.forEach { unsetTarget(it, ctx, scope) }
            is Stmt.IncludeStmt -> handleInclude(stmt.pathExpr, stmt.isRequire, stmt.isOnce, ctx, scope, stmt.line)
        }
    }

    private fun evalExpr(expr: Expr, ctx: PhpExecutionContext, scope: Scope): PhpValue {
        val file = ctx.currentFile.absolutePath
        ctx.tickGuard(file, expr.line)
        return when (expr) {
            is Expr.Literal -> expr.value
            is Expr.TemplateString -> {
                val sb = StringBuilder()
                expr.parts.forEach { sb.append(evalExpr(it, ctx, scope).toPhpString()) }
                PhpString(sb.toString())
            }
            is Expr.Var -> getVar(expr.name, ctx, scope)
            is Expr.DynamicVar -> {
                val varName = evalExpr(expr.nameExpr, ctx, scope).toPhpString()
                getVar(varName, ctx, scope)
            }
            is Expr.MagicConst -> when (expr.kind) {
                "__DIR__" -> PhpString(ctx.currentDir.absolutePath)
                "__FILE__" -> PhpString(ctx.currentFile.absolutePath)
                "__LINE__" -> PhpInt(expr.line.toLong())
                "__FUNCTION__" -> PhpString(ctx.currentFunctionName)
                "__CLASS__" -> PhpString(ctx.currentClassName)
                else -> PhpString("")
            }
            is Expr.ConstantRef -> {
                ctx.constants[expr.name]
                    ?: ctx.constants[expr.name.uppercase()]
                    ?: PhpString(expr.name)
            }
            is Expr.ArrayLiteral -> {
                val arr = PhpArray()
                for (elem in expr.elements) {
                    val valItem = evalExpr(elem.value, ctx, scope)
                    if (elem.isSpread && valItem is PhpArray) {
                        valItem.entries.forEach { (k, v) -> if (k.toLongOrNull() != null) arr.push(v) else arr.set(k, v) }
                    } else if (elem.key != null) {
                        val keyStr = evalExpr(elem.key, ctx, scope).toPhpString()
                        arr.set(keyStr, valItem)
                    } else {
                        arr.push(valItem)
                    }
                }
                arr
            }
            is Expr.ArrayAccess -> {
                val target = evalExpr(expr.target, ctx, scope)
                val key = expr.index?.let { evalExpr(it, ctx, scope).toPhpString() } ?: return PhpNull
                when (target) {
                    is PhpArray -> target.get(key)
                    is PhpString -> {
                        val i = key.toIntOrNull() ?: return PhpString("")
                        if (i in target.value.indices) PhpString(target.value[i].toString()) else PhpString("")
                    }
                    else -> PhpNull
                }
            }
            is Expr.PropertyAccess -> {
                val obj = evalExpr(expr.target, ctx, scope)
                if (obj is PhpNull && expr.nullSafe) return PhpNull
                if (obj !is PhpObject) return PhpNull
                obj.properties[expr.propertyName] ?: PhpNull
            }
            is Expr.StaticAccess -> {
                val clsName = resolveClassName(expr.className, scope)
                if (clsName.equals("pdo", true)) {
                    return PdoConstants.constants[expr.memberName] ?: PhpNull
                }
                val cls = ctx.classes[clsName.lowercase()]
                val constExpr = cls?.constants?.get(expr.memberName)
                if (constExpr != null) return evalExpr(constExpr, ctx, scope)
                val cleanProp = expr.memberName.removePrefix("$")
                ctx.staticProps[clsName.lowercase()]?.get(cleanProp) ?: PhpNull
            }
            is Expr.Assign -> evalAssign(expr, ctx, scope)
            is Expr.Binary -> evalBinary(expr, ctx, scope)
            is Expr.Unary -> evalUnary(expr, ctx, scope)
            is Expr.Cast -> castValue(expr.targetType, evalExpr(expr.operand, ctx, scope))
            is Expr.Ternary -> {
                val condVal = evalExpr(expr.cond, ctx, scope)
                if (condVal.toBool()) {
                    expr.thenExpr?.let { evalExpr(it, ctx, scope) } ?: condVal
                } else {
                    evalExpr(expr.elseExpr, ctx, scope)
                }
            }
            is Expr.Call -> {
                val args = expr.args.map { evalExpr(it, ctx, scope) }
                if (expr.callee is Expr.ConstantRef) {
                    val fnName = expr.callee.name
                    val builtin = PhpStdLib.callBuiltin(
                        fnName,
                        args,
                        ctx,
                        invoker = { cb, cbArgs -> invokeCallable(cb, cbArgs, ctx, expr.line) },
                        file = file,
                        line = expr.line,
                    )
                    if (builtin != null) return builtin
                    val userFn = ctx.functions[fnName.lowercase()]
                    if (userFn != null) {
                        return invokeUserFunction(userFn.name, userFn.params, userFn.body, args, ctx, null, null, null)
                    }
                    throw PhpRuntimeException("Call to undefined function $fnName()", file, expr.line)
                }
                val callable = evalExpr(expr.callee, ctx, scope)
                invokeCallable(callable, args, ctx, expr.line)
            }
            is Expr.MethodCall -> {
                val obj = evalExpr(expr.target, ctx, scope)
                if (obj is PhpNull && expr.nullSafe) return PhpNull
                if (obj !is PhpObject) {
                    throw PhpRuntimeException("Call to a member function ${expr.methodName}() on ${obj.typeName()}", file, expr.line)
                }
                val args = expr.args.map { evalExpr(it, ctx, scope) }
                invokeMethod(obj, expr.methodName, args, ctx, expr.line)
            }
            is Expr.StaticCall -> {
                val clsName = resolveClassName(expr.className, scope)
                val args = expr.args.map { evalExpr(it, ctx, scope) }
                val method = findClassMethod(ctx, clsName, expr.methodName)
                    ?: throw PhpRuntimeException("Call to undefined method $clsName::${expr.methodName}()", file, expr.line)
                invokeUserFunction(
                    "${clsName}::${method.name}",
                    method.params,
                    method.body,
                    args,
                    ctx,
                    thisObj = scope.thisObject,
                    className = clsName,
                    captured = null,
                )
            }
            is Expr.NewInstance -> instantiateClass(expr.className, expr.args.map { evalExpr(it, ctx, scope) }, ctx, expr.line)
            is Expr.ClosureExpr -> {
                val captured = mutableMapOf<String, PhpValue>()
                expr.useVars.forEach { v -> captured[v] = getVar(v, ctx, scope) }
                PhpClosure(expr.params, expr.body, captured, scope.thisObject, scope.activeClassName)
            }
            is Expr.IssetExpr -> PhpBool(expr.targets.all { isTargetSet(it, ctx, scope) })
            is Expr.EmptyExpr -> {
                val v = runCatching { evalExpr(expr.target, ctx, scope) }.getOrDefault(PhpNull)
                PhpBool(v.isEmpty())
            }
            is Expr.ExitExpr -> {
                val argVal = expr.arg?.let { evalExpr(it, ctx, scope) }
                if (argVal != null && argVal !is PhpInt) {
                    ctx.writeOutput(argVal.toPhpString())
                }
                throw ExitSignal(argVal?.toInt()?.toInt() ?: 0)
            }
            is Expr.IncludeExpr -> handleInclude(expr.pathExpr, expr.isRequire, expr.isOnce, ctx, scope, expr.line)
            is Expr.MatchExpr -> {
                val subj = evalExpr(expr.subject, ctx, scope)
                for (arm in expr.arms) {
                    if (arm.conditions == null || arm.conditions.any { PhpOps.strictEquals(subj, evalExpr(it, ctx, scope)) }) {
                        return evalExpr(arm.resultExpr, ctx, scope)
                    }
                }
                throw PhpRuntimeException("Unhandled match case", file, expr.line)
            }
            is Expr.InstanceOfExpr -> {
                val v = evalExpr(expr.expr, ctx, scope)
                PhpBool(v is PhpObject && v.className.equals(expr.className, ignoreCase = true))
            }
            is Expr.SuppressError -> {
                try {
                    evalExpr(expr.expr, ctx, scope)
                } catch (_: PhpRuntimeException) {
                    PhpNull
                }
            }
        }
    }

    private fun evalAssign(expr: Expr.Assign, ctx: PhpExecutionContext, scope: Scope): PhpValue {
        if (expr.op == "??=") {
            if (isTargetSet(expr.target, ctx, scope)) {
                return evalExpr(expr.target, ctx, scope)
            }
        }
        val rhs = evalExpr(expr.value, ctx, scope)
        val newVal = if (expr.op == "=" || expr.op == "??=") {
            rhs
        } else {
            val lhs = evalExpr(expr.target, ctx, scope)
            when (expr.op) {
                "+=" -> PhpOps.add(lhs, rhs)
                "-=" -> PhpOps.sub(lhs, rhs)
                "*=" -> PhpOps.mul(lhs, rhs)
                "/=" -> PhpOps.div(lhs, rhs, ctx.currentFile.absolutePath, expr.line)
                "%=" -> PhpOps.mod(lhs, rhs, ctx.currentFile.absolutePath, expr.line)
                ".=" -> PhpString(lhs.toPhpString() + rhs.toPhpString())
                else -> rhs
            }
        }
        assignToTarget(expr.target, newVal, ctx, scope)
        return newVal
    }

    private fun assignToTarget(target: Expr, value: PhpValue, ctx: PhpExecutionContext, scope: Scope) {
        when (target) {
            is Expr.Var -> setVar(target.name, value, ctx, scope)
            is Expr.DynamicVar -> {
                val name = evalExpr(target.nameExpr, ctx, scope).toPhpString()
                setVar(name, value, ctx, scope)
            }
            is Expr.PropertyAccess -> {
                val obj = evalExpr(target.target, ctx, scope)
                if (obj is PhpObject) obj.properties[target.propertyName] = value
            }
            is Expr.ArrayAccess -> {
                var container = ensureArrayTarget(target.target, ctx, scope)
                if (container !is PhpArray) {
                    container = PhpArray()
                    assignToTarget(target.target, container, ctx, scope)
                }
                val key = target.index?.let { evalExpr(it, ctx, scope).toPhpString() }
                container.set(key, value)
            }
            else -> throw PhpRuntimeException("Invalid assignment target", ctx.currentFile.absolutePath, target.line)
        }
    }

    private fun ensureArrayTarget(target: Expr, ctx: PhpExecutionContext, scope: Scope): PhpValue {
        val current = evalExpr(target, ctx, scope)
        if (current is PhpArray) return current
        val created = PhpArray()
        assignToTarget(target, created, ctx, scope)
        return created
    }

    private fun evalBinary(expr: Expr.Binary, ctx: PhpExecutionContext, scope: Scope): PhpValue {
        val file = ctx.currentFile.absolutePath
        when (expr.op) {
            "&&" -> {
                val l = evalExpr(expr.left, ctx, scope).toBool()
                return PhpBool(l && evalExpr(expr.right, ctx, scope).toBool())
            }
            "||" -> {
                val l = evalExpr(expr.left, ctx, scope).toBool()
                return PhpBool(l || evalExpr(expr.right, ctx, scope).toBool())
            }
            "??" -> {
                return if (isTargetSet(expr.left, ctx, scope)) {
                    val v = evalExpr(expr.left, ctx, scope)
                    if (v !is PhpNull) v else evalExpr(expr.right, ctx, scope)
                } else {
                    evalExpr(expr.right, ctx, scope)
                }
            }
        }
        val left = evalExpr(expr.left, ctx, scope)
        val right = evalExpr(expr.right, ctx, scope)
        return when (expr.op) {
            "+" -> PhpOps.add(left, right)
            "-" -> PhpOps.sub(left, right)
            "*" -> PhpOps.mul(left, right)
            "/" -> PhpOps.div(left, right, file, expr.line)
            "%" -> PhpOps.mod(left, right, file, expr.line)
            "**" -> PhpOps.pow(left, right)
            "." -> PhpString(left.toPhpString() + right.toPhpString())
            "==" -> PhpBool(PhpOps.looseEquals(left, right))
            "!=" -> PhpBool(!PhpOps.looseEquals(left, right))
            "===" -> PhpBool(PhpOps.strictEquals(left, right))
            "!==" -> PhpBool(!PhpOps.strictEquals(left, right))
            "<" -> PhpBool(PhpOps.compare(left, right) < 0)
            "<=" -> PhpBool(PhpOps.compare(left, right) <= 0)
            ">" -> PhpBool(PhpOps.compare(left, right) > 0)
            ">=" -> PhpBool(PhpOps.compare(left, right) >= 0)
            "<=>" -> PhpInt(PhpOps.compare(left, right).coerceIn(-1, 1).toLong())
            "xor" -> PhpBool(left.toBool() xor right.toBool())
            "&" -> PhpInt(left.toInt() and right.toInt())
            "|" -> PhpInt(left.toInt() or right.toInt())
            "^" -> PhpInt(left.toInt() xor right.toInt())
            "<<" -> PhpInt(left.toInt() shl right.toInt().toInt())
            ">>" -> PhpInt(left.toInt() shr right.toInt().toInt())
            else -> PhpNull
        }
    }

    private fun evalUnary(expr: Expr.Unary, ctx: PhpExecutionContext, scope: Scope): PhpValue {
        if (expr.op == "++" || expr.op == "--") {
            val delta = if (expr.op == "++") 1L else -1L
            val cur = evalExpr(expr.operand, ctx, scope)
            val next = if (cur is PhpFloat) PhpFloat(cur.value + delta) else PhpInt(cur.toInt() + delta)
            assignToTarget(expr.operand, next, ctx, scope)
            return if (expr.isPrefix) next else cur
        }
        val v = evalExpr(expr.operand, ctx, scope)
        return when (expr.op) {
            "!" -> PhpBool(!v.toBool())
            "-" -> if (v is PhpFloat) PhpFloat(-v.value) else PhpInt(-v.toInt())
            "+" -> if (v is PhpFloat) v else PhpInt(v.toInt())
            "~" -> PhpInt(v.toInt().inv())
            else -> v
        }
    }

    private fun castValue(type: String, value: PhpValue): PhpValue = when (type) {
        "int", "integer" -> PhpInt(value.toInt())
        "float", "double", "real" -> PhpFloat(value.toFloat())
        "string" -> PhpString(value.toPhpString())
        "bool", "boolean" -> PhpBool(value.toBool())
        "array" -> when (value) {
            is PhpArray -> value
            is PhpNull -> PhpArray()
            else -> PhpArray(mapOf("0" to value))
        }
        else -> value
    }

    private fun instantiateClass(className: String, args: List<PhpValue>, ctx: PhpExecutionContext, line: Int): PhpObject {
        val file = ctx.currentFile.absolutePath
        when (className.lowercase()) {
            "pdo" -> {
                val dsn = args.getOrNull(0)?.toPhpString() ?: ""
                return PhpPdoBridge.openPdo(dsn, ctx.projectRoot, { ctx.logSql(it) }, file, line)
            }
            "sqlite3" -> {
                val path = args.getOrNull(0)?.toPhpString() ?: ":memory:"
                return PhpPdoBridge.openSqlite3(path, ctx.projectRoot, { ctx.logSql(it) }, file, line)
            }
            "stdclass" -> return PhpObject("stdClass")
            "exception", "runtimeexception", "pdoexception" -> {
                val props = LinkedHashMap<String, PhpValue>()
                props["message"] = PhpString(args.getOrNull(0)?.toPhpString() ?: "")
                props["code"] = PhpInt(args.getOrNull(1)?.toInt() ?: 0L)
                return PhpObject(className, props)
            }
        }
        val cls = ctx.classes[className.lowercase()]
            ?: throw PhpRuntimeException("Class '$className' not found", file, line)
        val obj = PhpObject(cls.name)
        populateClassProperties(ctx, cls, obj, scope = Scope())
        val ctor = findClassMethod(ctx, cls.name, "__construct")
        if (ctor != null) {
            invokeUserFunction("${cls.name}::__construct", ctor.params, ctor.body, args, ctx, obj, cls.name, null)
        }
        return obj
    }

    private fun populateClassProperties(ctx: PhpExecutionContext, cls: ClassDef, obj: PhpObject, scope: Scope) {
        cls.parentName?.let { parent ->
            ctx.classes[parent.lowercase()]?.let { populateClassProperties(ctx, it, obj, scope) }
        }
        for (prop in cls.properties) {
            if (!prop.isStatic) {
                obj.properties[prop.name] = prop.defaultExpr?.let { evalExpr(it, ctx, scope) } ?: PhpNull
            }
        }
    }

    private fun invokeMethod(obj: PhpObject, methodName: String, args: List<PhpValue>, ctx: PhpExecutionContext, line: Int): PhpValue {
        val file = ctx.currentFile.absolutePath
        if (obj.className.equals("PDO", true) || obj.className.equals("SQLite3", true)) {
            return PhpPdoBridge.callPdoMethod(obj, methodName, args, file, line)
        }
        if (obj.className.equals("PDOStatement", true)) {
            return PhpPdoBridge.callStatementMethod(obj, methodName, args, file, line)
        }
        if (obj.className.endsWith("Exception", true)) {
            return when (methodName.lowercase()) {
                "getmessage" -> obj.properties["message"] ?: PhpString("")
                "getcode" -> obj.properties["code"] ?: PhpInt(0)
                else -> PhpNull
            }
        }
        val method = findClassMethod(ctx, obj.className, methodName)
            ?: throw PhpRuntimeException("Call to undefined method ${obj.className}::$methodName()", file, line)
        return invokeUserFunction(
            "${obj.className}::${method.name}",
            method.params,
            method.body,
            args,
            ctx,
            thisObj = obj,
            className = obj.className,
            captured = null,
        )
    }

    private fun findClassMethod(ctx: PhpExecutionContext, className: String, methodName: String): MethodDef? {
        var cur: ClassDef? = ctx.classes[className.lowercase()]
        val target = methodName.lowercase()
        while (cur != null) {
            val found = cur.methods[target]
            if (found != null) return found
            cur = cur.parentName?.let { ctx.classes[it.lowercase()] }
        }
        return null
    }

    private fun invokeCallable(cb: PhpValue, args: List<PhpValue>, ctx: PhpExecutionContext, line: Int): PhpValue {
        return when (cb) {
            is PhpClosure -> invokeUserFunction(
                "Closure",
                cb.params,
                cb.body,
                args,
                ctx,
                cb.boundThis,
                cb.boundClassName,
                cb.capturedVars,
            )
            is PhpString -> {
                val fnName = cb.value
                PhpStdLib.callBuiltin(fnName, args, ctx, { c, a -> invokeCallable(c, a, ctx, line) }, ctx.currentFile.absolutePath, line)
                    ?: ctx.functions[fnName.lowercase()]?.let {
                        invokeUserFunction(it.name, it.params, it.body, args, ctx, null, null, null)
                    }
                    ?: throw PhpRuntimeException("Call to undefined function '$fnName'", ctx.currentFile.absolutePath, line)
            }
            else -> throw PhpRuntimeException("Value is not callable", ctx.currentFile.absolutePath, line)
        }
    }

    private fun invokeUserFunction(
        fnName: String,
        params: List<ParamDef>,
        body: List<Stmt>,
        args: List<PhpValue>,
        ctx: PhpExecutionContext,
        thisObj: PhpObject?,
        className: String?,
        captured: Map<String, PhpValue>?,
    ): PhpValue {
        val fnScope = Scope(thisObject = thisObj, activeClassName = className)
        captured?.forEach { (k, v) -> fnScope.locals[k] = v }
        if (thisObj != null) fnScope.locals["this"] = thisObj

        params.forEachIndexed { index, param ->
            if (param.isVariadic) {
                val rest = PhpArray()
                args.drop(index).forEach { rest.push(it) }
                fnScope.locals[param.name] = rest
            } else if (index < args.size) {
                fnScope.locals[param.name] = args[index]
            } else if (param.defaultExpr != null) {
                fnScope.locals[param.name] = evalExpr(param.defaultExpr, ctx, fnScope)
            } else {
                fnScope.locals[param.name] = PhpNull
            }
        }

        val prevFn = ctx.currentFunctionName
        val prevCls = ctx.currentClassName
        ctx.currentFunctionName = fnName
        if (className != null) ctx.currentClassName = className
        return try {
            execStatements(body, ctx, fnScope)
            PhpNull
        } catch (r: ReturnSignal) {
            r.value
        } finally {
            ctx.currentFunctionName = prevFn
            ctx.currentClassName = prevCls
        }
    }

    private fun handleInclude(
        pathExpr: Expr,
        isRequire: Boolean,
        isOnce: Boolean,
        ctx: PhpExecutionContext,
        scope: Scope,
        line: Int,
    ): PhpValue {
        val rawPath = evalExpr(pathExpr, ctx, scope).toPhpString()
        val target = PhpStdLib.resolveProjectFile(ctx.projectRoot, ctx.currentDir, rawPath)
        if (target == null || !target.isFile) {
            val msg = "Failed opening ${if (isRequire) "required" else "included"} file '$rawPath'"
            if (isRequire) {
                throw PhpRuntimeException(msg, ctx.currentFile.absolutePath, line)
            } else {
                ctx.errors += PhpLogItem(false, "Warning: $msg", ctx.relativePathOf(ctx.currentFile.absolutePath), line)
                return PhpBool(false)
            }
        }
        val canonicalPath = target.canonicalPath
        if (isOnce && canonicalPath in ctx.includedFiles) {
            return PhpBool(true)
        }
        return runFile(target, ctx, scope, line)
    }

    private fun isTargetSet(target: Expr, ctx: PhpExecutionContext, scope: Scope): Boolean {
        return when (target) {
            is Expr.Var -> getVar(target.name, ctx, scope) !is PhpNull
            is Expr.ArrayAccess -> {
                val arr = runCatching { evalExpr(target.target, ctx, scope) }.getOrNull() as? PhpArray ?: return false
                val key = target.index?.let { evalExpr(it, ctx, scope).toPhpString() } ?: return false
                arr.containsKey(key) && arr.get(key) !is PhpNull
            }
            is Expr.PropertyAccess -> {
                val obj = runCatching { evalExpr(target.target, ctx, scope) }.getOrNull() as? PhpObject ?: return false
                val v = obj.properties[target.propertyName]
                v != null && v !is PhpNull
            }
            else -> runCatching { evalExpr(target, ctx, scope) !is PhpNull }.getOrDefault(false)
        }
    }

    private fun unsetTarget(target: Expr, ctx: PhpExecutionContext, scope: Scope) {
        when (target) {
            is Expr.Var -> {
                if (target.name in SUPERGLOBALS || target.name in scope.globalBindings) {
                    ctx.globalVars.remove(target.name)
                } else {
                    scope.locals.remove(target.name)
                }
            }
            is Expr.ArrayAccess -> {
                val arr = runCatching { evalExpr(target.target, ctx, scope) }.getOrNull() as? PhpArray ?: return
                val key = target.index?.let { evalExpr(it, ctx, scope).toPhpString() } ?: return
                arr.remove(key)
            }
            is Expr.PropertyAccess -> {
                val obj = runCatching { evalExpr(target.target, ctx, scope) }.getOrNull() as? PhpObject ?: return
                obj.properties.remove(target.propertyName)
            }
            else -> Unit
        }
    }

    private fun getVar(name: String, ctx: PhpExecutionContext, scope: Scope): PhpValue {
        if (name == "GLOBALS") {
            return PhpArray(ctx.globalVars)
        }
        if (name in SUPERGLOBALS || name in scope.globalBindings) {
            return ctx.globalVars[name] ?: PhpNull
        }
        return scope.locals[name] ?: PhpNull
    }

    private fun setVar(name: String, value: PhpValue, ctx: PhpExecutionContext, scope: Scope) {
        if (name in SUPERGLOBALS || name in scope.globalBindings) {
            ctx.globalVars[name] = value
        } else {
            scope.locals[name] = value
        }
    }

    private fun resolveClassName(raw: String, scope: Scope): String {
        return when (raw.lowercase()) {
            "self", "static" -> scope.activeClassName ?: raw
            else -> raw
        }
    }

    companion object {
        private val SUPERGLOBALS = setOf("_GET", "_POST", "_REQUEST", "_SERVER", "_COOKIE", "_SESSION", "_FILES", "GLOBALS")
    }
}
