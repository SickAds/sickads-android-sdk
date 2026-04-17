package com.sickads.ads.internal

import android.content.res.Configuration
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sickads.ads.SickAdsTrackResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

private val SickAdsBg = Color(0xFF242424)
private val SickAdsHeaderBg = Color(0xFF313131)
private val SickAdsYellow = Color(0xFFFAC212)
private val SickAdsProgressYellow = Color(0xFFFABA0D)

@Composable
internal fun SickAdsAdRoot(
    trackResponse: SickAdsTrackResponse,
    onMediationCompleted: () -> Unit,
    onComplete: (Result<Unit>) -> Unit,
    viewModel: SickAdsAdViewModel = viewModel(
        factory = SickAdsAdViewModelFactory(trackResponse)
    ),
) {
    // Wire onMediationCompleted into the view model once.
    LaunchedEffect(Unit) {
        viewModel.onMediationCompleted = onMediationCompleted
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_START) {
                viewModel.refreshCountdownIfNeeded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var didCompleteMediation by remember { mutableStateOf(false) }
    fun finishMediationSuccess() {
        if (didCompleteMediation) return
        didCompleteMediation = true
        onComplete(Result.success(Unit))
    }

    val reloadKey = viewModel.reloadKey
    var previousReloadKey by remember { mutableStateOf<UUID?>(null) }
    LaunchedEffect(reloadKey) {
        if (previousReloadKey != null && previousReloadKey != reloadKey) {
            viewModel.resetFromWebReload()
            viewModel.setWebLoading(true)
        }
        previousReloadKey = reloadKey
    }

    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val statusBarTop = WindowInsets.statusBars.asPaddingValues(density).calculateTopPadding()

    val headerContentHeight = when {
        isLandscape -> 56.dp
        viewModel.showReward -> 162.dp
        else -> 164.dp
    }
    val webContentTop = statusBarTop + headerContentHeight
    val stepOneArrowTop = webContentTop - 32.dp
    val stepTwoArrowTop = webContentTop - 92.dp

    Box(modifier = Modifier.fillMaxSize().background(SickAdsBg)) {
        key(reloadKey) {
            Box(modifier = Modifier.fillMaxSize()) {
                SickAdsAdWebView(
                    startUri = viewModel.startUri,
                    onLoadingStateChange = { viewModel.setWebLoading(it) },
                    onMainFrameNavigation = { viewModel.handleMainFrameNavigation(it) },
                    onMailOrTel = { finishMediationSuccess() },
                    modifier = Modifier.fillMaxSize(),
                )

                if (viewModel.isLoading) {
                    WebLoadingOverlay()
                }

                when (viewModel.currentStep) {
                    SickAdsAdStep.YellowBlocks ->
                        StepOneArrowOverlay(
                            modifier = Modifier.align(Alignment.TopCenter).offset(y = stepOneArrowTop),
                        )
                    SickAdsAdStep.SearchResults ->
                        StepTwoArrowOverlay(
                            modifier = Modifier.align(Alignment.TopCenter).offset(y = stepTwoArrowTop),
                        )
                    else -> {}
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SickAdsHeaderBg)
                .align(Alignment.TopCenter),
        ) {
            Spacer(modifier = Modifier.fillMaxWidth().height(statusBarTop))
            HeaderSection(
                viewModel = viewModel,
                compact = isLandscape,
                totalSeconds = viewModel.mediationCountdownSeconds,
                onCollect = {
                    viewModel.handleCollectTap()
                    finishMediationSuccess()
                },
                modifier = Modifier.fillMaxWidth().height(headerContentHeight),
            )
        }
    }
}

@Composable
private fun HeaderSection(
    viewModel: SickAdsAdViewModel,
    compact: Boolean,
    totalSeconds: Int,
    onCollect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.background(SickAdsHeaderBg)) {
        if (viewModel.showReward) {
            RewardHeader(onCollect = onCollect, compact = compact)
        } else {
            when (viewModel.currentStep) {
                SickAdsAdStep.Loading ->
                    HeaderCard(
                        stepText = "",
                        title = "Loading…",
                        cardWidth = 279.dp,
                        cardHeight = 60.dp,
                        showStepRow = false,
                        compact = compact,
                    )
                SickAdsAdStep.YellowBlocks ->
                    HeaderCard(
                        stepText = "Step 1 / 3",
                        title = "Tap on any orange box",
                        cardWidth = 279.dp,
                        cardHeight = 60.dp,
                        compact = compact,
                    )
                SickAdsAdStep.SearchResults ->
                    HeaderCard(
                        stepText = "Step 2 / 3",
                        title = "Tap \u201cVisit Website\u201d to continue",
                        cardWidth = 243.dp,
                        cardHeight = 84.dp,
                        compact = compact,
                    )
                SickAdsAdStep.AdSite ->
                    StepThreeHeader(
                        remainingSeconds = viewModel.remainingSeconds,
                        totalSeconds = totalSeconds,
                        compact = compact,
                    )
            }
        }
    }
}

@Composable
private fun HeaderCard(
    stepText: String,
    title: String,
    cardWidth: Dp,
    cardHeight: Dp,
    showStepRow: Boolean = true,
    compact: Boolean = false,
) {
    if (compact) {
        val shape = RoundedCornerShape(14.dp)
        if (!showStepRow) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(36.dp).background(Color.White, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                StepBadgeCompact(stepText = stepText)
                Box(
                    modifier = Modifier.weight(1f).height(36.dp).background(Color.White, shape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp),
                    )
                }
            }
        }
        return
    }

    val shape = RoundedCornerShape(18.dp)
    Column(modifier = Modifier.fillMaxSize()) {
        if (showStepRow) StepLabelRow(stepText = stepText)
        Box(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.width(cardWidth).height(cardHeight).background(Color.White, shape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.Black,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun StepBadgeCompact(stepText: String) {
    val firstPart = stepText.replace(" / 3", "")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = firstPart, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
        Text(text = " / 3", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.3f))
    }
}

@Composable
private fun StepLabelRow(stepText: String) {
    val firstPart = stepText.replace(" / 3", "")
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().height(36.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(text = firstPart, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Text(text = " / 3", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.3f))
        }
        Box(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp).height(2.dp)
                .background(Color.White.copy(alpha = 0.05f)),
        )
    }
}

@Composable
private fun StepThreeHeader(
    remainingSeconds: Int,
    totalSeconds: Int,
    compact: Boolean = false,
) {
    val safeTotalSeconds = if (totalSeconds > 0) totalSeconds else 1
    val progress = (safeTotalSeconds - remainingSeconds).toFloat() / safeTotalSeconds.toFloat()
    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60
    val formatted = "%02d:%02d".format(minutes, seconds)

    if (compact) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "Step 3", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                Text(text = " / 3", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.3f))
            }
            Text(text = "Please wait $formatted", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            ProgressTrack(
                progress = progress.coerceIn(0f, 1f),
                modifier = Modifier.width(160.dp).height(8.dp),
            )
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column {
            Text(
                text = "Step 3 / 3",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.fillMaxWidth().height(36.dp),
                textAlign = TextAlign.Center,
            )
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp).height(2.dp)
                    .background(Color.White.copy(alpha = 0.05f)),
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "Almost done!\nPlease wait $formatted",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(16.dp))
            ProgressTrack(
                progress = progress.coerceIn(0f, 1f),
                modifier = Modifier.width(255.dp).height(8.dp),
            )
        }
    }
}

@Composable
private fun ProgressTrack(progress: Float, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier) {
        val trackW = maxWidth
        Box(
            modifier = Modifier.fillMaxWidth().height(8.dp)
                .background(Color.White.copy(alpha = 0.28f), RoundedCornerShape(percent = 50)),
        )
        Box(
            modifier = Modifier.width(trackW * progress.coerceIn(0f, 1f)).height(8.dp)
                .background(SickAdsProgressYellow, RoundedCornerShape(percent = 50)),
        )
    }
}

@Composable
private fun RewardHeader(onCollect: () -> Unit, compact: Boolean = false) {
    if (compact) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "Your reward is ready!", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            Spacer(modifier = Modifier.width(16.dp))
            Button(
                onClick = onCollect,
                modifier = Modifier.width(120.dp).height(36.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SickAdsYellow, contentColor = Color.Black),
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(0.dp),
            ) {
                Text(text = "Collect", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Your reward is ready!",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onCollect,
            modifier = Modifier.width(255.dp).height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = SickAdsYellow, contentColor = Color.Black),
            shape = RoundedCornerShape(50),
        ) {
            Text(text = "Collect", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun WebLoadingOverlay() {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
                .padding(20.dp),
        ) {
            CircularProgressIndicator(color = Color.White)
        }
    }
}

@Composable
private fun StepOneArrowOverlay(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Top) {
            repeat(3) {
                SickAdsPdfArrow(assetPath = "sickads/arrow_down.pdf", widthDp = 73.5.dp, heightDp = 175.dp)
            }
        }
    }
}

@Composable
private fun StepTwoArrowOverlay(modifier: Modifier = Modifier) {
    SickAdsPdfArrow(
        assetPath = "sickads/small_arrow_down.pdf",
        widthDp = 74.dp,
        heightDp = 260.dp,
        modifier = modifier,
    )
}

@Composable
private fun SickAdsPdfArrow(
    assetPath: String,
    widthDp: Dp,
    heightDp: Dp,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val wPx = with(density) { widthDp.roundToPx() }
    val hPx = with(density) { heightDp.roundToPx() }
    var bitmap by remember(assetPath, wPx, hPx) {
        mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    }
    LaunchedEffect(assetPath, wPx, hPx) {
        bitmap = withContext(Dispatchers.IO) {
            renderSickAdsPdfFromAssets(context, assetPath, wPx, hPx)?.asImageBitmap()
        }
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            modifier = modifier.size(widthDp, heightDp),
            contentScale = ContentScale.Fit,
        )
    }
}
