package tech.krvnium.campusbrain.data.local

import androidx.room.ColumnInfo

data class EmbeddedChunkSearchRow(
    @ColumnInfo(name = "chunkId") val chunkId: Long,
    @ColumnInfo(name = "documentId") val documentId: Long,
    @ColumnInfo(name = "documentTitle") val documentTitle: String,
    @ColumnInfo(name = "pageNumber") val pageNumber: Int,
    @ColumnInfo(name = "text") val text: String,
    @ColumnInfo(name = "modelName") val modelName: String,
    @ColumnInfo(name = "dimensions") val dimensions: Int,
    @ColumnInfo(name = "vectorBlob") val vectorBlob: ByteArray,
)
