package com.example.ui.editor

import android.content.Context
import androidx.compose.ui.graphics.Color

enum class EditorThemeId(
    val displayName: String,
    val subtitle: String,
) {
    DARK_PLUS(
        displayName = "VS Code Dark+",
        subtitle = "السمة الكلاسيكية المعتمدة في Visual Studio Code",
    ),
    ONE_DARK_PRO(
        displayName = "One Dark Pro",
        subtitle = "تباين متوازن وألوان مريحة للجلسات البرمجية الطويلة",
    ),
    MONOKAI_PRO(
        displayName = "Monokai Pro",
        subtitle = "تباين عالٍ بألوان دافئة ومميزة للمتغيرات والوسوم",
    ),
}

data class EditorThemePalette(
    val id: EditorThemeId,
    val editorBg: Color,
    val sidebarBg: Color,
    val activityBarBg: Color,
    val tabBarBg: Color,
    val tabActiveBg: Color,
    val tabInactiveBg: Color,
    val tabActiveTopBorder: Color,
    val statusBarBg: Color,
    val statusBarText: Color,
    val gutterBg: Color,
    val gutterText: Color,
    val gutterActiveText: Color,
    val activeLineBg: Color,
    val errorLineBg: Color,
    val searchMatchBg: Color,
    val activeMatchBg: Color,
    val border: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val syntaxKeyword: Color,
    val syntaxVariable: Color,
    val syntaxSuperglobal: Color,
    val syntaxString: Color,
    val syntaxNumber: Color,
    val syntaxComment: Color,
    val syntaxTag: Color,
    val syntaxAttribute: Color,
    val syntaxFunction: Color,
    val syntaxClass: Color,
    val syntaxConstant: Color,
    val syntaxOperator: Color,
)

object EditorThemeRegistry {

    val darkPlus = EditorThemePalette(
        id = EditorThemeId.DARK_PLUS,
        editorBg = Color(0xFF1E1E1E),
        sidebarBg = Color(0xFF252526),
        activityBarBg = Color(0xFF2D2D30),
        tabBarBg = Color(0xFF252526),
        tabActiveBg = Color(0xFF1E1E1E),
        tabInactiveBg = Color(0xFF2D2D2D),
        tabActiveTopBorder = Color(0xFF007ACC),
        statusBarBg = Color(0xFF007ACC),
        statusBarText = Color(0xFFFFFFFF),
        gutterBg = Color(0xFF1E1E1E),
        gutterText = Color(0xFF858585),
        gutterActiveText = Color(0xFFC6C6C6),
        activeLineBg = Color(0xFF2A2D2E),
        errorLineBg = Color(0x38F14C4C),
        searchMatchBg = Color(0x44EA5C00),
        activeMatchBg = Color(0x88515C6A),
        border = Color(0xFF3C3C3C),
        accent = Color(0xFF3794FF),
        textPrimary = Color(0xFFD4D4D4),
        textSecondary = Color(0xFFCCCCCC),
        textMuted = Color(0xFF858585),
        syntaxKeyword = Color(0xFF569CD6),
        syntaxVariable = Color(0xFF9CDCFE),
        syntaxSuperglobal = Color(0xFF4FC1FF),
        syntaxString = Color(0xFFCE9178),
        syntaxNumber = Color(0xFFB5CEA8),
        syntaxComment = Color(0xFF6A9955),
        syntaxTag = Color(0xFF569CD6),
        syntaxAttribute = Color(0xFF9CDCFE),
        syntaxFunction = Color(0xFFDCDCAA),
        syntaxClass = Color(0xFF4EC9B0),
        syntaxConstant = Color(0xFF4FC1FF),
        syntaxOperator = Color(0xFFD4D4D4),
    )

    val oneDarkPro = EditorThemePalette(
        id = EditorThemeId.ONE_DARK_PRO,
        editorBg = Color(0xFF282C34),
        sidebarBg = Color(0xFF21252B),
        activityBarBg = Color(0xFF1B1F24),
        tabBarBg = Color(0xFF21252B),
        tabActiveBg = Color(0xFF282C34),
        tabInactiveBg = Color(0xFF21252B),
        tabActiveTopBorder = Color(0xFF61AFEF),
        statusBarBg = Color(0xFF21252B),
        statusBarText = Color(0xFFABB2BF),
        gutterBg = Color(0xFF282C34),
        gutterText = Color(0xFF495162),
        gutterActiveText = Color(0xFFABB2BF),
        activeLineBg = Color(0xFF2C313C),
        errorLineBg = Color(0x38E06C75),
        searchMatchBg = Color(0x44E5C07B),
        activeMatchBg = Color(0x7761AFEF),
        border = Color(0xFF3E4451),
        accent = Color(0xFF61AFEF),
        textPrimary = Color(0xFFABB2BF),
        textSecondary = Color(0xFF9DA5B4),
        textMuted = Color(0xFF5C6370),
        syntaxKeyword = Color(0xFFC678DD),
        syntaxVariable = Color(0xFFE06C75),
        syntaxSuperglobal = Color(0xFFE5C07B),
        syntaxString = Color(0xFF98C379),
        syntaxNumber = Color(0xFFD19A66),
        syntaxComment = Color(0xFF5C6370),
        syntaxTag = Color(0xFFE06C75),
        syntaxAttribute = Color(0xFFD19A66),
        syntaxFunction = Color(0xFF61AFEF),
        syntaxClass = Color(0xFFE5C07B),
        syntaxConstant = Color(0xFF56B6C2),
        syntaxOperator = Color(0xFF56B6C2),
    )

    val monokaiPro = EditorThemePalette(
        id = EditorThemeId.MONOKAI_PRO,
        editorBg = Color(0xFF2D2A2E),
        sidebarBg = Color(0xFF221F22),
        activityBarBg = Color(0xFF19181A),
        tabBarBg = Color(0xFF221F22),
        tabActiveBg = Color(0xFF2D2A2E),
        tabInactiveBg = Color(0xFF221F22),
        tabActiveTopBorder = Color(0xFFFFD866),
        statusBarBg = Color(0xFF221F22),
        statusBarText = Color(0xFFFCFCFA),
        gutterBg = Color(0xFF2D2A2E),
        gutterText = Color(0xFF5B595C),
        gutterActiveText = Color(0xFFC1C0C0),
        activeLineBg = Color(0xFF383539),
        errorLineBg = Color(0x38FF6188),
        searchMatchBg = Color(0x44FFD866),
        activeMatchBg = Color(0x7778DCE8),
        border = Color(0xFF403E41),
        accent = Color(0xFFFFD866),
        textPrimary = Color(0xFFFCFCFA),
        textSecondary = Color(0xFFC1C0C0),
        textMuted = Color(0xFF727072),
        syntaxKeyword = Color(0xFFFF6188),
        syntaxVariable = Color(0xFFFC9867),
        syntaxSuperglobal = Color(0xFFAB9DF2),
        syntaxString = Color(0xFFFFD866),
        syntaxNumber = Color(0xFFAB9DF2),
        syntaxComment = Color(0xFF727072),
        syntaxTag = Color(0xFFFF6188),
        syntaxAttribute = Color(0xFF78DCE8),
        syntaxFunction = Color(0xFFA9DC76),
        syntaxClass = Color(0xFF78DCE8),
        syntaxConstant = Color(0xFFAB9DF2),
        syntaxOperator = Color(0xFFFF6188),
    )

    fun paletteFor(id: EditorThemeId): EditorThemePalette = when (id) {
        EditorThemeId.DARK_PLUS -> darkPlus
        EditorThemeId.ONE_DARK_PRO -> oneDarkPro
        EditorThemeId.MONOKAI_PRO -> monokaiPro
    }
}

class EditorPreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("php_studio_editor_prefs", Context.MODE_PRIVATE)

    fun loadConfig(): CodeEditorConfig {
        val themeName = prefs.getString("theme_id", EditorThemeId.DARK_PLUS.name)
        val themeId = runCatching { EditorThemeId.valueOf(themeName ?: EditorThemeId.DARK_PLUS.name) }
            .getOrDefault(EditorThemeId.DARK_PLUS)
        val savedExts = prefs.getStringSet("enabled_extensions", null)
        val enabledExtensions = if (savedExts == null) {
            EditorExtensionId.entries.toSet()
        } else {
            savedExts.mapNotNull { runCatching { EditorExtensionId.valueOf(it) }.getOrNull() }.toSet()
        }
        return CodeEditorConfig(
            fontSizeSp = prefs.getFloat("font_size_sp", 13.5f).coerceIn(10f, 22f),
            showLineNumbers = prefs.getBoolean("show_line_numbers", true),
            wordWrap = prefs.getBoolean("word_wrap", false),
            autoIndent = prefs.getBoolean("auto_indent", true),
            tabSize = prefs.getInt("tab_size", 4).coerceIn(2, 8),
            highlightActiveLine = prefs.getBoolean("highlight_active_line", true),
            showStatusBar = prefs.getBoolean("show_status_bar", true),
            themeId = themeId,
            showMinimap = prefs.getBoolean("show_minimap", true),
            autoClosePairs = prefs.getBoolean("auto_close_pairs", true),
            enableIntelliSense = prefs.getBoolean("enable_intellisense", true),
            enabledExtensions = enabledExtensions,
        )
    }

    fun saveConfig(config: CodeEditorConfig) {
        prefs.edit()
            .putString("theme_id", config.themeId.name)
            .putFloat("font_size_sp", config.fontSizeSp)
            .putBoolean("show_line_numbers", config.showLineNumbers)
            .putBoolean("word_wrap", config.wordWrap)
            .putBoolean("auto_indent", config.autoIndent)
            .putInt("tab_size", config.tabSize)
            .putBoolean("highlight_active_line", config.highlightActiveLine)
            .putBoolean("show_status_bar", config.showStatusBar)
            .putBoolean("show_minimap", config.showMinimap)
            .putBoolean("auto_close_pairs", config.autoClosePairs)
            .putBoolean("enable_intellisense", config.enableIntelliSense)
            .putStringSet("enabled_extensions", config.enabledExtensions.map { it.name }.toSet())
            .apply()
    }
}
