package com.example

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.MyApplicationTheme
import android.content.Context

class MainActivity : ComponentActivity() {

    private val viewModel: MacroViewModel by viewModels {
        MacroViewModel.Factory(applicationContext as Application)
    }

    override fun attachBaseContext(newBase: Context) {
        val lang = LocaleHelper.getSavedLanguage(newBase)
        val context = LocaleHelper.applyLocale(newBase, lang)
        super.attachBaseContext(context)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val lang = LocaleHelper.getSavedLanguage(this)
        LocaleHelper.applyLocale(this, lang)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent
                ) { innerPadding ->
                    GlassMacroDashboard(
                        viewModel = viewModel,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkPermissions()
    }
}

@Composable
fun GlassMacroDashboard(
    viewModel: MacroViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val points by viewModel.pointsState.collectAsStateWithLifecycle()

    val isOverlayGranted by viewModel.isOverlayPermissionGranted.collectAsStateWithLifecycle()
    val isAccessibilityGranted by viewModel.isAccessibilityPermissionGranted.collectAsStateWithLifecycle()

    // Base Sophisticated Dark Solid True Black background
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0F0F0F))
            .verticalScroll(scrollState)
            .padding(20.dp)
    ) {
        val isArabic = context.resources.configuration.locales[0].language == "ar"

        Column(
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            // 1. App Header Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp, top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isArabic) "جلاس تاتش" else "GlassTouch",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = "GlassTouch Macro v1.0",
                        color = Color(0xFF94A3B8), // Slate-400
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Row holding Language direct switch and active indicator
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Globe / Language toggle icon in Glassmorphism style
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                            .clickable {
                                val newLang = if (isArabic) "en" else "ar"
                                LocaleHelper.saveLanguage(context, newLang)
                                LocaleHelper.applyLocale(context, newLang)
                                // Recreate activity to force update of layout direction and configuration instantly
                                (context as? android.app.Activity)?.recreate()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "🌐",
                            fontSize = 17.sp,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }

                    // Header active indicator badge (Emerald green indicator pill)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color.White.copy(alpha = 0.03f))
                            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(99.dp))
                            .clickable { viewModel.toggleService() }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        val isActive = settings.isServiceEnabled
                        Text(
                            text = if (isActive) (if (isArabic) "نشط" else "Active") else (if (isArabic) "متوقف" else "Inactive"),
                            color = if (isActive) Color(0xFF34D399) else Color(0xFF94A3B8),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(20.dp)
                                .clip(CircleShape)
                                .background(if (isActive) Color(0xFF10B981).copy(alpha = 0.2f) else Color.White.copy(alpha = 0.1f))
                                .border(1.dp, if (isActive) Color(0xFF10B981).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.2f), CircleShape)
                                .padding(2.dp),
                            contentAlignment = if (isActive) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) Color(0xFF34D399) else Color.White.copy(alpha = 0.4f))
                            )
                        }
                    }
                }
            }

            // 2. Onboarding / Permissions Checklist Card (GlassSurfaceCard with ultra rounded corners)
            GlassSurfaceCard {
                Text(
                    text = context.getString(R.string.onboarding_title),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                // Permission item 1
                PermissionCheckRow(
                    label = context.getString(R.string.perm_overlay),
                    isGranted = isOverlayGranted,
                    onGrantClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    }
                )

                Divider(color = Color.White.copy(alpha = 0.05f), modifier = Modifier.padding(vertical = 10.dp))

                // Permission item 2
                PermissionCheckRow(
                    label = context.getString(R.string.perm_accessibility),
                    isGranted = isAccessibilityGranted,
                    onGrantClick = {
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        context.startActivity(intent)
                    }
                )

                // Unified glowing verification badge if fully ready
                if (isOverlayGranted && isAccessibilityGranted) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF10B981).copy(alpha = 0.1f))
                            .border(1.dp, Color(0xFF10B981).copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "✓",
                                color = Color(0xFF34D399),
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp
                            )
                            Text(
                                text = context.getString(R.string.perm_granted),
                                color = Color(0xFF34D399),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // 3. Compact Main Operational Power Card
            GlassSurfaceCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = context.getString(R.string.global_switch),
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (settings.isServiceEnabled) context.getString(R.string.service_running) else context.getString(R.string.service_stopped),
                            color = if (settings.isServiceEnabled) Color(0xFF34D399) else Color.White.copy(alpha = 0.5f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Tactile Master Switch in sleek Glass style
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(
                                if (settings.isServiceEnabled) Color(0xFF10B981) else Color.White.copy(alpha = 0.08f)
                            )
                            .clickable { viewModel.toggleService() }
                            .padding(3.dp),
                        contentAlignment = if (settings.isServiceEnabled) Alignment.CenterEnd else Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                    }
                }
            }

            // 4. Grid Configuration and Feature Controls
            if (settings.isServiceEnabled) {
                // Two Column Grid matching design
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Column 1: Click Countdown Delay configuration
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(32.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(32.dp))
                            .padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Mini blue indicator ring matching Tailwind design
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF3B82F6).copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .border(2.dp, Color(0xFF60A5FA), CircleShape)
                                        )
                                    }

                                    // Dedicated Pause/Play toggle inside Delayed Click info card
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(if (settings.isDelayedClickPaused) Color(0xFFEF4444).copy(alpha = 0.15f) else Color(0xFF10B981).copy(alpha = 0.15f))
                                            .border(1.dp, if (settings.isDelayedClickPaused) Color(0xFFEF4444).copy(alpha = 0.35f) else Color(0xFF10B981).copy(alpha = 0.35f), CircleShape)
                                            .clickable { viewModel.toggleDelayedClickPaused(!settings.isDelayedClickPaused) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (settings.isDelayedClickPaused) "▶️" else "⏸️",
                                            fontSize = 10.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) "تأخير النقرة" else "Click Delay",
                                        color = Color(0xFF94A3B8), // slate-400
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (settings.isDelayedClickPaused) "⏸️" else "🟢",
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            Column {
                                Text(
                                    text = "${settings.delayedClickMs} ms",
                                    color = if (settings.isDelayedClickPaused) Color.White.copy(alpha = 0.5f) else Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraLight,
                                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                // Styled Mini Progress bar representer
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.1f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(fraction = (settings.delayedClickMs / 500f).coerceIn(0f, 1f))
                                            .clip(CircleShape)
                                            .background(if (settings.isDelayedClickPaused) Color.Gray else Color(0xFF60A5FA))
                                    )
                                }
                            }
                        }
                    }

                    // Column 2: Macro Mode Configuration
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(32.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(32.dp))
                            .padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Mini purple indicator block matching Tailwind design
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF8B5CF6).copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .border(1.dp, Color(0xFFA78BFA), RoundedCornerShape(2.dp))
                                        )
                                    }

                                    // Dedicated Pause/Play toggle inside Macro Mode card
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(if (settings.isMacroPaused) Color(0xFFEF4444).copy(alpha = 0.15f) else Color(0xFF10B981).copy(alpha = 0.15f))
                                            .border(1.dp, if (settings.isMacroPaused) Color(0xFFEF4444).copy(alpha = 0.35f) else Color(0xFF10B981).copy(alpha = 0.35f), CircleShape)
                                            .clickable { viewModel.toggleMacroPaused(!settings.isMacroPaused) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (settings.isMacroPaused) "▶️" else "⏸️",
                                            fontSize = 10.sp
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (isArabic) "وضع الماكرو" else "Macro Mode",
                                        color = Color(0xFF94A3B8), // slate-400
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (settings.isMacroPaused) "⏸️" else "🟢",
                                        fontSize = 10.sp
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (settings.isMacroActive) {
                                        if (settings.isMacroPaused) {
                                            (if (isArabic) "موقوف مؤقتاً" else "Paused")
                                        } else {
                                            (if (isArabic) "متعدد" else "Multi")
                                        }
                                    } else {
                                        (if (isArabic) "مغلق" else "Off")
                                    },
                                    color = if (settings.isMacroActive) {
                                        if (settings.isMacroPaused) Color(0xFFFDA4AF) else Color(0xFFC084FC)
                                    } else {
                                        Color.White.copy(alpha = 0.4f)
                                    },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.06f))
                                        .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                                        .clickable { viewModel.toggleMacro(!settings.isMacroActive) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (settings.isMacroActive) "✓" else "+",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Visual Customization Panel (Size and Opacity)
                GlassSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isArabic) "تخصيص المظهر" else "Visual Design",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = if (isArabic) "زجاجي" else "Glassy",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Slider 1: Button Opacity Level
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = context.getString(R.string.button_opacity),
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${(settings.buttonOpacity * 100).toInt()}%",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = settings.buttonOpacity,
                        onValueChange = { viewModel.updateOpacity(it) },
                        valueRange = 0.2f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White.copy(alpha = 0.5f),
                            inactiveTrackColor = Color.White.copy(alpha = 0.08f)
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Slider 2: Button Scale
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = context.getString(R.string.button_size),
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${settings.buttonScale} dp",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = settings.buttonScale.toFloat(),
                        onValueChange = { viewModel.updateScale(it.toInt()) },
                        valueRange = 40f..90f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White.copy(alpha = 0.5f),
                            inactiveTrackColor = Color.White.copy(alpha = 0.08f)
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Slider 3: Delay duration MS settings (displayed beautifully inside redesign layout)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = context.getString(R.string.delay_duration),
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${settings.delayedClickMs} ms",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = settings.delayedClickMs.toFloat(),
                        onValueChange = { viewModel.updateDelayedMs(it.toInt()) },
                        valueRange = 10f..500f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color(0xFF60A5FA),
                            inactiveTrackColor = Color.White.copy(alpha = 0.08f)
                        )
                    )
                }

                // 6. Detailed Feature Switches Inside Glass
                GlassSurfaceCard {
                    // Feature 1: Delayed Button
                    FeatureSwitchRow(
                        title = context.getString(R.string.delayed_click_mode),
                        checked = settings.isDelayedButtonVisible,
                        onCheckedChange = { viewModel.toggleDelayedButton(it) }
                    )

                    AnimatedVisibility(visible = settings.isDelayedButtonVisible) {
                        Column {
                            Spacer(modifier = Modifier.height(4.dp))
                            FeatureSwitchRow(
                                title = "  ↳ " + (if (isArabic) "إيقاف مؤقت للنقر المتأخر" else "Pause Delayed Touch"),
                                checked = settings.isDelayedClickPaused,
                                onCheckedChange = { viewModel.toggleDelayedClickPaused(it) }
                            )
                        }
                    }

                    Divider(color = Color.White.copy(alpha = 0.04f), modifier = Modifier.padding(vertical = 10.dp))

                    // Feature 2: Macro System (Master/Slave)
                    FeatureSwitchRow(
                        title = context.getString(R.string.macro_mode),
                        checked = settings.isMacroActive,
                        onCheckedChange = { viewModel.toggleMacro(it) }
                    )

                    AnimatedVisibility(visible = settings.isMacroActive) {
                        Column {
                            Spacer(modifier = Modifier.height(4.dp))
                            FeatureSwitchRow(
                                title = "  ↳ " + (if (isArabic) "إيقاف مؤقت للماكرو" else "Pause Macro Buttons"),
                                checked = settings.isMacroPaused,
                                onCheckedChange = { viewModel.toggleMacroPaused(it) }
                            )
                        }
                    }

                    // Floating Point controls displayed within Macro expansion
                    AnimatedVisibility(
                        visible = settings.isMacroActive,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Button(
                                    onClick = { viewModel.addSlavePoint() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.05f)),
                                    border = borderStroke(Color.White.copy(alpha = 0.15f)),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = context.getString(R.string.add_btn),
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Button(
                                    onClick = { viewModel.clearSlavePoints() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.1f)),
                                    border = borderStroke(Color(0xFFEF4444).copy(alpha = 0.25f)),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = context.getString(R.string.clear_btn),
                                        color = Color(0xFFFCA5A5),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            
                            // Displays number of active slave points in macro list UI
                            if (points.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (isArabic) "النقاط المضافة حالياً: ${points.size}" else "Current points loaded: ${points.size}",
                                    color = Color(0xFFC084FC),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = if (isArabic) TextAlign.Right else TextAlign.Left
                                )
                            }
                        }
                    }

                    Divider(color = Color.White.copy(alpha = 0.04f), modifier = Modifier.padding(vertical = 10.dp))

                    // Feature 3: Proxy Shortcut Button
                    FeatureSwitchRow(
                        title = context.getString(R.string.proxy_click_mode),
                        checked = settings.isProxyActive,
                        onCheckedChange = { viewModel.toggleProxy(it) }
                    )

                    Divider(color = Color.White.copy(alpha = 0.04f), modifier = Modifier.padding(vertical = 10.dp))

                    // Feature 4: Invisible Mode (Temp Mode modifier)
                    FeatureSwitchRow(
                        title = context.getString(R.string.invisible_mode),
                        checked = !settings.isUiVisible,
                        onCheckedChange = { viewModel.toggleUiVisible(!it) }
                    )
                }
            }

            // 7. Dynamic Mini Icon Visualizer/Footer preview matching Design HTML
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left elements: sleek indicator boxes representing options
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White.copy(alpha = 0.04f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .border(1.5.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                        )
                    }

                    Column {
                        Box(
                            modifier = Modifier
                                .size(width = 24.dp, height = 3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.4f))
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Box(
                            modifier = Modifier
                                .size(width = 24.dp, height = 3.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.2f))
                        )
                    }
                }

                // Center right elements: Responsive Star Floating Button Live Preview
                Box(
                    modifier = Modifier.size(72.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    // Responsive button preview representing setting parameters
                    Box(
                        modifier = Modifier
                            .size((settings.buttonScale * 0.8f).coerceIn(38f, 64f).dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.12f * settings.buttonOpacity),
                                        Color.White.copy(alpha = 0.02f * settings.buttonOpacity)
                                    )
                                )
                            )
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = (0.28f * settings.buttonOpacity).coerceAtLeast(0.1f)),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.4f))
                        )
                    }

                    // Floating Green "LIVE / مباشر" Badge
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF10B981))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (isArabic) "مُباشر" else "LIVE",
                            color = Color.Black,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                // Hide All floating buttons toggle button from template footer
                Button(
                    onClick = { viewModel.toggleUiVisible(!settings.isUiVisible) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (settings.isUiVisible) Color.White else Color.White.copy(alpha = 0.1f)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = if (settings.isUiVisible) {
                            (if (isArabic) "إخفاء الكل" else "Hide All")
                        } else {
                            (if (isArabic) "إظهار الكل" else "Show All")
                        },
                        color = if (settings.isUiVisible) Color.Black else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 8. User Instructions Manual (Sleek fiberglass design card)
            GlassSurfaceCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = context.getString(R.string.instructions_title),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = context.getString(R.string.instructions_text),
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

/**
 * Reusable fiberglass transparent design surface container card
 */
@Composable
fun GlassSurfaceCard(
    modifier: Modifier = Modifier,
    glowColor: Color = Color.Transparent,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(
                width = 1.dp,
                color = if (glowColor != Color.Transparent) glowColor.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(32.dp)
            )
            .padding(20.dp)
    ) {
        Column {
            content()
        }
    }
}

/**
 * Toggle Row Composable
 */
@Composable
fun FeatureSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF10B981), // Emerald active green
                uncheckedThumbColor = Color.White.copy(alpha = 0.4f),
                uncheckedTrackColor = Color.White.copy(alpha = 0.08f),
                uncheckedBorderColor = Color.White.copy(alpha = 0.15f)
            )
        )
    }
}

/**
 * Custom check Row helper for permissions checklist
 */
@Composable
fun PermissionCheckRow(
    label: String,
    isGranted: Boolean,
    onGrantClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )

        if (isGranted) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF10B981).copy(alpha = 0.15f))
                    .border(1.dp, Color(0xFF10B981).copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = LocalContext.current.getString(R.string.perm_granted),
                    color = Color(0xFF34D399),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Button(
                onClick = onGrantClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.08f)),
                border = borderStroke(Color.White.copy(alpha = 0.15f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text(
                    text = LocalContext.current.getString(R.string.perm_grant),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Reusable border Stroke factory to avoid Android SDK compile collisions
 */
private fun borderStroke(color: Color) = androidx.compose.foundation.BorderStroke(1.dp, color)
