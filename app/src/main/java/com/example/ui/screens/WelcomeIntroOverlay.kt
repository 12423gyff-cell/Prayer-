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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.ArefRuqaaFontFamily
import com.example.ui.theme.EngravedWelcomeNameStyle
import com.example.ui.theme.EngravedWelcomeTitleStyle
import com.example.ui.theme.GoldAccent
import kotlinx.coroutines.delay

/**
 * شاشة الترحيب السينمائية عند فتح التطبيق:
 * 1. تشغّل الفيديو بملء الشاشة وزوايا التطبيق بالكامل (Center-Crop) دون أي عناصر تحكم مرئية.
 * 2. تحترم وضع الصامت في الهاتف (تشغّل المؤثر الصوتي الهادئ في الوضع العام فقط).
 * 3. تثبت في نهاية الفيديو بسلاسة تامة على الإطار الزمردي المذهّب الأخير (img_intro_final_frame).
 * 4. تعرض رسالة ترحيبية بيضاء منقوشة بأسلوب شاشات iPhone الفاخرة («مرحباً بك» / «مرحباً يا ...»).
 * 5. تدعم التخطي الفوري باللمس عندما يكون الاسم محفوظاً لضمان سرعة واستقرار الدخول في كل مرة.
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
    var showGreetingCard by remember { mutableStateOf(false) }
    var draftName by remember(savedUserName) { mutableStateOf(savedUserName) }
    var justConfirmedName by remember { mutableStateOf(false) }

    // Reveal the engraved greeting smoothly and ensure a deterministic fallback timer if hardware decoder lags
    LaunchedEffect(Unit) {
        delay(1_200L)
        showGreetingCard = true
        delay(3_200L)
        videoFinished = true
    }

    // When video finishes and the user already had a saved name, hold the engraved greeting for 1.8s then transition to Home
    LaunchedEffect(videoFinished, savedUserName, justConfirmedName) {
        if (videoFinished && savedUserName.isNotBlank() && !justConfirmedName) {
            showGreetingCard = true
            delay(1_800L)
            onDismissIntro()
        }
    }

    // When the user types and confirms their name on first launch, show the full engraved "مرحباً يا [الاسم]" for 1.4s then enter Home
    LaunchedEffect(justConfirmedName) {
        if (justConfirmedName) {
            delay(1_400L)
            onDismissIntro()
        }
    }

    val touchToSkipInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF062C27))
            .clickable(
                interactionSource = touchToSkipInteraction,
                indication = null
            ) {
                // Allow instant touch-to-skip when user already saved their name
                if (savedUserName.isNotBlank()) {
                    onDismissIntro()
                } else {
                    showGreetingCard = true
                    videoFinished = true
                }
            }
            .testTag("welcome_intro_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Layer 1 (Base): Final frame image permanently anchored full-screen so when the video completes,
        // it rests on the exact final frame with zero black flash.
        Image(
            painter = painterResource(R.drawable.img_intro_final_frame),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Layer 2: Edge-to-Edge Full-Screen Decorative Video (no controls, no pause, center-cropped to screen corners)
        if (!videoFinished) {
            SeamlessIntroVideoPlayer(
                context = context,
                onVideoCompleted = {
                    showGreetingCard = true
                    videoFinished = true
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (videoFinished) 0f else 1f)
            )
        }

        // Layer 3: Subtle vignette for high-contrast white engraved calligraphy readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x33000000),
                            Color(0x55041F1B),
                            Color(0x44000000)
                        )
                    )
                )
        )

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
                color = Color(0x4D04221E),
                border = BorderStroke(0.8.dp, GoldAccent.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("welcome_skip_button")
            ) {
                Text(
                    text = "تخطي للدخول",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = Color.White.copy(alpha = 0.92f),
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Layer 4: Engraved White Calligraphy Greeting & Name Input / Confirmation
        AnimatedVisibility(
            visible = showGreetingCard,
            enter = fadeIn(animationSpec = tween(550)) + scaleIn(
                initialScale = 0.95f,
                animationSpec = tween(550)
            ),
            exit = fadeOut(animationSpec = tween(350))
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
                // Top ornamental golden-white divider
                Surface(
                    shape = RoundedCornerShape(50),
                    color = GoldAccent.copy(alpha = 0.75f),
                    modifier = Modifier
                        .widthIn(min = 72.dp, max = 96.dp)
                        .height(2.5.dp)
                ) {}

                Spacer(modifier = Modifier.height(18.dp))

                // Primary engraved white iPhone-style Arabic greeting ("مرحباً بك" or "مرحباً يا")
                Text(
                    text = if (activeDisplayName.isNotBlank()) "مرحباً يا" else "مرحباً بك",
                    style = EngravedWelcomeTitleStyle,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag("welcome_engraved_heading")
                )

                // Live engraved name display directly underneath in the exact same white calligraphic style
                if (activeDisplayName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activeDisplayName,
                        style = EngravedWelcomeNameStyle,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("welcome_engraved_user_name")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "رفيق الصلاة والسنن",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = GoldAccent,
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
                        color = Color(0x59052924),
                        border = BorderStroke(1.2.dp, GoldAccent.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "اختر اسمك ليُحفظ في ذاكرة التطبيق ويظهر في ترحيبك دائماً",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color.White.copy(alpha = 0.9f)
                                ),
                                textAlign = TextAlign.Center
                            )

                            OutlinedTextField(
                                value = draftName,
                                onValueChange = { if (it.length <= 30) draftName = it },
                                placeholder = {
                                    Text(
                                        text = "اكتب اسمك هنا (مثال: محمد، علي…)",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = Color.White.copy(alpha = 0.6f)
                                        ),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                },
                                textStyle = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = ArefRuqaaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 24.sp,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.White,
                                    unfocusedBorderColor = GoldAccent.copy(alpha = 0.7f),
                                    focusedContainerColor = Color(0x33FFFFFF),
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
                                    containerColor = GoldAccent,
                                    contentColor = Color(0xFF062C27),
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
                                        fontWeight = FontWeight.Bold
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
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                )
                            }
                        }
                    }
                } else {
                    // Subtle ornamental divider underneath the saved name
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth(0.6f)
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            thickness = 0.8.dp,
                            color = GoldAccent.copy(alpha = 0.65f)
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
            runCatching {
                mediaPlayerRef.value?.stop()
            }
            runCatching {
                mediaPlayerRef.value?.release()
            }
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
 * Scales the video to fill 100% of the screen width and height (Center-Crop) so there are
 * never black bars and the video matches the exact corners and dimensions of the app.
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
        scaleX = videoAspect / viewAspect
        scaleY = 1f
    } else {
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
