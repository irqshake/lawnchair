package app.lawnchair.views

import android.content.Context
import android.graphics.Color
import android.util.AttributeSet
import app.lawnchair.preferences.PreferenceManager
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.states.HintState
import com.android.launcher3.uioverrides.states.AllAppsState
import com.android.launcher3.uioverrides.states.OverviewState
import com.android.launcher3.util.SystemUiController
import com.android.launcher3.util.Themes
import com.android.launcher3.views.ScrimView
import com.android.quickstep.RecentsActivity

class LawnchairScrimView(context: Context, attrs: AttributeSet?) : ScrimView(context, attrs) {

    private var drawerOpacity = 0f
    private var recentsBackgroundOpacity = 1f

    private val activeOpacity: Float
        get() = when {
            context is RecentsActivity -> recentsBackgroundOpacity

            else -> when ((context as? Launcher)?.stateManager?.state) {
                is AllAppsState -> drawerOpacity
                is OverviewState, is HintState -> recentsBackgroundOpacity
                else -> drawerOpacity
            }
        }

    init {
        val pm = PreferenceManager.getInstance(context)
        pm.drawerOpacity.subscribeValues(this) {
            drawerOpacity = it
        }
        pm.recentsBackgroundOpacity.subscribeValues(this) {
            recentsBackgroundOpacity = it
        }
    }

    override fun updateSysUiColors() {
        val threshold = STATUS_BAR_COLOR_FORCE_UPDATE_THRESHOLD
        val opacity = activeOpacity
        val forceChange = visibility == VISIBLE &&
            alpha > threshold &&
            opacity > 0f &&
            Color.alpha(mBackgroundColor) / (255f * opacity) > threshold
        with(systemUiController) {
            if (forceChange) {
                updateUiState(SystemUiController.UI_STATE_SCRIM_VIEW, !isScrimDark)
            } else {
                updateUiState(SystemUiController.UI_STATE_SCRIM_VIEW, 0)
            }
        }
    }

    override fun isScrimDark() = if (activeOpacity <= 0.3f) {
        !Themes.getAttrBoolean(context, R.attr.isWorkspaceDarkText)
    } else {
        super.isScrimDark()
    }
}
