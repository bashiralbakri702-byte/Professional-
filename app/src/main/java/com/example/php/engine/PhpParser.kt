package com.example.php.engine

class PhpParser(
    private val tokens: List<Token>,
    private val fileName: String,
) {
    private var idx = 0

    fun parseProgram(): List<Stmt> {
        val stmts = mutableListOf<Stmt>()
        while (!isAtEnd()) {
            stmts += parseStatement()
        }
        return stmts
    }

    private fun parseStatement(): Stmt {
        val tok = peek()
        return when (tok.type) {
            TokenType.INLINE_HTML -> {
                advance()
                Stmt.InlineHtml(tok.lexeme, tok.line)
            }
            TokenType.OPEN_ECHO_TAG -> {
                advance()
                val exprs = mutableListOf<Expr>()
                exprs += parseExpression()
                while (match(TokenType.COMMA)) {
                    exprs += parseExpression()
                }
                match(TokenType.SEMI)
                Stmt.Echo(exprs, tok.line)
            }
            TokenType.SEMI -> {
                advance()
                Stmt.Block(emptyList(), tok.line)
            }
            TokenType.LBRACE -> {
                advance()
                val inner = mutableListOf<Stmt>()
                while (!isAtEnd() && !check(TokenType.RBRACE)) {
                    inner += parseStatement()
                }
                consume(TokenType.RBRACE, "Expected '}'")
                Stmt.Block(inner, tok.line)
            }
            TokenType.KW_ECHO -> {
                advance()
                val exprs = mutableListOf<Expr>()
                exprs += parseExpression()
                while (match(TokenType.COMMA)) {
                    exprs += parseExpression()
                }
                consumeSemicolonOrCloseTag()
                Stmt.Echo(exprs, tok.line)
            }
            TokenType.KW_IF -> parseIf()
            TokenType.KW_WHILE -> parseWhile()
            TokenType.KW_DO -> parseDoWhile()
            TokenType.KW_FOR -> parseFor()
            TokenType.KW_FOREACH -> parseForeach()
            TokenType.KW_SWITCH -> parseSwitch()
            TokenType.KW_BREAK -> {
                advance()
                val levels = if (check(TokenType.INT)) advance().lexeme.toIntOrNull() ?: 1 else 1
                consumeSemicolonOrCloseTag()
                Stmt.Break(levels, tok.line)
            }
            TokenType.KW_CONTINUE -> {
                advance()
                val levels = if (check(TokenType.INT)) advance().lexeme.toIntOrNull() ?: 1 else 1
                consumeSemicolonOrCloseTag()
                Stmt.Continue(levels, tok.line)
            }
            TokenType.KW_RETURN -> {
                advance()
                val expr = if (!check(TokenType.SEMI) && !check(TokenType.RBRACE) && !isAtEnd()) {
                    parseExpression()
                } else null
                consumeSemicolonOrCloseTag()
                Stmt.Return(expr, tok.line)
            }
            TokenType.KW_FUNCTION -> {
                if (peekNext().type == TokenType.IDENT) {
                    parseFunctionDecl()
                } else {
                    val expr = parseExpression()
                    consumeSemicolonOrCloseTag()
                    Stmt.ExprStmt(expr, tok.line)
                }
            }
            TokenType.KW_CLASS -> parseClassDecl()
            TokenType.KW_CONST -> {
                advance()
                val name = consumeIdentLike("Expected constant name")
                consume(TokenType.ASSIGN, "Expected '=' after constant name")
                val value = parseExpression()
                consumeSemicolonOrCloseTag()
                Stmt.ConstDecl(name, value, tok.line)
            }
            TokenType.KW_GLOBAL -> {
                advance()
                val names = mutableListOf<String>()
                do {
                    val v = consume(TokenType.VAR, "Expected variable in global statement")
                    names += v.lexeme
                } while (match(TokenType.COMMA))
                consumeSemicolonOrCloseTag()
                Stmt.GlobalDecl(names, tok.line)
            }
            TokenType.KW_STATIC -> {
                if (peekNext().type == TokenType.VAR) {
                    advance()
                    val decls = mutableListOf<Pair<String, Expr?>>()
                    do {
                        val v = consume(TokenType.VAR, "Expected variable after static")
                        val init = if (match(TokenType.ASSIGN)) parseExpression() else null
                        decls += v.lexeme to init
                    } while (match(TokenType.COMMA))
                    consumeSemicolonOrCloseTag()
                    Stmt.StaticVarDecl(decls, tok.line)
                } else {
                    val expr = parseExpression()
                    consumeSemicolonOrCloseTag()
                    Stmt.ExprStmt(expr, tok.line)
                }
            }
            TokenType.KW_TRY -> parseTryCatch()
            TokenType.KW_THROW -> {
                advance()
                val expr = parseExpression()
                consumeSemicolonOrCloseTag()
                Stmt.ThrowStmt(expr, tok.line)
            }
            TokenType.KW_UNSET -> {
                advance()
                consume(TokenType.LPAREN, "Expected '(' after unset")
                val targets = mutableListOf<Expr>()
                if (!check(TokenType.RPAREN)) {
                    do {
                        targets += parseExpression()
                    } while (match(TokenType.COMMA))
                }
                consume(TokenType.RPAREN, "Expected ')'")
                consumeSemicolonOrCloseTag()
                Stmt.UnsetStmt(targets, tok.line)
            }
            TokenType.KW_REQUIRE, TokenType.KW_REQUIRE_ONCE, TokenType.KW_INCLUDE, TokenType.KW_INCLUDE_ONCE -> {
                val isReq = tok.type == TokenType.KW_REQUIRE || tok.type == TokenType.KW_REQUIRE_ONCE
                val isOnce = tok.type == TokenType.KW_REQUIRE_ONCE || tok.type == TokenType.KW_INCLUDE_ONCE
                advance()
                val pathExpr = parseExpression()
                consumeSemicolonOrCloseTag()
                Stmt.IncludeStmt(pathExpr, isReq, isOnce, tok.line)
            }
            TokenType.KW_NAMESPACE, TokenType.KW_DECLARE -> {
                advance()
                while (!isAtEnd() && !check(TokenType.SEMI) && !check(TokenType.LBRACE)) {
                    advance()
                }
                if (match(TokenType.LBRACE)) {
                    val stmts = mutableListOf<Stmt>()
                    while (!isAtEnd() && !check(TokenType.RBRACE)) stmts += parseStatement()
                    consume(TokenType.RBRACE, "Expected '}'")
                    Stmt.Block(stmts, tok.line)
                } else {
                    match(TokenType.SEMI)
                    Stmt.Block(emptyList(), tok.line)
                }
            }
            else -> {
                val expr = parseExpression()
                consumeSemicolonOrCloseTag()
                Stmt.ExprStmt(expr, tok.line)
            }
        }
    }

    private fun parseBodyUntil(vararg stopTokens: TokenType): List<Stmt> {
        val stmts = mutableListOf<Stmt>()
        while (!isAtEnd() && peek().type !in stopTokens) {
            stmts += parseStatement()
        }
        return stmts
    }

    private fun parseBlockOrSingle(): List<Stmt> {
        return if (match(TokenType.LBRACE)) {
            val stmts = mutableListOf<Stmt>()
            while (!isAtEnd() && !check(TokenType.RBRACE)) {
                stmts += parseStatement()
            }
            consume(TokenType.RBRACE, "Expected '}'")
            stmts
        } else {
            listOf(parseStatement())
        }
    }

    private fun parseIf(): Stmt {
        val line = advance().line
        consume(TokenType.LPAREN, "Expected '(' after if")
        val cond = parseExpression()
        consume(TokenType.RPAREN, "Expected ')' after if condition")

        if (match(TokenType.COLON)) {
            val thenStmts = parseBodyUntil(TokenType.KW_ELSEIF, TokenType.KW_ELSE, TokenType.KW_ENDIF)
            val elseIfs = mutableListOf<Pair<Expr, List<Stmt>>>()
            while (match(TokenType.KW_ELSEIF)) {
                consume(TokenType.LPAREN, "Expected '(' after elseif")
                val eCond = parseExpression()
                consume(TokenType.RPAREN, "Expected ')'")
                consume(TokenType.COLON, "Expected ':'")
                val eBody = parseBodyUntil(TokenType.KW_ELSEIF, TokenType.KW_ELSE, TokenType.KW_ENDIF)
                elseIfs += eCond to eBody
            }
            var elseBody: List<Stmt>? = null
            if (match(TokenType.KW_ELSE)) {
                consume(TokenType.COLON, "Expected ':' after else")
                elseBody = parseBodyUntil(TokenType.KW_ENDIF)
            }
            consume(TokenType.KW_ENDIF, "Expected 'endif'")
            consumeSemicolonOrCloseTag()
            return Stmt.If(cond, thenStmts, elseIfs, elseBody, line)
        }

        val thenStmts = parseBlockOrSingle()
        val elseIfs = mutableListOf<Pair<Expr, List<Stmt>>>()
        while (true) {
            if (match(TokenType.KW_ELSEIF)) {
                consume(TokenType.LPAREN, "Expected '(' after elseif")
                val eCond = parseExpression()
                consume(TokenType.RPAREN, "Expected ')'")
                elseIfs += eCond to parseBlockOrSingle()
            } else if (check(TokenType.KW_ELSE) && peekNext().type == TokenType.KW_IF) {
                advance()
                advance()
                consume(TokenType.LPAREN, "Expected '(' after else if")
                val eCond = parseExpression()
                consume(TokenType.RPAREN, "Expected ')'")
                elseIfs += eCond to parseBlockOrSingle()
            } else {
                break
            }
        }
        val elseBranch = if (match(TokenType.KW_ELSE)) parseBlockOrSingle() else null
        return Stmt.If(cond, thenStmts, elseIfs, elseBranch, line)
    }

    private fun parseWhile(): Stmt {
        val line = advance().line
        consume(TokenType.LPAREN, "Expected '(' after while")
        val cond = parseExpression()
        consume(TokenType.RPAREN, "Expected ')'")
        return if (match(TokenType.COLON)) {
            val body = parseBodyUntil(TokenType.KW_ENDWHILE)
            consume(TokenType.KW_ENDWHILE, "Expected 'endwhile'")
            consumeSemicolonOrCloseTag()
            Stmt.While(cond, body, line)
        } else {
            Stmt.While(cond, parseBlockOrSingle(), line)
        }
    }

    private fun parseDoWhile(): Stmt {
        val line = advance().line
        val body = parseBlockOrSingle()
        consume(TokenType.KW_WHILE, "Expected 'while' after do block")
        consume(TokenType.LPAREN, "Expected '('")
        val cond = parseExpression()
        consume(TokenType.RPAREN, "Expected ')'")
        consumeSemicolonOrCloseTag()
        return Stmt.DoWhile(body, cond, line)
    }

    private fun parseFor(): Stmt {
        val line = advance().line
        consume(TokenType.LPAREN, "Expected '(' after for")
        val init = parseExprListUntil(TokenType.SEMI)
        consume(TokenType.SEMI, "Expected ';'")
        val cond = parseExprListUntil(TokenType.SEMI)
        consume(TokenType.SEMI, "Expected ';'")
        val step = parseExprListUntil(TokenType.RPAREN)
        consume(TokenType.RPAREN, "Expected ')'")
        return if (match(TokenType.COLON)) {
            val body = parseBodyUntil(TokenType.KW_ENDFOR)
            consume(TokenType.KW_ENDFOR, "Expected 'endfor'")
            consumeSemicolonOrCloseTag()
            Stmt.For(init, cond, step, body, line)
        } else {
            Stmt.For(init, cond, step, parseBlockOrSingle(), line)
        }
    }

    private fun parseExprListUntil(stop: TokenType): List<Expr> {
        if (check(stop)) return emptyList()
        val list = mutableListOf<Expr>()
        do {
            list += parseExpression()
        } while (match(TokenType.COMMA))
        return list
    }

    private fun parseForeach(): Stmt {
        val line = advance().line
        consume(TokenType.LPAREN, "Expected '(' after foreach")
        val iterable = parseExpression()
        consume(TokenType.KW_AS, "Expected 'as' in foreach")
        var byRef = match(TokenType.BIT_AND)
        val firstVar = consume(TokenType.VAR, "Expected variable in foreach").lexeme
        var keyVar: String? = null
        val valueVar: String
        if (match(TokenType.DOUBLE_ARROW)) {
            keyVar = firstVar
            byRef = match(TokenType.BIT_AND)
            valueVar = consume(TokenType.VAR, "Expected value variable after '=>'").lexeme
        } else {
            valueVar = firstVar
        }
        consume(TokenType.RPAREN, "Expected ')'")
        return if (match(TokenType.COLON)) {
            val body = parseBodyUntil(TokenType.KW_ENDFOREACH)
            consume(TokenType.KW_ENDFOREACH, "Expected 'endforeach'")
            consumeSemicolonOrCloseTag()
            Stmt.Foreach(iterable, keyVar, valueVar, byRef, body, line)
        } else {
            Stmt.Foreach(iterable, keyVar, valueVar, byRef, parseBlockOrSingle(), line)
        }
    }

    private fun parseSwitch(): Stmt {
        val line = advance().line
        consume(TokenType.LPAREN, "Expected '(' after switch")
        val subject = parseExpression()
        consume(TokenType.RPAREN, "Expected ')'")
        val isColon = match(TokenType.COLON)
        if (!isColon) consume(TokenType.LBRACE, "Expected '{'")
        val cases = mutableListOf<SwitchCase>()
        val endToken = if (isColon) TokenType.KW_ENDSWITCH else TokenType.RBRACE
        while (!isAtEnd() && !check(endToken)) {
            when {
                match(TokenType.KW_CASE) -> {
                    val matchExpr = parseExpression()
                    if (!match(TokenType.COLON)) match(TokenType.SEMI)
                    val body = parseBodyUntil(TokenType.KW_CASE, TokenType.KW_DEFAULT, endToken)
                    cases += SwitchCase(matchExpr, body)
                }
                match(TokenType.KW_DEFAULT) -> {
                    if (!match(TokenType.COLON)) match(TokenType.SEMI)
                    val body = parseBodyUntil(TokenType.KW_CASE, TokenType.KW_DEFAULT, endToken)
                    cases += SwitchCase(null, body)
                }
                else -> advance()
            }
        }
        consume(endToken, "Expected end of switch")
        if (isColon) consumeSemicolonOrCloseTag()
        return Stmt.Switch(subject, cases, line)
    }

    private fun parseTryCatch(): Stmt {
        val line = advance().line
        val tryBody = parseBlockOrSingle()
        val catches = mutableListOf<CatchClause>()
        while (match(TokenType.KW_CATCH)) {
            consume(TokenType.LPAREN, "Expected '(' after catch")
            val types = mutableListOf<String>()
            do {
                types += consumeIdentLike("Expected exception class name")
            } while (match(TokenType.BIT_OR))
            val varName = if (check(TokenType.VAR)) advance().lexeme else null
            consume(TokenType.RPAREN, "Expected ')'")
            val catchBody = parseBlockOrSingle()
            catches += CatchClause(types, varName, catchBody)
        }
        val finallyBody = if (match(TokenType.KW_FINALLY)) parseBlockOrSingle() else null
        return Stmt.TryCatch(tryBody, catches, finallyBody, line)
    }

    private fun parseFunctionDecl(): Stmt {
        val line = advance().line // function
        val name = consumeIdentLike("Expected function name")
        val params = parseParamList()
        if (match(TokenType.COLON)) {
            // Optional return type hint
            skipTypeHint()
        }
        consume(TokenType.LBRACE, "Expected '{' in function body")
        val body = parseBodyUntil(TokenType.RBRACE)
        consume(TokenType.RBRACE, "Expected '}'")
        return Stmt.FunctionDecl(name, params, body, line)
    }

    private fun parseParamList(): List<ParamDef> {
        consume(TokenType.LPAREN, "Expected '('")
        val params = mutableListOf<ParamDef>()
        if (!check(TokenType.RPAREN)) {
            do {
                // Skip optional type hint(s) like ?string, int|string, PDO
                while (!check(TokenType.VAR) && !check(TokenType.BIT_AND) && !check(TokenType.SPREAD) && !check(TokenType.RPAREN) && !isAtEnd()) {
                    advance()
                }
                if (check(TokenType.RPAREN)) break
                val isVariadic = match(TokenType.SPREAD)
                val byRef = match(TokenType.BIT_AND)
                val v = consume(TokenType.VAR, "Expected parameter variable")
                val defaultExpr = if (match(TokenType.ASSIGN)) parseExpression() else null
                params += ParamDef(v.lexeme, defaultExpr, byRef, isVariadic)
            } while (match(TokenType.COMMA))
        }
        consume(TokenType.RPAREN, "Expected ')'")
        return params
    }

    private fun skipTypeHint() {
        while (!check(TokenType.LBRACE) && !check(TokenType.SEMI) && !check(TokenType.DOUBLE_ARROW) && !isAtEnd()) {
            advance()
        }
    }

    private fun parseClassDecl(): Stmt {
        val line = advance().line // class
        val name = consumeIdentLike("Expected class name")
        val parentName = if (match(TokenType.KW_EXTENDS)) consumeIdentLike("Expected parent class name") else null
        if (match(TokenType.KW_IMPLEMENTS)) {
            do {
                consumeIdentLike("Expected interface name")
            } while (match(TokenType.COMMA))
        }
        consume(TokenType.LBRACE, "Expected '{' in class")
        val properties = mutableListOf<PropertyDef>()
        val constants = mutableMapOf<String, Expr>()
        val methods = mutableMapOf<String, MethodDef>()

        while (!isAtEnd() && !check(TokenType.RBRACE)) {
            var isStatic = false
            while (check(TokenType.KW_PUBLIC) || check(TokenType.KW_PRIVATE) || check(TokenType.KW_PROTECTED) || check(TokenType.KW_STATIC)) {
                if (peek().type == TokenType.KW_STATIC) isStatic = true
                advance()
            }
            when {
                match(TokenType.KW_CONST) -> {
                    val cName = consumeIdentLike("Expected constant name")
                    consume(TokenType.ASSIGN, "Expected '='")
                    val cVal = parseExpression()
                    consume(TokenType.SEMI, "Expected ';'")
                    constants[cName] = cVal
                }
                match(TokenType.KW_FUNCTION) -> {
                    val mName = consumeIdentLike("Expected method name")
                    val params = parseParamList()
                    if (match(TokenType.COLON)) skipTypeHint()
                    consume(TokenType.LBRACE, "Expected '{'")
                    val body = parseBodyUntil(TokenType.RBRACE)
                    consume(TokenType.RBRACE, "Expected '}'")
                    methods[mName.lowercase()] = MethodDef(mName, params, body, isStatic)
                }
                else -> {
                    // Optional typed property skip
                    while (!check(TokenType.VAR) && !check(TokenType.SEMI) && !check(TokenType.RBRACE) && !isAtEnd()) {
                        advance()
                    }
                    if (check(TokenType.VAR)) {
                        do {
                            val propVar = consume(TokenType.VAR, "Expected property name")
                            val def = if (match(TokenType.ASSIGN)) parseExpression() else null
                            properties += PropertyDef(propVar.lexeme, def, isStatic)
                        } while (match(TokenType.COMMA))
                        consume(TokenType.SEMI, "Expected ';' after property")
                    } else {
                        advance()
                    }
                }
            }
        }
        consume(TokenType.RBRACE, "Expected '}' at end of class")
        return Stmt.ClassDecl(ClassDef(name, parentName, properties, constants, methods), line)
    }

    // Expressions with PHP Precedence
    private fun parseExpression(): Expr = parseLogicalWordsOr()

    private fun parseLogicalWordsOr(): Expr {
        var left = parseLogicalWordsXor()
        while (match(TokenType.KW_OR)) {
            val line = previous().line
            left = Expr.Binary(left, "||", parseLogicalWordsXor(), line)
        }
        return left
    }

    private fun parseLogicalWordsXor(): Expr {
        var left = parseLogicalWordsAnd()
        while (match(TokenType.KW_XOR)) {
            val line = previous().line
            left = Expr.Binary(left, "xor", parseLogicalWordsAnd(), line)
        }
        return left
    }

    private fun parseLogicalWordsAnd(): Expr {
        var left = parseAssignment()
        while (match(TokenType.KW_AND)) {
            val line = previous().line
            left = Expr.Binary(left, "&&", parseAssignment(), line)
        }
        return left
    }

    private fun parseAssignment(): Expr {
        val left = parseTernary()
        val tok = peek()
        val op = when (tok.type) {
            TokenType.ASSIGN -> "="
            TokenType.PLUS_ASSIGN -> "+="
            TokenType.MINUS_ASSIGN -> "-="
            TokenType.MUL_ASSIGN -> "*="
            TokenType.DIV_ASSIGN -> "/="
            TokenType.MOD_ASSIGN -> "%="
            TokenType.DOT_ASSIGN -> ".="
            TokenType.COALESCE_ASSIGN -> "??="
            else -> null
        }
        if (op != null) {
            advance()
            if (op == "=" && match(TokenType.BIT_AND)) {
                // ignore reference symbol & for basic value copy
            }
            val right = parseAssignment()
            return Expr.Assign(left, op, right, tok.line)
        }
        return left
    }

    private fun parseTernary(): Expr {
        var expr = parseNullCoalesce()
        while (match(TokenType.QUESTION)) {
            val line = previous().line
            val thenExpr = if (check(TokenType.COLON)) null else parseExpression()
            consume(TokenType.COLON, "Expected ':' in ternary")
            val elseExpr = parseTernary()
            expr = Expr.Ternary(expr, thenExpr, elseExpr, line)
        }
        return expr
    }

    private fun parseNullCoalesce(): Expr {
        var left = parseOr()
        if (match(TokenType.COALESCE)) {
            val line = previous().line
            left = Expr.Binary(left, "??", parseNullCoalesce(), line)
        }
        return left
    }

    private fun parseOr(): Expr {
        var left = parseAnd()
        while (match(TokenType.OR_OR)) {
            val line = previous().line
            left = Expr.Binary(left, "||", parseAnd(), line)
        }
        return left
    }

    private fun parseAnd(): Expr {
        var left = parseBitOr()
        while (match(TokenType.AND_AND)) {
            val line = previous().line
            left = Expr.Binary(left, "&&", parseBitOr(), line)
        }
        return left
    }

    private fun parseBitOr(): Expr {
        var left = parseBitXor()
        while (match(TokenType.BIT_OR)) {
            val line = previous().line
            left = Expr.Binary(left, "|", parseBitXor(), line)
        }
        return left
    }

    private fun parseBitXor(): Expr {
        var left = parseBitAnd()
        while (match(TokenType.BIT_XOR)) {
            val line = previous().line
            left = Expr.Binary(left, "^", parseBitAnd(), line)
        }
        return left
    }

    private fun parseBitAnd(): Expr {
        var left = parseEquality()
        while (match(TokenType.BIT_AND)) {
            val line = previous().line
            left = Expr.Binary(left, "&", parseEquality(), line)
        }
        return left
    }

    private fun parseEquality(): Expr {
        var left = parseComparison()
        while (true) {
            val op = when (peek().type) {
                TokenType.EQ -> "=="
                TokenType.STRICT_EQ -> "==="
                TokenType.NEQ -> "!="
                TokenType.STRICT_NEQ -> "!=="
                TokenType.SPACESHIP -> "<=>"
                else -> break
            }
            val line = advance().line
            left = Expr.Binary(left, op, parseComparison(), line)
        }
        return left
    }

    private fun parseComparison(): Expr {
        var left = parseShift()
        while (true) {
            val op = when (peek().type) {
                TokenType.LT -> "<"
                TokenType.LTE -> "<="
                TokenType.GT -> ">"
                TokenType.GTE -> ">="
                else -> break
            }
            val line = advance().line
            left = Expr.Binary(left, op, parseShift(), line)
        }
        return left
    }

    private fun parseShift(): Expr {
        var left = parseAdditiveAndConcat()
        while (match(TokenType.SHL) || match(TokenType.SHR)) {
            val tok = previous()
            left = Expr.Binary(left, tok.lexeme, parseAdditiveAndConcat(), tok.line)
        }
        return left
    }

    private fun parseAdditiveAndConcat(): Expr {
        var left = parseMultiplicative()
        while (true) {
            val op = when (peek().type) {
                TokenType.PLUS -> "+"
                TokenType.MINUS -> "-"
                TokenType.DOT -> "."
                else -> break
            }
            val line = advance().line
            left = Expr.Binary(left, op, parseMultiplicative(), line)
        }
        return left
    }

    private fun parseMultiplicative(): Expr {
        var left = parsePower()
        while (true) {
            val op = when (peek().type) {
                TokenType.MUL -> "*"
                TokenType.DIV -> "/"
                TokenType.MOD -> "%"
                else -> break
            }
            val line = advance().line
            left = Expr.Binary(left, op, parsePower(), line)
        }
        return left
    }

    private fun parsePower(): Expr {
        val left = parseUnary()
        if (match(TokenType.POW)) {
            val line = previous().line
            return Expr.Binary(left, "**", parsePower(), line)
        }
        return left
    }

    private fun parseUnary(): Expr {
        val tok = peek()
        if (match(TokenType.BANG) || match(TokenType.MINUS) || match(TokenType.PLUS) ||
            match(TokenType.BIT_NOT) || match(TokenType.PLUS_PLUS) || match(TokenType.MINUS_MINUS)
        ) {
            return Expr.Unary(tok.lexeme, parseUnary(), isPrefix = true, line = tok.line)
        }
        if (match(TokenType.AT)) {
            return Expr.SuppressError(parseUnary(), tok.line)
        }
        // Check PHP cast: (int), (float), (string), (bool), (array)
        if (check(TokenType.LPAREN) && isCastLookahead()) {
            advance() // (
            val castType = advance().lexeme.lowercase()
            consume(TokenType.RPAREN, "Expected ')' after cast")
            return Expr.Cast(castType, parseUnary(), tok.line)
        }
        var expr = parsePostfix()
        if (match(TokenType.KW_INSTANCEOF)) {
            val cls = consumeIdentLike("Expected class name after instanceof")
            expr = Expr.InstanceOfExpr(expr, cls, tok.line)
        }
        return expr
    }

    private fun isCastLookahead(): Boolean {
        if (idx + 2 >= tokens.size) return false
        val t1 = tokens[idx + 1]
        val t2 = tokens[idx + 2]
        if (t2.type != TokenType.RPAREN) return false
        return t1.type == TokenType.KW_ARRAY ||
            (t1.type == TokenType.IDENT && t1.lexeme.lowercase() in setOf(
                "int", "integer", "float", "double", "real", "string", "bool", "boolean", "object",
            ))
    }

    private fun parsePostfix(): Expr {
        var expr = parsePrimary()
        while (true) {
            val tok = peek()
            when {
                match(TokenType.LPAREN) -> {
                    val args = parseArgList()
                    expr = Expr.Call(expr, args, tok.line)
                }
                match(TokenType.LBRACKET) -> {
                    val indexExpr = if (check(TokenType.RBRACKET)) null else parseExpression()
                    consume(TokenType.RBRACKET, "Expected ']'")
                    expr = Expr.ArrayAccess(expr, indexExpr, tok.line)
                }
                match(TokenType.ARROW) || match(TokenType.NULLSAFE_ARROW) -> {
                    val nullSafe = tok.type == TokenType.NULLSAFE_ARROW
                    val member = consumeIdentLike("Expected property or method name")
                    if (match(TokenType.LPAREN)) {
                        val args = parseArgList()
                        expr = Expr.MethodCall(expr, member, args, nullSafe, tok.line)
                    } else {
                        expr = Expr.PropertyAccess(expr, member, nullSafe, tok.line)
                    }
                }
                match(TokenType.DOUBLE_COLON) -> {
                    val className = when (expr) {
                        is Expr.ConstantRef -> expr.name
                        is Expr.Var -> expr.name
                        else -> "self"
                    }
                    val member = consumeIdentLike("Expected static member")
                    if (match(TokenType.LPAREN)) {
                        val args = parseArgList()
                        expr = Expr.StaticCall(className, member, args, tok.line)
                    } else {
                        expr = Expr.StaticAccess(className, member, tok.line)
                    }
                }
                match(TokenType.PLUS_PLUS) || match(TokenType.MINUS_MINUS) -> {
                    expr = Expr.Unary(tok.lexeme, expr, isPrefix = false, line = tok.line)
                }
                else -> break
            }
        }
        return expr
    }

    private fun parseArgList(): List<Expr> {
        val args = mutableListOf<Expr>()
        if (!check(TokenType.RPAREN)) {
            do {
                if (check(TokenType.RPAREN)) break
                args += parseExpression()
            } while (match(TokenType.COMMA))
        }
        consume(TokenType.RPAREN, "Expected ')' after arguments")
        return args
    }

    private fun parsePrimary(): Expr {
        val tok = peek()
        return when (tok.type) {
            TokenType.INT -> {
                advance()
                val num = if (tok.lexeme.startsWith("0x", true)) {
                    tok.lexeme.substring(2).toLongOrNull(16) ?: 0L
                } else {
                    tok.lexeme.toLongOrNull() ?: 0L
                }
                Expr.Literal(PhpInt(num), tok.line)
            }
            TokenType.FLOAT -> {
                advance()
                Expr.Literal(PhpFloat(tok.lexeme.toDoubleOrNull() ?: 0.0), tok.line)
            }
            TokenType.SINGLE_STRING -> {
                advance()
                Expr.Literal(PhpString(tok.lexeme), tok.line)
            }
            TokenType.DOUBLE_STRING -> {
                advance()
                parseInterpolatedString(tok.lexeme, tok.line)
            }
            TokenType.KW_TRUE -> { advance(); Expr.Literal(PhpBool(true), tok.line) }
            TokenType.KW_FALSE -> { advance(); Expr.Literal(PhpBool(false), tok.line) }
            TokenType.KW_NULL -> { advance(); Expr.Literal(PhpNull, tok.line) }
            TokenType.VAR -> {
                advance()
                Expr.Var(tok.lexeme, tok.line)
            }
            TokenType.DOLLAR -> {
                advance()
                if (match(TokenType.LBRACE)) {
                    val inner = parseExpression()
                    consume(TokenType.RBRACE, "Expected '}'")
                    Expr.DynamicVar(inner, tok.line)
                } else {
                    Expr.DynamicVar(parseUnary(), tok.line)
                }
            }
            TokenType.LPAREN -> {
                advance()
                val inner = parseExpression()
                consume(TokenType.RPAREN, "Expected ')'")
                inner
            }
            TokenType.LBRACKET -> {
                advance()
                parseArrayElements(TokenType.RBRACKET, tok.line)
            }
            TokenType.KW_ARRAY -> {
                advance()
                consume(TokenType.LPAREN, "Expected '(' after array")
                parseArrayElements(TokenType.RPAREN, tok.line)
            }
            TokenType.KW_NEW -> {
                advance()
                val cls = consumeIdentLike("Expected class name after new")
                val args = if (match(TokenType.LPAREN)) parseArgList() else emptyList()
                Expr.NewInstance(cls, args, tok.line)
            }
            TokenType.KW_FUNCTION -> {
                advance()
                val params = parseParamList()
                val useVars = mutableListOf<String>()
                if (match(TokenType.KW_USE)) {
                    consume(TokenType.LPAREN, "Expected '(' after use")
                    do {
                        match(TokenType.BIT_AND)
                        useVars += consume(TokenType.VAR, "Expected variable in use()").lexeme
                    } while (match(TokenType.COMMA))
                    consume(TokenType.RPAREN, "Expected ')'")
                }
                if (match(TokenType.COLON)) skipTypeHint()
                consume(TokenType.LBRACE, "Expected '{'")
                val body = parseBodyUntil(TokenType.RBRACE)
                consume(TokenType.RBRACE, "Expected '}'")
                Expr.ClosureExpr(params, useVars, body, tok.line)
            }
            TokenType.KW_FN -> {
                advance()
                val params = parseParamList()
                if (match(TokenType.COLON)) skipTypeHint()
                consume(TokenType.DOUBLE_ARROW, "Expected '=>' in arrow function")
                val bodyExpr = parseExpression()
                Expr.ClosureExpr(params, emptyList(), listOf(Stmt.Return(bodyExpr, tok.line)), tok.line)
            }
            TokenType.KW_ISSET -> {
                advance()
                consume(TokenType.LPAREN, "Expected '(' after isset")
                val targets = mutableListOf<Expr>()
                do { targets += parseExpression() } while (match(TokenType.COMMA))
                consume(TokenType.RPAREN, "Expected ')'")
                Expr.IssetExpr(targets, tok.line)
            }
            TokenType.KW_EMPTY -> {
                advance()
                consume(TokenType.LPAREN, "Expected '(' after empty")
                val target = parseExpression()
                consume(TokenType.RPAREN, "Expected ')'")
                Expr.EmptyExpr(target, tok.line)
            }
            TokenType.KW_PRINT -> {
                advance()
                Expr.Call(Expr.ConstantRef("print", tok.line), listOf(parseUnary()), tok.line)
            }
            TokenType.KW_DIE, TokenType.KW_EXIT -> {
                advance()
                val arg = if (match(TokenType.LPAREN)) {
                    val e = if (!check(TokenType.RPAREN)) parseExpression() else null
                    consume(TokenType.RPAREN, "Expected ')'")
                    e
                } else null
                Expr.ExitExpr(arg, tok.line)
            }
            TokenType.KW_REQUIRE, TokenType.KW_REQUIRE_ONCE, TokenType.KW_INCLUDE, TokenType.KW_INCLUDE_ONCE -> {
                val isReq = tok.type == TokenType.KW_REQUIRE || tok.type == TokenType.KW_REQUIRE_ONCE
                val isOnce = tok.type == TokenType.KW_REQUIRE_ONCE || tok.type == TokenType.KW_INCLUDE_ONCE
                advance()
                Expr.IncludeExpr(parseUnary(), isReq, isOnce, tok.line)
            }
            TokenType.KW_MATCH -> parseMatchExpr()
            TokenType.KW_STATIC -> {
                advance()
                Expr.ConstantRef("static", tok.line)
            }
            TokenType.IDENT -> {
                advance()
                val upper = tok.lexeme.uppercase()
                when (upper) {
                    "__DIR__", "__FILE__", "__LINE__", "__FUNCTION__", "__CLASS__" ->
                        Expr.MagicConst(upper, tok.line)
                    else -> Expr.ConstantRef(tok.lexeme, tok.line)
                }
            }
            else -> throw PhpParseException("Unexpected token '${tok.lexeme}'", fileName, tok.line)
        }
    }

    private fun parseArrayElements(endToken: TokenType, line: Int): Expr.ArrayLiteral {
        val elems = mutableListOf<ArrayElement>()
        while (!check(endToken) && !isAtEnd()) {
            val isSpread = match(TokenType.SPREAD)
            val first = parseExpression()
            if (!isSpread && match(TokenType.DOUBLE_ARROW)) {
                val value = parseExpression()
                elems += ArrayElement(first, value, false)
            } else {
                elems += ArrayElement(null, first, isSpread)
            }
            if (!match(TokenType.COMMA)) break
        }
        consume(endToken, "Expected closing bracket in array")
        return Expr.ArrayLiteral(elems, line)
    }

    private fun parseMatchExpr(): Expr {
        val line = advance().line
        consume(TokenType.LPAREN, "Expected '(' after match")
        val subject = parseExpression()
        consume(TokenType.RPAREN, "Expected ')'")
        consume(TokenType.LBRACE, "Expected '{'")
        val arms = mutableListOf<MatchArm>()
        while (!check(TokenType.RBRACE) && !isAtEnd()) {
            val conditions = if (match(TokenType.KW_DEFAULT)) {
                null
            } else {
                val conds = mutableListOf<Expr>()
                do { conds += parseExpression() } while (match(TokenType.COMMA))
                conds
            }
            consume(TokenType.DOUBLE_ARROW, "Expected '=>' in match arm")
            val res = parseExpression()
            arms += MatchArm(conditions, res)
            if (!match(TokenType.COMMA)) break
        }
        consume(TokenType.RBRACE, "Expected '}'")
        return Expr.MatchExpr(subject, arms, line)
    }

    private fun parseInterpolatedString(raw: String, line: Int): Expr {
        if (!raw.contains('$')) {
            return Expr.Literal(PhpString(raw), line)
        }
        val parts = mutableListOf<Expr>()
        val literal = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length && raw[i + 1] == '$') {
                literal.append('$')
                i += 2
                continue
            }
            if (ch == '{' && i + 1 < raw.length && raw[i + 1] == '$') {
                if (literal.isNotEmpty()) {
                    parts += Expr.Literal(PhpString(literal.toString()), line)
                    literal.clear()
                }
                var depth = 1
                val start = i + 1
                var j = start
                while (j < raw.length && depth > 0) {
                    if (raw[j] == '{') depth++
                    else if (raw[j] == '}') depth--
                    if (depth > 0) j++
                }
                val subCode = raw.substring(start, j)
                val subTokens = PhpLexer(subCode, fileName).tokenize(startInPhp = true)
                parts += PhpParser(subTokens, fileName).parseExpression()
                i = j + 1
                continue
            }
            if (ch == '$' && i + 1 < raw.length && (raw[i + 1].isLetter() || raw[i + 1] == '_')) {
                if (literal.isNotEmpty()) {
                    parts += Expr.Literal(PhpString(literal.toString()), line)
                    literal.clear()
                }
                var j = i + 1
                while (j < raw.length && (raw[j].isLetterOrDigit() || raw[j] == '_')) j++
                var expr: Expr = Expr.Var(raw.substring(i + 1, j), line)
                if (j + 1 < raw.length && raw[j] == '-' && raw[j + 1] == '>') {
                    j += 2
                    val propStart = j
                    while (j < raw.length && (raw[j].isLetterOrDigit() || raw[j] == '_')) j++
                    if (j > propStart) {
                        expr = Expr.PropertyAccess(expr, raw.substring(propStart, j), false, line)
                    }
                }
                parts += expr
                i = j
                continue
            }
            literal.append(ch)
            i++
        }
        if (literal.isNotEmpty()) {
            parts += Expr.Literal(PhpString(literal.toString()), line)
        }
        return if (parts.size == 1) parts[0] else Expr.TemplateString(parts, line)
    }

    private fun consumeSemicolonOrCloseTag() {
        if (match(TokenType.SEMI)) return
        if (check(TokenType.INLINE_HTML) || check(TokenType.RBRACE) || isAtEnd()) return
        val tok = peek()
        throw PhpParseException("Expected ';' before '${tok.lexeme}'", fileName, tok.line)
    }

    private fun consumeIdentLike(msg: String): String {
        val tok = peek()
        if (tok.type == TokenType.IDENT || tok.type.name.startsWith("KW_")) {
            advance()
            return tok.lexeme
        }
        throw PhpParseException(msg, fileName, tok.line)
    }

    private fun match(type: TokenType): Boolean {
        if (check(type)) {
            advance()
            return true
        }
        return false
    }

    private fun consume(type: TokenType, msg: String): Token {
        if (check(type)) return advance()
        val tok = peek()
        throw PhpParseException("$msg (found '${tok.lexeme}')", fileName, tok.line)
    }

    private fun check(type: TokenType): Boolean = peek().type == type
    private fun isAtEnd(): Boolean = peek().type == TokenType.EOF
    private fun peek(): Token = tokens[idx]
    private fun peekNext(): Token = tokens.getOrElse(idx + 1) { tokens.last() }
    private fun previous(): Token = tokens[(idx - 1).coerceAtLeast(0)]
    private fun advance(): Token {
        val t = tokens[idx]
        if (idx < tokens.size - 1) idx++
        return t
    }
}
