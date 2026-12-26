package top.deepcommunity.app

import android.content.res.Configuration
import android.os.Build
import android.view.WindowManager

/**
 * Horizontal safe insets belong to the activity's content in portrait,
 * and to the navigation workspace in landscape. Configuration orientation
 * is stable when IME opens; do not infer it from resized composable height.
 */
internal fun navigationOwnsHorizontalInsets(orientation: Int): Boolean =
    orientation == Configuration.ORIENTATION_LANDSCAPE

/** Called only when the cutout API is present (API 28+). */
internal fun supportedCutoutMode(sdkInt: Int): Int =
    if (sdkInt >= Build.VERSION_CODES.R) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
