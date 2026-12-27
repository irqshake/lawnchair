package app.lawnchair.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.util.AttributeSet
import app.lawnchair.preferences.PreferenceManager
import app.lawnchair.wallpaper.ParallaxBitmapDrawable
import app.lawnchair.wallpaper.isRecentsBlurSurfaceState
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherState
import com.android.launcher3.R
import com.android.launcher3.states.HintState
import com.android.launcher3.statemanager.StateManager
import com.android.launcher3.uioverrides.states.AllAppsState
import com.android.launcher3.uioverrides.states.OverviewState
import com.android.launcher3.util.SystemUiController
import com.android.launcher3.util.Themes
import com.android.launcher3.views.ScrimView
import com.android.quickstep.RecentsActivity

class LawnchairScrimView(context: Context, attrs: AttributeSet?) : ScrimView(context, attrs) {

    private var drawerOpacity = 0f
    private var recentsBackgroundOpacity = 1f
    private var appDrawerBlurEnabled = false
    private var recentsBlurEnabled = false
    private var logicalBackgroundColor = Color.TRANSPARENT
    private var blurDrawable: ParallaxBitmapDrawable? = null
    private var blurDrawnInBottomSheet = false
    private var stateListenerRegistered = false

    private val stateListener = object : StateManager.StateListener<LauncherState> {
        override fun onStateTransitionStart(toState: LauncherState) {
            syncBackgroundWithState()
        }

        override fun onStateTransitionComplete(finalState: LauncherState) {
            if (!applyStateBackgroundColor()) {
                syncBackgroundWithState()
            }
        }
    }

    private val isAppDrawerSurface: Boolean
        get() {
            val stateManager = (context as? Launcher)?.stateManager ?: return false
            return stateManager.state is AllAppsState ||
                stateManager.currentStableState is AllAppsState
        }

    private val isRecentsSurface: Boolean
        get() {
            if (context is RecentsActivity) {
                return true
            }
            val launcher = context as? Launcher ?: return false
            if (launcher.rootView.isRecentsBlurRevealActive) {
                return true
            }
            val stateManager = launcher.stateManager ?: return false
            return isRecentsBlurSurfaceState(stateManager.state) ||
                isRecentsBlurSurfaceState(stateManager.currentStableState)
        }

    private val appDrawerBlurActive: Boolean
        get() = appDrawerBlurEnabled && isAppDrawerSurface

    private val recentsBlurActive: Boolean
        get() = recentsBlurEnabled && isRecentsSurface

    private val usesBlurBackground: Boolean
        get() = appDrawerBlurActive || recentsBlurActive

    private val drawsBlurInBottomSheet: Boolean
        get() = appDrawerBlurActive && blurDrawnInBottomSheet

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
        pm.enableAppDrawerBlur.subscribeValues(this) { enabled ->
            val changed = appDrawerBlurEnabled != enabled
            appDrawerBlurEnabled = enabled
            if (changed && isAttachedToWindow) {
                refreshBackgroundAfterBlurToggle()
            }
        }
        pm.enableRecentsBlur.subscribeValues(this) { enabled ->
            val changed = recentsBlurEnabled != enabled
            recentsBlurEnabled = enabled
            if (changed && isAttachedToWindow) {
                refreshBackgroundAfterBlurToggle()
            }
        }
    }

    private fun refreshBackgroundAfterBlurToggle() {
        if (!isInTransition() && applyStateBackgroundColor()) {
            return
        }
        syncBackgroundWithState()
    }

    fun isTransitionInProgress(): Boolean = isInTransition()

    fun onRecentsBlurRevealChanged() {
        if (!applyStateBackgroundColor()) {
            syncBackgroundWithState()
        }
    }

    private fun isInTransition(): Boolean = when (val ctx = context) {
        is Launcher -> ctx.stateManager?.isInTransition == true
        is RecentsActivity -> ctx.stateManager?.isInTransition == true
        else -> false
    }

    private fun resolveStateBackgroundColor(): Int? {
        val launcher = context as? Launcher
        if (launcher != null) {
            val state = launcher.stateManager?.state ?: return null
            return state.getWorkspaceScrimColor(launcher)
        }
        val recentsActivity = context as? RecentsActivity
        if (recentsActivity != null) {
            val state = recentsActivity.stateManager?.state ?: return null
            return state.getScrimColor(recentsActivity)
        }
        return null
    }

    private fun applyStateBackgroundColor(): Boolean {
        val color = resolveStateBackgroundColor() ?: return false
        setBackgroundColor(color)
        return true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!stateListenerRegistered) {
            (context as? Launcher)?.stateManager?.let { stateManager ->
                stateManager.addStateListener(stateListener)
                stateListenerRegistered = true
            }
        }
        if (isInTransition() || !applyStateBackgroundColor()) {
            syncBackgroundWithState()
        }
    }

    override fun onDetachedFromWindow() {
        if (stateListenerRegistered) {
            (context as? Launcher)?.stateManager?.removeStateListener(stateListener)
            stateListenerRegistered = false
        }
        super.onDetachedFromWindow()
    }

    private fun syncBackgroundWithState() {
        if (usesBlurBackground) {
            super.setBackgroundColor(Color.TRANSPARENT)
        } else {
            super.setBackgroundColor(logicalBackgroundColor)
        }
        updateBlurAppearance()
        updateSysUiColors()
        dispatchVisibilityListenersIfNeeded()
    }

    override fun setBackgroundColor(color: Int) {
        logicalBackgroundColor = color
        if (usesBlurBackground) {
            // The blurred wallpaper is drawn separately, so keep the framework background
            // transparent.
            super.setBackgroundColor(Color.TRANSPARENT)
        } else {
            super.setBackgroundColor(color)
        }
        updateBlurAppearance()
        updateSysUiColors()
        dispatchVisibilityListenersIfNeeded()
        if (usesBlurBackground) {
            invalidate()
        }
    }

    override fun getBackgroundColor(): Int = logicalBackgroundColor

    override fun isBackgroundOpaque(): Boolean {
        if (!usesBlurBackground) {
            return Color.alpha(logicalBackgroundColor) == 255
        }
        return blurDrawable != null &&
            !drawsBlurInBottomSheet &&
            Color.alpha(logicalBackgroundColor) == 255
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        blurDrawable?.setBounds(0, 0, w, h)
    }

    override fun onDraw(canvas: Canvas) {
        if (usesBlurBackground && !drawsBlurInBottomSheet) {
            blurDrawable?.draw(canvas)
        }
        super.onDraw(canvas)
    }

    fun setBlurDrawable(drawable: ParallaxBitmapDrawable?) {
        if (blurDrawable === drawable) {
            updateBlurAppearance()
            return
        }
        blurDrawable = drawable
        if (drawable != null) {
            drawable.setBounds(0, 0, width, height)
        }
        updateBlurAppearance()
        invalidate()
        invalidateDrawingController()
    }

    fun getBlurDrawable(): ParallaxBitmapDrawable? = blurDrawable

    fun isBlurBackgroundActive(): Boolean = appDrawerBlurActive

    fun isBlurBackgroundOpaque(): Boolean =
        usesBlurBackground &&
            !isInTransition() &&
            !drawsBlurInBottomSheet &&
            alpha == 1f &&
            blurDrawable != null &&
            Color.alpha(logicalBackgroundColor) == 255

    fun setBlurDrawnInBottomSheet(drawInBottomSheet: Boolean) {
        if (blurDrawnInBottomSheet == drawInBottomSheet) {
            return
        }
        blurDrawnInBottomSheet = drawInBottomSheet
        updateBlurAppearance()
        invalidate()
    }

    private fun updateBlurAppearance() {
        val drawable = blurDrawable
        if (drawable != null) {
            drawable.alpha = when {
                !usesBlurBackground -> 0
                drawsBlurInBottomSheet -> 255
                else -> Color.alpha(logicalBackgroundColor)
            }
            if (drawsBlurInBottomSheet) {
                invalidateDrawingController()
            } else {
                invalidate()
            }
        }
        dispatchVisibilityListenersIfNeeded()
    }

    override fun updateSysUiColors() {
        val threshold = STATUS_BAR_COLOR_FORCE_UPDATE_THRESHOLD
        val opacity = if (usesBlurBackground) 1f else activeOpacity
        val forceChange = visibility == VISIBLE &&
            alpha > threshold &&
            opacity > 0f &&
            Color.alpha(logicalBackgroundColor) / (255f * opacity) > threshold
        with(systemUiController) {
            if (forceChange) {
                updateUiState(SystemUiController.UI_STATE_SCRIM_VIEW, !isScrimDark)
            } else {
                updateUiState(SystemUiController.UI_STATE_SCRIM_VIEW, 0)
            }
        }
    }

    override fun isScrimDark(): Boolean = if (usesBlurBackground || activeOpacity <= 0.3f) {
        !Themes.getAttrBoolean(context, R.attr.isWorkspaceDarkText)
    } else {
        super.isScrimDark()
    }
}
