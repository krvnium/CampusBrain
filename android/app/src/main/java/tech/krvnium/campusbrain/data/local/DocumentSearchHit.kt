package tech.krvnium.campusbrain.data.local

import androidx.room.ColumnInfo

data class DocumentSearchHit(
    @ColumnInfo(name = "chunkId") val chunkId: Long,
    @ColumnInfo(name = "documentId") val documentId: Long,
    @ColumnInfo(name = "documentTitle") val documentTitle: String,
    @ColumnInfo(name = "pageNumber") val pageNumber: Int,
    @ColumnInfo(name = "snippet") val snippet: String,
)
