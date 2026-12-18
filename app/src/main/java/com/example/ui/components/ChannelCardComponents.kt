package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelEpgStatus
import com.example.data.preferences.IpTvSettings
import com.example.data.preferences.PlayerCardSize
import com.example.ui.theme.AppIcons
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TivonTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatEpgMarqueeText(
    epgStatus: ChannelEpgStatus?,
    timeFmt: SimpleDateFormat
): String? {
    val currentProg = epgStatus?.currentProgram ?: return null
    val nextProg = epgStatus.nextProgram
    return buildString {
        append(timeFmt.format(Date(currentProg.startTimeMs)))
        append("-")
        append(timeFmt.format(Date(currentProg.stopTimeMs)))
        append(" • ")
        append(currentProg.title)
        if (nextProg != null) {
            append("   •   Sonra (")
            append(timeFmt.format(Date(nextProg.startTimeMs)))
            append("): ")
            append(nextProg.title)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayerChannelCarousel(
    channelList: List<ChannelEntity>,
    currentIndex: Int,
    epgMap: Map<Long, ChannelEpgStatus>,
    settings: IpTvSettings,
    carouselListState: LazyListState,
    onSelectChannel: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = TivonTheme.colors
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale("tr", "TR")) }
    val logoSize = when (settings.playerCardSize) {
        PlayerCardSize.COMPACT -> 24.dp
        PlayerCardSize.NORMAL -> 30.dp
        PlayerCardSize.LARGE -> 36.dp
    }

    LazyRow(
        state = carouselListState,
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("player_channel_carousel")
    ) {
        itemsIndexed(
            items = channelList,
            key = { index, ch -> "${ch.id}_$index" }
        ) { index, ch ->
            val isActive = index == currentIndex
            val epgStatus = epgMap[ch.id]
            val epgMarqueeText = if (settings.showCardEpgMarquee) {
                formatEpgMarqueeText(epgStatus, timeFmt)
            } else {
                null
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isActive) palette.container else palette.surfaceCard.copy(alpha = 0.94f),
                border = BorderStroke(
                    width = if (isActive) 1.5.dp else 1.dp,
                    color = if (isActive) palette.primary else palette.surfaceBorder
                ),
                modifier = Modifier
                    .width(settings.playerCardSize.widthDp.dp)
                    .height(settings.playerCardSize.heightDp.dp)
                    .tvFocusBorder(RoundedCornerShape(8.dp))
                    .clickable { onSelectChannel(index) }
                    .testTag("player_carousel_item_$index")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.showCardLogos) {
                        if (ch.tvgLogo.isNotBlank()) {
                            AsyncImage(
                                model = ch.tvgLogo,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(logoSize)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        } else {
                            Icon(
                                imageVector = AppIcons.liveTv,
                                contentDescription = null,
                                tint = if (isActive) palette.primary else palette.textSecondary,
                                modifier = Modifier.size((logoSize.value - 4).dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = ch.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (isActive) palette.primary else palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (epgMarqueeText != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = epgMarqueeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) palette.primary.copy(alpha = 0.9f) else palette.textSecondary,
                                maxLines = 1,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .basicMarquee(
                                        iterations = Int.MAX_VALUE,
                                        velocity = settings.cardMarqueeSpeed.dpPerSec.dp
                                    )
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { epgStatus?.progressFraction() ?: 0f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.dp),
                                color = palette.primary,
                                trackColor = PureBlack
                            )
                        } else if (settings.showCardEpgMarquee && ch.groupTitle.isNotBlank()) {
                            Spacer(modifier = Modifier.height(1.dp))
                            Text(
                                text = ch.groupTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textDim,
                                maxLines = 1,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .basicMarquee(
                                        iterations = Int.MAX_VALUE,
                                        velocity = settings.cardMarqueeSpeed.dpPerSec.dp
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}
