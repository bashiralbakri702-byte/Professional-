package com.example.php.engine

enum class TokenType {
    INLINE_HTML,
    OPEN_ECHO_TAG,
    IDENT,
    VAR,
    INT,
    FLOAT,
    SINGLE_STRING,
    DOUBLE_STRING,
    EOF,

    // Keywords
    KW_IF, KW_ELSE, KW_ELSEIF, KW_ENDIF,
    KW_WHILE, KW_ENDWHILE, KW_DO,
    KW_FOR, KW_ENDFOR, KW_FOREACH, KW_ENDFOREACH, KW_AS,
    KW_SWITCH, KW_CASE, KW_DEFAULT, KW_ENDSWITCH, KW_MATCH,
    KW_BREAK, KW_CONTINUE, KW_RETURN,
    KW_FUNCTION, KW_FN, KW_USE,
    KW_CLASS, KW_EXTENDS, KW_IMPLEMENTS, KW_INTERFACE,
    KW_PUBLIC, KW_PRIVATE, KW_PROTECTED, KW_STATIC, KW_CONST,
    KW_NEW, KW_THROW, KW_TRY, KW_CATCH, KW_FINALLY,
    KW_ECHO, KW_PRINT, KW_GLOBAL,
    KW_REQUIRE, KW_REQUIRE_ONCE, KW_INCLUDE, KW_INCLUDE_ONCE,
    KW_ISSET, KW_UNSET, KW_EMPTY, KW_DIE, KW_EXIT,
    KW_ARRAY, KW_LIST, KW_TRUE, KW_FALSE, KW_NULL,
    KW_AND, KW_OR, KW_XOR, KW_INSTANCEOF, KW_NAMESPACE, KW_DECLARE,

    // Symbols & Operators
    LPAREN, RPAREN, LBRACE, RBRACE, LBRACKET, RBRACKET,
    SEMI, COMMA, DOT, COLON, QUESTION, AT, DOLLAR,
    ARROW, NULLSAFE_ARROW, DOUBLE_ARROW, DOUBLE_COLON, SPREAD,
    ASSIGN, PLUS_ASSIGN, MINUS_ASSIGN, MUL_ASSIGN, DIV_ASSIGN, MOD_ASSIGN, DOT_ASSIGN, COALESCE_ASSIGN,
    EQ, STRICT_EQ, NEQ, STRICT_NEQ, SPACESHIP, LT, LTE, GT, GTE,
    COALESCE, PLUS, MINUS, MUL, DIV, MOD, POW,
    PLUS_PLUS, MINUS_MINUS,
    AND_AND, OR_OR, BANG,
    BIT_AND, BIT_OR, BIT_XOR, BIT_NOT, SHL, SHR,
}

data class Token(
    val type: TokenType,
    val lexeme: String,
    val line: Int,
)

class PhpLexer(
    private val source: String,
    private val fileName: String,
) {
    private var pos = 0
    private var line = 1
    private var inPhp = false

    companion object {
        private val KEYWORDS = mapOf(
            "if" to TokenType.KW_IF,
            "else" to TokenType.KW_ELSE,
            "elseif" to TokenType.KW_ELSEIF,
            "endif" to TokenType.KW_ENDIF,
            "while" to TokenType.KW_WHILE,
            "endwhile" to TokenType.KW_ENDWHILE,
            "do" to TokenType.KW_DO,
            "for" to TokenType.KW_FOR,
            "endfor" to TokenType.KW_ENDFOR,
            "foreach" to TokenType.KW_FOREACH,
            "endforeach" to TokenType.KW_ENDFOREACH,
            "as" to TokenType.KW_AS,
            "switch" to TokenType.KW_SWITCH,
            "case" to TokenType.KW_CASE,
            "default" to TokenType.KW_DEFAULT,
            "endswitch" to TokenType.KW_ENDSWITCH,
            "match" to TokenType.KW_MATCH,
            "break" to TokenType.KW_BREAK,
            "continue" to TokenType.KW_CONTINUE,
            "return" to TokenType.KW_RETURN,
            "function" to TokenType.KW_FUNCTION,
            "fn" to TokenType.KW_FN,
            "use" to TokenType.KW_USE,
            "class" to TokenType.KW_CLASS,
            "extends" to TokenType.KW_EXTENDS,
            "implements" to TokenType.KW_IMPLEMENTS,
            "interface" to TokenType.KW_INTERFACE,
            "public" to TokenType.KW_PUBLIC,
            "private" to TokenType.KW_PRIVATE,
            "protected" to TokenType.KW_PROTECTED,
            "static" to TokenType.KW_STATIC,
            "const" to TokenType.KW_CONST,
            "new" to TokenType.KW_NEW,
            "throw" to TokenType.KW_THROW,
            "try" to TokenType.KW_TRY,
            "catch" to TokenType.KW_CATCH,
            "finally" to TokenType.KW_FINALLY,
            "echo" to TokenType.KW_ECHO,
            "print" to TokenType.KW_PRINT,
            "global" to TokenType.KW_GLOBAL,
            "require" to TokenType.KW_REQUIRE,
            "require_once" to TokenType.KW_REQUIRE_ONCE,
            "include" to TokenType.KW_INCLUDE,
            "include_once" to TokenType.KW_INCLUDE_ONCE,
            "isset" to TokenType.KW_ISSET,
            "unset" to TokenType.KW_UNSET,
            "empty" to TokenType.KW_EMPTY,
            "die" to TokenType.KW_DIE,
            "exit" to TokenType.KW_EXIT,
            "array" to TokenType.KW_ARRAY,
            "list" to TokenType.KW_LIST,
            "true" to TokenType.KW_TRUE,
            "false" to TokenType.KW_FALSE,
            "null" to TokenType.KW_NULL,
            "and" to TokenType.KW_AND,
            "or" to TokenType.KW_OR,
            "xor" to TokenType.KW_XOR,
            "instanceof" to TokenType.KW_INSTANCEOF,
            "namespace" to TokenType.KW_NAMESPACE,
            "declare" to TokenType.KW_DECLARE,
        )
    }

    fun tokenize(startInPhp: Boolean = false): List<Token> {
        inPhp = startInPhp
        val tokens = mutableListOf<Token>()

        while (pos < source.length) {
            if (!inPhp) {
                val htmlStartLine = line
                val sb = StringBuilder()
                while (pos < source.length) {
                    if (matchPrefix("<?php") && (pos + 5 >= source.length || source[pos + 5].isWhitespace())) {
                        if (sb.isNotEmpty()) tokens += Token(TokenType.INLINE_HTML, sb.toString(), htmlStartLine)
                        advance(5)
                        inPhp = true
                        break
                    } else if (matchPrefix("<?=")) {
                        if (sb.isNotEmpty()) tokens += Token(TokenType.INLINE_HTML, sb.toString(), htmlStartLine)
                        val tagLine = line
                        advance(3)
                        inPhp = true
                        tokens += Token(TokenType.OPEN_ECHO_TAG, "<?=", tagLine)
                        break
                    } else {
                        val ch = source[pos]
                        sb.append(ch)
                        advance(1)
                    }
                }
                if (!inPhp && sb.isNotEmpty()) {
                    tokens += Token(TokenType.INLINE_HTML, sb.toString(), htmlStartLine)
                }
                continue
            }

            skipWhitespaceAndComments()
            if (pos >= source.length) break

            if (matchPrefix("?>")) {
                advance(2)
                // PHP ignores one immediately following newline after ?>
                if (pos < source.length && source[pos] == '\r') advance(1)
                if (pos < source.length && source[pos] == '\n') advance(1)
                inPhp = false
                continue
            }

            val tokLine = line
            val ch = source[pos]

            when {
                ch == '\'' -> tokens += Token(TokenType.SINGLE_STRING, readSingleQuotedString(), tokLine)
                ch == '"' -> tokens += Token(TokenType.DOUBLE_STRING, readDoubleQuotedString(), tokLine)
                matchPrefix("<<<") -> tokens += readHeredocOrNowdoc(tokLine)
                ch == '$' -> {
                    if (pos + 1 < source.length && isIdentStart(source[pos + 1])) {
                        advance(1)
                        val name = readIdent()
                        tokens += Token(TokenType.VAR, name, tokLine)
                    } else {
                        advance(1)
                        tokens += Token(TokenType.DOLLAR, "$", tokLine)
                    }
                }
                ch.isDigit() || (ch == '.' && pos + 1 < source.length && source[pos + 1].isDigit()) -> {
                    tokens += readNumber(tokLine)
                }
                isIdentStart(ch) -> {
                    val word = readIdent()
                    val kw = KEYWORDS[word.lowercase()]
                    if (kw != null) {
                        tokens += Token(kw, word, tokLine)
                    } else {
                        tokens += Token(TokenType.IDENT, word, tokLine)
                    }
                }
                else -> tokens += readOperator(tokLine)
            }
        }

        tokens += Token(TokenType.EOF, "", line)
        return tokens
    }

    private fun skipWhitespaceAndComments() {
        while (pos < source.length) {
            val ch = source[pos]
            when {
                ch.isWhitespace() -> advance(1)
                matchPrefix("//") || ch == '#' -> {
                    while (pos < source.length && source[pos] != '\n' && !matchPrefix("?>")) {
                        advance(1)
                    }
                }
                matchPrefix("/*") -> {
                    val startLine = line
                    advance(2)
                    while (pos < source.length && !matchPrefix("*/")) {
                        advance(1)
                    }
                    if (pos >= source.length) {
                        throw PhpParseException("Unterminated block comment", fileName, startLine)
                    }
                    advance(2)
                }
                else -> return
            }
        }
    }

    private fun readSingleQuotedString(): String {
        val startLine = line
        advance(1) // '
        val sb = StringBuilder()
        while (pos < source.length) {
            val ch = source[pos]
            if (ch == '\\' && pos + 1 < source.length) {
                val next = source[pos + 1]
                if (next == '\'' || next == '\\') {
                    sb.append(next)
                    advance(2)
                    continue
                }
            }
            if (ch == '\'') {
                advance(1)
                return sb.toString()
            }
            sb.append(ch)
            advance(1)
        }
        throw PhpParseException("Unterminated single-quoted string", fileName, startLine)
    }

    private fun readDoubleQuotedString(): String {
        val startLine = line
        advance(1) // "
        val sb = StringBuilder()
        var braceDepth = 0
        while (pos < source.length) {
            val ch = source[pos]
            if (ch == '\\' && pos + 1 < source.length) {
                val next = source[pos + 1]
                when (next) {
                    'n' -> { sb.append('\n'); advance(2) }
                    'r' -> { sb.append('\r'); advance(2) }
                    't' -> { sb.append('\t'); advance(2) }
                    '\\' -> { sb.append('\\'); advance(2) }
                    '"' -> { sb.append('"'); advance(2) }
                    '$' -> { sb.append("\\\$"); advance(2) } // preserve escaped $ for template parser
                    else -> { sb.append(ch).append(next); advance(2) }
                }
                continue
            }
            if (ch == '{' && pos + 1 < source.length && source[pos + 1] == '$') {
                braceDepth++
                sb.append(ch)
                advance(1)
                continue
            }
            if (braceDepth > 0) {
                if (ch == '{') braceDepth++
                else if (ch == '}') braceDepth--
                sb.append(ch)
                advance(1)
                continue
            }
            if (ch == '"') {
                advance(1)
                return sb.toString()
            }
            sb.append(ch)
            advance(1)
        }
        throw PhpParseException("Unterminated double-quoted string", fileName, startLine)
    }

    private fun readHeredocOrNowdoc(tokLine: Int): Token {
        advance(3) // <<<
        while (pos < source.length && (source[pos] == ' ' || source[pos] == '\t')) advance(1)
        val isNowdoc = pos < source.length && source[pos] == '\''
        if (isNowdoc) advance(1)
        else if (pos < source.length && source[pos] == '"') advance(1)
        val tag = readIdent()
        if (pos < source.length && (source[pos] == '\'' || source[pos] == '"')) advance(1)
        while (pos < source.length && source[pos] != '\n') advance(1)
        if (pos < source.length) advance(1)

        val sb = StringBuilder()
        while (pos < source.length) {
            val lineStart = pos
            val lineEnd = source.indexOf('\n', pos).let { if (it == -1) source.length else it }
            val currentLine = source.substring(lineStart, lineEnd).trimEnd('\r')
            val trimmed = currentLine.trimStart()
            if (trimmed == tag || trimmed == "$tag;") {
                pos = lineStart + currentLine.indexOf(tag) + tag.length
                return Token(if (isNowdoc) TokenType.SINGLE_STRING else TokenType.DOUBLE_STRING, sb.toString(), tokLine)
            }
            sb.append(currentLine)
            pos = lineEnd
            if (pos < source.length && source[pos] == '\n') {
                sb.append('\n')
                line++
                pos++
            }
        }
        throw PhpParseException("Unterminated heredoc '$tag'", fileName, tokLine)
    }

    private fun readNumber(tokLine: Int): Token {
        val sb = StringBuilder()
        if (matchPrefix("0x") || matchPrefix("0X")) {
            sb.append("0x")
            advance(2)
            while (pos < source.length && (source[pos].isDigit() || source[pos] in 'a'..'f' || source[pos] in 'A'..'F' || source[pos] == '_')) {
                if (source[pos] != '_') sb.append(source[pos])
                advance(1)
            }
            return Token(TokenType.INT, sb.toString(), tokLine)
        }
        var isFloat = false
        while (pos < source.length) {
            val c = source[pos]
            if (c.isDigit()) {
                sb.append(c); advance(1)
            } else if (c == '_') {
                advance(1)
            } else if (c == '.' && !isFloat && pos + 1 < source.length && source[pos + 1].isDigit()) {
                isFloat = true
                sb.append(c); advance(1)
            } else if ((c == 'e' || c == 'E') && !sb.contains('e', true)) {
                isFloat = true
                sb.append(c); advance(1)
                if (pos < source.length && (source[pos] == '+' || source[pos] == '-')) {
                    sb.append(source[pos]); advance(1)
                }
            } else {
                break
            }
        }
        return Token(if (isFloat) TokenType.FLOAT else TokenType.INT, sb.toString(), tokLine)
    }

    private fun readIdent(): String {
        val start = pos
        while (pos < source.length && isIdentPart(source[pos])) {
            advance(1)
        }
        return source.substring(start, pos)
    }

    private fun readOperator(tokLine: Int): Token {
        val threeChar = when {
            matchPrefix("===") -> TokenType.STRICT_EQ
            matchPrefix("!==") -> TokenType.STRICT_NEQ
            matchPrefix("<=>") -> TokenType.SPACESHIP
            matchPrefix("??=") -> TokenType.COALESCE_ASSIGN
            matchPrefix("...") -> TokenType.SPREAD
            matchPrefix("?->") -> TokenType.NULLSAFE_ARROW
            else -> null
        }
        if (threeChar != null) {
            val lex = source.substring(pos, pos + 3)
            advance(3)
            return Token(threeChar, lex, tokLine)
        }

        val twoChar = when {
            matchPrefix("==") -> TokenType.EQ
            matchPrefix("!=") || matchPrefix("<>") -> TokenType.NEQ
            matchPrefix("<=") -> TokenType.LTE
            matchPrefix(">=") -> TokenType.GTE
            matchPrefix("&&") -> TokenType.AND_AND
            matchPrefix("||") -> TokenType.OR_OR
            matchPrefix("??") -> TokenType.COALESCE
            matchPrefix("**") -> TokenType.POW
            matchPrefix("++") -> TokenType.PLUS_PLUS
            matchPrefix("--") -> TokenType.MINUS_MINUS
            matchPrefix("+=") -> TokenType.PLUS_ASSIGN
            matchPrefix("-=") -> TokenType.MINUS_ASSIGN
            matchPrefix("*=") -> TokenType.MUL_ASSIGN
            matchPrefix("/=") -> TokenType.DIV_ASSIGN
            matchPrefix("%=") -> TokenType.MOD_ASSIGN
            matchPrefix(".=") -> TokenType.DOT_ASSIGN
            matchPrefix("->") -> TokenType.ARROW
            matchPrefix("=>") -> TokenType.DOUBLE_ARROW
            matchPrefix("::") -> TokenType.DOUBLE_COLON
            matchPrefix("<<") -> TokenType.SHL
            matchPrefix(">>") -> TokenType.SHR
            else -> null
        }
        if (twoChar != null) {
            val lex = source.substring(pos, pos + 2)
            advance(2)
            return Token(twoChar, lex, tokLine)
        }

        val ch = source[pos]
        advance(1)
        val oneType = when (ch) {
            '(' -> TokenType.LPAREN
            ')' -> TokenType.RPAREN
            '{' -> TokenType.LBRACE
            '}' -> TokenType.RBRACE
            '[' -> TokenType.LBRACKET
            ']' -> TokenType.RBRACKET
            ';' -> TokenType.SEMI
            ',' -> TokenType.COMMA
            '.' -> TokenType.DOT
            ':' -> TokenType.COLON
            '?' -> TokenType.QUESTION
            '@' -> TokenType.AT
            '=' -> TokenType.ASSIGN
            '<' -> TokenType.LT
            '>' -> TokenType.GT
            '+' -> TokenType.PLUS
            '-' -> TokenType.MINUS
            '*' -> TokenType.MUL
            '/' -> TokenType.DIV
            '%' -> TokenType.MOD
            '!' -> TokenType.BANG
            '&' -> TokenType.BIT_AND
            '|' -> TokenType.BIT_OR
            '^' -> TokenType.BIT_XOR
            '~' -> TokenType.BIT_NOT
            '\\' -> TokenType.IDENT // namespace separator fallback
            else -> throw PhpParseException("Unexpected character '$ch'", fileName, tokLine)
        }
        return Token(oneType, ch.toString(), tokLine)
    }

    private fun matchPrefix(s: String): Boolean = source.regionMatches(pos, s, 0, s.length)

    private fun advance(count: Int) {
        for (i in 0 until count) {
            if (pos < source.length) {
                if (source[pos] == '\n') line++
                pos++
            }
        }
    }

    private fun isIdentStart(c: Char): Boolean = c.isLetter() || c == '_' || c.code >= 0x80
    private fun isIdentPart(c: Char): Boolean = c.isLetterOrDigit() || c == '_' || c.code >= 0x80
}
