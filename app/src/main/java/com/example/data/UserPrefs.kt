package com.example.data

import android.content.Context
import android.content.SharedPreferences

class UserPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSortOption(): NoteSortOption =
        NoteSortOption.fromKey(prefs.getString(KEY_SORT, NoteSortOption.UPDATED_DESC.key))

    fun setSortOption(option: NoteSortOption) {
        prefs.edit().putString(KEY_SORT, option.key).apply()
    }

    fun isGridView(): Boolean = prefs.getBoolean(KEY_GRID_VIEW, false)

    fun setGridView(grid: Boolean) {
        prefs.edit().putBoolean(KEY_GRID_VIEW, grid).apply()
    }

    fun isMoveDoneToBottom(): Boolean = prefs.getBoolean(KEY_MOVE_DONE_BOTTOM, true)

    fun setMoveDoneToBottom(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MOVE_DONE_BOTTOM, enabled).apply()
    }

    companion object {
        private const val PREFS_NAME = "yad_negar_prefs"
        private const val KEY_SORT = "sort_option"
        private const val KEY_GRID_VIEW = "grid_view"
        private const val KEY_MOVE_DONE_BOTTOM = "move_done_bottom"
    }
}
