package com.frenchgate.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.frenchgate.app.AppModel
import com.frenchgate.app.art.Theme
import com.frenchgate.core.Release
import com.frenchgate.core.WhatsNew

/** Shown once after an update, with everything new since the version used before. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(model: AppModel) =
    ModalBottomSheet({ model.readNews() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Theme.background) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp).testTag("whats-new"), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                PageTitle("What's new")
                LivingScene(true, Modifier.fillMaxWidth().height(150.dp))
                Releases(model.news)
            }
            GateButton("Continue") { model.readNews() }
        }
    }

/** Every version so far, for reading again. */
@Composable
fun WhatsNewScreen(back: () -> Unit) = Page(back, spacing = 14.dp) {
    PageTitle("What's new")
    Releases(WhatsNew.releases)
}

@Composable
private fun Releases(releases: List<Release>) {
    for (release in releases) {
        SectionLabel("Version ${release.version}")
        for (change in release.changes) Column(Modifier.fillMaxWidth().panel(), Arrangement.spacedBy(4.dp)) {
            Text(change.title, style = Theme.heading, color = Theme.text)
            Text(change.details, style = Theme.body, color = Theme.muted)
        }
    }
}
