package com.example.ui.screens

import android.content.Context
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.ui.components.EngravedCalligraphyText
import com.example.ui.theme.ArefRuqaaFontFamily
import com.example.ui.theme.GoldAccent
import kotlinx.coroutines.delay

/**
 * شاشة الترحيب السينمائية عند فتح التطبيق (الإصدار الهندسي v2.0):
 * 1. تشغّل الفيديو كاملاً بدون أي اقتصاص (Frame-Exact Fit) فوق خلفية زمردية متطابقة (#0E3B33).
 * 2. عند انتهاء الفيديو الطبيعي (STATE_ENDED / onCompletion)، تتلاشى طبقة الفيديو خلال 350ms
 *    لتستقر بسلاسة مطلقة وصفر قفزة بصرية على الإطار النهائي المطابق (img_intro_final_frame)، ثم تحرر موارد المشغل فوراً.
 * 3. تعرض نقش «مرحباً» واسم المستخدم بخط الرقعة العربي الأصيل مائلاً بزاوية فنية (-6°) مع حركة ظهور
 *    من اليمين إلى اليسار (RTL Reveal Mask) وتدرج عاجي-ذهبي وظل نحت عميق يحاكي ترحيب أجهزة iPhone.
 * 4. تدعم التخطي باللمس بعد 400ms عندما يكون الاسم محفوظاً لضمان سرعة الدخول.
 */
@Composable
fun WelcomeIntroOverlay(
    savedUserName: String,
    onSaveUserNameAndContinue: (String) -> Unit,
    onDismissIntro: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var videoFinished by remember { mutableStateOf(false) }
    var releaseVideoResources by remember { mutableStateOf(false) }
    var showGreetingCard by remember { mutableStateOf(false) }
    var canTouchSkip by remember { mutableStateOf(false) }
    var draftName by remember(savedUserName) { mutableStateOf(savedUserName) }
    var justConfirmedName by remember { mutableStateOf(false) }

    val videoLayerAlpha by animateFloatAsState(
        targetValue = if (videoFinished) 0f else 1f,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        finishedListener = { alpha ->
            if (alpha == 0f) {
                releaseVideoResources = true
            }
        },
        label = "videoCrossfadeAlpha"
    )

    val rtlRevealProgress by animateFloatAsState(
        targetValue = if (showGreetingCard) 1f else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "rtlCalligraphyReveal"
    )

    // Enable instant touch-to-skip after 400ms and provide a safety timeout only if hardware video decoder stalls (>10s)
    LaunchedEffect(Unit) {
        delay(400L)
        canTouchSkip = true
        delay(9_600L)
        if (!videoFinished) {
            videoFinished = true
            showGreetingCard = true
        }
    }

    // When video completes naturally, reveal the slanted iPhone-style engraved greeting on the final frame
    LaunchedEffect(videoFinished, savedUserName, justConfirmedName) {
        if (videoFinished) {
            showGreetingCard = true
            if (savedUserName.isNotBlank() && !justConfirmedName) {
                delay(2_200L)
                onDismissIntro()
            }
        }
    }

    // When the user types and confirms their name on first launch, showcase the engraved "مرحباً يا [الاسم]" then enter Home
    LaunchedEffect(justConfirmedName) {
        if (justConfirmedName) {
            showGreetingCard = true
            delay(1_800L)
            onDismissIntro()
        }
    }

    val touchToSkipInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E3B33))
            .clickable(
                interactionSource = touchToSkipInteraction,
                indication = null
            ) {
                if (!canTouchSkip) return@clickable
                if (savedUserName.isNotBlank()) {
                    if (!videoFinished) {
                        videoFinished = true
                        showGreetingCard = true
                    } else {
                        onDismissIntro()
                    }
                } else {
                    videoFinished = true
                    showGreetingCard = true
                }
            }
            .testTag("welcome_intro_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Layer 1 (Base): Final frame image permanently pre-loaded with identical Fit scaling so when the video
        // crossfades out at completion, there is zero cropping, zero black flash, and zero visual jump.
        Image(
            painter = painterResource(R.drawable.img_intro_final_frame),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        // Layer 2: Uncropped Video Player (TextureView) with smooth 350ms alpha crossfade on completion
        if (!releaseVideoResources) {
            SeamlessIntroVideoPlayer(
                context = context,
                onVideoCompleted = {
                    videoFinished = true
                    showGreetingCard = true
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(videoLayerAlpha)
            )
        }

        // Layer 3: Subtle atmospheric vignette once greeting appears for crystal-clear engraved readability
        if (showGreetingCard) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x33041A16),
                                Color(0x66041F1B),
                                Color(0x55041A16)
                            )
                        )
                    )
            )
        }

        // Top-corner quick skip pill for instant entry anytime
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.TopEnd
        ) {
            Surface(
                onClick = onDismissIntro,
                shape = RoundedCornerShape(50),
                color = Color(0x6604221E),
                border = BorderStroke(0.9.dp, GoldAccent.copy(alpha = 0.65f)),
                modifier = Modifier.testTag("welcome_skip_button")
            ) {
                Text(
                    text = "تخطي للدخول",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = Color(0xFFFFFDF7),
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Layer 4: Slanted Engraved iPhone-Style Calligraphy Greeting ("مرحباً") & Name Input
        AnimatedVisibility(
            visible = showGreetingCard,
            enter = fadeIn(animationSpec = tween(450)) + scaleIn(
                initialScale = 0.95f,
                animationSpec = tween(500, easing = FastOutSlowInEasing)
            ),
            exit = fadeOut(animationSpec = tween(300))
        ) {
            val activeDisplayName = when {
                justConfirmedName -> draftName.trim()
                savedUserName.isNotBlank() -> savedUserName.trim()
                else -> draftName.trim()
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .padding(horizontal = 28.dp)
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Top ornamental golden-ivory bar
                Surface(
                    shape = RoundedCornerShape(50),
                    color = GoldAccent.copy(alpha = 0.85f),
                    modifier = Modifier
                        .widthIn(min = 76.dp, max = 104.dp)
                        .height(2.5.dp)
                ) {}

                Spacer(modifier = Modifier.height(16.dp))

                // Slanted (-6°) iPhone-style RTL reveal calligraphy container
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            val revealWidth = size.width * rtlRevealProgress
                            val leftEdge = (size.width - revealWidth).coerceAtLeast(0f)
                            clipRect(
                                left = leftEdge,
                                top = -24f,
                                right = size.width,
                                bottom = size.height + 24f
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                ) {
                    EngravedCalligraphyText(
                        text = if (activeDisplayName.isNotBlank()) "مرحباً يا" else "مرحباً بك",
                        fontFamily = ArefRuqaaFontFamily,
                        fontSize = 52.sp,
                        lineHeight = 76.sp,
                        slantDegrees = -6f,
                        useGoldenIvoryBrush = true,
                        shadowColor = Color(0xDD021512),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("welcome_engraved_heading")
                    )

                    if (activeDisplayName.isNotBlank()) {
                        EngravedCalligraphyText(
                            text = activeDisplayName,
                            fontFamily = ArefRuqaaFontFamily,
                            fontSize = 44.sp,
                            lineHeight = 66.sp,
                            slantDegrees = -6f,
                            useGoldenIvoryBrush = true,
                            shadowColor = Color(0xDD021512),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("welcome_engraved_user_name")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "رفيق الصلاة والسنن",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color(0xFFE8D2A6),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                // First-time Name Entry Box (hidden once the user already saved their name)
                if (savedUserName.isBlank() && !justConfirmedName) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0x73062621),
                        border = BorderStroke(1.2.dp, GoldAccent.copy(alpha = 0.75f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "اختر اسمك ليُحفظ في ذاكرة التطبيق ويظهر منقوشاً في ترحيبك دائماً",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color(0xFFFFFDF7)
                                ),
                                textAlign = TextAlign.Center
                            )

                            OutlinedTextField(
                                value = draftName,
                                onValueChange = { if (it.length <= 30) draftName = it },
                                placeholder = {
                                    Text(
                                        text = "اكتب اسمك هنا (مثال: محمد أحمد…)",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = Color.White.copy(alpha = 0.65f)
                                        ),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                },
                                textStyle = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = ArefRuqaaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = Color(0xFFFFFDF7),
                                    textAlign = TextAlign.Center
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFFFFFDF7),
                                    unfocusedBorderColor = GoldAccent.copy(alpha = 0.8f),
                                    focusedContainerColor = Color(0x33FFFFFF),
                                    unfocusedContainerColor = Color(0x1FFFFFFF),
                                    cursorColor = Color(0xFFFFFDF7),
                                    focusedTextColor = Color(0xFFFFFDF7),
                                    unfocusedTextColor = Color(0xFFFFFDF7)
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        val clean = draftName.trim()
                                        if (clean.isNotBlank()) {
                                            focusManager.clearFocus()
                                            onSaveUserNameAndContinue(clean)
                                            justConfirmedName = true
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("welcome_name_input")
                            )

                            Button(
                                onClick = {
                                    val clean = draftName.trim()
                                    if (clean.isNotBlank()) {
                                        focusManager.clearFocus()
                                        onSaveUserNameAndContinue(clean)
                                        justConfirmedName = true
                                    }
                                },
                                enabled = draftName.trim().isNotBlank(),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GoldAccent,
                                    contentColor = Color(0xFF0B1F1B),
                                    disabledContainerColor = Color.White.copy(alpha = 0.25f),
                                    disabledContentColor = Color.White.copy(alpha = 0.55f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("welcome_save_name_button")
                            ) {
                                Text(
                                    text = "حفظ الاسم والدخول",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0B1F1B)
                                    )
                                )
                            }

                            TextButton(
                                onClick = onDismissIntro,
                                modifier = Modifier.testTag("welcome_continue_without_name_button")
                            ) {
                                Text(
                                    text = "الدخول للرئيسية الآن",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = Color(0xFFFFFDF7).copy(alpha = 0.9f)
                                    )
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth(0.55f)
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            thickness = 1.dp,
                            color = GoldAccent.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeamlessIntroVideoPlayer(
    context: Context,
    onVideoCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mediaPlayerRef = remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayerRef.value?.stop() }
            runCatching { mediaPlayerRef.value?.release() }
            mediaPlayerRef.value = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surfaceTexture: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        runCatching {
                            val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                            val isNormalRinger = audioManager?.ringerMode == AudioManager.RINGER_MODE_NORMAL
                            val mp = MediaPlayer()
                            mediaPlayerRef.value = mp
                            mp.setSurface(Surface(surfaceTexture))
                            mp.setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                    .build()
                            )
                            val videoUri = Uri.parse("android.resource://${ctx.packageName}/${R.raw.intro_welcome_video}")
                            mp.setDataSource(ctx, videoUri)
                            mp.isLooping = false
                            val volume = if (isNormalRinger) 0.75f else 0f
                            mp.setVolume(volume, volume)
                            mp.setOnPreparedListener { player ->
                                applyUncroppedFitTransform(
                                    textureView = this@apply,
                                    viewWidth = width,
                                    viewHeight = height,
                                    videoWidth = player.videoWidth,
                                    videoHeight = player.videoHeight
                                )
                                player.start()
                            }
                            mp.setOnVideoSizeChangedListener { _, vWidth, vHeight ->
                                applyUncroppedFitTransform(
                                    textureView = this@apply,
                                    viewWidth = this@apply.width,
                                    viewHeight = this@apply.height,
                                    videoWidth = vWidth,
                                    videoHeight = vHeight
                                )
                            }
                            mp.setOnCompletionListener {
                                onVideoCompleted()
                            }
                            mp.setOnErrorListener { _, _, _ ->
                                onVideoCompleted()
                                true
                            }
                            mp.prepareAsync()
                        }.onFailure {
                            onVideoCompleted()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val player = mediaPlayerRef.value ?: return
                        applyUncroppedFitTransform(
                            textureView = this@apply,
                            viewWidth = width,
                            viewHeight = height,
                            videoWidth = player.videoWidth,
                            videoHeight = player.videoHeight
                        )
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        runCatching {
                            mediaPlayerRef.value?.release()
                            mediaPlayerRef.value = null
                        }
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        }
    )
}

/**
 * Applies exact uncropped Fit-Center transform to the TextureView so that 100% of the video frame
 * is visible without any edge cropping on tall 20:9 / 19.5:9 displays and matches ContentScale.Fit
 * on img_intro_final_frame pixel-for-pixel.
 */
private fun applyUncroppedFitTransform(
    textureView: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    videoWidth: Int,
    videoHeight: Int
) {
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return
    val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()
    val videoAspect = videoWidth.toFloat() / videoHeight.toFloat()

    val scaleX: Float
    val scaleY: Float
    if (videoAspect > viewAspect) {
        // Video is wider than view: fit width (scaleX = 1f), letterbox height proportionally
        scaleX = 1f
        scaleY = viewAspect / videoAspect
    } else {
        // Video is taller/narrower than view: fit height (scaleY = 1f), pillarbox width proportionally
        scaleX = videoAspect / viewAspect
        scaleY = 1f
    }

    val pivotX = viewWidth / 2f
    val pivotY = viewHeight / 2f
    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, pivotX, pivotY)
    }
    textureView.setTransform(matrix)
}
