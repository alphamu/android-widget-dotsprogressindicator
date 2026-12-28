package com.alimuzaffar.sample.dotsprogressindicator

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.alimuzaffar.lib.widgets.compose.DotsProgressIndicator

class SampleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Sample() }
    }
}

@Composable
private fun Sample() {
    var isLoading by rememberSaveable { mutableStateOf(true) }
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.White)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BasicText("The dots follow after a second. Tap twice quickly and they stay as they are.")
        Button(if (isLoading) "Hide" else "Show") { isLoading = !isLoading }
        Title("Compose")
        ComposeDots(isLoading)
        Title("Views")
        ViewDots(isLoading)
    }
}

/** The defaults, dots that fill the width, and dots of a set size. */
@Composable
private fun ComposeDots(isLoading: Boolean) {
    val colors = listOf(
        colorResource(R.color.indigo),
        colorResource(R.color.teal),
        colorResource(R.color.amber),
        colorResource(R.color.pink),
    )
    DotsProgressIndicator(isVisible = isLoading)
    DotsProgressIndicator(
        modifier = Modifier.fillMaxWidth(),
        isVisible = isLoading,
        dotCount = 5,
        spacing = 24.dp,
        colors = colors,
    )
    DotsProgressIndicator(
        isVisible = isLoading,
        dotCount = 8,
        dotSize = 20.dp,
        spacing = 2.dp,
        colors = colors,
    )
}

/** The same from an XML layout, for apps that do not use Compose. */
@Composable
private fun ViewDots(isLoading: Boolean) {
    AndroidView(
        modifier = Modifier.fillMaxWidth(),
        factory = { context ->
            LayoutInflater.from(context).inflate(R.layout.view_dots, null) as ViewGroup
        },
        update = { parent ->
            for (i in 0 until parent.childCount) {
                parent.getChildAt(i).visibility = if (isLoading) View.VISIBLE else View.GONE
            }
        },
    )
}

@Composable
private fun Button(text: String, onClick: () -> Unit) {
    BasicText(
        text,
        Modifier
            .clip(RoundedCornerShape(50))
            .background(colorResource(R.color.indigo))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        style = TextStyle(color = Color.White, fontWeight = FontWeight.Medium),
    )
}

@Composable
private fun Title(text: String) {
    BasicText(text, style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold))
}
