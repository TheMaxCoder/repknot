package com.repknot.app

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.repknot.domain.ExerciseFinding

@Composable
internal fun CompletionFeedback(session: WorkoutUiState.Session, review: WorkoutReview) {
    var expanded by rememberSaveable(session.row.id) { mutableStateOf(false) }
    val sets = session.exercises.sumOf { it.sets.size }
    val logged = session.exercises.count { it.sets.isNotEmpty() }
    val total = session.exercises.size
    val setCount = if (sets == 1) "1 set" else "$sets sets"
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Workout review", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary)
                Text(listOfNotNull(setCount, review.minutes?.let { "$it min" }).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = muted)
            }
            val matched = review.session.size
            val headline = when {
                matched > 0 -> review.summary
                logged == 0 -> "No sets logged"
                total == 1 -> "1 exercise logged"
                else -> "$logged of $total exercises logged"
            }
            Text(headline, style = MaterialTheme.typography.titleMedium)
            val detail = when {
                matched == 0 -> review.summary
                logged == 1 -> "Compared with the previous match"
                else -> "$matched of $logged exercises matched"
            }
            Text(detail, style = MaterialTheme.typography.bodySmall, color = muted)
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
