package com.codex.offlineide

import android.app.Application
import com.codex.offlineide.data.local.db.CodeXDatabase
import com.codex.offlineide.data.local.prefs.SettingsRepository
import com.codex.offlineide.data.model.EditorThemeOption
import com.codex.offlineide.data.repository.ProjectRepository
import com.codex.offlineide.engine.common.ScopedStdIo
import com.codex.offlineide.engine.java.JavaExecutionEngine
import com.codex.offlineide.engine.python.PythonExecutionEngine
import io.github.rosemoe.sora.langs.textmate.registry.FileProviderRegistry
import io.github.rosemoe.sora.langs.textmate.registry.GrammarRegistry
import io.github.rosemoe.sora.langs.textmate.registry.ThemeRegistry
import io.github.rosemoe.sora.langs.textmate.registry.model.ThemeModel
import io.github.rosemoe.sora.langs.textmate.registry.provider.AssetsFileResolver
import org.eclipse.tm4e.core.registry.IThemeSource

class CodeXApplication : Application() {

    lateinit var database: CodeXDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var projectRepository: ProjectRepository
        private set
    lateinit var pythonEngine: PythonExecutionEngine
        private set
    lateinit var javaEngine: JavaExecutionEngine
        private set

    @Volatile
    var isTextMateReady: Boolean = false
        private set

    override fun onCreate() {
        super.onCreate()
        database = CodeXDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        projectRepository = ProjectRepository(this, database.projectDao())
        pythonEngine = PythonExecutionEngine(this)
        javaEngine = JavaExecutionEngine(this)

        ScopedStdIo.ensureInstalled()
        initTextMateRegistries()
    }

    private fun initTextMateRegistries() {
        try {
            FileProviderRegistry.getInstance().addFileProvider(AssetsFileResolver(assets))
            val grammarRegistry = GrammarRegistry.getInstance()
            val themeRegistry = ThemeRegistry.getInstance()
            EditorThemeOption.entries.forEach { option ->
                val stream = FileProviderRegistry.getInstance().tryGetInputStream(option.assetPath)
                if (stream != null) {
                    val source = IThemeSource.fromInputStream(stream, option.assetPath, null)
                    val model = ThemeModel(source, option.id).apply {
                        isDark = option.isDark
                    }
                    themeRegistry.loadTheme(model)
                }
            }
            themeRegistry.setTheme(EditorThemeOption.CODEX_OBSIDIAN.id)
            grammarRegistry.loadGrammars("textmate/langs.json")
            themeRegistry.currentThemeModel?.let { grammarRegistry.setTheme(it) }
            isTextMateReady = true
        } catch (_: Throwable) {
            isTextMateReady = false
        }
    }
}
