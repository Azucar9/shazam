package com.shzm.ui.recognition

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.shzm.domain.model.HistoryItem
import com.shzm.domain.model.Song
import com.shzm.ui.theme.ShzmBlue
import com.shzm.ui.theme.ShzmCyan
import com.shzm.ui.theme.ShzmPurple

@Composable
fun RecognitionScreen(
    viewModel: RecognitionViewModel,
    latestItem: HistoryItem? = null,
    onNavigateToResult: (Song, Float, Double?) -> Unit,
    onNavigateToHistory: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
        if (isGranted) {
            viewModel.startListening()
        }
    }

    LaunchedEffect(uiState) {
        if (uiState is RecognitionUiState.Matched) {
            val matched = uiState as RecognitionUiState.Matched
            onNavigateToResult(matched.song, matched.confidence, matched.offsetSeconds)
            viewModel.reset()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Top Brand Header Bar
            TopBrandBar(uiState = uiState)

            // 2. Center Hero Hub (Interactive Pulsing Core)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = when (uiState) {
                        is RecognitionUiState.Idle -> "Tap to Shazam"
                        is RecognitionUiState.Listening -> "Listening for music…"
                        is RecognitionUiState.Processing -> "Identifying track…"
                        is RecognitionUiState.NoMatch -> "No Match Found"
                        is RecognitionUiState.Error -> "Recognition Error"
                        is RecognitionUiState.Matched -> "Matched!"
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = when (uiState) {
                        is RecognitionUiState.Idle -> "Make sure your device can clearly hear the song"
                        is RecognitionUiState.Listening -> {
                            val elapsed = (uiState as RecognitionUiState.Listening).elapsedSeconds
                            "Sampling audio snippet: ${elapsed}s / 5s"
                        }
                        is RecognitionUiState.Processing -> "Matching audio fingerprints in database…"
                        is RecognitionUiState.NoMatch -> "We couldn't find a match. Move closer to the speaker."
                        is RecognitionUiState.Error -> (uiState as RecognitionUiState.Error).message
                        is RecognitionUiState.Matched -> "Found a match!"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Pulsing Shazam Button
                val isListening = uiState is RecognitionUiState.Listening
                val isProcessing = uiState is RecognitionUiState.Processing
                val amplitude = if (uiState is RecognitionUiState.Listening) {
                    (uiState as RecognitionUiState.Listening).amplitude
                } else 0f

                PulsingRecognitionButton(
                    isListening = isListening,
                    isProcessing = isProcessing,
                    amplitude = amplitude,
                    onClick = {
                        when (uiState) {
                            is RecognitionUiState.Idle, is RecognitionUiState.NoMatch, is RecognitionUiState.Error -> {
                                if (hasPermission) {
                                    viewModel.startListening()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                            is RecognitionUiState.Listening -> {
                                viewModel.cancelListening()
                            }
                            else -> {}
                        }
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Live Sound Wave Visualizer when listening
                if (isListening) {
                    LiveSoundWaveVisualizer(amplitude = amplitude)
                } else if (uiState is RecognitionUiState.NoMatch || uiState is RecognitionUiState.Error) {
                    Button(
                        onClick = {
                            if (hasPermission) {
                                viewModel.startListening()
                            } else {
                                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ShzmBlue),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Retry")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "Try Again", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Spacer(modifier = Modifier.height(28.dp))
                }
            }

            // 3. Bottom Discovery Card (Quick Peek & Engagement)
            BottomDiscoveryCard(
                latestItem = latestItem,
                onNavigateToResult = onNavigateToResult
            )

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun TopBrandBar(uiState: RecognitionUiState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
                    .background(
                        Brush.linearGradient(listOf(ShzmCyan, ShzmBlue)),
                        CircleShape
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = "SHZM",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = when (uiState) {
                is RecognitionUiState.Listening -> Color(0xFFFF3366).copy(alpha = 0.15f)
                is RecognitionUiState.Processing -> ShzmCyan.copy(alpha = 0.15f)
                else -> ShzmBlue.copy(alpha = 0.12f)
            },
            border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = when (uiState) {
                    is RecognitionUiState.Listening -> Color(0xFFFF3366).copy(alpha = 0.4f)
                    is RecognitionUiState.Processing -> ShzmCyan.copy(alpha = 0.4f)
                    else -> ShzmBlue.copy(alpha = 0.25f)
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(
                            color = when (uiState) {
                                is RecognitionUiState.Listening -> Color(0xFFFF3366)
                                is RecognitionUiState.Processing -> ShzmCyan
                                else -> Color(0xFF00E676)
                            },
                            shape = CircleShape
                        )
                )
                Text(
                    text = when (uiState) {
                        is RecognitionUiState.Listening -> "Listening..."
                        is RecognitionUiState.Processing -> "Matching..."
                        else -> "Engine Ready"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = when (uiState) {
                        is RecognitionUiState.Listening -> Color(0xFFFF3366)
                        is RecognitionUiState.Processing -> ShzmCyan
                        else -> Color(0xFF00E676)
                    }
                )
            }
        }
    }
}

@Composable
private fun LiveSoundWaveVisualizer(amplitude: Float) {
    val infiniteTransition = rememberInfiniteTransition(label = "eq")
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(28.dp)
    ) {
        val bars = 7
        for (i in 0 until bars) {
            val phaseDelay = i * 120
            val animHeight by infiniteTransition.animateFloat(
                initialValue = 6f,
                targetValue = 24f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 400 + (i * 70), delayMillis = phaseDelay, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "bar_$i"
            )
            val currentHeight = (animHeight * (0.4f + amplitude * 1.5f)).coerceIn(5f, 28f)
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(currentHeight.dp)
                    .background(
                        brush = Brush.verticalGradient(listOf(ShzmCyan, ShzmBlue)),
                        shape = RoundedCornerShape(2.dp)
                    )
            )
        }
    }
}

@Composable
private fun BottomDiscoveryCard(
    latestItem: HistoryItem?,
    onNavigateToResult: (Song, Float, Double?) -> Unit
) {
    if (latestItem != null) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    val song = Song(
                        id = latestItem.songId,
                        publicId = latestItem.songId,
                        title = latestItem.title,
                        artistNames = listOf(latestItem.artistNames),
                        albumTitle = latestItem.albumTitle,
                        artworkUrl = latestItem.artworkUrl
                    )
                    onNavigateToResult(song, latestItem.confidence, null)
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!latestItem.artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(latestItem.artworkUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(
                                Brush.linearGradient(listOf(ShzmBlue, ShzmCyan)),
                                RoundedCornerShape(10.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LAST IDENTIFIED",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = ShzmCyan,
                        fontSize = 10.sp
                    )
                    Text(
                        text = latestItem.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = latestItem.artistNames,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ShzmBlue.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "${(latestItem.confidence * 100).toInt()}%",
                        color = ShzmBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "View",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    } else {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .background(ShzmBlue.copy(alpha = 0.12f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = ShzmBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Identify any song in seconds",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Play music nearby and tap the pulse button to identify",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PulsingRecognitionButton(
    isListening: Boolean,
    isProcessing: Boolean,
    amplitude: Float,
    onClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ripple")

    val baseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val rippleProgress1 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple1"
    )

    val rippleProgress2 by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, delayMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple2"
    )

    Box(
        modifier = Modifier
            .size(260.dp),
        contentAlignment = Alignment.Center
    ) {
        // Concentric Ripple Canvas when listening
        if (isListening) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2, size.height / 2)
                val maxRadius = size.minDimension / 2

                // Amplitude-driven outer ring
                val dynamicExtra = amplitude * 30f

                // Ripple 1
                val r1 = (maxRadius * 0.5f) + (maxRadius * 0.5f * rippleProgress1) + dynamicExtra
                val alpha1 = (1f - rippleProgress1).coerceIn(0f, 1f) * 0.4f
                drawCircle(
                    color = ShzmCyan.copy(alpha = alpha1),
                    radius = r1,
                    center = center
                )

                // Ripple 2
                val r2 = (maxRadius * 0.5f) + (maxRadius * 0.5f * rippleProgress2) + dynamicExtra
                val alpha2 = (1f - rippleProgress2).coerceIn(0f, 1f) * 0.4f
                drawCircle(
                    color = ShzmBlue.copy(alpha = alpha2),
                    radius = r2,
                    center = center
                )
            }
        }

        // Inner Core Button
        val buttonScale = if (isListening) {
            baseScale + (amplitude * 0.25f)
        } else if (isProcessing) {
            1f
        } else {
            1f
        }

        Box(
            modifier = Modifier
                .size(160.dp)
                .scale(buttonScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(ShzmCyan, ShzmBlue, ShzmPurple)
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isProcessing) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(64.dp),
                    strokeWidth = 4.dp
                )
            } else {
                val infiniteTransition = rememberInfiniteTransition(label = "SonicVortexAnim")
                val vortexRotation by if (isListening) {
                    infiniteTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(2800, easing = LinearEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "vortexRotation"
                    )
                } else {
                    remember { mutableFloatStateOf(0f) }
                }

                val vortexScale by if (isListening) {
                    infiniteTransition.animateFloat(
                        initialValue = 0.92f,
                        targetValue = 1.08f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(650, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "vortexScale"
                    )
                } else {
                    remember { mutableFloatStateOf(1f) }
                }

                Icon(
                    painter = painterResource(id = com.shzm.R.drawable.ic_sonic_vortex),
                    contentDescription = "Identify Track",
                    tint = Color.White,
                    modifier = Modifier
                        .size(76.dp)
                        .scale(vortexScale)
                        .graphicsLayer { rotationZ = vortexRotation }
                )
            }
        }
    }
}
