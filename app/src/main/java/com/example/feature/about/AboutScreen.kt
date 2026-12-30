package com.example.feature.about

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.SectionHeader
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.TacticalCard

@Composable
fun AboutScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = contentPadding.calculateTopPadding())
    ) {
        SubScreenHeader(
            title = stringResource(R.string.screen_about),
            subtitle = "Version ${BuildConfig.VERSION_NAME}",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 4.dp,
                bottom = contentPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                TacticalCard {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.mt_man_icon_fg_1798659363825),
                            contentDescription = "MT MAN",
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Text("MT MAN", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Mobile Gaming Performance, Stability & Diagnostic Manager",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "v${BuildConfig.VERSION_NAME} • Apache License 2.0",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item { SectionHeader(title = "Engineering Honesty Principles") }
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("• Zero fabricated FPS, ping, or thermal numbers.")
                        Text("• Display refresh rate (Hz) is never presented as game FPS.")
                        Text("• Missing hardware gyroscopes are clearly disclosed.")
                        Text("• Shizuku ADB mode (UID 2000) is never advertised as ROOT.")
                        Text("• No game memory reading, input injection, or anti-cheat bypass.")
                        Text("• Local-only Room storage with zero silent telemetry uploads.")
                    }
                }
            }

            item { SectionHeader(title = "Open-Source Integrations") }
            item {
                TacticalCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("• Shizuku API (dev.rikka.shizuku:api 13.1.5)")
                        Text("• Jetpack Compose & Material 3")
                        Text("• Android Room & DataStore Preferences")
                        Text("• OkHttp (bounded HTTPS throughput tests)")
                        Text("• Kotlinx Coroutines & Serialization")
                    }
                }
            }
        }
    }
}
