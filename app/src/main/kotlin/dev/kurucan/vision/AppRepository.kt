package dev.kurucan.vision

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import java.text.Collator
import java.util.Locale

class AppEntry(
    val label: String,
    val component: String,
    val landscape: Boolean,
    /** Two layers: the front layer lifts forward when gazed at. */
    val back: Bitmap,
    val front: Bitmap,
) {
    var backTex = 0
    var frontTex = 0
}

object AppRepository {
    private const val SIZE = 168
    private val LANDSCAPE = setOf(
        ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,
        ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE, ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
    )

    fun load(context: Context): List<AppEntry> {
        val launcher = context.getSystemService(LauncherApps::class.java)
        val collator = Collator.getInstance(Locale.getDefault())
        return launcher.getActivityList(null, Process.myUserHandle())
            .filter { it.componentName.packageName != context.packageName }
            .map { info ->
                val (back, front) = layers(info.getIcon(0) ?: context.packageManager.defaultActivityIcon)
                AppEntry(
                    info.label.toString(), info.componentName.flattenToString(),
                    info.activityInfo.screenOrientation in LANDSCAPE, back, front,
                )
            }
            .sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    private fun layers(icon: Drawable): Pair<Bitmap, Bitmap> {
        if (icon is AdaptiveIconDrawable) {
            // Adaptive icon layers are 108 units; the visible area is the central 72 units.
            val pad = SIZE / 4
            val back = render(icon.background ?: ColorDrawable(Color.WHITE), -pad, SIZE + pad)
            return back to render(icon.foreground, -pad, SIZE + pad)
        }
        val inset = SIZE / 6
        return render(ColorDrawable(0xFFF2F3F6.toInt()), 0, SIZE) to render(icon, inset, SIZE - inset)
    }

    private fun render(drawable: Drawable?, from: Int, to: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        drawable?.setBounds(from, from, to, to)
        drawable?.draw(Canvas(bitmap))
        return bitmap
    }
}
