package com.example.data.local

import java.io.File

enum class StarterTemplate(
    val title: String,
    val subtitle: String,
    val defaultName: String,
    val entryFile: String,
) {
    SQLITE_PDO_TASKS(
        title = "تطبيق مهام مع SQLite PDO",
        subtitle = "نموذج CRUD متكامل بقاعدة بيانات محلية، نماذج POST، وجلسات",
        defaultName = "مدير المهام PHP",
        entryFile = "index.php",
    ),
    JSON_REST_API(
        title = "واجهة برمجية JSON REST API",
        subtitle = "نقاط نهاية API مع json_encode وواجهة اختبار تفاعلية",
        defaultName = "واجهة API محلية",
        entryFile = "index.php",
    ),
    HELLO_PHP_SITE(
        title = "موقع PHP تفاعلي",
        subtitle = "ملف index.php مع includes، عداد جلسات، ومعلومات الخادم",
        defaultName = "مشروع PHP جديد",
        entryFile = "index.php",
    ),
    PHP_FULLSTACK_MVC(
        title = "مشروع PHP Full-Stack منظم",
        subtitle = "هيكل احترافي مع includes وملفات CSS/JS منفصلة ونقطة API",
        defaultName = "مشروع PHP متكامل",
        entryFile = "index.php",
    ),
    HTML_CSS_JS_SITE(
        title = "موقع ويب حديث (HTML5 + CSS3 + JS)",
        subtitle = "هيكل جاهز للواجهات الأمامية مع تفاعلات جافا سكريبت وتصميم داكن",
        defaultName = "موقع ويب حديث",
        entryFile = "index.html",
    ),
    LANDING_PAGE(
        title = "صفحة هبوط احترافية (Landing Page)",
        subtitle = "صفحة تسويقية متجاوبة ببطاقات ميزات وتنقل سلس وCSS متقدم",
        defaultName = "صفحة هبوط",
        entryFile = "index.html",
    ),
}

object ProjectTemplates {

    fun populateTemplate(rootDir: File, template: StarterTemplate) {
        when (template) {
            StarterTemplate.SQLITE_PDO_TASKS -> writeSqliteTasksTemplate(rootDir)
            StarterTemplate.JSON_REST_API -> writeJsonApiTemplate(rootDir)
            StarterTemplate.HELLO_PHP_SITE -> writeHelloPhpTemplate(rootDir)
            StarterTemplate.PHP_FULLSTACK_MVC -> writePhpFullStackTemplate(rootDir)
            StarterTemplate.HTML_CSS_JS_SITE -> writeHtmlCssJsTemplate(rootDir)
            StarterTemplate.LANDING_PAGE -> writeLandingPageTemplate(rootDir)
        }
    }

    private fun writeFile(rootDir: File, relativePath: String, content: String) {
        val file = File(rootDir, relativePath)
        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    private fun writeSqliteTasksTemplate(rootDir: File) {
        val d = "$"
        writeFile(
            rootDir,
            "db.php",
            """<?php
${d}dbPath = __DIR__ . '/tasks.db';
${d}pdo = new PDO('sqlite:' . ${d}dbPath);
${d}pdo->setAttribute(PDO::ATTR_ERRMODE, PDO::ERRMODE_EXCEPTION);

${d}pdo->exec("
    CREATE TABLE IF NOT EXISTS tasks (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        title TEXT NOT NULL,
        priority TEXT DEFAULT 'متوسطة',
        is_done INTEGER DEFAULT 0,
        created_at TEXT DEFAULT CURRENT_TIMESTAMP
    )
");
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "style.css",
            """* { box-sizing: border-box; font-family: system-ui, -apple-system, sans-serif; }
body {
    margin: 0;
    padding: 20px;
    background: #0f172a;
    color: #e2e8f0;
    direction: rtl;
}
.container {
    max-width: 680px;
    margin: 0 auto;
    background: #1e293b;
    border: 1px solid #334155;
    border-radius: 16px;
    padding: 20px;
}
h1 { margin-top: 0; color: #818cf8; font-size: 22px; }
.badge {
    display: inline-block;
    background: #0f766e;
    color: #ccfbf1;
    font-size: 12px;
    padding: 4px 10px;
    border-radius: 999px;
    margin-bottom: 14px;
}
form.add-form {
    display: flex;
    gap: 8px;
    margin-bottom: 18px;
    flex-wrap: wrap;
}
input[type="text"], select {
    flex: 1;
    min-width: 160px;
    padding: 10px 12px;
    border-radius: 10px;
    border: 1px solid #475569;
    background: #0f172a;
    color: #f8fafc;
}
button {
    padding: 10px 16px;
    border: none;
    border-radius: 10px;
    background: #6366f1;
    color: white;
    font-weight: bold;
    cursor: pointer;
}
.task {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 12px;
    background: #0f172a;
    border: 1px solid #334155;
    border-radius: 12px;
    margin-bottom: 10px;
}
.task.done .title { text-decoration: line-through; color: #64748b; }
.actions { display: flex; gap: 8px; }
.btn-toggle { background: #0d9488; font-size: 12px; padding: 6px 10px; }
.btn-del { background: #dc2626; font-size: 12px; padding: 6px 10px; }
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "index.php",
            """<?php
session_start();
require_once __DIR__ . '/db.php';

if (${d}_SERVER['REQUEST_METHOD'] === 'POST') {
    ${d}action = ${d}_POST['action'] ?? '';
    if (${d}action === 'add' && !empty(trim(${d}_POST['title'] ?? ''))) {
        ${d}stmt = ${d}pdo->prepare('INSERT INTO tasks (title, priority) VALUES (:title, :priority)');
        ${d}stmt->execute([
            ':title' => trim(${d}_POST['title']),
            ':priority' => ${d}_POST['priority'] ?? 'متوسطة',
        ]);
        ${d}_SESSION['flash'] = 'تمت إضافة المهمة بنجاح إلى SQLite!';
    } elseif (${d}action === 'toggle' && isset(${d}_POST['id'])) {
        ${d}stmt = ${d}pdo->prepare('UPDATE tasks SET is_done = 1 - is_done WHERE id = :id');
        ${d}stmt->execute([':id' => (int)${d}_POST['id']]);
    } elseif (${d}action === 'delete' && isset(${d}_POST['id'])) {
        ${d}stmt = ${d}pdo->prepare('DELETE FROM tasks WHERE id = :id');
        ${d}stmt->execute([':id' => (int)${d}_POST['id']]);
        ${d}_SESSION['flash'] = 'تم حذف المهمة.';
    }
    header('Location: /index.php');
    exit;
}

${d}flash = ${d}_SESSION['flash'] ?? null;
unset(${d}_SESSION['flash']);
${d}tasks = ${d}pdo->query('SELECT * FROM tasks ORDER BY id DESC')->fetchAll(PDO::FETCH_ASSOC);
?>
<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>مدير المهام - PHP + SQLite PDO</title>
    <link rel="stylesheet" href="style.css">
</head>
<body>
<div class="container">
    <span class="badge">PHP <?= phpversion() ?> • SQLite PDO</span>
    <h1>قائمة المهام المحلية</h1>

    <?php if (${d}flash): ?>
        <p style="color:#34d399; font-weight:bold;"><?= htmlspecialchars(${d}flash) ?></p>
    <?php endif; ?>

    <form method="POST" class="add-form">
        <input type="hidden" name="action" value="add">
        <input type="text" name="title" placeholder="أدخل عنوان المهمة..." required>
        <select name="priority">
            <option value="عالية">عالية</option>
            <option value="متوسطة" selected>متوسطة</option>
            <option value="منخفضة">منخفضة</option>
        </select>
        <button type="submit">إضافة</button>
    </form>

    <?php if (count(${d}tasks) === 0): ?>
        <p style="color:#94a3b8;">لا توجد مهام حالياً. أضف مهمتك الأولى أعلاه!</p>
    <?php endif; ?>

    <?php foreach (${d}tasks as ${d}task): ?>
        <div class="task <?= ${d}task['is_done'] ? 'done' : '' ?>">
            <div>
                <div class="title"><?= htmlspecialchars(${d}task['title']) ?></div>
                <small style="color:#94a3b8;">الأولوية: <?= htmlspecialchars(${d}task['priority']) ?></small>
            </div>
            <div class="actions">
                <form method="POST" style="margin:0;">
                    <input type="hidden" name="action" value="toggle">
                    <input type="hidden" name="id" value="<?= ${d}task['id'] ?>">
                    <button class="btn-toggle" type="submit"><?= ${d}task['is_done'] ? 'تراجع' : 'إنجاز' ?></button>
                </form>
                <form method="POST" style="margin:0;">
                    <input type="hidden" name="action" value="delete">
                    <input type="hidden" name="id" value="<?= ${d}task['id'] ?>">
                    <button class="btn-del" type="submit">حذف</button>
                </form>
            </div>
        </div>
    <?php endforeach; ?>
</div>
</body>
</html>
""".trimIndent(),
        )
    }

    private fun writeJsonApiTemplate(rootDir: File) {
        val d = "$"
        writeFile(
            rootDir,
            "api.php",
            """<?php
header('Content-Type: application/json; charset=utf-8');

${d}method = ${d}_SERVER['REQUEST_METHOD'] ?? 'GET';
${d}resource = ${d}_GET['resource'] ?? 'status';

if (${d}method === 'POST') {
    ${d}raw = file_get_contents('php://input');
    ${d}payload = json_decode(${d}raw, true);
    if (!is_array(${d}payload)) {
        ${d}payload = ${d}_POST;
    }
    echo json_encode([
        'ok' => true,
        'received_method' => ${d}method,
        'echo' => ${d}payload,
        'server_time' => date('Y-m-d H:i:s'),
    ], JSON_UNESCAPED_UNICODE | JSON_PRETTY_PRINT);
    exit;
}

${d}data = [
    'service' => 'PHP Studio Local API',
    'php_version' => phpversion(),
    'resource' => ${d}resource,
    'items' => [
        ['id' => 1, 'name' => 'خادم PHP محلي', 'active' => true],
        ['id' => 2, 'name' => 'محرك SQLite PDO', 'active' => true],
    ],
    'timestamp' => time(),
];

echo json_encode(${d}data, JSON_UNESCAPED_UNICODE | JSON_PRETTY_PRINT);
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "index.php",
            """<?php
${d}endpoint = '/api.php?resource=projects';
?>
<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>مختبر JSON API</title>
    <style>
        body { font-family: system-ui, sans-serif; background: #0b0f17; color: #e2e8f0; padding: 20px; }
        .card { background: #131a26; border: 1px solid #27344a; border-radius: 14px; padding: 18px; max-width: 680px; margin: auto; }
        button { background: #7c83ff; color: #0a0d1c; border: none; padding: 10px 16px; border-radius: 10px; font-weight: bold; cursor: pointer; margin: 6px 4px; }
        pre { background: #080b11; border: 1px solid #1e293b; border-radius: 10px; padding: 14px; direction: ltr; text-align: left; overflow-x: auto; color: #86efac; }
    </style>
</head>
<body>
<div class="card">
    <h2 style="margin-top:0;color:#22d3ee;">مختبر واجهة PHP JSON API</h2>
    <p>اختبر استدعاء نقطة النهاية <code>/api.php</code> عبر GET و POST:</p>
    <button onclick="callGet()">اختبار GET /api.php</button>
    <button onclick="callPost()">اختبار POST JSON</button>
    <pre id="out">اضغط على أحد الأزرار لعرض استجابة JSON...</pre>
</div>
<script>
async function callGet() {
    const res = await fetch('/api.php?resource=items');
    document.getElementById('out').textContent = await res.text();
}
async function callPost() {
    const res = await fetch('/api.php', {
        method: 'POST',
        headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({project: 'PHP Studio', lang: 'ar', tested: true})
    });
    document.getElementById('out').textContent = await res.text();
}
</script>
</body>
</html>
""".trimIndent(),
        )
    }

    private fun writeHelloPhpTemplate(rootDir: File) {
        val d = "$"
        writeFile(
            rootDir,
            "includes/header.php",
            """<?php
${d}siteTitle = 'مرحباً بك في PHP ستوديو';
?>
<header style="padding:14px 18px;background:#1e293b;border-bottom:2px solid #7c83ff;border-radius:12px;margin-bottom:16px;">
    <strong style="color:#7c83ff;font-size:18px;"><?= htmlspecialchars(${d}siteTitle) ?></strong>
</header>
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "index.php",
            """<?php
session_start();
${d}_SESSION['visits'] = (${d}_SESSION['visits'] ?? 0) + 1;
${d}name = trim(${d}_GET['name'] ?? 'مطور PHP');
?>
<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>مشروع PHP تفاعلي</title>
</head>
<body style="font-family:system-ui,sans-serif;background:#0f172a;color:#f1f5f9;padding:20px;max-width:680px;margin:auto;">
    <?php include __DIR__ . '/includes/header.php'; ?>
    <div style="background:#131a26;border:1px solid #27344a;border-radius:14px;padding:18px;">
        <h2 style="margin-top:0;color:#22d3ee;">أهلاً يا <?= htmlspecialchars(${d}name) ?>!</h2>
        <p>تم تشغيل هذا المشروع محلياً بالكامل بدون إنترنت.</p>
        <ul>
            <li>إصدار المحرك: <strong><?= phpversion() ?></strong></li>
            <li>عدد زيارات الجلسة: <strong><?= ${d}_SESSION['visits'] ?></strong></li>
            <li>الوقت الحالي: <strong><?= date('Y-m-d H:i:s') ?></strong></li>
            <li>المنفذ المحلي: <strong><?= ${d}_SERVER['SERVER_PORT'] ?? '8080' ?></strong></li>
        </ul>
        <form method="GET" style="margin-top:16px;display:flex;gap:8px;">
            <input type="text" name="name" value="<?= htmlspecialchars(${d}name) ?>" placeholder="اكتب اسمك..." style="flex:1;padding:10px;border-radius:8px;border:1px solid #334155;background:#0b0f17;color:white;">
            <button type="submit" style="padding:10px 16px;border:none;border-radius:8px;background:#7c83ff;color:#0a0d1c;font-weight:bold;">تحديث</button>
        </form>
    </div>
</body>
</html>
""".trimIndent(),
        )
    }

    private fun writePhpFullStackTemplate(rootDir: File) {
        val d = "$"
        writeFile(
            rootDir,
            "includes/header.php",
            """<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title><?= htmlspecialchars(${d}pageTitle ?? 'مشروع PHP متكامل') ?></title>
    <link rel="stylesheet" href="assets/css/app.css">
</head>
<body>
<nav class="navbar">
    <strong class="brand">PHP Full-Stack</strong>
    <span class="pill">PHP <?= phpversion() ?></span>
</nav>
<main class="container">
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "includes/footer.php",
            """</main>
<script src="assets/js/app.js"></script>
</body>
</html>
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "api/data.php",
            """<?php
header('Content-Type: application/json; charset=utf-8');
echo json_encode([
    'status' => 'ok',
    'time' => date('H:i:s'),
    'items' => [
        ['id' => 1, 'title' => 'بنية ملفات منظمة'],
        ['id' => 2, 'title' => 'تحديث فوري عبر Fetch API'],
        ['id' => 3, 'title' => 'جاهز للتطوير داخل المحرر'],
    ],
], JSON_UNESCAPED_UNICODE);
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "assets/css/app.css",
            """* { box-sizing: border-box; margin: 0; padding: 0; }
body { font-family: system-ui, sans-serif; background: #0f172a; color: #e2e8f0; min-height: 100vh; }
.navbar { display: flex; justify-content: space-between; align-items: center; padding: 14px 20px; background: #1e293b; border-bottom: 1px solid #334155; }
.brand { color: #818cf8; font-size: 18px; }
.pill { background: #0f766e; color: #ccfbf1; padding: 4px 10px; border-radius: 999px; font-size: 12px; }
.container { max-width: 720px; margin: 24px auto; padding: 0 16px; display: grid; gap: 16px; }
.card { background: #1e293b; border: 1px solid #334155; border-radius: 14px; padding: 18px; }
button { background: #6366f1; color: #fff; border: none; padding: 10px 16px; border-radius: 10px; font-weight: bold; cursor: pointer; margin-top: 10px; }
ul { margin-top: 12px; padding-right: 18px; display: grid; gap: 8px; }
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "assets/js/app.js",
            """document.addEventListener('DOMContentLoaded', () => {
    const btn = document.getElementById('loadApiBtn');
    const list = document.getElementById('apiList');
    if (!btn || !list) return;

    btn.addEventListener('click', async () => {
        btn.disabled = true;
        try {
            const res = await fetch('/api/data.php');
            const data = await res.json();
            list.innerHTML = data.items.map(i => `<li>#${'$'}{i.id} — ${'$'}{i.title}</li>`).join('');
        } finally {
            btn.disabled = false;
        }
    });
});
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "index.php",
            """<?php
${d}pageTitle = 'مشروع PHP Full-Stack';
require __DIR__ . '/includes/header.php';
?>
<section class="card">
    <h2>مشروع ويب متكامل (PHP + CSS + JS)</h2>
    <p style="margin-top:8px;color:#94a3b8;">جرّب تعديل ملفات <code>assets/css/app.css</code> أو <code>api/data.php</code> من مستكشف الملفات.</p>
    <button id="loadApiBtn">جلب البيانات من api/data.php</button>
    <ul id="apiList"></ul>
</section>
<?php require __DIR__ . '/includes/footer.php'; ?>
""".trimIndent(),
        )
    }

    private fun writeHtmlCssJsTemplate(rootDir: File) {
        writeFile(
            rootDir,
            "css/style.css",
            """:root {
    --bg: #0b1120;
    --card: #151f32;
    --border: #26354d;
    --primary: #38bdf8;
    --text: #e2e8f0;
}
* { box-sizing: border-box; margin: 0; padding: 0; }
body { font-family: system-ui, sans-serif; background: var(--bg); color: var(--text); padding: 24px; }
.app { max-width: 640px; margin: 0 auto; background: var(--card); border: 1px solid var(--border); border-radius: 16px; padding: 22px; }
h1 { color: var(--primary); margin-bottom: 10px; }
.counter-box { display: flex; align-items: center; gap: 12px; margin-top: 18px; }
.count { font-size: 28px; font-weight: bold; min-width: 48px; text-align: center; }
button { background: var(--primary); color: #082f49; border: none; padding: 10px 18px; border-radius: 10px; font-weight: bold; cursor: pointer; }
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "js/app.js",
            """document.addEventListener('DOMContentLoaded', () => {
    let count = 0;
    const countEl = document.getElementById('count');
    document.getElementById('incBtn')?.addEventListener('click', () => {
        count += 1;
        countEl.textContent = String(count);
    });
    document.getElementById('resetBtn')?.addEventListener('click', () => {
        count = 0;
        countEl.textContent = '0';
    });
});
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "index.html",
            """<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>موقع HTML5 + CSS3 + JS</title>
    <link rel="stylesheet" href="css/style.css">
</head>
<body>
    <main class="app">
        <h1>تطبيق واجهة أمامية حديث</h1>
        <p>مشروع منظم بملفات HTML وCSS وJavaScript جاهز للتطوير والمعاينة الفورية.</p>
        <div class="counter-box">
            <button id="incBtn">+ زيادة</button>
            <span id="count" class="count">0</span>
            <button id="resetBtn">تصفير</button>
        </div>
    </main>
    <script src="js/app.js"></script>
</body>
</html>
""".trimIndent(),
        )
    }

    private fun writeLandingPageTemplate(rootDir: File) {
        writeFile(
            rootDir,
            "assets/styles.css",
            """* { box-sizing: border-box; margin: 0; padding: 0; }
body { font-family: system-ui, sans-serif; background: linear-gradient(160deg, #090d16, #111b2e); color: #f1f5f9; min-height: 100vh; }
header { display: flex; justify-content: space-between; align-items: center; padding: 18px 24px; border-bottom: 1px solid rgba(148,163,184,0.18); }
.hero { text-align: center; padding: 56px 20px 36px; max-width: 760px; margin: 0 auto; }
.hero h1 { font-size: 32px; background: linear-gradient(90deg, #818cf8, #22d3ee); -webkit-background-clip: text; color: transparent; margin-bottom: 12px; }
.hero p { color: #94a3b8; margin-bottom: 22px; line-height: 1.7; }
.cta { background: #6366f1; color: white; border: none; padding: 12px 24px; border-radius: 12px; font-weight: bold; cursor: pointer; }
.grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 14px; max-width: 860px; margin: 20px auto; padding: 0 20px 40px; }
.feature { background: rgba(30,41,59,0.7); border: 1px solid rgba(148,163,184,0.2); border-radius: 14px; padding: 18px; }
.feature h3 { color: #38bdf8; margin-bottom: 6px; }
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "assets/main.js",
            """document.getElementById('ctaBtn')?.addEventListener('click', () => {
    const msg = document.getElementById('ctaStatus');
    if (msg) msg.textContent = 'أهلاً بك! يمكنك تخصيص هذه الصفحة من المحرر.';
});
""".trimIndent(),
        )

        writeFile(
            rootDir,
            "index.html",
            """<!DOCTYPE html>
<html lang="ar" dir="rtl">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>صفحة هبوط احترافية</title>
    <link rel="stylesheet" href="assets/styles.css">
</head>
<body>
    <header>
        <strong>منتجي الرقمي</strong>
        <span style="color:#38bdf8;">v1.0</span>
    </header>
    <section class="hero">
        <h1>ابنِ موقعك الاحترافي بسرعة وأناقة</h1>
        <p>قالب صفحة هبوط متجاوب بالكامل مع شبكة ميزات وتدرجات عصرية وتفاعل جافا سكريبت خفيف.</p>
        <button id="ctaBtn" class="cta">ابدأ الآن</button>
        <p id="ctaStatus" style="margin-top:12px;color:#34d399;"></p>
    </section>
    <section class="grid">
        <article class="feature"><h3>أداء فائق</h3><p>تحميل فوري بدون مكتبات ثقيلة.</p></article>
        <article class="feature"><h3>تصميم متجاوب</h3><p>يعمل بسلاسة على الهواتف والأجهزة اللوحية.</p></article>
        <article class="feature"><h3>قابل للتخصيص</h3><p>عدّل الألوان والأقسام مباشرةً من المحرر.</p></article>
    </section>
    <script src="assets/main.js"></script>
</body>
</html>
""".trimIndent(),
        )
    }
}
