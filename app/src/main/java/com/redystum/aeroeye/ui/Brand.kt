package com.redystum.aeroeye.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.redystum.aeroeye.R
import com.redystum.aeroeye.ui.theme.BrandBlue
import com.redystum.aeroeye.ui.theme.BrandTeal
import com.redystum.aeroeye.ui.theme.OnBrand

internal val ItemShape = RoundedCornerShape(16.dp)

/** Window width from which screens use the side by side layout. */
internal val WideLayoutMinWidth = 720.dp

private val ActionHeight = 56.dp
private val BrandGradient = Brush.horizontalGradient(listOf(BrandBlue, BrandTeal))

/** Full logo with lettering. The crop removes the empty bands above and below the artwork. */
@Composable
fun AeroEyeLogo(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.aeroeye_logo),
        contentDescription = "AeroEye",
        contentScale = ContentScale.Crop,
        modifier = modifier.aspectRatio(1294f / 940f)
    )
}

/** Only the eye, for places where the lettering would be too small to read. */
@Composable
fun AeroEyeMark(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.aeroeye_mark),
        contentDescription = null,
        modifier = modifier
    )
}

/** The main action of a screen, in the logo gradient. Use only one per screen. */
@Composable
internal fun PrimaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null
) {
    val active = enabled && !loading

    Button(
        onClick = onClick,
        enabled = active,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = OnBrand,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        ),
        contentPadding = PaddingValues(horizontal = 32.dp),
        modifier = modifier
            .height(ActionHeight)
            .clip(CircleShape)
            .background(BrandGradient, alpha = if (active) 1f else 0.3f)
    ) {
        ActionContent(text = text, icon = icon, loading = loading)
    }
}

@Composable
internal fun SecondaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 24.dp),
        modifier = modifier.height(ActionHeight)
    ) {
        ActionContent(text = text, icon = icon, loading = loading)
    }
}

@Composable
private fun ActionContent(text: String, icon: ImageVector?, loading: Boolean) {
    if (loading) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(modifier = Modifier.width(10.dp))
    } else if (icon != null) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
    }
    Text(text = text, maxLines = 1)
}
