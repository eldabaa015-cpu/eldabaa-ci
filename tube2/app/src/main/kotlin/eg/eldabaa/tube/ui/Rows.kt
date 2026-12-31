package eg.eldabaa.tube.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import eg.eldabaa.tube.net.VideoItem

/** بودكاست لو العنوان فيه الكلمة (عربي أو إنجليزي، أي حروف كبيرة أو صغيرة). */
fun isPodcast(title: String): Boolean =
    title.contains("بودكاست") || title.contains("podcast", ignoreCase = true)

/** صورة حقيقية دايمًا: لو الاستخراج ما رجعش صورة، صورة يوتيوب الثابتة بتاعة الفيديو. */
fun thumbOf(v: VideoItem): String? =
    v.thumb ?: eg.eldabaa.tube.core.VideoLinks.parse(v.url)?.youtubeId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

/** صورة الفيديو 16:9: اللون يبان بس وهي بتحمّل أو لو فشلت. */
@Composable
fun Thumb(v: VideoItem, modifier: Modifier = Modifier, corner: Int = 12) {
    Box(modifier.aspectRatio(16f / 9f).clip(RoundedCornerShape(corner.dp))) {
        AsyncImage(
            model = thumbOf(v), contentDescription = null,
            placeholder = ColorPainter(TubeColors.Mint), error = ColorPainter(TubeColors.Mint),
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
        )
        val d = Fmt.duration(v.durationSec)
        if (d.isNotEmpty() || v.isShort) {
            Text(
                if (v.isShort) "شورت" else d, color = Color.White, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                    .background(Color(0xCC000000), RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

/** علامة «بودكاست» صغيرة. */
@Composable
fun PodcastTag() {
    Text(
        "بودكاست", color = Color.White, fontSize = 11.sp,
        modifier = Modifier.padding(top = 4.dp).background(Color(0xFF7B1FA2), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp).testTag("podcastTag"),
    )
}

/** صف فيديو زي يوتيوب: صورة 16:9 وعليها المدة، والعنوان سطرين، وسطر ميتا هادي. */
@Composable
fun VideoRow(v: VideoItem, dark: Boolean = false, onClick: () -> Unit) {
    val fg = if (dark) Color.White else MaterialTheme.colorScheme.onSurface
    val muted = if (dark) Color(0xFFB8C4C2) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp)
            .semantics { contentDescription = v.title },
        verticalAlignment = Alignment.Top,
    ) {
        Thumb(v, Modifier.width(160.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(v.title, color = fg, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            val meta = listOf(v.channel, Fmt.views(v.views)).filter { it.isNotBlank() }.joinToString(" • ")
            Text(meta, color = muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (isPodcast(v.title)) PodcastTag()
        }
    }
}

/** كارت كبير زي رئيسية يوتيوب: الصورة بعرض الشاشة، وتحتها العنوان والقناة والمشاهدات. */
@Composable
fun VideoCard(v: VideoItem, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(bottom = 14.dp)
            .semantics { contentDescription = v.title },
    ) {
        Thumb(v, Modifier.fillMaxWidth(), corner = 0)
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(v.title, color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            val meta = listOf(v.channel, Fmt.views(v.views)).filter { it.isNotBlank() }.joinToString(" • ")
            if (meta.isNotEmpty()) Text(meta, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (isPodcast(v.title)) PodcastTag()
        }
    }
}

/** صف أفقي بكروت صغيرة (للأقسام زي «أناشيد وقصائد مقترحة»). */
@Composable
fun VideoShelf(title: String, list: List<VideoItem>, onOpen: (VideoItem) -> Unit) {
    if (list.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(title, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 8.dp)) {
            items(list, key = { it.url }) { v ->
                Column(Modifier.width(200.dp).padding(4.dp).clickable { onOpen(v) }.semantics { contentDescription = v.title }) {
                    Thumb(v, Modifier.fillMaxWidth(), corner = 10)
                    Text(v.title, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    if (v.channel.isNotBlank()) Text(v.channel, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (isPodcast(v.title)) PodcastTag()
                }
            }
        }
    }
}

/** صف المواقع في الرئيسية: أول 8 مواقع، والدوسة بتفتح الموقع جوه التطبيق. */
@Composable
fun SitesRow(onSite: (SiteTile) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 8.dp), modifier = Modifier.fillMaxWidth().testTag("homeSites")) {
        items(SITE_TILES.take(8), key = { it.site.name }) { t ->
            Column(Modifier.width(72.dp).padding(4.dp).clickable { onSite(t) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 2.dp, modifier = Modifier.size(48.dp)) {
                    Image(painterResource(t.icon), contentDescription = t.name, modifier = Modifier.padding(9.dp))
                }
                Text(t.name, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}
