package com.repknot.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.repknot.domain.ExerciseFinding
import com.repknot.app.ui.theme.GlassSurface

@Composable
internal fun CompletionFeedback(session: WorkoutUiState.Session, review: WorkoutReview, marked: Int) {
    var expanded by rememberSaveable(session.row.id) { mutableStateOf(false) }
    val logged = session.exercises.count { it.sets.isNotEmpty() }
    val total = session.exercises.size
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GlassSurface(MaterialTheme.shapes.large) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Workout review", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            // The page's own marks say what moved; a second verdict here, on the review's stricter
            // rules, contradicted them (task 109). With nothing to compare, the card says why.
            if (reviewSaysWhy(review.session.size, marked)) {
                Text(when {
                    logged == 0 -> "No sets logged"
                    total == 1 -> "1 exercise logged"
                    else -> "$logged of $total exercises logged"
                }, style = MaterialTheme.typography.titleMedium)
                Text(review.summary, style = MaterialTheme.typography.bodySmall, color = muted)
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text("Last 7 days · ${review.week}", style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                Text(if (expanded) "Hide details" else "How this compares")
            }
            if (expanded) {
                Text("Each exercise counts once this week. We look back 28 days and compare matches less than 14 days apart.",
                    style = MaterialTheme.typography.bodySmall, color = muted)
                Text("Matches need the same exercise position, load, unit and number of top sets. We compare time or reps, adding RIR when recorded for every top set.",
                    style = MaterialTheme.typography.bodySmall, color = muted)
                if (review.session.isNotEmpty()) Evidence("This workout", review.session)
                if (review.other.isNotEmpty()) Evidence("Other exercises this week", review.other)
            }
        }
    }
}

@Composable
internal fun Evidence(title: String, findings: List<ExerciseFinding>) {
    Text(title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary)
    findings.forEach { finding ->
        val latest = finding.evidence.last()
        Text("${latest.name} · ${finding.resultLabel()}", style = MaterialTheme.typography.titleSmall)
        for (exposure in finding.evidence.asReversed()) {
            Text(exposureLine(exposure.copy(sets = exposure.topSets)), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
