package com.ted.gitred.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import com.ted.gitred.data.Mirror

/** 图片先走镜像；加载失败自动退回原地址。非 GitHub 图片直接加载。 */
@Composable
fun MirrorImage(
    url: String,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier
) {
    val context = LocalContext.current
    var useDirect by remember(url) { mutableStateOf(false) }
    val candidates = Mirror.imageCandidates(url)
    val data = if (useDirect || candidates.size == 1) url else candidates.first()

    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(data)
            .crossfade(true)
            .build(),
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        onState = { state ->
            if (!useDirect && candidates.size > 1 && state is AsyncImagePainter.State.Error) {
                useDirect = true
            }
        }
    )
}
