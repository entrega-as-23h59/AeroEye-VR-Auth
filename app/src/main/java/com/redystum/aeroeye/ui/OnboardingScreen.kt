package com.redystum.aeroeye.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.RawRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.redystum.aeroeye.R
import com.redystum.aeroeye.ui.theme.AeroEyeTheme
import kotlinx.coroutines.launch

/** To change an animation, replace its 16:9 GIF in res/raw and keep the file name. */
private data class Step(@param:RawRes val gif: Int, val title: String, val description: String)

private val steps = listOf(
    Step(
        gif = R.raw.onboarding_choose,
        title = "Choose an anomaly to solve",
        description = "Pick one from your list and check where it is."
    ),
    Step(
        gif = R.raw.onboarding_annotate,
        title = "Annotate in VR",
        description = "Enter VR, look through the drone and draw on the problem."
    ),
    Step(
        gif = R.raw.onboarding_done,
        title = "Mark as done",
        description = "Close the anomaly once it is solved. This cannot be undone."
    )
)

/** Windows shorter than this show the text beside the animation instead of below it. */
private val ShortWindowHeight = 480.dp

/** Shown the first time the app opens, and later from "How it works" on the login screen. */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { steps.size })
    val scope = rememberCoroutineScope()
    val isLastStep = pagerState.currentPage == steps.lastIndex

    fun goTo(step: Int) {
        scope.launch { pagerState.animateScrollToPage(step) }
    }

    BackHandler(enabled = pagerState.currentPage > 0) { goTo(pagerState.currentPage - 1) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        val sideBySide = maxHeight < ShortWindowHeight && maxWidth > maxHeight

        Column(
            modifier = Modifier
                .widthIn(max = 880.dp)
                .fillMaxSize()
        ) {
            HorizontalPager(
                state = pagerState,
                pageSpacing = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { index ->
                StepPage(
                    step = steps[index],
                    playing = index == pagerState.settledPage,
                    sideBySide = sideBySide
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Box(modifier = Modifier.fillMaxWidth()) {
                if (!isLastStep) {
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .height(56.dp)
                    ) {
                        Text(text = "Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                StepIndicator(
                    current = pagerState.currentPage,
                    modifier = Modifier.align(Alignment.Center)
                )

                PrimaryAction(
                    text = if (isLastStep) "Start" else "Next",
                    onClick = {
                        if (isLastStep) onFinish() else goTo(pagerState.currentPage + 1)
                    },
                    modifier = Modifier.align(Alignment.CenterEnd)
                )
            }
        }
    }
}

@Composable
private fun StepPage(step: Step, playing: Boolean, sideBySide: Boolean) {
    val animation: @Composable (Modifier) -> Unit = { modifier ->
        GifImage(
            gif = step.gif,
            playing = playing,
            modifier = modifier
                .aspectRatio(16f / 9f)
                .clip(ItemShape)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(1.dp, MaterialTheme.colorScheme.outline, ItemShape)
        )
    }

    if (sideBySide) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            animation(Modifier.weight(1.2f))
            Column(modifier = Modifier.weight(1f)) { StepText(step, TextAlign.Start) }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            animation(Modifier.weight(1f, fill = false))
            Spacer(modifier = Modifier.height(24.dp))
            StepText(step, TextAlign.Center)
        }
    }
}

@Composable
private fun StepText(step: Step, align: TextAlign) {
    Text(
        text = step.title,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = align
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = step.description,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = align
    )
}

@Composable
private fun StepIndicator(current: Int, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(steps.size) { index ->
            val selected = index == current
            val width by animateDpAsState(if (selected) 24.dp else 8.dp, label = "stepWidth")
            val color by animateColorAsState(
                if (selected) colors.primary else colors.outline,
                label = "stepColor"
            )
            Box(
                modifier = Modifier
                    .size(width = width, height = 8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Preview(widthDp = 1024, heightDp = 640)
@Composable
private fun OnboardingPreview() {
    AeroEyeTheme {
        OnboardingScreen(onFinish = {})
    }
}
