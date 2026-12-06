package com.example.ui.navigation

object AriyaRoutes {
    const val HOME = "home"
    const val CHAT = "chat"
    const val VOICE = "voice"
    const val HUB = "hub"
    const val SETTINGS = "settings"

    const val CONTENT_GENERATOR = "content_generator"
    const val MULTI_APP_WORKFLOW = "multi_app_workflow"
    const val CUSTOM_SHORTCUTS = "custom_shortcuts"

    const val MOBILE_CONTROL = "mobile_control"
    const val SCREEN_INTELLIGENCE = "screen_intelligence"
    const val PERMISSIONS_DASHBOARD = "permissions_dashboard"

    const val TRANSLATOR = "translator"
    const val CAMERA_AI = "camera_ai"
    const val MEMORY = "memory"
    const val PLANNER = "planner"
    const val TRADING_GUARD = "trading_guard"
    const val EXPENSE_MANAGER = "expense_manager"
    const val SECURITY = "security"
    const val PLUGINS = "plugins"
    const val GAME_ASSISTANT = "game_assistant"
    const val ROUTINES = "routines"
    const val PRIVACY_LOG = "privacy_log"
    const val ASSISTANT_STUDIO = "assistant_studio/{moduleId}"

    fun assistantStudioRoute(moduleId: String): String = "assistant_studio/$moduleId"
}
