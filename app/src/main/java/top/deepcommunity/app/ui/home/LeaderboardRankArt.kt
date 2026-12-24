package top.deepcommunity.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

/** Each board has its own illustrated crest collection. Assets are local, never user supplied URLs. */
internal fun rankArtPath(board: Int, rank: Int): String? {
    if (rank !in 1..5) return null
    val boardName = when (board) {
        0 -> "total"
        1 -> "early"
        2 -> "active"
        else -> return null
    }
    return "file:///android_asset/rank-art/${boardName}-$rank.webp"
}

@Composable
internal fun LeaderboardRankArt(board: Int, rank: Int) {
    val art = rankArtPath(board, rank)
    var unavailable by remember(art) { mutableStateOf(false) }
    Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
        if (art == null || unavailable) {
            Text(
                rank.toString(), color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium, fontSize = 13.sp,
            )
        } else {
            val artSize = when (rank) { 1 -> 38; 2 -> 36; 3 -> 34; 4 -> 32; else -> 30 }
            // The five visible crests use decoded 192px WebP, without background download,
            // animated decoding, or one request per leaderboard row.
            AsyncImage(
                model = art, contentDescription = null,
                modifier = Modifier.size(artSize.dp), contentScale = ContentScale.Fit,
                onError = { unavailable = true },
            )
            val (background, foreground) = when (rank) {
                1 -> Color(0xFFFFDF81) to Color(0xFF2C170B)
                2 -> Color(0xFFE4F5FF) to Color(0xFF17324F)
                3 -> Color(0xFF8C472A) to Color(0xFFFFF2DC)
                4 -> Color(0xFF574083) to Color(0xFFF9EFFF)
                else -> Color(0xFF163B32) to Color(0xFFE7FFF1)
            }
            val chip = if (rank == 1) 15.dp else 14.dp
            Box(
                modifier = Modifier.align(Alignment.BottomEnd).defaultMinSize(minWidth = chip, minHeight = chip)
                    .background(background, RoundedCornerShape(4.dp))
                    .border(0.7.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(rank.toString(), color = foreground, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
