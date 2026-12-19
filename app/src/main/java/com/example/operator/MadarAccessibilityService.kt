package com.example.operator

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val A11Y_TAG = "MadarA11yService"
private const val MAX_ELEMENTS = 70

/**
 * User-consented Android AccessibilityService that ONLY reads the active screen
 * when an explicit user-triggered chat xM1 Operator command is executing.
 * Password nodes are always masked and never sent to the cloud model.
 */
class MadarAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        Log.i(A11Y_TAG, "chat xM1 Accessibility Service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Deliberately passive: never snoops or sends events in the background.
        // Screen snapshots are pulled ONLY on demand during an active user task.
    }

    override fun onInterrupt() {
        Log.w(A11Y_TAG, "chat xM1 Accessibility Service interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
            _isConnected.value = false
        }
    }

    fun captureScreenSnapshot(): PhoneScreenSnapshot {
        val root = rootInActiveWindow ?: return PhoneScreenSnapshot(
            accessibilityConnected = true,
            windowTitle = "لا توجد نافذة نشطة حاليًا"
        )

        val pkg = root.packageName?.toString().orEmpty()
        val elements = mutableListOf<ScreenElementNode>()
        val rect = Rect()

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 22 || elements.size >= MAX_ELEMENTS) return

            val isPassword = node.isPassword
            val rawText = if (isPassword) "[كلمة مرور محمية]" else node.text?.toString()?.trim().orEmpty()
            val rawDesc = if (isPassword) "" else node.contentDescription?.toString()?.trim().orEmpty()
            val combinedLabel = when {
                rawText.isNotBlank() && rawDesc.isNotBlank() && rawText != rawDesc -> "$rawText ($rawDesc)"
                rawText.isNotBlank() -> rawText
                else -> rawDesc
            }.take(90)

            val clickable = node.isClickable
            val editable = node.isEditable
            val scrollable = node.isScrollable

            if (node.isVisibleToUser && (combinedLabel.isNotBlank() || editable || scrollable)) {
                node.getBoundsInScreen(rect)
                if (rect.width() > 0 && rect.height() > 0) {
                    val shortClass = node.className?.toString()?.substringAfterLast('.').orEmpty()
                    val shortId = node.viewIdResourceName?.substringAfterLast('/').orEmpty()
                    elements += ScreenElementNode(
                        index = elements.size,
                        label = combinedLabel.ifBlank { if (editable) "[حقل إدخال]" else if (scrollable) "[قائمة قابلة للتمرير]" else "" },
                        viewId = shortId,
                        className = shortClass,
                        isClickable = clickable,
                        isEditable = editable,
                        isScrollable = scrollable,
                        centerX = rect.centerX(),
                        centerY = rect.centerY()
                    )
                }
            }

            for (i in 0 until node.childCount) {
                if (elements.size >= MAX_ELEMENTS) break
                val child = node.getChild(i) ?: continue
                traverse(child, depth + 1)
                @Suppress("DEPRECATION")
                child.recycle()
            }
        }

        traverse(root, 0)
        @Suppress("DEPRECATION")
        root.recycle()

        val title = elements.firstOrNull { it.label.isNotBlank() }?.label.orEmpty()
        return PhoneScreenSnapshot(
            packageName = pkg,
            windowTitle = title,
            accessibilityConnected = true,
            elements = elements
        )
    }

    fun tapElement(node: ScreenElementNode): Boolean {
        // First try semantic node click if inside active window, fallback to real touch gesture
        val root = rootInActiveWindow
        if (root != null) {
            val clicked = findAndAct(root) { info, rect ->
                if (rect.centerX() == node.centerX && rect.centerY() == node.centerY && info.isClickable) {
                    info.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                } else false
            }
            @Suppress("DEPRECATION")
            root.recycle()
            if (clicked) return true
        }
        return dispatchTapGesture(node.centerX.toFloat(), node.centerY.toFloat())
    }

    fun typeTextInElement(node: ScreenElementNode, text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val result = findAndAct(root) { info, rect ->
            val match = (info.isEditable && rect.centerX() == node.centerX && rect.centerY() == node.centerY) ||
                (info.isEditable && info.isFocused)
            if (match && !info.isPassword) {
                info.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                val args = Bundle().apply {
                    putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
                }
                info.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            } else false
        }
        @Suppress("DEPRECATION")
        root.recycle()
        return result
    }

    fun scrollScreen(direction: String): Boolean {
        val metrics = resources.displayMetrics
        val w = metrics.widthPixels.toFloat()
        val h = metrics.heightPixels.toFloat()
        val cx = w / 2f
        val (startY, endY) = when (direction.lowercase()) {
            "up", "top" -> (h * 0.30f) to (h * 0.78f)
            else -> (h * 0.78f) to (h * 0.28f)
        }
        val path = Path().apply {
            moveTo(cx, startY)
            lineTo(cx, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 320L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    fun performSystemAction(actionType: PhoneActionType): Boolean = when (actionType) {
        PhoneActionType.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
        PhoneActionType.HOME -> performGlobalAction(GLOBAL_ACTION_HOME)
        PhoneActionType.RECENTS -> performGlobalAction(GLOBAL_ACTION_RECENTS)
        PhoneActionType.NOTIFICATIONS -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
        else -> false
    }

    private fun dispatchTapGesture(x: Float, y: Float): Boolean {
        val safeX = x.coerceAtLeast(1f)
        val safeY = y.coerceAtLeast(1f)
        val path = Path().apply { moveTo(safeX, safeY) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 90L))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun findAndAct(
        root: AccessibilityNodeInfo,
        predicate: (AccessibilityNodeInfo, Rect) -> Boolean
    ): Boolean {
        val rect = Rect()
        fun walk(node: AccessibilityNodeInfo?, depth: Int): Boolean {
            if (node == null || depth > 22) return false
            if (node.isVisibleToUser) {
                node.getBoundsInScreen(rect)
                if (predicate(node, rect)) return true
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val ok = walk(child, depth + 1)
                @Suppress("DEPRECATION")
                child.recycle()
                if (ok) return true
            }
            return false
        }
        return walk(root, 0)
    }

    companion object {
        @Volatile
        private var instance: MadarAccessibilityService? = null

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun activeInstance(): MadarAccessibilityService? = instance

        fun isEnabledInSettings(context: Context): Boolean {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            val expected = "${context.packageName}/${MadarAccessibilityService::class.java.name}"
            return enabled.contains(expected, ignoreCase = true)
        }
    }
}
