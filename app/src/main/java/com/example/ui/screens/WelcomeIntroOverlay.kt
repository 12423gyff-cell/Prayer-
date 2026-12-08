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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
 * شاشة الترحيب السينمائية بملء الشاشة الكامل (Fullscreen Edge-to-Edge):
 * 1. تشغّل الفيديو بملء الشاشة الكامل (CENTER_CROP) من الحافة للحافة بدون أي صورة خلفية منفصلة،
 *    فلا تظهر أي حواف أو هلال مكسور أعلى أو أسفل الفيديو على أي مقاس شاشة.
 * 2. عند انتهاء الفيديو الطبيعي، يتم التقاط وتجميد الإطار الأخير الفعلي من الفيديو نفسه (Bitmap)
 *    أو تثبيت السطح على آخر إطار مع تحرير MediaPlayer، فيظهر الترحيب فوق آخر إطار في الفيديو مباشرةً
 *    بصفر قفزة بصرية وصفر وميض أسود.
 * 3. تعرض كلمة «مرحباً يا [الاسم]» باللون الأبيض النقي الكبير (#FFFFFF) مع ظل ناعم راقٍ وميلان فني (-6°).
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
    var frozenLastFrame by remember { mutableStateOf<ImageBitmap?>(null) }
    var showGreetingCard by remember { mutableStateOf(false) }
    var canTouchSkip by remember { mutableStateOf(false) }
    var draftName by remember(savedUserName) { mutableStateOf(savedUserName) }
    var justConfirmedName by remember { mutableStateOf(false) }

    val rtlRevealProgress by animateFloatAsState(
        targetValue = if (showGreetingCard) 1f else 0f,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "rtlCalligraphyReveal"
    )

    // Enable instant touch-to-skip after 400ms and provide a safety timeout if hardware video decoder stalls (>10s)
    LaunchedEffect(Unit) {
        delay(400L)
        canTouchSkip = true
        delay(9_600L)
        if (!videoFinished) {
            videoFinished = true
            showGreetingCard = true
        }
    }

    // When video completes naturally, reveal the slanted iPhone-style white greeting on the frozen last frame
    LaunchedEffect(videoFinished, savedUserName, justConfirmedName) {
        if (videoFinished) {
            showGreetingCard = true
            if (savedUserName.isNotBlank() && !justConfirmedName) {
                delay(2_200L)
                onDismissIntro()
            }
        }
    }

    // When the user types and confirms their name on first launch, showcase the white "مرحباً يا [الاسم]" then enter Home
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
        val highResFinalBackdrop = painterResource(R.drawable.img_intro_final_frame)

        // Layer 1: Fullscreen Edge-to-Edge Video Player (TextureView with CENTER_CROP).
        // Remains mounted until frozenLastFrame is captured so there is zero black flash.
        if (frozenLastFrame == null) {
            SeamlessIntroVideoPlayer(
                context = context,
                shouldFreezeNow = videoFinished,
                onFrameFrozenAndCompleted = { capturedBitmap ->
                    if (capturedBitmap != null) {
                        frozenLastFrame = capturedBitmap
                    }
                    videoFinished = true
                    showGreetingCard = true
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Layer 2: Exact Frozen Final Frame captured directly from the video TextureView
        frozenLastFrame?.let { frameBitmap ->
            Image(
                bitmap = frameBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Layer 2b: High-resolution lossless artwork fading in smoothly immediately after the video finishes
        AnimatedVisibility(
            visible = videoFinished,
            enter = fadeIn(animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)),
            exit = fadeOut(animationSpec = tween(durationMillis = 200)),
            modifier = Modifier.fillMaxSize()
        ) {
            Image(
                painter = highResFinalBackdrop,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("welcome_high_res_backdrop")
            )
        }

        // Layer 3: Subtle atmospheric vignette once greeting appears for crystal-clear pure-white readability
        if (showGreetingCard) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x40041A16),
                                Color(0x75041F1B),
                                Color(0x66041A16)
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
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("welcome_skip_button")
            ) {
                Text(
                    text = "تخطي للدخول",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Layer 4: Slanted Pure-White Large iPhone-Style Calligraphy Greeting ("مرحباً") & Name Input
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
                // Top ornamental pure-white accent bar
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier
                        .widthIn(min = 76.dp, max = 104.dp)
                        .height(2.5.dp)
                ) {}

                Spacer(modifier = Modifier.height(16.dp))

                // Enlarged pure-white Arabic calligraphy greeting ("مرحباً بك يا [الاسم]") with generous zero-clip bounds
                val adaptiveNameFontSize = when {
                    activeDisplayName.length > 20 -> 44.sp
                    activeDisplayName.length > 14 -> 52.sp
                    else -> 62.sp
                }
                val adaptiveNameLineHeight = when {
                    activeDisplayName.length > 20 -> 68.sp
                    activeDisplayName.length > 14 -> 78.sp
                    else -> 92.sp
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            val revealWidth = size.width * rtlRevealProgress
                            val leftEdge = (size.width - revealWidth - 28f).coerceAtLeast(-28f)
                            clipRect(
                                left = leftEdge,
                                top = -80f,
                                right = size.width + 28f,
                                bottom = size.height + 80f
                            ) {
                                this@drawWithContent.drawContent()
                            }
                        }
                ) {
                    EngravedCalligraphyText(
                        text = if (activeDisplayName.isNotBlank()) "مرحباً بك يا" else "مرحباً بك",
                        fontFamily = com.example.ui.theme.UrduTypesettingFontFamily,
                        fontSize = if (activeDisplayName.isNotBlank()) 66.sp else 74.sp,
                        lineHeight = if (activeDisplayName.isNotBlank()) 98.sp else 108.sp,
                        slantDegrees = -4f,
                        useGoldenIvoryBrush = false,
                        solidColor = Color.White,
                        shadowColor = Color(0xEC01120F),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("welcome_engraved_heading")
                    )

                    if (activeDisplayName.isNotBlank()) {
                        EngravedCalligraphyText(
                            text = activeDisplayName,
                            fontFamily = com.example.ui.theme.UrduTypesettingFontFamily,
                            fontSize = adaptiveNameFontSize,
                            lineHeight = adaptiveNameLineHeight,
                            slantDegrees = -4f,
                            useGoldenIvoryBrush = false,
                            solidColor = Color.White,
                            shadowColor = Color(0xEC01120F),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            modifier = Modifier.testTag("welcome_engraved_user_name")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "رفيق الصلاة والسنن",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color(0xFFEBD29A),
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 0.5.sp
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                // First-time Name Entry Box (hidden once the user already saved their name)
                if (savedUserName.isBlank() && !justConfirmedName) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0x9405241F),
                        border = BorderStroke(1.3.dp, Color(0xB8E1C06D)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "اكتب اسمك ليظهر لك الترحيب بحجم واضح وجميل عند كل فتح للتطبيق",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color.White,
                                    fontSize = 13.sp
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
                                            color = Color.White.copy(alpha = 0.72f)
                                        ),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                },
                                textStyle = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = ArefRuqaaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 27.sp,
                                    lineHeight = 42.sp,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFFE1C06D),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.75f),
                                    focusedContainerColor = Color(0x36FFFFFF),
                                    unfocusedContainerColor = Color(0x1FFFFFFF),
                                    cursorColor = Color.White,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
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
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF0B2E28),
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
                                        color = Color(0xFF0B2E28)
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
                                        color = Color.White.copy(alpha = 0.92f)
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
                            color = Color.White.copy(alpha = 0.75f)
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
    shouldFreezeNow: Boolean,
    onFrameFrozenAndCompleted: (ImageBitmap?) -> Unit,
    modifier: Modifier = Modifier
) {
    val mediaPlayerRef = remember { mutableStateOf<MediaPlayer?>(null) }
    val textureViewRef = remember { mutableStateOf<TextureView?>(null) }
    val hasFrozenRef = remember { mutableStateOf(false) }

    fun captureCurrentFrameAndRelease() {
        if (hasFrozenRef.value) return
        hasFrozenRef.value = true
        val captured = runCatching {
            val tv = textureViewRef.value
            if (tv != null && tv.isAvailable && tv.width > 0 && tv.height > 0) {
                tv.bitmap?.asImageBitmap()
            } else {
                null
            }
        }.getOrNull()
        runCatching { mediaPlayerRef.value?.pause() }
        onFrameFrozenAndCompleted(captured)
    }

    LaunchedEffect(shouldFreezeNow) {
        if (shouldFreezeNow && !hasFrozenRef.value) {
            captureCurrentFrameAndRelease()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaPlayerRef.value?.stop() }
            runCatching { mediaPlayerRef.value?.release() }
            mediaPlayerRef.value = null
            textureViewRef.value = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                textureViewRef.value = this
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
                                applyCenterCropTransform(
                                    textureView = this@apply,
                                    viewWidth = width,
                                    viewHeight = height,
                                    videoWidth = player.videoWidth,
                                    videoHeight = player.videoHeight
                                )
                                player.start()
                            }
                            mp.setOnVideoSizeChangedListener { _, vWidth, vHeight ->
                                applyCenterCropTransform(
                                    textureView = this@apply,
                                    viewWidth = this@apply.width,
                                    viewHeight = this@apply.height,
                                    videoWidth = vWidth,
                                    videoHeight = vHeight
                                )
                            }
                            mp.setOnCompletionListener {
                                captureCurrentFrameAndRelease()
                            }
                            mp.setOnErrorListener { _, _, _ ->
                                captureCurrentFrameAndRelease()
                                true
                            }
                            mp.prepareAsync()
                        }.onFailure {
                            captureCurrentFrameAndRelease()
                        }
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int
                    ) {
                        val player = mediaPlayerRef.value ?: return
                        applyCenterCropTransform(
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
 * Applies full-screen edge-to-edge Center-Crop transform to the TextureView so that the video
 * fills 100% of the screen width and height seamlessly without any letterbox or pillarbox bars.
 */
private fun applyCenterCropTransform(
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
        // Video is wider than screen: match full height and scale width proportionally to fill edge-to-edge
        scaleX = videoAspect / viewAspect
        scaleY = 1f
    } else {
        // Video is taller than screen: match full width and scale height proportionally to fill edge-to-edge
        scaleX = 1f
        scaleY = viewAspect / videoAspect
    }

    val pivotX = viewWidth / 2f
    val pivotY = viewHeight / 2f
    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, pivotX, pivotY)
    }
    textureView.setTransform(matrix)
}
