package org.greensidegaming.chalkboard.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import org.greensidegaming.chalkboard.ui.components.PrimaryButton
import org.greensidegaming.chalkboard.ui.theme.ChalkboardTheme
import org.greensidegaming.chalkboard.ui.theme.MinTapTarget

/** Shown when a widget is added, and again from its long-press menu: pick what it shows. */
class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
        // Backing out must leave no half-made widget behind.
        setResult(RESULT_CANCELED, result)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setContent {
            var chosen by rememberSaveable { mutableStateOf(ArrayList(ChalkWidgetPrefs.parts(this, id))) }
            ChalkboardTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("What should this widget show?", style = MaterialTheme.typography.headlineSmall)
                        WidgetPart.entries.forEach { part ->
                            val on = part in chosen
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = MinTapTarget).toggleable(
                                    value = on,
                                    role = Role.Checkbox,
                                    onValueChange = { chosen = ArrayList(if (it) chosen + part else chosen - part) },
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = on, onCheckedChange = null)
                                Text(part.label, modifier = Modifier.padding(start = 12.dp))
                            }
                        }
                        PrimaryButton(
                            text = "Save widget",
                            enabled = chosen.isNotEmpty(),
                            onClick = {
                                ChalkWidgetPrefs.save(this@WidgetConfigActivity, id, chosen.toSet())
                                lifecycleScope.launch {
                                    updateWidgets(this@WidgetConfigActivity)
                                    setResult(RESULT_OK, result)
                                    finish()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
