package com.redystum.aeroeye.ui

import android.animation.ValueAnimator
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Plays a GIF from res/raw with the decoder built into Android. It starts from the first frame
 * each time [playing] becomes true, and stays still if the user turned animations off.
 */
@Composable
internal fun GifImage(@RawRes gif: Int, playing: Boolean, modifier: Modifier = Modifier) {
    val resources = LocalContext.current.resources
    val drawable by produceState<Drawable?>(initialValue = null, gif) {
        value = withContext(Dispatchers.IO) {
            ImageDecoder.decodeDrawable(ImageDecoder.createSource(resources, gif))
        }
    }

    AndroidView(
        factory = { context ->
            ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        },
        update = { view ->
            if (view.drawable !== drawable) view.setImageDrawable(drawable)
            (drawable as? AnimatedImageDrawable)?.let {
                if (playing && ValueAnimator.areAnimatorsEnabled()) it.start() else it.stop()
            }
        },
        modifier = modifier
    )
}
