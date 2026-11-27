package com.example.ui.editor

enum class SnippetCategory(val label: String) {
    PHP("PHP & PDO"),
    HTML("HTML5"),
    CSS("CSS3"),
    JAVASCRIPT("JavaScript"),
    SQL("SQLite SQL"),
    EMMET("Emmet"),
}

data class CodeSnippetItem(
    val id: String,
    val prefix: String,
    val title: String,
    val description: String,
    val category: SnippetCategory,
    val body: String, // Use $0 to mark final cursor position
)

data class SnippetExpansion(
    val text: String,
    val cursorOffsetInText: Int,
)

object VsCodeSnippetLibrary {
    private const val D = "$"
    private const val CURSOR = "\${CURSOR}"

    val allSnippets: List<CodeSnippetItem> = listOf(
        // --- PHP & PDO Snippets ---
        CodeSnippetItem(
            id = "php_tag",
            prefix = "php",
            title = "كتلة PHP كاملة",
            description = "فتح كتلة كود PHP جديدة",
            category = SnippetCategory.PHP,
            body = "<?php\n$CURSOR\n",
        ),
        CodeSnippetItem(
            id = "php_echo",
            prefix = "phpe",
            title = "طباعة مختصرة آمنة",
            description = "طباعة متغير مع حماية htmlspecialchars",
            category = SnippetCategory.PHP,
            body = "<?= htmlspecialchars(${D}$CURSOR) ?>",
        ),
        CodeSnippetItem(
            id = "php_fn",
            prefix = "fn",
            title = "دالة PHP",
            description = "تعريف دالة جديدة بمعاملات وقيمة مرجعة",
            category = SnippetCategory.PHP,
            body = "function ${CURSOR}myFunction(${D}param) {\n    return ${D}param;\n}",
        ),
        CodeSnippetItem(
            id = "php_class",
            prefix = "cls",
            title = "صنف Class مع باني",
            description = "تعريف كلاس PHP مع __construct",
            category = SnippetCategory.PHP,
            body = "class ${CURSOR}MyClass {\n    public function __construct(private string ${D}name) {}\n\n    public function getName(): string {\n        return ${D}this->name;\n    }\n}",
        ),
        CodeSnippetItem(
            id = "php_foreach",
            prefix = "foreach",
            title = "حلقة foreach",
            description = "التكرار على عناصر مصفوفة بمفتاح وقيمة",
            category = SnippetCategory.PHP,
            body = "foreach (${D}${CURSOR}items as ${D}key => ${D}item) {\n    \n}",
        ),
        CodeSnippetItem(
            id = "php_if",
            prefix = "ife",
            title = "شرط if / else",
            description = "بنية شرطية كاملة",
            category = SnippetCategory.PHP,
            body = "if (${CURSOR}true) {\n    \n} else {\n    \n}",
        ),
        CodeSnippetItem(
            id = "php_try",
            prefix = "try",
            title = "معالجة أخطاء try/catch",
            description = "التقاط الاستثناءات وطباعة رسالة الخطأ",
            category = SnippetCategory.PHP,
            body = "try {\n    $CURSOR\n} catch (Exception ${D}e) {\n    error_log(${D}e->getMessage());\n}",
        ),
        CodeSnippetItem(
            id = "php_pdo",
            prefix = "pdo",
            title = "اتصال SQLite PDO",
            description = "إنشاء كائن اتصال PDO بقاعدة بيانات SQLite محلية",
            category = SnippetCategory.PHP,
            body = "${D}pdo = new PDO('sqlite:' . __DIR__ . '/${CURSOR}app.db');\n${D}pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);",
        ),
        CodeSnippetItem(
            id = "php_pdosel",
            prefix = "pdosel",
            title = "استعلام SELECT عبر PDO",
            description = "جلب السجلات بأمان عبر prepare وfetchAll",
            category = SnippetCategory.PHP,
            body = "${D}stmt = ${D}pdo->prepare('SELECT * FROM ${CURSOR}users WHERE id = :id');\n${D}stmt->execute([':id' => ${D}id]);\n${D}rows = ${D}stmt->fetchAll(PDO::FETCH_ASSOC);",
        ),
        CodeSnippetItem(
            id = "php_pdoins",
            prefix = "pdoins",
            title = "إدراج INSERT عبر PDO",
            description = "إدخال صف جديد بمعاملات آمنة",
            category = SnippetCategory.PHP,
            body = "${D}stmt = ${D}pdo->prepare('INSERT INTO ${CURSOR}items (title) VALUES (:title)');\n${D}stmt->execute([':title' => ${D}title]);",
        ),
        CodeSnippetItem(
            id = "php_json",
            prefix = "json",
            title = "استجابة JSON API",
            description = "إرسال ترويسة JSON وترميز مصفوفة بالعربية",
            category = SnippetCategory.PHP,
            body = "header('Content-Type: application/json; charset=utf-8');\necho json_encode(['ok' => true, 'data' => ${CURSOR}[]], JSON_UNESCAPED_UNICODE | JSON_PRETTY_PRINT);",
        ),
        CodeSnippetItem(
            id = "php_post",
            prefix = "post",
            title = "معالجة طلب POST",
            description = "التحقق من POST وقراءة الحقول",
            category = SnippetCategory.PHP,
            body = "if (${D}_SERVER['REQUEST_METHOD'] === 'POST') {\n    ${D}value = trim(${D}_POST['${CURSOR}field'] ?? '');\n}",
        ),
        CodeSnippetItem(
            id = "php_sess",
            prefix = "sess",
            title = "بدء جلسة PHP",
            description = "تهيئة الجلسة وقراءة قيمة محفوظة",
            category = SnippetCategory.PHP,
            body = "session_start();\n${D}user = ${D}_SESSION['${CURSOR}user'] ?? null;",
        ),
        CodeSnippetItem(
            id = "php_route",
            prefix = "route",
            title = "موجّه مسارات PHP بسيط",
            description = "توزيع المسارات عبر match على REQUEST_URI",
            category = SnippetCategory.PHP,
            body = "${D}path = parse_url(${D}_SERVER['REQUEST_URI'], PHP_URL_PATH);\nswitch (${D}path) {\n    case '/':\n        ${CURSOR}echo 'Home';\n        break;\n    default:\n        http_response_code(404);\n        echo '404 Not Found';\n}",
        ),

        // --- HTML5 Snippets ---
        CodeSnippetItem(
            id = "html_5",
            prefix = "!",
            title = "هيكل صفحة HTML5 عربية",
            description = "قالب HTML5 كامل مع RTL وviewport وملف CSS/JS",
            category = SnippetCategory.HTML,
            body = """<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>${CURSOR}صفحة جديدة</title>
    <link rel="stylesheet" href="style.css">
</head>
<body>
    <main class="container">
        <h1>مرحباً بالعالم</h1>
    </main>
    <script src="app.js"></script>
</body>
</html>""",
        ),
        CodeSnippetItem(
            id = "html_link_css",
            prefix = "link:css",
            title = "ربط ملف CSS",
            description = "وسم استيراد ورقة أنماط خارجية",
            category = SnippetCategory.HTML,
            body = "<link rel=\"stylesheet\" href=\"${CURSOR}style.css\">",
        ),
        CodeSnippetItem(
            id = "html_script_src",
            prefix = "script:src",
            title = "ربط ملف JavaScript",
            description = "استدعاء ملف سكريبت خارجي مع defer",
            category = SnippetCategory.HTML,
            body = "<script src=\"${CURSOR}app.js\" defer></script>",
        ),
        CodeSnippetItem(
            id = "html_form",
            prefix = "form",
            title = "نموذج POST متكامل",
            description = "نموذج إدخال مع حقل وزر إرسال",
            category = SnippetCategory.HTML,
            body = "<form method=\"POST\" action=\"${CURSOR}\">\n    <label for=\"name\">الاسم</label>\n    <input id=\"name\" name=\"name\" type=\"text\" required>\n    <button type=\"submit\">إرسال</button>\n</form>",
        ),
        CodeSnippetItem(
            id = "html_nav",
            prefix = "nav",
            title = "شريط تنقل Navbar",
            description = "شريط علوي بشعار وقائمة روابط",
            category = SnippetCategory.HTML,
            body = "<nav class=\"navbar\">\n    <a class=\"brand\" href=\"/\">${CURSOR}موقعي</a>\n    <ul class=\"nav-links\">\n        <li><a href=\"#home\">الرئيسية</a></li>\n        <li><a href=\"#about\">عن المشروع</a></li>\n    </ul>\n</nav>",
        ),
        CodeSnippetItem(
            id = "html_card",
            prefix = "card",
            title = "بطاقة محتوى Card",
            description = "بطاقة HTML منظمة بعنوان ووصف وزر",
            category = SnippetCategory.HTML,
            body = "<article class=\"card\">\n    <h3>${CURSOR}عنوان البطاقة</h3>\n    <p>وصف مختصر للمحتوى هنا.</p>\n    <button class=\"btn\">المزيد</button>\n</article>",
        ),
        CodeSnippetItem(
            id = "html_table",
            prefix = "table",
            title = "جدول بيانات HTML",
            description = "جدول برأس وجسم منسق",
            category = SnippetCategory.HTML,
            body = "<table>\n    <thead>\n        <tr>\n            <th>${CURSOR}العمود 1</th>\n            <th>العمود 2</th>\n        </tr>\n    </thead>\n    <tbody>\n        <tr>\n            <td>قيمة 1</td>\n            <td>قيمة 2</td>\n        </tr>\n    </tbody>\n</table>",
        ),
        CodeSnippetItem(
            id = "html_php_foreach",
            prefix = "phpfor",
            title = "قالب foreach داخل HTML",
            description = "تكرار عناصر PHP داخل قالب HTML",
            category = SnippetCategory.HTML,
            body = "<?php foreach (${D}${CURSOR}items as ${D}item): ?>\n    <div><?= htmlspecialchars(${D}item) ?></div>\n<?php endforeach; ?>",
        ),

        // --- CSS3 Snippets ---
        CodeSnippetItem(
            id = "css_reset",
            prefix = "reset",
            title = "تصفير CSS حديث",
            description = "تجهيز box-sizing ومتغيرات ألوان داكنة",
            category = SnippetCategory.CSS,
            body = "* {\n    box-sizing: border-box;\n    margin: 0;\n    padding: 0;\n}\n\nbody {\n    font-family: system-ui, -apple-system, sans-serif;\n    background: #0f172a;\n    color: #e2e8f0;\n    line-height: 1.6;\n    $CURSOR\n}",
        ),
        CodeSnippetItem(
            id = "css_flex",
            prefix = "flex",
            title = "تخطيط Flexbox",
            description = "محاذاة مرنة أفقية مع فجوة",
            category = SnippetCategory.CSS,
            body = "display: flex;\nalign-items: center;\njustify-content: ${CURSOR}space-between;\ngap: 12px;",
        ),
        CodeSnippetItem(
            id = "css_center",
            prefix = "center",
            title = "توسيط كامل Grid",
            description = "توسيط العنصر أفقياً وعمودياً",
            category = SnippetCategory.CSS,
            body = "display: grid;\nplace-items: center;\n$CURSOR",
        ),
        CodeSnippetItem(
            id = "css_grid",
            prefix = "grid",
            title = "شبكة متجاوبة CSS Grid",
            description = "أعمدة متجاوبة تلقائياً حسب عرض الشاشة",
            category = SnippetCategory.CSS,
            body = "display: grid;\ngrid-template-columns: repeat(auto-fit, minmax(${CURSOR}240px, 1fr));\ngap: 16px;",
        ),
        CodeSnippetItem(
            id = "css_vars",
            prefix = "vars",
            title = "متغيرات :root",
            description = "تعريف لوحة ألوان CSS Custom Properties",
            category = SnippetCategory.CSS,
            body = ":root {\n    --bg: #0f172a;\n    --surface: #1e293b;\n    --primary: #6366f1;\n    --text: #f8fafc;\n    $CURSOR\n}",
        ),
        CodeSnippetItem(
            id = "css_media",
            prefix = "media",
            title = "استعلام شاشة متجاوب",
            description = "Media Query للهواتف",
            category = SnippetCategory.CSS,
            body = "@media (max-width: ${CURSOR}768px) {\n    \n}",
        ),
        CodeSnippetItem(
            id = "css_glass",
            prefix = "glass",
            title = "بطاقة زجاجية Glassmorphism",
            description = "تأثير شفافية مع تمويه خلفية وحد ناعم",
            category = SnippetCategory.CSS,
            body = "background: rgba(30, 41, 59, 0.72);\nbackdrop-filter: blur(12px);\nborder: 1px solid rgba(148, 163, 184, 0.2);\nborder-radius: 16px;\n$CURSOR",
        ),

        // --- JavaScript (ES6+ / DOM) Snippets ---
        CodeSnippetItem(
            id = "js_clg",
            prefix = "clg",
            title = "طباعة في الكونسول",
            description = "console.log السريع",
            category = SnippetCategory.JAVASCRIPT,
            body = "console.log(${CURSOR});",
        ),
        CodeSnippetItem(
            id = "js_qs",
            prefix = "qs",
            title = "تحديد عنصر DOM",
            description = "document.querySelector",
            category = SnippetCategory.JAVASCRIPT,
            body = "const el = document.querySelector('${CURSOR}.selector');",
        ),
        CodeSnippetItem(
            id = "js_ael",
            prefix = "ael",
            title = "مستمع حدث EventListener",
            description = "ربط حدث نقر أو إرسال بعنصر",
            category = SnippetCategory.JAVASCRIPT,
            body = "element.addEventListener('${CURSOR}click', (event) => {\n    \n});",
        ),
        CodeSnippetItem(
            id = "js_dom",
            prefix = "dom",
            title = "جاهزية الصفحة DOMContentLoaded",
            description = "تشغيل الكود فور تحميل عناصر HTML",
            category = SnippetCategory.JAVASCRIPT,
            body = "document.addEventListener('DOMContentLoaded', () => {\n    $CURSOR\n});",
        ),
        CodeSnippetItem(
            id = "js_fetch",
            prefix = "fetch",
            title = "طلب Fetch API (GET)",
            description = "جلب بيانات JSON غير متزامن مع try/catch",
            category = SnippetCategory.JAVASCRIPT,
            body = "async function loadData() {\n    try {\n        const res = await fetch('${CURSOR}/api.php');\n        const data = await res.json();\n        console.log(data);\n    } catch (err) {\n        console.error(err);\n    }\n}",
        ),
        CodeSnippetItem(
            id = "js_fetchp",
            prefix = "fetchp",
            title = "إرسال Fetch POST JSON",
            description = "إرسال بيانات JSON إلى نقطة نهاية PHP",
            category = SnippetCategory.JAVASCRIPT,
            body = "const res = await fetch('${CURSOR}/api.php', {\n    method: 'POST',\n    headers: { 'Content-Type': 'application/json' },\n    body: JSON.stringify({ key: 'value' }),\n});\nconst result = await res.json();",
        ),
        CodeSnippetItem(
            id = "js_afn",
            prefix = "afn",
            title = "دالة سهمية Arrow Function",
            description = "دالة ES6 مختصرة",
            category = SnippetCategory.JAVASCRIPT,
            body = "const ${CURSOR}handler = (item) => {\n    return item;\n};",
        ),
        CodeSnippetItem(
            id = "js_ls",
            prefix = "ls",
            title = "حفظ وقراءة localStorage",
            description = "تخزين كائن JSON محلياً في المتصفح",
            category = SnippetCategory.JAVASCRIPT,
            body = "localStorage.setItem('${CURSOR}key', JSON.stringify(data));\nconst saved = JSON.parse(localStorage.getItem('key') || 'null');",
        ),

        // --- SQLite SQL Snippets ---
        CodeSnippetItem(
            id = "sql_sel",
            prefix = "sel",
            title = "استعلام SELECT",
            description = "جلب الصفوف بترتيب وحد أقصى",
            category = SnippetCategory.SQL,
            body = "SELECT * FROM ${CURSOR}table_name ORDER BY id DESC LIMIT 50;",
        ),
        CodeSnippetItem(
            id = "sql_ctbl",
            prefix = "ctbl",
            title = "إنشاء جدول SQLite",
            description = "بنية CREATE TABLE مع مفتاح تلقائي",
            category = SnippetCategory.SQL,
            body = "CREATE TABLE IF NOT EXISTS ${CURSOR}items (\n    id INTEGER PRIMARY KEY AUTOINCREMENT,\n    title TEXT NOT NULL,\n    created_at TEXT DEFAULT CURRENT_TIMESTAMP\n);",
        ),

        // --- Emmet Reference Examples ---
        CodeSnippetItem(
            id = "emmet_card",
            prefix = "div.card>h2+p",
            title = "بطاقة Emmet مركّبة",
            description = "توليد عنصر div بصنف card وبداخله h2 وp",
            category = SnippetCategory.EMMET,
            body = "<div class=\"card\">\n    <h2>$CURSOR</h2>\n    <p></p>\n</div>",
        ),
        CodeSnippetItem(
            id = "emmet_list",
            prefix = "ul.menu>li.item-$*3",
            title = "قائمة مرقمة Emmet (*3)",
            description = "إنشاء قائمة من 3 عناصر بترقيم تلقائي",
            category = SnippetCategory.EMMET,
            body = "<ul class=\"menu\">\n    <li class=\"item-1\">$CURSOR</li>\n    <li class=\"item-2\"></li>\n    <li class=\"item-3\"></li>\n</ul>",
        ),
    )

    fun snippetsForLanguage(language: CodeLanguage): List<CodeSnippetItem> {
        return when (language) {
            CodeLanguage.PHP -> allSnippets.filter {
                it.category == SnippetCategory.PHP ||
                    it.category == SnippetCategory.HTML ||
                    it.category == SnippetCategory.EMMET
            }
            CodeLanguage.HTML -> allSnippets.filter {
                it.category == SnippetCategory.HTML || it.category == SnippetCategory.EMMET
            }
            CodeLanguage.CSS -> allSnippets.filter { it.category == SnippetCategory.CSS }
            CodeLanguage.JAVASCRIPT -> allSnippets.filter { it.category == SnippetCategory.JAVASCRIPT }
            CodeLanguage.SQL -> allSnippets.filter { it.category == SnippetCategory.SQL }
            else -> allSnippets
        }
    }

    fun resolveExpansion(body: String, baseIndent: String = ""): SnippetExpansion {
        val indented = if (baseIndent.isEmpty()) {
            body
        } else {
            body.lines().mapIndexed { idx, line ->
                if (idx == 0) line else "$baseIndent$line"
            }.joinToString("\n")
        }
        val markerIdx = indented.indexOf(CURSOR)
        return if (markerIdx >= 0) {
            SnippetExpansion(
                text = indented.removeRange(markerIdx, markerIdx + CURSOR.length),
                cursorOffsetInText = markerIdx,
            )
        } else {
            SnippetExpansion(text = indented, cursorOffsetInText = indented.length)
        }
    }
}

object EmmetExpander {

    private val HTML_VOID_TAGS = setOf("img", "input", "br", "hr", "meta", "link", "source", "area", "base", "col", "embed", "wbr")

    private val HTML_KNOWN_TAGS = setOf(
        "div", "span", "p", "a", "h1", "h2", "h3", "h4", "h5", "h6",
        "section", "article", "header", "footer", "main", "nav", "aside",
        "ul", "ol", "li", "form", "input", "button", "label", "select", "option", "textarea",
        "table", "thead", "tbody", "tr", "th", "td", "img", "figure", "figcaption",
        "strong", "em", "small", "code", "pre", "blockquote", "hr", "br", "canvas", "svg",
    )

    private val CSS_ABBREVIATIONS = mapOf(
        "df" to "display: flex;",
        "dg" to "display: grid;",
        "db" to "display: block;",
        "dn" to "display: none;",
        "dib" to "display: inline-block;",
        "jcc" to "justify-content: center;",
        "jcsb" to "justify-content: space-between;",
        "aic" to "align-items: center;",
        "fdc" to "flex-direction: column;",
        "fdr" to "flex-direction: row;",
        "fw" to "flex-wrap: wrap;",
        "m0" to "margin: 0;",
        "ma" to "margin: 0 auto;",
        "p0" to "padding: 0;",
        "w100" to "width: 100%;",
        "h100" to "height: 100%;",
        "tac" to "text-align: center;",
        "tdn" to "text-decoration: none;",
        "cp" to "cursor: pointer;",
        "oh" to "overflow: hidden;",
        "posr" to "position: relative;",
        "posa" to "position: absolute;",
        "posf" to "position: fixed;",
        "bg" to "background: \${CURSOR};",
        "c" to "color: \${CURSOR};",
    )

    fun expand(abbreviation: String, language: CodeLanguage, baseIndent: String = ""): SnippetExpansion? {
        val expr = abbreviation.trim()
        if (expr.isEmpty() || expr.contains(' ')) return null

        // 1. Exact snippet match for current language
        val exactSnippet = VsCodeSnippetLibrary.snippetsForLanguage(language)
            .firstOrNull { it.prefix.equals(expr, ignoreCase = false) }
        if (exactSnippet != null) {
            return VsCodeSnippetLibrary.resolveExpansion(exactSnippet.body, baseIndent)
        }

        // 2. CSS dynamic & shorthand Emmet
        if (language == CodeLanguage.CSS) {
            return expandCssEmmet(expr, baseIndent)
        }

        // 3. HTML / PHP-HTML dynamic Emmet (e.g., div.card>h2+p, ul>li.item-$*3, .container, input:email)
        if (language == CodeLanguage.HTML || language == CodeLanguage.PHP) {
            return expandHtmlEmmet(expr, baseIndent)
        }

        return null
    }

    private fun expandCssEmmet(expr: String, baseIndent: String): SnippetExpansion? {
        CSS_ABBREVIATIONS[expr]?.let {
            return VsCodeSnippetLibrary.resolveExpansion(it, baseIndent)
        }
        val numMatch = Regex("""^(p|m|mt|mb|ml|mr|pt|pb|pl|pr|gap|br|fz|w|h)(\d+)$""").matchEntire(expr)
        if (numMatch != null) {
            val prop = when (numMatch.groupValues[1]) {
                "p" -> "padding"
                "m" -> "margin"
                "mt" -> "margin-top"
                "mb" -> "margin-bottom"
                "ml" -> "margin-left"
                "mr" -> "margin-right"
                "pt" -> "padding-top"
                "pb" -> "padding-bottom"
                "pl" -> "padding-left"
                "pr" -> "padding-right"
                "gap" -> "gap"
                "br" -> "border-radius"
                "fz" -> "font-size"
                "w" -> "width"
                "h" -> "height"
                else -> return null
            }
            val value = numMatch.groupValues[2]
            return VsCodeSnippetLibrary.resolveExpansion("$prop: ${value}px;", baseIndent)
        }
        return null
    }

    private fun expandHtmlEmmet(expr: String, baseIndent: String): SnippetExpansion? {
        // Common colon shorthands
        when (expr) {
            "input:text", "input:t" -> return VsCodeSnippetLibrary.resolveExpansion("<input type=\"text\" name=\"\${CURSOR}\">", baseIndent)
            "input:email" -> return VsCodeSnippetLibrary.resolveExpansion("<input type=\"email\" name=\"\${CURSOR}\" required>", baseIndent)
            "input:password", "input:p" -> return VsCodeSnippetLibrary.resolveExpansion("<input type=\"password\" name=\"\${CURSOR}\" required>", baseIndent)
            "input:submit", "btn:s" -> return VsCodeSnippetLibrary.resolveExpansion("<button type=\"submit\">\${CURSOR}إرسال</button>", baseIndent)
            "a:link", "a:blank" -> return VsCodeSnippetLibrary.resolveExpansion("<a href=\"https://\${CURSOR}\" target=\"_blank\" rel=\"noopener\"></a>", baseIndent)
            "img:r" -> return VsCodeSnippetLibrary.resolveExpansion("<img src=\"\${CURSOR}\" alt=\"\" loading=\"lazy\">", baseIndent)
        }

        // Validate expression shape so plain PHP/text words don't falsely expand unless structured or known tag
        val isStructured = expr.contains('.') || expr.contains('#') || expr.contains('>') || expr.contains('+') || expr.contains('*') || expr.contains('{')
        if (!isStructured && expr !in HTML_KNOWN_TAGS) return null
        if (!Regex("""^[a-zA-Z0-9.#>+*{}${'$'}_\-\u0600-\u06FF]+$""").matches(expr)) return null

        val rendered = renderChildChain(expr, depth = 0) ?: return null
        val withCursor = injectFirstCursor(rendered)
        return VsCodeSnippetLibrary.resolveExpansion(withCursor, baseIndent)
    }

    private fun renderChildChain(expr: String, depth: Int): String? {
        val parts = expr.split('>')
        if (parts.any { it.isBlank() }) return null
        return renderHierarchy(parts, 0, depth)
    }

    private fun renderHierarchy(parts: List<String>, index: Int, depth: Int): String? {
        val segment = parts[index]
        val siblings = segment.split('+')
        if (siblings.any { it.isBlank() }) return null
        val hasChildren = index + 1 < parts.size

        val outputs = mutableListOf<String>()
        for ((sibIdx, sib) in siblings.withIndex()) {
            val isLastSibling = sibIdx == siblings.lastIndex
            val childContent = if (hasChildren && isLastSibling) {
                renderHierarchy(parts, index + 1, depth + 1) ?: return null
            } else {
                null
            }
            val renderedSib = renderSingleAtom(sib, childContent, depth) ?: return null
            outputs += renderedSib
        }
        return outputs.joinToString("\n")
    }

    private fun renderSingleAtom(atom: String, childHtml: String?, depth: Int): String? {
        val multParts = atom.split('*')
        val baseSpec = multParts[0]
        val count = if (multParts.size == 2) {
            multParts[1].toIntOrNull()?.coerceIn(1, 20) ?: return null
        } else if (multParts.size > 2) {
            return null
        } else {
            1
        }

        // Extract optional {text}
        var textContent = ""
        val cleanSpec = if (baseSpec.contains('{') && baseSpec.endsWith('}')) {
            val openBrace = baseSpec.indexOf('{')
            textContent = baseSpec.substring(openBrace + 1, baseSpec.length - 1)
            baseSpec.substring(0, openBrace)
        } else {
            baseSpec
        }

        // Parse tag, #id, .class1.class2
        val tagMatch = Regex("""^([a-zA-Z][a-zA-Z0-9]*)?((?:[.#][a-zA-Z0-9_$-]+)*)$""").matchEntire(cleanSpec)
            ?: return null
        val rawTag = tagMatch.groupValues[1]
        val modifiers = tagMatch.groupValues[2]
        val tag = rawTag.ifBlank { if (modifiers.isNotEmpty()) "div" else return null }.lowercase()

        var idAttr: String? = null
        val classes = mutableListOf<String>()
        Regex("""([.#])([a-zA-Z0-9_$-]+)""").findAll(modifiers).forEach { m ->
            if (m.groupValues[1] == "#") idAttr = m.groupValues[2]
            else classes += m.groupValues[2]
        }

        val indent = "    ".repeat(depth)
        val lines = mutableListOf<String>()
        for (i in 1..count) {
            val num = i.toString()
            val attrs = buildString {
                if (!idAttr.isNullOrBlank()) {
                    append(" id=\"${idAttr!!.replace("$", num)}\"")
                }
                if (classes.isNotEmpty()) {
                    append(" class=\"${classes.joinToString(" ") { it.replace("$", num) }}\"")
                }
                when (tag) {
                    "a" -> append(" href=\"#\"")
                    "img" -> append(" src=\"\" alt=\"\"")
                    "input" -> append(" type=\"text\"")
                }
            }
            val resolvedText = textContent.replace("$", num)

            val element = when {
                tag in HTML_VOID_TAGS -> "$indent<$tag$attrs>"
                childHtml != null -> "$indent<$tag$attrs>\n$childHtml\n$indent</$tag>"
                else -> "$indent<$tag$attrs>$resolvedText</$tag>"
            }
            lines += element
        }
        return lines.joinToString("\n")
    }

    private fun injectFirstCursor(html: String): String {
        val emptyTagIdx = html.indexOf("></")
        if (emptyTagIdx >= 0) {
            return html.substring(0, emptyTagIdx + 1) + "\${CURSOR}" + html.substring(emptyTagIdx + 1)
        }
        val emptyAttrIdx = html.indexOf("\"\"")
        if (emptyAttrIdx >= 0) {
            return html.substring(0, emptyAttrIdx + 1) + "\${CURSOR}" + html.substring(emptyAttrIdx + 1)
        }
        return html + "\${CURSOR}"
    }
}
