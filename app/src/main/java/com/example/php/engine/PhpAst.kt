package com.example.php.engine

data class ParamDef(
    val name: String,
    val defaultExpr: Expr? = null,
    val byReference: Boolean = false,
    val isVariadic: Boolean = false,
)

data class PropertyDef(
    val name: String,
    val defaultExpr: Expr? = null,
    val isStatic: Boolean = false,
)

data class MethodDef(
    val name: String,
    val params: List<ParamDef>,
    val body: List<Stmt>,
    val isStatic: Boolean = false,
)

data class ClassDef(
    val name: String,
    val parentName: String? = null,
    val properties: List<PropertyDef> = emptyList(),
    val constants: Map<String, Expr> = emptyMap(),
    val methods: Map<String, MethodDef> = emptyMap(),
)

data class CatchClause(
    val exceptionTypes: List<String>,
    val varName: String?,
    val body: List<Stmt>,
)

data class SwitchCase(
    val matchExpr: Expr?, // null means default
    val body: List<Stmt>,
)

data class MatchArm(
    val conditions: List<Expr>?, // null means default
    val resultExpr: Expr,
)

sealed class Stmt(val line: Int) {
    class InlineHtml(val html: String, line: Int) : Stmt(line)
    class Echo(val exprs: List<Expr>, line: Int) : Stmt(line)
    class ExprStmt(val expr: Expr, line: Int) : Stmt(line)
    class Block(val stmts: List<Stmt>, line: Int) : Stmt(line)
    class If(
        val condition: Expr,
        val thenBranch: List<Stmt>,
        val elseIfs: List<Pair<Expr, List<Stmt>>>,
        val elseBranch: List<Stmt>?,
        line: Int,
    ) : Stmt(line)
    class While(val condition: Expr, val body: List<Stmt>, line: Int) : Stmt(line)
    class DoWhile(val body: List<Stmt>, val condition: Expr, line: Int) : Stmt(line)
    class For(
        val init: List<Expr>,
        val cond: List<Expr>,
        val step: List<Expr>,
        val body: List<Stmt>,
        line: Int,
    ) : Stmt(line)
    class Foreach(
        val iterable: Expr,
        val keyVar: String?,
        val valueVar: String,
        val byReference: Boolean,
        val body: List<Stmt>,
        line: Int,
    ) : Stmt(line)
    class Switch(val subject: Expr, val cases: List<SwitchCase>, line: Int) : Stmt(line)
    class Break(val levels: Int, line: Int) : Stmt(line)
    class Continue(val levels: Int, line: Int) : Stmt(line)
    class Return(val expr: Expr?, line: Int) : Stmt(line)
    class FunctionDecl(val name: String, val params: List<ParamDef>, val body: List<Stmt>, line: Int) : Stmt(line)
    class ClassDecl(val classDef: ClassDef, line: Int) : Stmt(line)
    class ConstDecl(val name: String, val valueExpr: Expr, line: Int) : Stmt(line)
    class GlobalDecl(val varNames: List<String>, line: Int) : Stmt(line)
    class StaticVarDecl(val declarations: List<Pair<String, Expr?>>, line: Int) : Stmt(line)
    class TryCatch(val tryBody: List<Stmt>, val catches: List<CatchClause>, val finallyBody: List<Stmt>?, line: Int) : Stmt(line)
    class ThrowStmt(val expr: Expr, line: Int) : Stmt(line)
    class UnsetStmt(val targets: List<Expr>, line: Int) : Stmt(line)
    class IncludeStmt(val pathExpr: Expr, val isRequire: Boolean, val isOnce: Boolean, line: Int) : Stmt(line)
}

data class ArrayElement(
    val key: Expr?,
    val value: Expr,
    val isSpread: Boolean = false,
)

sealed class Expr(val line: Int) {
    class Literal(val value: PhpValue, line: Int) : Expr(line)
    class TemplateString(val parts: List<Expr>, line: Int) : Expr(line)
    class Var(val name: String, line: Int) : Expr(line)
    class DynamicVar(val nameExpr: Expr, line: Int) : Expr(line)
    class ConstantRef(val name: String, line: Int) : Expr(line)
    class MagicConst(val kind: String, line: Int) : Expr(line)
    class ArrayLiteral(val elements: List<ArrayElement>, line: Int) : Expr(line)
    class ArrayAccess(val target: Expr, val index: Expr?, line: Int) : Expr(line)
    class PropertyAccess(val target: Expr, val propertyName: String, val nullSafe: Boolean = false, line: Int) : Expr(line)
    class StaticAccess(val className: String, val memberName: String, line: Int) : Expr(line)
    class Assign(val target: Expr, val op: String, val value: Expr, line: Int) : Expr(line)
    class Binary(val left: Expr, val op: String, val right: Expr, line: Int) : Expr(line)
    class Unary(val op: String, val operand: Expr, val isPrefix: Boolean = true, line: Int) : Expr(line)
    class Cast(val targetType: String, val operand: Expr, line: Int) : Expr(line)
    class Ternary(val cond: Expr, val thenExpr: Expr?, val elseExpr: Expr, line: Int) : Expr(line)
    class Call(val callee: Expr, val args: List<Expr>, line: Int) : Expr(line)
    class MethodCall(val target: Expr, val methodName: String, val args: List<Expr>, val nullSafe: Boolean = false, line: Int) : Expr(line)
    class StaticCall(val className: String, val methodName: String, val args: List<Expr>, line: Int) : Expr(line)
    class NewInstance(val className: String, val args: List<Expr>, line: Int) : Expr(line)
    class ClosureExpr(val params: List<ParamDef>, val useVars: List<String>, val body: List<Stmt>, line: Int) : Expr(line)
    class IssetExpr(val targets: List<Expr>, line: Int) : Expr(line)
    class EmptyExpr(val target: Expr, line: Int) : Expr(line)
    class ExitExpr(val arg: Expr?, line: Int) : Expr(line)
    class IncludeExpr(val pathExpr: Expr, val isRequire: Boolean, val isOnce: Boolean, line: Int) : Expr(line)
    class MatchExpr(val subject: Expr, val arms: List<MatchArm>, line: Int) : Expr(line)
    class InstanceOfExpr(val expr: Expr, val className: String, line: Int) : Expr(line)
    class SuppressError(val expr: Expr, line: Int) : Expr(line)
}
