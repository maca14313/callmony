package com.callmony.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.callmony.i18n.t
import com.callmony.theme.F
import com.callmony.ui.kit.C
import com.callmony.ui.kit.Field
import com.callmony.ui.kit.MdiIcon

data class PickOption(val key: String, val label: String, val detail: String = "")

/** Pick one from a list; long lists get a search box. */
@Composable
fun PickSheet(title: String, options: List<PickOption>, selected: String, onClose: () -> Unit, custom: (String) -> PickOption? = { null }, onPick: (String) -> Unit) {
    val C = C()
    var query by remember { mutableStateOf("") }
    val shown = options.filter { query.isBlank() || it.label.contains(query.trim(), true) || it.key.contains(query.trim(), true) || it.detail.contains(query.trim(), true) }
    val all = shown.ifEmpty { listOfNotNull(custom(query.trim())) }
    BottomSheet(title = title, onClose = onClose, noScroll = true) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 12.dp)) {
            if (options.size > 7) Field(value = query, onChangeText = { query = it }, placeholder = t("act.search"))
            LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                items(all, key = { it.key }) { o ->
                    val on = o.key == selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(o.key); onClose() }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(o.label, fontSize = F.body.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = C.ink, modifier = Modifier.weight(1f))
                        if (o.detail.isNotEmpty()) Text(o.detail, fontSize = F.small.sp, color = C.sub)
                        if (on) MdiIcon("check", 20, C.brand)
                    }
                }
            }
        }
    }
}
